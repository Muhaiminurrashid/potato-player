package com.personal.musicplayer.data.local

import android.content.Context
import androidx.media3.common.Player

data class SavedPlaybackSession(
    val songId: Long,
    val positionMs: Long,
    val shuffleEnabled: Boolean,
    val repeatMode: Int
)

class PlaybackPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "playback_session",
        Context.MODE_PRIVATE
    )

    fun saveSession(
        songId: Long,
        positionMs: Long,
        shuffleEnabled: Boolean,
        repeatMode: Int
    ) {
        prefs.edit()
            .putLong(KEY_SONG_ID, songId)
            .putLong(KEY_POSITION_MS, positionMs.coerceAtLeast(0L))
            .putBoolean(KEY_SHUFFLE, shuffleEnabled)
            .putInt(KEY_REPEAT, repeatMode)
            .apply()
    }

    fun loadSession(): SavedPlaybackSession? {
        val songId = prefs.getLong(KEY_SONG_ID, -1L)
        if (songId == -1L) return null
        return SavedPlaybackSession(
            songId = songId,
            positionMs = prefs.getLong(KEY_POSITION_MS, 0L).coerceAtLeast(0L),
            shuffleEnabled = prefs.getBoolean(KEY_SHUFFLE, false),
            repeatMode = prefs.getInt(KEY_REPEAT, Player.REPEAT_MODE_OFF)
        )
    }

    private companion object {
        const val KEY_SONG_ID = "last_song_id"
        const val KEY_POSITION_MS = "last_position_ms"
        const val KEY_SHUFFLE = "shuffle_enabled"
        const val KEY_REPEAT = "repeat_mode"
    }
}
