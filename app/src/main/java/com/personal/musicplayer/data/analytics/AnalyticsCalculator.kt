package com.personal.musicplayer.data.analytics

import androidx.compose.runtime.Immutable
import com.personal.musicplayer.data.local.PlayEventEntity

enum class AnalyticsRange(val label: String, val days: Int?) {
    ALL_TIME("All Time", null),
    LAST_30_DAYS("30 Days", 30),
    LAST_7_DAYS("7 Days", 7)
}

@Immutable
data class SongStat(
    val songId: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val playCount: Int,
    val totalTimeMs: Long
)

@Immutable
data class ArtistStat(
    val artist: String,
    val playCount: Int,
    val totalTimeMs: Long,
    val uniqueSongsCount: Int,
    val topSongId: Long?
)

@Immutable
data class AnalyticsSummary(
    val range: AnalyticsRange = AnalyticsRange.ALL_TIME,
    val totalTimeMs: Long = 0L,
    val totalPlays: Int = 0,
    val uniqueSongsCount: Int = 0,
    val uniqueArtistsCount: Int = 0,
    val topSong: SongStat? = null,
    val topArtist: ArtistStat? = null,
    val topSongs: List<SongStat> = emptyList(),
    val topArtists: List<ArtistStat> = emptyList()
)

object AnalyticsCalculator {

    private const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L
    private const val DEFAULT_PLAY_THRESHOLD_MS = 10_000L
    private const val MIN_PLAY_THRESHOLD_MS = 1_000L

    fun playThresholdMs(songDurationMs: Long): Long {
        if (songDurationMs <= 0L) return DEFAULT_PLAY_THRESHOLD_MS
        return minOf(DEFAULT_PLAY_THRESHOLD_MS, (songDurationMs / 2L).coerceAtLeast(MIN_PLAY_THRESHOLD_MS))
    }

    fun computeSummary(
        events: List<PlayEventEntity>,
        range: AnalyticsRange,
        nowMs: Long = System.currentTimeMillis(),
        maxItems: Int = 20
    ): AnalyticsSummary {
        val cutoffMs = range.days?.let { nowMs - it * MILLIS_PER_DAY } ?: Long.MIN_VALUE
        val filtered = events.filter { it.playedAt >= cutoffMs }

        if (filtered.isEmpty()) {
            return AnalyticsSummary(range = range)
        }

        val totalTimeMs = filtered.sumOf { it.durationPlayedMs.coerceAtLeast(0L) }
        val totalPlays = filtered.sumOf { it.plays.coerceAtLeast(0) }

        val allSongStats = filtered
            .groupBy { it.songId }
            .map { (songId, songEvents) ->
                val latest = songEvents.maxByOrNull { it.playedAt } ?: songEvents.first()
                SongStat(
                    songId = songId,
                    title = latest.songTitle,
                    artist = latest.artist.ifBlank { "Unknown Artist" },
                    album = latest.album,
                    albumId = latest.albumId,
                    playCount = songEvents.sumOf { it.plays.coerceAtLeast(0) },
                    totalTimeMs = songEvents.sumOf { it.durationPlayedMs.coerceAtLeast(0L) }
                )
            }
            .filter { it.playCount > 0 }
            .sortedWith(
                compareByDescending<SongStat> { it.playCount }
                    .thenByDescending { it.totalTimeMs }
                    .thenBy { it.title.lowercase() }
            )

        val allArtistStats = filtered
            .groupBy { it.artist.ifBlank { "Unknown Artist" } }
            .map { (artistName, artistEvents) ->
                val playCount = artistEvents.sumOf { it.plays.coerceAtLeast(0) }
                val artistTimeMs = artistEvents.sumOf { it.durationPlayedMs.coerceAtLeast(0L) }
                val playedSongsByArtist = artistEvents
                    .filter { it.plays > 0 }
                    .groupBy { it.songId }
                val topArtistSongId = playedSongsByArtist
                    .maxByOrNull { (_, evs) ->
                        evs.sumOf { it.plays.coerceAtLeast(0) } * 1_000_000L +
                            evs.sumOf { it.durationPlayedMs.coerceAtLeast(0L) }
                    }
                    ?.key
                ArtistStat(
                    artist = artistName,
                    playCount = playCount,
                    totalTimeMs = artistTimeMs,
                    uniqueSongsCount = playedSongsByArtist.size,
                    topSongId = topArtistSongId
                )
            }
            .filter { it.playCount > 0 }
            .sortedWith(
                compareByDescending<ArtistStat> { it.playCount }
                    .thenByDescending { it.totalTimeMs }
                    .thenBy { it.artist.lowercase() }
            )

        return AnalyticsSummary(
            range = range,
            totalTimeMs = totalTimeMs,
            totalPlays = totalPlays,
            uniqueSongsCount = allSongStats.size,
            uniqueArtistsCount = allArtistStats.size,
            topSong = allSongStats.firstOrNull(),
            topArtist = allArtistStats.firstOrNull(),
            topSongs = allSongStats.take(maxItems),
            topArtists = allArtistStats.take(maxItems)
        )
    }
}
