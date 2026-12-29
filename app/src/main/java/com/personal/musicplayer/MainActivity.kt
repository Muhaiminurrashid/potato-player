package com.personal.musicplayer

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.personal.musicplayer.data.model.Song
import com.personal.musicplayer.ui.MusicViewModel
import com.personal.musicplayer.ui.components.AddToPlaylistDialog
import com.personal.musicplayer.ui.components.MiniPlayer
import com.personal.musicplayer.ui.screens.AlbumsScreen
import com.personal.musicplayer.ui.screens.AnalyticsScreen
import com.personal.musicplayer.ui.screens.NowPlayingSheet
import com.personal.musicplayer.ui.screens.PlaylistsScreen
import com.personal.musicplayer.ui.screens.SongsScreen
import com.personal.musicplayer.ui.theme.BackgroundDark
import com.personal.musicplayer.ui.theme.OfflineMusicPlayerTheme
import com.personal.musicplayer.ui.theme.PrimaryAccent
import com.personal.musicplayer.ui.theme.SurfaceDark
import com.personal.musicplayer.ui.theme.SurfaceElevated
import com.personal.musicplayer.ui.theme.TextPrimary
import com.personal.musicplayer.ui.theme.TextSecondary

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OfflineMusicPlayerTheme {
                MusicPlayerApp()
            }
        }
    }
}

@Composable
private fun MusicPlayerApp(viewModel: MusicViewModel = viewModel()) {
    val context = LocalContext.current
    val hasPermission by viewModel.hasPermission.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
    val allSongs by viewModel.songs.collectAsStateWithLifecycle()
    val filteredSongs by viewModel.filteredSongs.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val songSortOrder by viewModel.songSortOrder.collectAsStateWithLifecycle()
    val albums by viewModel.filteredAlbums.collectAsStateWithLifecycle()
    val albumSearchQuery by viewModel.albumSearchQuery.collectAsStateWithLifecycle()
    val albumSortOrder by viewModel.albumSortOrder.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val favoriteSongs by viewModel.favoriteSongs.collectAsStateWithLifecycle()
    val currentSongId by viewModel.currentSongId.collectAsStateWithLifecycle()
    val dominantColor by viewModel.dominantColor.collectAsStateWithLifecycle()
    val sleepTimer by viewModel.sleepTimer.collectAsStateWithLifecycle()
    val analyticsSummary by viewModel.analyticsSummary.collectAsStateWithLifecycle()

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val permissionsToRequest = remember {
        buildList {
            add(audioPermission)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val audioGranted = grants[audioPermission] == true ||
            ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        viewModel.onPermissionResult(audioGranted)
    }

    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.onPermissionResult(true)
        } else {
            permissionLauncher.launch(permissionsToRequest)
        }
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var isNowPlayingOpen by remember { mutableStateOf(false) }
    var songPendingPlaylist by remember { mutableStateOf<Song?>(null) }

    BackHandler(enabled = isNowPlayingOpen) {
        isNowPlayingOpen = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
    ) {
        Scaffold(
            containerColor = BackgroundDark,
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BackgroundDark)
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = when (selectedTab) {
                            0 -> "Potato Music Player"
                            1 -> "Albums"
                            2 -> "Playlists"
                            else -> "Your Wrapped"
                        },
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )

                    if (hasPermission) {
                        FilledTonalButton(
                            onClick = {
                                viewModel.rescanLibrary { count ->
                                    Toast.makeText(
                                        context,
                                        "Scanned $count tracks",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            enabled = !isScanning,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = SurfaceElevated,
                                contentColor = PrimaryAccent
                            ),
                            shape = RoundedCornerShape(18.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            if (isScanning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = PrimaryAccent
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Sync,
                                    contentDescription = "Scan music",
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (isScanning) "Scanning..." else "Scan",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            },
            bottomBar = {
                val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (playbackState.currentSong != null) {
                        MiniPlayer(
                            playbackState = playbackState,
                            accentColor = dominantColor,
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onSkipNext = viewModel::skipNext,
                            onSkipPrevious = viewModel::skipPrevious,
                            onDismiss = viewModel::dismissPlayback,
                            onExpand = { isNowPlayingOpen = true }
                        )
                    }

                    NavigationBar(containerColor = SurfaceDark) {
                        NavigationBarItem(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            icon = {
                                Icon(
                                    Icons.Rounded.LibraryMusic,
                                    contentDescription = "Songs",
                                    modifier = Modifier.size(22.dp)
                                )
                            },
                            label = { Text("Songs", fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = PrimaryAccent,
                                selectedTextColor = PrimaryAccent,
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary,
                                indicatorColor = PrimaryAccent.copy(alpha = 0.14f)
                            )
                        )
                        NavigationBarItem(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            icon = {
                                Icon(
                                    Icons.Rounded.Album,
                                    contentDescription = "Albums",
                                    modifier = Modifier.size(22.dp)
                                )
                            },
                            label = { Text("Albums", fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = PrimaryAccent,
                                selectedTextColor = PrimaryAccent,
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary,
                                indicatorColor = PrimaryAccent.copy(alpha = 0.14f)
                            )
                        )
                        NavigationBarItem(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            icon = {
                                Icon(
                                    Icons.AutoMirrored.Rounded.QueueMusic,
                                    contentDescription = "Playlists",
                                    modifier = Modifier.size(22.dp)
                                )
                            },
                            label = { Text("Playlists", fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = PrimaryAccent,
                                selectedTextColor = PrimaryAccent,
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary,
                                indicatorColor = PrimaryAccent.copy(alpha = 0.14f)
                            )
                        )
                        NavigationBarItem(
                            selected = selectedTab == 3,
                            onClick = { selectedTab = 3 },
                            icon = {
                                Icon(
                                    Icons.Rounded.Insights,
                                    contentDescription = "Wrapped",
                                    modifier = Modifier.size(22.dp)
                                )
                            },
                            label = { Text("Wrapped", fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = PrimaryAccent,
                                selectedTextColor = PrimaryAccent,
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary,
                                indicatorColor = PrimaryAccent.copy(alpha = 0.14f)
                            )
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (!hasPermission) {
                    PermissionPrompt(
                        onGrantClick = { permissionLauncher.launch(permissionsToRequest) }
                    )
                } else {
                    when (selectedTab) {
                        0 -> SongsScreen(
                            songs = filteredSongs,
                            searchQuery = searchQuery,
                            sortOrder = songSortOrder,
                            currentSongId = currentSongId,
                            favoriteIds = favoriteIds,
                            isScanning = isScanning,
                            onSearchQueryChange = viewModel::updateSearchQuery,
                            onSortOrderChange = viewModel::updateSongSortOrder,
                            onSongClick = { song -> viewModel.playSong(song, filteredSongs) },
                            onShuffleAll = { viewModel.shuffleAndPlay(filteredSongs) },
                            onPlayAll = {
                                filteredSongs.firstOrNull()?.let { viewModel.playSong(it, filteredSongs) }
                            },
                            onToggleFavorite = viewModel::toggleFavorite,
                            onAddToPlaylist = { song -> songPendingPlaylist = song },
                            onPlayNext = { song ->
                                viewModel.playNext(song)
                                Toast.makeText(context, "Playing next", Toast.LENGTH_SHORT).show()
                            },
                            onAddToQueue = { song ->
                                viewModel.addToQueue(song)
                                Toast.makeText(context, "Added to queue", Toast.LENGTH_SHORT).show()
                            }
                        )

                        1 -> AlbumsScreen(
                            albums = albums,
                            searchQuery = albumSearchQuery,
                            sortOrder = albumSortOrder,
                            currentSongId = currentSongId,
                            favoriteIds = favoriteIds,
                            onSearchQueryChange = viewModel::updateAlbumSearchQuery,
                            onSortOrderChange = viewModel::updateAlbumSortOrder,
                            onPlayAlbumSong = viewModel::playSong,
                            onShuffleSongs = viewModel::shuffleAndPlay,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onAddToPlaylist = { song -> songPendingPlaylist = song },
                            onPlayNext = { song ->
                                viewModel.playNext(song)
                                Toast.makeText(context, "Playing next", Toast.LENGTH_SHORT).show()
                            },
                            onAddToQueue = { song ->
                                viewModel.addToQueue(song)
                                Toast.makeText(context, "Added to queue", Toast.LENGTH_SHORT).show()
                            }
                        )

                        2 -> PlaylistsScreen(
                            playlists = playlists,
                            favoriteSongs = favoriteSongs,
                            currentSongId = currentSongId,
                            favoriteIds = favoriteIds,
                            onCreatePlaylist = viewModel::createPlaylist,
                            onRenamePlaylist = viewModel::renamePlaylist,
                            onDeletePlaylist = viewModel::deletePlaylist,
                            onRemoveSongFromPlaylist = viewModel::removeSongFromPlaylist,
                            onPlaySongs = viewModel::playSong,
                            onShuffleSongs = viewModel::shuffleAndPlay,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onAddToPlaylist = { song -> songPendingPlaylist = song },
                            onPlayNext = { song ->
                                viewModel.playNext(song)
                                Toast.makeText(context, "Playing next", Toast.LENGTH_SHORT).show()
                            },
                            onAddToQueue = { song ->
                                viewModel.addToQueue(song)
                                Toast.makeText(context, "Added to queue", Toast.LENGTH_SHORT).show()
                            }
                        )

                        else -> AnalyticsScreen(
                            summary = analyticsSummary,
                            songs = allSongs,
                            currentSongId = currentSongId,
                            onSelectRange = viewModel::setAnalyticsRange,
                            onPlaySong = viewModel::playSong,
                            onShuffleAll = { viewModel.shuffleAndPlay(allSongs) },
                            onClearAnalytics = viewModel::clearAnalytics
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = isNowPlayingOpen && currentSongId != null,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it })
        ) {
            val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
            NowPlayingSheet(
                playbackState = playbackState,
                dominantColor = dominantColor,
                favoriteIds = favoriteIds,
                sleepTimer = sleepTimer,
                onCollapse = { isNowPlayingOpen = false },
                onTogglePlayPause = viewModel::togglePlayPause,
                onSeekTo = viewModel::seekTo,
                onSkipNext = viewModel::skipNext,
                onSkipPrevious = viewModel::skipPrevious,
                onToggleShuffle = viewModel::toggleShuffle,
                onCycleRepeat = viewModel::cycleRepeatMode,
                onToggleFavorite = viewModel::toggleFavorite,
                onAddToPlaylist = { song -> songPendingPlaylist = song },
                onSelectQueueIndex = viewModel::skipToQueueIndex,
                onRemoveFromQueue = viewModel::removeFromQueue,
                onSetSleepTimerMinutes = viewModel::setSleepTimerMinutes,
                onSetSleepAtEndOfTrack = viewModel::setSleepAtEndOfTrack,
                onCancelSleepTimer = viewModel::cancelSleepTimer
            )
        }

        songPendingPlaylist?.let { pendingSong ->
            AddToPlaylistDialog(
                song = pendingSong,
                playlists = playlists,
                onSelectPlaylist = { playlistId ->
                    viewModel.addSongToPlaylist(playlistId, pendingSong.id)
                },
                onCreateNewPlaylist = { name ->
                    viewModel.createPlaylist(name)
                },
                onDismiss = { songPendingPlaylist = null }
            )
        }
    }
}

@Composable
private fun PermissionPrompt(onGrantClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = PrimaryAccent,
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Audio Access Needed",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Allow access to your device's audio files so Potato Music Player can scan and play your music.",
            fontSize = 13.sp,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(18.dp))
        Button(
            onClick = onGrantClick,
            colors = ButtonDefaults.buttonColors(
                containerColor = PrimaryAccent,
                contentColor = BackgroundDark
            ),
            shape = RoundedCornerShape(18.dp),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 0.dp),
            modifier = Modifier.height(36.dp)
        ) {
            Text("Grant Permission", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
