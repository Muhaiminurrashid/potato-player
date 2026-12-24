package com.personal.musicplayer

import com.personal.musicplayer.ui.util.AlbumSortOrder
import com.personal.musicplayer.ui.util.MusicUtils
import com.personal.musicplayer.ui.util.SongSortOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicUtilsTest {

    @Test
    fun formatDuration_formatsMinutesAndSeconds() {
        assertEquals("0:00", MusicUtils.formatDuration(0L))
        assertEquals("0:05", MusicUtils.formatDuration(5_000L))
        assertEquals("3:42", MusicUtils.formatDuration(222_000L))
        assertEquals("12:00", MusicUtils.formatDuration(720_000L))
    }

    @Test
    fun matchesQuery_matchesTitleArtistOrAlbumCaseInsensitive() {
        assertTrue(MusicUtils.matchesQuery("Midnight City", "M83", "Hurry Up", ""))
        assertTrue(MusicUtils.matchesQuery("Midnight City", "M83", "Hurry Up", "midnight"))
        assertTrue(MusicUtils.matchesQuery("Blinding Lights", "The Weeknd", "After Hours", "weeknd"))
        assertTrue(MusicUtils.matchesQuery("Starboy", "The Weeknd", "Starboy", "  starboy "))
        assertFalse(MusicUtils.matchesQuery("Midnight City", "M83", "Hurry Up", "daft punk"))
    }

    @Test
    fun sortOrders_exposeExpectedLabels() {
        assertEquals(4, SongSortOrder.entries.size)
        assertEquals("Recently Added", SongSortOrder.DATE_ADDED_DESC.label)
        assertEquals(3, AlbumSortOrder.entries.size)
        assertEquals("Most Tracks", AlbumSortOrder.TRACK_COUNT_DESC.label)
    }
}
