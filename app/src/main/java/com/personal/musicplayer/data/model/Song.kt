package com.personal.musicplayer.data.model

import android.net.Uri
import androidx.compose.runtime.Immutable

@Immutable
data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val contentUri: Uri,
    val artworkUri: Uri,
    val dateAdded: Long,
    val mimeType: String
)

@Immutable
data class Album(
    val id: Long,
    val title: String,
    val artist: String,
    val artworkUri: Uri,
    val songs: List<Song>
)

@Immutable
data class Playlist(
    val id: Long,
    val name: String,
    val songIds: List<Long>,
    val songs: List<Song>
)
