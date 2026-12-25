package com.personal.musicplayer.data.repository

import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import com.personal.musicplayer.data.local.FavoriteSongEntity
import com.personal.musicplayer.data.local.PlaylistDao
import com.personal.musicplayer.data.local.PlaylistEntity
import com.personal.musicplayer.data.local.PlaylistSongCrossRef
import com.personal.musicplayer.data.local.SongEntity
import com.personal.musicplayer.data.model.Album
import com.personal.musicplayer.data.model.Playlist
import com.personal.musicplayer.data.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MusicRepository(
    private val context: Context,
    private val playlistDao: PlaylistDao
) {
    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _songs.asStateFlow()

    private var mediaObserver: ContentObserver? = null
    private var debounceJob: Job? = null

    fun startObservingMediaStore(scope: CoroutineScope, onMediaChanged: () -> Unit) {
        if (mediaObserver != null) return
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                debounceJob?.cancel()
                debounceJob = scope.launch {
                    delay(1200L)
                    onMediaChanged()
                }
            }
        }
        mediaObserver = observer
        context.contentResolver.registerContentObserver(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            true,
            observer
        )
    }

    fun stopObservingMediaStore() {
        debounceJob?.cancel()
        mediaObserver?.let { observer ->
            runCatching { context.contentResolver.unregisterContentObserver(observer) }
        }
        mediaObserver = null
    }

    val albums: Flow<List<Album>> = _songs.map { songList ->
        songList
            .groupBy { it.albumId }
            .values
            .map { albumSongs ->
                val first = albumSongs.first()
                Album(
                    id = first.albumId,
                    title = first.album,
                    artist = first.artist,
                    artworkUri = first.artworkUri,
                    songs = albumSongs.sortedBy { it.title.lowercase() }
                )
            }
            .sortedBy { it.title.lowercase() }
    }

    val favoriteIds: Flow<Set<Long>> = playlistDao.observeFavoriteSongIds().map { it.toSet() }

    val playlists: Flow<List<Playlist>> = combine(
        playlistDao.observePlaylists(),
        playlistDao.observeAllPlaylistSongs(),
        _songs
    ) { playlistEntities, crossRefs, allSongs ->
        val songMap = allSongs.associateBy { it.id }
        val refsByPlaylist = crossRefs.groupBy { it.playlistId }
        playlistEntities.map { entity ->
            val refs = refsByPlaylist[entity.id].orEmpty()
            val orderedSongs = refs.mapNotNull { songMap[it.songId] }
            Playlist(
                id = entity.id,
                name = entity.name,
                songIds = refs.map { it.songId },
                songs = orderedSongs
            )
        }
    }

    suspend fun loadCachedSongs(): List<Song> = withContext(Dispatchers.IO) {
        val cached = playlistDao.getCachedSongs().map { entity ->
            Song(
                id = entity.id,
                title = entity.title,
                artist = entity.artist,
                album = entity.album,
                albumId = entity.albumId,
                durationMs = entity.durationMs,
                contentUri = Uri.parse(entity.contentUri),
                artworkUri = Uri.parse(entity.artworkUri),
                dateAdded = entity.dateAdded,
                mimeType = entity.mimeType
            )
        }
        if (cached.isNotEmpty()) {
            _songs.value = cached
        }
        cached
    }

    suspend fun scanDeviceMusic(): List<Song> = withContext(Dispatchers.IO) {
        val scanned = mutableListOf<Song>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.MIME_TYPE
        )

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 0"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        context.contentResolver.query(
            collection,
            projection,
            selection,
            null,
            sortOrder
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val dateAddedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val mimeTypeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)

            val albumArtBaseUri = Uri.parse("content://media/external/audio/albumart")

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: "Unknown Title"
                val rawArtist = cursor.getString(artistCol)
                val artist = if (rawArtist.isNullOrBlank() || rawArtist == "<unknown>") {
                    "Unknown Artist"
                } else {
                    rawArtist
                }
                val rawAlbum = cursor.getString(albumCol)
                val album = if (rawAlbum.isNullOrBlank() || rawAlbum == "<unknown>") {
                    "Unknown Album"
                } else {
                    rawAlbum
                }
                val albumId = cursor.getLong(albumIdCol)
                val durationMs = cursor.getLong(durationCol)
                val dateAdded = cursor.getLong(dateAddedCol)
                val mimeType = cursor.getString(mimeTypeCol) ?: "audio/*"

                val contentUri = ContentUris.withAppendedId(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    id
                )
                val artworkUri = ContentUris.withAppendedId(albumArtBaseUri, albumId)

                scanned.add(
                    Song(
                        id = id,
                        title = title,
                        artist = artist,
                        album = album,
                        albumId = albumId,
                        durationMs = durationMs,
                        contentUri = contentUri,
                        artworkUri = artworkUri,
                        dateAdded = dateAdded,
                        mimeType = mimeType
                    )
                )
            }
        }

        playlistDao.replaceAllSongs(
            scanned.map { song ->
                SongEntity(
                    id = song.id,
                    title = song.title,
                    artist = song.artist,
                    album = song.album,
                    albumId = song.albumId,
                    durationMs = song.durationMs,
                    contentUri = song.contentUri.toString(),
                    artworkUri = song.artworkUri.toString(),
                    dateAdded = song.dateAdded,
                    mimeType = song.mimeType
                )
            }
        )
        _songs.value = scanned
        scanned
    }

    suspend fun createPlaylist(name: String): Long {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return -1L
        return playlistDao.insertPlaylist(PlaylistEntity(name = trimmed))
    }

    suspend fun renamePlaylist(playlistId: Long, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isNotEmpty()) {
            playlistDao.renamePlaylist(playlistId, trimmed)
        }
    }

    suspend fun deletePlaylist(playlistId: Long) {
        playlistDao.deletePlaylist(playlistId)
    }

    suspend fun addSongToPlaylist(playlistId: Long, songId: Long) {
        val nextPos = playlistDao.nextPosition(playlistId)
        playlistDao.addSongToPlaylist(
            PlaylistSongCrossRef(
                playlistId = playlistId,
                songId = songId,
                position = nextPos
            )
        )
    }

    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        playlistDao.removeSongFromPlaylist(playlistId, songId)
    }

    suspend fun toggleFavorite(songId: Long) {
        if (playlistDao.isFavorite(songId)) {
            playlistDao.removeFavorite(songId)
        } else {
            playlistDao.addFavorite(FavoriteSongEntity(songId = songId))
        }
    }
}
