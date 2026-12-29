package com.personal.musicplayer.data.analytics

import android.os.SystemClock
import com.personal.musicplayer.data.local.AnalyticsDao
import com.personal.musicplayer.data.local.PlayEventEntity
import com.personal.musicplayer.data.model.Song
import com.personal.musicplayer.playback.PlaybackState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class PlaybackAnalyticsTracker(
    private val analyticsDao: AnalyticsDao
) {
    private class ActiveSession(
        val song: Song,
        val startedAtMs: Long,
        var accumulatedMs: Long = 0L,
        var lastFlushedMs: Long = 0L,
        var playCounted: Boolean = false,
        var rowId: Long? = null,
        var lastPositionMs: Long = 0L
    )

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val dbMutex = Mutex()

    private var activeSession: ActiveSession? = null
    private var wasPlaying: Boolean = false
    private var lastTickElapsedMs: Long = 0L

    fun onPlaybackState(state: PlaybackState) {
        val nowElapsed = SystemClock.elapsedRealtime()
        val song = state.currentSong

        if (song == null) {
            activeSession?.let { flushAsync(it) }
            activeSession = null
            wasPlaying = false
            lastTickElapsedMs = 0L
            return
        }

        val current = activeSession
        if (current == null || current.song.id != song.id) {
            current?.let { flushAsync(it) }
            activeSession = ActiveSession(
                song = song,
                startedAtMs = System.currentTimeMillis(),
                lastPositionMs = state.positionMs
            )
            wasPlaying = state.isPlaying
            lastTickElapsedMs = if (state.isPlaying) nowElapsed else 0L
            return
        }

        // Detect track repeat/restart on the same song after a play was already counted.
        if (
            current.playCounted &&
            state.isPlaying &&
            current.lastPositionMs > 5_000L &&
            state.positionMs < 2_000L &&
            song.durationMs > 8_000L
        ) {
            flushAsync(current)
            activeSession = ActiveSession(
                song = song,
                startedAtMs = System.currentTimeMillis(),
                lastPositionMs = state.positionMs
            )
            wasPlaying = true
            lastTickElapsedMs = nowElapsed
            return
        }

        current.lastPositionMs = state.positionMs

        if (state.isPlaying) {
            if (wasPlaying && lastTickElapsedMs > 0L) {
                val delta = (nowElapsed - lastTickElapsedMs).coerceIn(0L, 2_000L)
                current.accumulatedMs += delta
            }
            wasPlaying = true
            lastTickElapsedMs = nowElapsed

            val threshold = AnalyticsCalculator.playThresholdMs(song.durationMs)
            if (!current.playCounted && current.accumulatedMs >= threshold) {
                current.playCounted = true
                flushAsync(current)
            } else if (current.accumulatedMs - current.lastFlushedMs >= 15_000L) {
                flushAsync(current)
            }
        } else {
            if (wasPlaying && lastTickElapsedMs > 0L) {
                val delta = (nowElapsed - lastTickElapsedMs).coerceIn(0L, 2_000L)
                current.accumulatedMs += delta
                flushAsync(current)
            }
            wasPlaying = false
            lastTickElapsedMs = 0L
        }
    }

    fun flushAndRelease() {
        val session = activeSession
        activeSession = null
        if (session != null) {
            val totalMs = session.accumulatedMs
            val plays = if (session.playCounted) 1 else 0
            if (totalMs >= 1_000L || plays > 0) {
                ioScope.launch {
                    persistSession(session, totalMs, plays)
                    ioScope.cancel()
                }
                return
            }
        }
        ioScope.cancel()
    }

    private fun flushAsync(session: ActiveSession) {
        val totalMs = session.accumulatedMs
        val plays = if (session.playCounted) 1 else 0
        if (totalMs < 1_000L && plays == 0) return

        session.lastFlushedMs = totalMs
        ioScope.launch {
            persistSession(session, totalMs, plays)
        }
    }

    private suspend fun persistSession(session: ActiveSession, totalMs: Long, plays: Int) {
        dbMutex.withLock {
            val existingId = session.rowId
            if (existingId == null) {
                session.rowId = analyticsDao.insertPlayEvent(
                    PlayEventEntity(
                        songId = session.song.id,
                        songTitle = session.song.title,
                        artist = session.song.artist,
                        album = session.song.album,
                        albumId = session.song.albumId,
                        playedAt = session.startedAtMs,
                        durationPlayedMs = totalMs,
                        plays = plays
                    )
                )
            } else {
                analyticsDao.updatePlayEvent(
                    id = existingId,
                    durationPlayedMs = totalMs,
                    plays = plays
                )
            }
        }
    }
}
