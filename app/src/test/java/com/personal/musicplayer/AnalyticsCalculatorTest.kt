package com.personal.musicplayer

import com.personal.musicplayer.data.analytics.AnalyticsCalculator
import com.personal.musicplayer.data.analytics.AnalyticsRange
import com.personal.musicplayer.data.local.PlayEventEntity
import com.personal.musicplayer.ui.util.MusicUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AnalyticsCalculatorTest {

    private val dayMs = 24L * 60L * 60L * 1000L
    private val now = 1_750_000_000_000L

    private fun event(
        songId: Long,
        title: String,
        artist: String,
        plays: Int,
        durationMs: Long,
        daysAgo: Long = 0L
    ) = PlayEventEntity(
        id = songId,
        songId = songId,
        songTitle = title,
        artist = artist,
        album = "Album",
        albumId = songId * 10L,
        playedAt = now - daysAgo * dayMs,
        durationPlayedMs = durationMs,
        plays = plays
    )

    @Test
    fun computeSummary_emptyEvents_returnsEmptySummary() {
        val summary = AnalyticsCalculator.computeSummary(emptyList(), AnalyticsRange.ALL_TIME, now)
        assertEquals(0L, summary.totalTimeMs)
        assertEquals(0, summary.totalPlays)
        assertNull(summary.topSong)
        assertNull(summary.topArtist)
    }

    @Test
    fun computeSummary_ranksTopSongsAndArtistsAndTotalTime() {
        val events = listOf(
            event(1L, "Midnight City", "M83", plays = 3, durationMs = 600_000L, daysAgo = 1),
            event(1L, "Midnight City", "M83", plays = 2, durationMs = 400_000L, daysAgo = 2),
            event(2L, "Wait", "M83", plays = 1, durationMs = 250_000L, daysAgo = 3),
            event(3L, "Starboy", "The Weeknd", plays = 4, durationMs = 900_000L, daysAgo = 2),
            // Skipped track (< threshold): contributes time but 0 plays
            event(4L, "Intro", "Daft Punk", plays = 0, durationMs = 4_000L, daysAgo = 1)
        )

        val summary = AnalyticsCalculator.computeSummary(events, AnalyticsRange.ALL_TIME, now)

        assertEquals(2_154_000L, summary.totalTimeMs)
        assertEquals(10, summary.totalPlays)
        assertEquals(3, summary.uniqueSongsCount)
        assertEquals(2, summary.uniqueArtistsCount)

        // Top song is Midnight City (5 plays)
        assertEquals(1L, summary.topSong?.songId)
        assertEquals(5, summary.topSong?.playCount)
        assertEquals(1_000_000L, summary.topSong?.totalTimeMs)

        // Top artist is M83 (6 plays total across 2 songs)
        assertEquals("M83", summary.topArtist?.artist)
        assertEquals(6, summary.topArtist?.playCount)
        assertEquals(1_250_000L, summary.topArtist?.totalTimeMs)
        assertEquals(2, summary.topArtist?.uniqueSongsCount)
        assertEquals(1L, summary.topArtist?.topSongId)
    }

    @Test
    fun computeSummary_filtersByTimeRange() {
        val events = listOf(
            event(1L, "Recent Track", "Artist A", plays = 2, durationMs = 300_000L, daysAgo = 2),
            event(2L, "Month Track", "Artist B", plays = 4, durationMs = 500_000L, daysAgo = 15),
            event(3L, "Old Track", "Artist C", plays = 10, durationMs = 2_000_000L, daysAgo = 60)
        )

        val last7 = AnalyticsCalculator.computeSummary(events, AnalyticsRange.LAST_7_DAYS, now)
        assertEquals(2, last7.totalPlays)
        assertEquals(1L, last7.topSong?.songId)

        val last30 = AnalyticsCalculator.computeSummary(events, AnalyticsRange.LAST_30_DAYS, now)
        assertEquals(6, last30.totalPlays)
        assertEquals(2L, last30.topSong?.songId)

        val allTime = AnalyticsCalculator.computeSummary(events, AnalyticsRange.ALL_TIME, now)
        assertEquals(16, allTime.totalPlays)
        assertEquals(3L, allTime.topSong?.songId)
    }

    @Test
    fun playThresholdMs_handlesNormalAndShortTracks() {
        assertEquals(10_000L, AnalyticsCalculator.playThresholdMs(180_000L))
        assertEquals(4_000L, AnalyticsCalculator.playThresholdMs(8_000L))
        assertEquals(1_000L, AnalyticsCalculator.playThresholdMs(1_500L))
        assertEquals(10_000L, AnalyticsCalculator.playThresholdMs(0L))
    }

    @Test
    fun formatListeningTime_formatsSecondsMinutesHours() {
        assertEquals("0s", MusicUtils.formatListeningTime(500L))
        assertEquals("45s", MusicUtils.formatListeningTime(45_000L))
        assertEquals("4m 15s", MusicUtils.formatListeningTime(255_000L))
        assertEquals("25m", MusicUtils.formatListeningTime(1_500_000L))
        assertEquals("2h 15m", MusicUtils.formatListeningTime(8_100_000L))
        assertEquals("3h", MusicUtils.formatListeningTime(10_800_000L))
    }
}
