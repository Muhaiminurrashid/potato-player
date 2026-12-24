package com.personal.musicplayer.playback

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.personal.musicplayer.data.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlaybackState(
    val currentSong: Song? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val queue: List<Song> = emptyList(),
    val currentIndex: Int = -1
)

class PlayerConnection(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controller: MediaController? = null
    private var positionPollJob: Job? = null
    private var songLookup: Map<String, Song> = emptyMap()

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            syncFromPlayer(player)
        }
    }

    fun connect() {
        if (controller != null) return
        scope.launch {
            runCatching {
                val token = SessionToken(
                    context,
                    ComponentName(context, PlaybackService::class.java)
                )
                val built = MediaController.Builder(context, token).buildAsync().await()
                controller = built
                built.addListener(playerListener)
                syncFromPlayer(built)
                startPositionPolling()
            }
        }
    }

    fun updateCatalog(songs: List<Song>) {
        songLookup = songs.associateBy { it.id.toString() }
        controller?.let { syncFromPlayer(it) }
    }

    fun playSong(song: Song, queue: List<Song>) {
        val activeController = controller ?: return
        val effectiveQueue = if (queue.isEmpty()) listOf(song) else queue
        songLookup = (songLookup + effectiveQueue.associateBy { it.id.toString() })
        val startIndex = effectiveQueue.indexOfFirst { it.id == song.id }.coerceAtLeast(0)

        val mediaItems = effectiveQueue.map { it.toMediaItem() }
        activeController.setMediaItems(mediaItems, startIndex, 0L)
        activeController.prepare()
        activeController.play()
    }

    fun shuffleAndPlay(songs: List<Song>) {
        if (songs.isEmpty()) return
        val activeController = controller ?: return
        songLookup = (songLookup + songs.associateBy { it.id.toString() })
        activeController.shuffleModeEnabled = true
        val randomStart = songs.indices.random()
        activeController.setMediaItems(songs.map { it.toMediaItem() }, randomStart, 0L)
        activeController.prepare()
        activeController.play()
    }

    fun togglePlayPause() {
        val activeController = controller ?: return
        if (activeController.isPlaying) {
            activeController.pause()
        } else {
            activeController.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val activeController = controller ?: return
        activeController.seekTo(positionMs.coerceAtLeast(0L))
        _playbackState.value = _playbackState.value.copy(positionMs = positionMs.coerceAtLeast(0L))
    }

    fun skipNext() {
        val activeController = controller ?: return
        if (activeController.hasNextMediaItem()) {
            activeController.seekToNextMediaItem()
        }
    }

    fun skipPrevious() {
        val activeController = controller ?: return
        if (activeController.currentPosition > 3000L) {
            activeController.seekTo(0L)
        } else if (activeController.hasPreviousMediaItem()) {
            activeController.seekToPreviousMediaItem()
        } else {
            activeController.seekTo(0L)
        }
    }

    fun toggleShuffle() {
        val activeController = controller ?: return
        activeController.shuffleModeEnabled = !activeController.shuffleModeEnabled
        syncFromPlayer(activeController)
    }

    fun cycleRepeatMode() {
        val activeController = controller ?: return
        val nextMode = when (activeController.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        activeController.repeatMode = nextMode
        syncFromPlayer(activeController)
    }

    fun skipToQueueIndex(index: Int) {
        val activeController = controller ?: return
        if (index in 0 until activeController.mediaItemCount) {
            activeController.seekToDefaultPosition(index)
            activeController.play()
        }
    }

    fun release() {
        positionPollJob?.cancel()
        controller?.removeListener(playerListener)
        controller?.release()
        controller = null
    }

    private fun startPositionPolling() {
        positionPollJob?.cancel()
        positionPollJob = scope.launch {
            while (isActive) {
                val activeController = controller
                if (activeController != null && activeController.isPlaying) {
                    _playbackState.value = _playbackState.value.copy(
                        positionMs = activeController.currentPosition.coerceAtLeast(0L),
                        durationMs = activeController.duration.coerceAtLeast(0L)
                    )
                }
                delay(250L)
            }
        }
    }

    private fun syncFromPlayer(player: Player) {
        val count = player.mediaItemCount
        val queue = buildList {
            for (i in 0 until count) {
                val item = player.getMediaItemAt(i)
                val matched = songLookup[item.mediaId]
                if (matched != null) {
                    add(matched)
                }
            }
        }

        val currentMediaId = player.currentMediaItem?.mediaId
        val currentSong = currentMediaId?.let { songLookup[it] }
        val duration = player.duration.takeIf { it > 0L } ?: currentSong?.durationMs ?: 0L

        _playbackState.value = PlaybackState(
            currentSong = currentSong,
            isPlaying = player.isPlaying,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = duration,
            shuffleEnabled = player.shuffleModeEnabled,
            repeatMode = player.repeatMode,
            queue = queue,
            currentIndex = player.currentMediaItemIndex
        )
    }

    private fun Song.toMediaItem(): MediaItem {
        val extras = Bundle().apply {
            putLong("albumId", albumId)
            putLong("durationMs", durationMs)
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(artworkUri)
            .setExtras(extras)
            .build()

        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(contentUri)
            .setMediaMetadata(metadata)
            .build()
    }
}
