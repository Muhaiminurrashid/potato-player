package com.personal.musicplayer.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import com.personal.musicplayer.data.analytics.AnalyticsRange
import com.personal.musicplayer.data.analytics.AnalyticsSummary
import com.personal.musicplayer.data.analytics.ArtistStat
import com.personal.musicplayer.data.analytics.SongStat
import com.personal.musicplayer.data.model.Song
import com.personal.musicplayer.ui.components.AlbumArtwork
import com.personal.musicplayer.ui.components.rememberAudioImageLoader
import com.personal.musicplayer.ui.theme.BackgroundDark
import com.personal.musicplayer.ui.theme.DividerSubtle
import com.personal.musicplayer.ui.theme.PrimaryAccent
import com.personal.musicplayer.ui.theme.SecondaryAccent
import com.personal.musicplayer.ui.theme.SurfaceDark
import com.personal.musicplayer.ui.theme.SurfaceElevated
import com.personal.musicplayer.ui.theme.TextPrimary
import com.personal.musicplayer.ui.theme.TextSecondary
import com.personal.musicplayer.ui.util.MusicUtils

@Composable
fun AnalyticsScreen(
    summary: AnalyticsSummary,
    songs: List<Song>,
    currentSongId: Long?,
    onSelectRange: (AnalyticsRange) -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onShuffleAll: () -> Unit,
    onClearAnalytics: () -> Unit
) {
    val imageLoader = rememberAudioImageLoader()
    val songMap = remember(songs) { songs.associateBy { it.id } }
    val topSongsQueue = remember(summary.topSongs, songMap) {
        summary.topSongs.mapNotNull { songMap[it.songId] }
    }
    var showClearDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Range selector + reset action
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AnalyticsRange.entries.forEach { range ->
                    val selected = range == summary.range
                    Surface(
                        onClick = { onSelectRange(range) },
                        shape = RoundedCornerShape(18.dp),
                        color = if (selected) PrimaryAccent else SurfaceElevated,
                        border = if (selected) null else BorderStroke(1.dp, DividerSubtle)
                    ) {
                        Text(
                            text = range.label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) BackgroundDark else TextSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            if (summary.totalTimeMs > 0L || summary.totalPlays > 0) {
                IconButton(
                    onClick = { showClearDialog = true },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Reset stats",
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (summary.topSong == null && summary.totalTimeMs < 1_000L) {
            EmptyAnalyticsState(
                hasSongs = songs.isNotEmpty(),
                onShuffleAll = onShuffleAll
            )
        } else {
            val maxSongPlays = (summary.topSongs.firstOrNull()?.playCount ?: 1).coerceAtLeast(1)
            val maxArtistPlays = (summary.topArtists.firstOrNull()?.playCount ?: 1).coerceAtLeast(1)

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "hero") {
                    WrappedHeroCard(summary = summary)
                }

                summary.topSong?.let { topSong ->
                    item(key = "top_song_spotlight") {
                        TopSongSpotlightCard(
                            stat = topSong,
                            song = songMap[topSong.songId],
                            imageLoader = imageLoader,
                            onPlay = {
                                songMap[topSong.songId]?.let { song ->
                                    val queue = topSongsQueue.ifEmpty { listOf(song) }
                                    onPlaySong(song, queue)
                                }
                            }
                        )
                    }
                }

                summary.topArtist?.let { topArtist ->
                    item(key = "top_artist_spotlight") {
                        TopArtistSpotlightCard(
                            stat = topArtist,
                            representativeSong = topArtist.topSongId?.let { songMap[it] },
                            imageLoader = imageLoader
                        )
                    }
                }

                if (summary.topSongs.isNotEmpty()) {
                    item(key = "top_songs_header") {
                        SectionHeader(
                            title = "Top Songs",
                            subtitle = "Ranked by plays"
                        )
                    }
                    itemsIndexed(
                        items = summary.topSongs,
                        key = { _, item -> "song_${item.songId}" }
                    ) { index, item ->
                        val matchedSong = songMap[item.songId]
                        TopSongRow(
                            rank = index + 1,
                            stat = item,
                            song = matchedSong,
                            maxPlays = maxSongPlays,
                            isCurrent = currentSongId == item.songId,
                            imageLoader = imageLoader,
                            onClick = {
                                if (matchedSong != null) {
                                    val queue = topSongsQueue.ifEmpty { listOf(matchedSong) }
                                    onPlaySong(matchedSong, queue)
                                }
                            }
                        )
                    }
                }

                if (summary.topArtists.isNotEmpty()) {
                    item(key = "top_artists_header") {
                        Spacer(modifier = Modifier.height(4.dp))
                        SectionHeader(
                            title = "Top Artists",
                            subtitle = "Ranked by plays"
                        )
                    }
                    itemsIndexed(
                        items = summary.topArtists,
                        key = { _, item -> "artist_${item.artist}" }
                    ) { index, item ->
                        TopArtistRow(
                            rank = index + 1,
                            stat = item,
                            representativeSong = item.topSongId?.let { songMap[it] },
                            maxPlays = maxArtistPlays,
                            imageLoader = imageLoader
                        )
                    }
                }

                item(key = "bottom_spacer") {
                    Spacer(modifier = Modifier.height(80.dp))
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = SurfaceElevated,
            title = { Text("Reset Listening Stats?", color = TextPrimary) },
            text = {
                Text(
                    "This will permanently clear your recorded play counts and listening time.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearAnalytics()
                    }
                ) {
                    Text("Reset", color = SecondaryAccent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun WrappedHeroCard(summary: AnalyticsSummary) {
    val gradient = Brush.linearGradient(
        colors = listOf(
            PrimaryAccent.copy(alpha = 0.24f),
            SurfaceElevated,
            SecondaryAccent.copy(alpha = 0.16f)
        )
    )
    Surface(
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, PrimaryAccent.copy(alpha = 0.30f)),
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .background(gradient)
                .padding(18.dp)
        ) {
            Text(
                text = "LISTENING WRAPPED • ${summary.range.label.uppercase()}",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.1.sp,
                color = PrimaryAccent
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = MusicUtils.formatListeningTime(summary.totalTimeMs),
                fontSize = 36.sp,
                fontWeight = FontWeight.ExtraBold,
                color = TextPrimary
            )
            Text(
                text = "Total time spent listening",
                fontSize = 13.sp,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricPill(
                    label = "Plays",
                    value = summary.totalPlays.toString(),
                    modifier = Modifier.weight(1f)
                )
                MetricPill(
                    label = "Songs",
                    value = summary.uniqueSongsCount.toString(),
                    modifier = Modifier.weight(1f)
                )
                MetricPill(
                    label = "Artists",
                    value = summary.uniqueArtistsCount.toString(),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MetricPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = SurfaceDark.copy(alpha = 0.72f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Text(
                text = label,
                fontSize = 11.sp,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun TopSongSpotlightCard(
    stat: SongStat,
    song: Song?,
    imageLoader: ImageLoader,
    onPlay: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfaceElevated,
        border = BorderStroke(1.dp, DividerSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "#1 MOST PLAYED SONG",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp,
                    color = PrimaryAccent
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = PrimaryAccent.copy(alpha = 0.15f)
                ) {
                    Text(
                        text = "${stat.playCount} ${if (stat.playCount == 1) "play" else "plays"}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryAccent,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                AlbumArtwork(
                    song = song,
                    modifier = Modifier.size(64.dp),
                    cornerRadius = 10.dp,
                    iconSize = 28.dp,
                    imageLoader = imageLoader
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stat.title,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stat.artist,
                        fontSize = 13.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${MusicUtils.formatListeningTime(stat.totalTimeMs)} listened",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextSecondary
                    )
                }
                if (song != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        onClick = onPlay,
                        shape = CircleShape,
                        color = PrimaryAccent,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Play top song",
                                tint = BackgroundDark,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopArtistSpotlightCard(
    stat: ArtistStat,
    representativeSong: Song?,
    imageLoader: ImageLoader
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfaceElevated,
        border = BorderStroke(1.dp, DividerSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "#1 TOP ARTIST",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp,
                    color = SecondaryAccent
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SecondaryAccent.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "${stat.playCount} ${if (stat.playCount == 1) "play" else "plays"}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = SecondaryAccent,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (representativeSong != null) {
                    AlbumArtwork(
                        song = representativeSong,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape),
                        cornerRadius = 28.dp,
                        iconSize = 24.dp,
                        imageLoader = imageLoader
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(SurfaceDark),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = TextSecondary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stat.artist,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "${MusicUtils.formatListeningTime(stat.totalTimeMs)} spent • ${stat.uniqueSongsCount} ${if (stat.uniqueSongsCount == 1) "track" else "tracks"}",
                        fontSize = 12.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Text(
            text = title,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )
        Text(
            text = subtitle,
            fontSize = 12.sp,
            color = TextSecondary
        )
    }
}

@Composable
private fun TopSongRow(
    rank: Int,
    stat: SongStat,
    song: Song?,
    maxPlays: Int,
    isCurrent: Boolean,
    imageLoader: ImageLoader,
    onClick: () -> Unit
) {
    val progress = (stat.playCount.toFloat() / maxPlays.toFloat()).coerceIn(0.06f, 1f)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = SurfaceDark,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = song != null, onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "$rank",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (rank == 1) PrimaryAccent else TextSecondary,
                    modifier = Modifier.width(24.dp),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(modifier = Modifier.size(40.dp)) {
                    AlbumArtwork(
                        song = song,
                        modifier = Modifier.fillMaxSize(),
                        cornerRadius = 6.dp,
                        iconSize = 18.dp,
                        imageLoader = imageLoader
                    )
                    if (isCurrent) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.Black.copy(alpha = 0.55f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = "Playing",
                                tint = PrimaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stat.title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isCurrent) PrimaryAccent else TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stat.artist,
                        fontSize = 12.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${stat.playCount} ${if (stat.playCount == 1) "play" else "plays"}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                    Text(
                        text = MusicUtils.formatListeningTime(stat.totalTimeMs),
                        fontSize = 11.sp,
                        color = TextSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.height(7.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(SurfaceElevated)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (rank == 1) PrimaryAccent else PrimaryAccent.copy(alpha = 0.55f))
                )
            }
        }
    }
}

@Composable
private fun TopArtistRow(
    rank: Int,
    stat: ArtistStat,
    representativeSong: Song?,
    maxPlays: Int,
    imageLoader: ImageLoader
) {
    val progress = (stat.playCount.toFloat() / maxPlays.toFloat()).coerceIn(0.06f, 1f)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = SurfaceDark,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "$rank",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (rank == 1) SecondaryAccent else TextSecondary,
                    modifier = Modifier.width(24.dp),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.width(8.dp))
                if (representativeSong != null) {
                    AlbumArtwork(
                        song = representativeSong,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape),
                        cornerRadius = 20.dp,
                        iconSize = 18.dp,
                        imageLoader = imageLoader
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(SurfaceElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stat.artist,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${stat.uniqueSongsCount} ${if (stat.uniqueSongsCount == 1) "song" else "songs"} played",
                        fontSize = 12.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${stat.playCount} ${if (stat.playCount == 1) "play" else "plays"}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                    Text(
                        text = MusicUtils.formatListeningTime(stat.totalTimeMs),
                        fontSize = 11.sp,
                        color = TextSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.height(7.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(SurfaceElevated)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (rank == 1) SecondaryAccent else SecondaryAccent.copy(alpha = 0.55f))
                )
            }
        }
    }
}

@Composable
private fun EmptyAnalyticsState(
    hasSongs: Boolean,
    onShuffleAll: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Insights,
            contentDescription = null,
            tint = PrimaryAccent,
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Your Wrapped Awaits",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Listen to your music to unlock your most played songs, top artists, play counts, and listening time.",
            fontSize = 13.sp,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
        if (hasSongs) {
            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = onShuffleAll,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryAccent,
                    contentColor = BackgroundDark
                ),
                shape = RoundedCornerShape(18.dp),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 0.dp),
                modifier = Modifier.height(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Shuffle & Play", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
