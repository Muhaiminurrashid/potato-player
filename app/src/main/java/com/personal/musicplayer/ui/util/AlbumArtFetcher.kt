package com.personal.musicplayer.ui.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Size
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.key.Keyer
import coil.request.Options
import androidx.core.graphics.drawable.toDrawable
import com.personal.musicplayer.data.model.Album
import com.personal.musicplayer.data.model.Song

enum class SongSortOrder(val label: String) {
    TITLE_ASC("Title A–Z"),
    DATE_ADDED_DESC("Recently Added"),
    ARTIST_ASC("Artist"),
    DURATION_DESC("Duration")
}

enum class AlbumSortOrder(val label: String) {
    TITLE_ASC("Title A–Z"),
    ARTIST_ASC("Artist"),
    TRACK_COUNT_DESC("Most Tracks")
}

data class AudioArtworkRequest(
    val contentUri: Uri,
    val artworkUri: Uri
)

class AudioArtworkKeyer : Keyer<AudioArtworkRequest> {
    override fun key(data: AudioArtworkRequest, options: Options): String {
        return "${data.contentUri}_${data.artworkUri}"
    }
}

class AudioArtworkFetcher(
    private val context: Context,
    private val data: AudioArtworkRequest,
    private val options: Options
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val bitmap = loadBitmap() ?: return null
        return DrawableResult(
            drawable = bitmap.toDrawable(context.resources),
            isSampled = true,
            dataSource = DataSource.DISK
        )
    }

    private fun loadBitmap(): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                return context.contentResolver.loadThumbnail(
                    data.contentUri,
                    Size(512, 512),
                    null
                )
            }
        }

        runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, data.contentUri)
                val embedded = retriever.embeddedPicture
                if (embedded != null) {
                    return BitmapFactory.decodeByteArray(embedded, 0, embedded.size)
                }
            } finally {
                retriever.release()
            }
        }

        runCatching {
            context.contentResolver.openInputStream(data.artworkUri)?.use { stream ->
                return BitmapFactory.decodeStream(stream)
            }
        }

        return null
    }

    class Factory(private val context: Context) : Fetcher.Factory<AudioArtworkRequest> {
        override fun create(
            data: AudioArtworkRequest,
            options: Options,
            imageLoader: ImageLoader
        ): Fetcher = AudioArtworkFetcher(context.applicationContext, data, options)
    }
}

object MusicUtils {
    fun formatDuration(durationMs: Long): String {
        if (durationMs <= 0L) return "0:00"
        val totalSeconds = durationMs / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return "%d:%02d".format(minutes, seconds)
    }

    fun matchesQuery(title: String, artist: String, album: String, query: String): Boolean {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return true
        return title.contains(trimmed, ignoreCase = true) ||
            artist.contains(trimmed, ignoreCase = true) ||
            album.contains(trimmed, ignoreCase = true)
    }

    fun filterSongs(songs: List<Song>, query: String): List<Song> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return songs
        return songs.filter { song ->
            matchesQuery(song.title, song.artist, song.album, trimmed)
        }
    }

    fun sortSongs(songs: List<Song>, order: SongSortOrder): List<Song> {
        return when (order) {
            SongSortOrder.TITLE_ASC -> songs.sortedBy { it.title.lowercase() }
            SongSortOrder.DATE_ADDED_DESC -> songs.sortedByDescending { it.dateAdded }
            SongSortOrder.ARTIST_ASC -> songs.sortedWith(
                compareBy<Song> { it.artist.lowercase() }.thenBy { it.title.lowercase() }
            )
            SongSortOrder.DURATION_DESC -> songs.sortedByDescending { it.durationMs }
        }
    }

    fun filterAlbums(albums: List<Album>, query: String): List<Album> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return albums
        return albums.filter { album ->
            album.title.contains(trimmed, ignoreCase = true) ||
                album.artist.contains(trimmed, ignoreCase = true)
        }
    }

    fun sortAlbums(albums: List<Album>, order: AlbumSortOrder): List<Album> {
        return when (order) {
            AlbumSortOrder.TITLE_ASC -> albums.sortedBy { it.title.lowercase() }
            AlbumSortOrder.ARTIST_ASC -> albums.sortedWith(
                compareBy<Album> { it.artist.lowercase() }.thenBy { it.title.lowercase() }
            )
            AlbumSortOrder.TRACK_COUNT_DESC -> albums.sortedWith(
                compareByDescending<Album> { it.songs.size }.thenBy { it.title.lowercase() }
            )
        }
    }
}
