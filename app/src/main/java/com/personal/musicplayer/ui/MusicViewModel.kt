package com.personal.musicplayer.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.os.Build
import android.util.Size
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.palette.graphics.Palette
import com.personal.musicplayer.data.analytics.AnalyticsCalculator
import com.personal.musicplayer.data.analytics.AnalyticsRange
import com.personal.musicplayer.data.analytics.AnalyticsSummary
import com.personal.musicplayer.data.analytics.PlaybackAnalyticsTracker
import com.personal.musicplayer.data.local.MusicDatabase
import com.personal.musicplayer.data.model.Album
import com.personal.musicplayer.data.model.Playlist
import com.personal.musicplayer.data.model.Song
import com.personal.musicplayer.data.repository.MusicRepository
import com.personal.musicplayer.playback.PlaybackState
import com.personal.musicplayer.playback.PlayerConnection
import com.personal.musicplayer.ui.theme.SurfaceElevated
import com.personal.musicplayer.ui.util.AlbumSortOrder
import com.personal.musicplayer.ui.util.MusicUtils
import com.personal.musicplayer.ui.util.SongSortOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SleepTimerState(
    val remainingMs: Long = 0L,
    val endOfTrack: Boolean = false
) {
    val isActive: Boolean get() = remainingMs > 0L || endOfTrack
}

class MusicViewModel(application: Application) : AndroidViewModel(application) {

    private val database = MusicDatabase.getInstance(application)
    private val repository = MusicRepository(application, database.playlistDao())
    private val analyticsDao = database.analyticsDao()
    private val analyticsTracker = PlaybackAnalyticsTracker(analyticsDao)
    private val playerConnection = PlayerConnection(application)

    private val _hasPermission = MutableStateFlow(false)
    val hasPermission: StateFlow<Boolean> = _hasPermission.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _songSortOrder = MutableStateFlow(SongSortOrder.TITLE_ASC)
    val songSortOrder: StateFlow<SongSortOrder> = _songSortOrder.asStateFlow()

    private val _albumSearchQuery = MutableStateFlow("")
    val albumSearchQuery: StateFlow<String> = _albumSearchQuery.asStateFlow()

    private val _albumSortOrder = MutableStateFlow(AlbumSortOrder.TITLE_ASC)
    val albumSortOrder: StateFlow<AlbumSortOrder> = _albumSortOrder.asStateFlow()

    private val _dominantColor = MutableStateFlow(SurfaceElevated)
    val dominantColor: StateFlow<Color> = _dominantColor.asStateFlow()

    private val _sleepTimer = MutableStateFlow(SleepTimerState())
    val sleepTimer: StateFlow<SleepTimerState> = _sleepTimer.asStateFlow()

    private val _analyticsRange = MutableStateFlow(AnalyticsRange.ALL_TIME)
    val analyticsRange: StateFlow<AnalyticsRange> = _analyticsRange.asStateFlow()

    private var sleepTimerJob: Job? = null

    val songs: StateFlow<List<Song>> = repository.songs
    val albums: StateFlow<List<Album>> = repository.albums
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val playlists: StateFlow<List<Playlist>> = repository.playlists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val favoriteIds: StateFlow<Set<Long>> = repository.favoriteIds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val filteredSongs: StateFlow<List<Song>> = combine(
        songs,
        searchQuery,
        songSortOrder
    ) { all, query, order ->
        MusicUtils.sortSongs(MusicUtils.filterSongs(all, query), order)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredAlbums: StateFlow<List<Album>> = combine(
        albums,
        albumSearchQuery,
        albumSortOrder
    ) { all, query, order ->
        MusicUtils.sortAlbums(MusicUtils.filterAlbums(all, query), order)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteSongs: StateFlow<List<Song>> = combine(songs, favoriteIds) { all, favs ->
        all.filter { it.id in favs }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playbackState: StateFlow<PlaybackState> = playerConnection.playbackState

    val currentSongId: StateFlow<Long?> = playbackState
        .map { it.currentSong?.id }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val analyticsSummary: StateFlow<AnalyticsSummary> = combine(
        analyticsDao.observeAllPlayEvents(),
        analyticsRange
    ) { events, range ->
        AnalyticsCalculator.computeSummary(events = events, range = range)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AnalyticsSummary())

    init {
        playerConnection.connect()
        viewModelScope.launch {
            var lastSongId: Long? = null
            playbackState.collect { state ->
                analyticsTracker.onPlaybackState(state)
                val current = state.currentSong
                if (current != null && current.id != lastSongId) {
                    if (lastSongId != null && _sleepTimer.value.endOfTrack) {
                        playerConnection.pause()
                        cancelSleepTimer()
                    }
                    lastSongId = current.id
                    extractDominantColor(current)
                }
            }
        }
    }

    fun onPermissionResult(granted: Boolean) {
        _hasPermission.value = granted
        if (granted) {
            loadLibraryOnLaunch()
        }
    }

    private fun loadLibraryOnLaunch() {
        viewModelScope.launch {
            val cached = repository.loadCachedSongs()
            if (cached.isNotEmpty()) {
                playerConnection.updateCatalog(cached)
            } else {
                rescanLibrary()
            }
        }
    }

    fun rescanLibrary(onComplete: ((Int) -> Unit)? = null) {
        if (_isScanning.value) return
        viewModelScope.launch {
            _isScanning.value = true
            try {
                val scanned = repository.scanDeviceMusic()
                playerConnection.updateCatalog(scanned)
                onComplete?.invoke(scanned.size)
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateSongSortOrder(order: SongSortOrder) {
        _songSortOrder.value = order
    }

    fun updateAlbumSearchQuery(query: String) {
        _albumSearchQuery.value = query
    }

    fun updateAlbumSortOrder(order: AlbumSortOrder) {
        _albumSortOrder.value = order
    }

    fun setAnalyticsRange(range: AnalyticsRange) {
        _analyticsRange.value = range
    }

    fun clearAnalytics() {
        viewModelScope.launch(Dispatchers.IO) {
            analyticsDao.clearAllPlayEvents()
        }
    }

    fun playSong(song: Song, queue: List<Song> = filteredSongs.value) {
        playerConnection.playSong(song, queue)
    }

    fun shuffleAndPlay(queue: List<Song> = songs.value) {
        playerConnection.shuffleAndPlay(queue)
    }

    fun playNext(song: Song) = playerConnection.playNext(song)
    fun addToQueue(song: Song) = playerConnection.addToQueue(song)
    fun removeFromQueue(index: Int) = playerConnection.removeFromQueue(index)

    fun togglePlayPause() = playerConnection.togglePlayPause()
    fun dismissPlayback() {
        cancelSleepTimer()
        playerConnection.dismissPlayback()
    }
    fun seekTo(positionMs: Long) = playerConnection.seekTo(positionMs)

    fun setSleepTimerMinutes(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            _sleepTimer.value = SleepTimerState()
            return
        }
        val totalMs = minutes * 60_000L
        _sleepTimer.value = SleepTimerState(remainingMs = totalMs, endOfTrack = false)
        sleepTimerJob = viewModelScope.launch {
            var remaining = totalMs
            while (isActive && remaining > 0L) {
                delay(1000L)
                remaining = (remaining - 1000L).coerceAtLeast(0L)
                _sleepTimer.value = SleepTimerState(remainingMs = remaining, endOfTrack = false)
            }
            if (isActive) {
                playerConnection.pause()
                _sleepTimer.value = SleepTimerState()
            }
        }
    }

    fun setSleepAtEndOfTrack() {
        sleepTimerJob?.cancel()
        _sleepTimer.value = SleepTimerState(remainingMs = 0L, endOfTrack = true)
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        _sleepTimer.value = SleepTimerState()
    }
    fun skipNext() = playerConnection.skipNext()
    fun skipPrevious() = playerConnection.skipPrevious()
    fun toggleShuffle() = playerConnection.toggleShuffle()
    fun cycleRepeatMode() = playerConnection.cycleRepeatMode()
    fun skipToQueueIndex(index: Int) = playerConnection.skipToQueueIndex(index)

    fun toggleFavorite(songId: Long) {
        viewModelScope.launch {
            repository.toggleFavorite(songId)
        }
    }

    fun createPlaylist(name: String) {
        viewModelScope.launch {
            repository.createPlaylist(name)
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        viewModelScope.launch {
            repository.renamePlaylist(playlistId, newName)
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
        }
    }

    fun addSongToPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch {
            repository.addSongToPlaylist(playlistId, songId)
        }
    }

    fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch {
            repository.removeSongFromPlaylist(playlistId, songId)
        }
    }

    private fun extractDominantColor(song: Song) {
        viewModelScope.launch(Dispatchers.IO) {
            val bitmap = loadSongBitmap(song)
            if (bitmap == null) {
                _dominantColor.value = SurfaceElevated
                return@launch
            }
            val palette = Palette.from(bitmap).generate()
            val rgb = palette.getVibrantColor(
                palette.getMutedColor(
                    palette.getDominantColor(0xFF1E1E24.toInt())
                )
            )
            withContext(Dispatchers.Main) {
                _dominantColor.value = Color(rgb)
            }
        }
    }

    private fun loadSongBitmap(song: Song): Bitmap? {
        val ctx = getApplication<Application>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                return ctx.contentResolver.loadThumbnail(song.contentUri, Size(256, 256), null)
            }
        }
        runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(ctx, song.contentUri)
                val bytes = retriever.embeddedPicture
                if (bytes != null) {
                    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }
            } finally {
                retriever.release()
            }
        }
        return null
    }

    override fun onCleared() {
        sleepTimerJob?.cancel()
        analyticsTracker.flushAndRelease()
        repository.stopObservingMediaStore()
        playerConnection.release()
        super.onCleared()
    }
}
