package com.personal.musicplayer.ui.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Size
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.key.Keyer
import coil.memory.MemoryCache
import coil.request.Options
import coil.size.pxOrElse
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import androidx.core.graphics.drawable.toDrawable
import com.personal.musicplayer.data.model.Album
import com.personal.musicplayer.data.model.Song

enum class SongSortOrder(val label: String) {
    TITLE_ASC("Title A–Z"),
    DATE_ADDED_DESC("Recently Added"),
    ARTIST_ASC("Artist"),
    DURATION_DESC("Duration")
}

enum class AlbumSortOrder(val label: String) {
    TITLE_ASC("Title A–Z"),
    ARTIST_ASC("Artist"),
    TRACK_COUNT_DESC("Most Tracks")
}

data class AudioArtworkRequest(
    val contentUri: Uri,
    val artworkUri: Uri,
    val albumId: Long = 0L
)

class AudioArtworkKeyer : Keyer<AudioArtworkRequest> {
    override fun key(data: AudioArtworkRequest, options: Options): String {
        return if (data.albumId > 0L) {
            "album_${data.albumId}"
        } else {
            "song_${data.contentUri}"
        }
    }
}

class AudioArtworkFetcher(
    private val context: Context,
    private val data: AudioArtworkRequest,
    private val options: Options
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val bitmap = loadBitmap() ?: return null
        return DrawableResult(
            drawable = bitmap.toDrawable(context.resources),
            isSampled = true,
            dataSource = DataSource.DISK
        )
    }

    private fun loadBitmap(): Bitmap? {
        val targetWidth = options.size.width.pxOrElse { 512 }.coerceIn(96, 512)
        val targetHeight = options.size.height.pxOrElse { 512 }.coerceIn(96, 512)
        val isSmallThumb = targetWidth <= 192 && targetHeight <= 192
        val cacheFile = if (isSmallThumb) {
            val dir = File(context.cacheDir, "art_thumbs").apply { mkdirs() }
            val keyName = if (data.albumId > 0L) {
                "album_${data.albumId}.jpg"
            } else {
                "song_${data.contentUri.lastPathSegment ?: data.contentUri.hashCode()}.jpg"
            }
            File(dir, keyName)
        } else {
            null
        }

        if (cacheFile != null && cacheFile.exists()) {
            runCatching {
                BitmapFactory.decodeFile(cacheFile.absolutePath)?.let { return it }
            }
        }

        val loaded = loadRawBitmap(targetWidth, targetHeight)
        if (loaded != null && cacheFile != null && !cacheFile.exists()) {
            runCatching {
                FileOutputStream(cacheFile).use { out ->
                    loaded.compress(Bitmap.CompressFormat.JPEG, 82, out)
                }
            }
        }
        return loaded
    }

    private fun loadRawBitmap(targetWidth: Int, targetHeight: Int): Bitmap? {
        runCatching {
            context.contentResolver.openInputStream(data.artworkUri)?.use { stream ->
                val bytes = stream.readBytes()
                if (bytes.isNotEmpty()) {
                    return decodeSampledBitmap(bytes, targetWidth, targetHeight)
                }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                return context.contentResolver.loadThumbnail(
                    data.contentUri,
                    Size(targetWidth, targetHeight),
                    null
                )
            }
        }

        runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, data.contentUri)
                val embedded = retriever.embeddedPicture
                if (embedded != null) {
                    return decodeSampledBitmap(embedded, targetWidth, targetHeight)
                }
            } finally {
                retriever.release()
            }
        }

        return null
    }

    private fun decodeSampledBitmap(bytes: ByteArray, reqWidth: Int, reqHeight: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var inSampleSize = 1
        if (bounds.outHeight > reqHeight || bounds.outWidth > reqWidth) {
            val halfHeight = bounds.outHeight / 2
            val halfWidth = bounds.outWidth / 2
            while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
                inSampleSize *= 2
            }
        }
        val decodeOpts = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
    }

    class Factory(private val context: Context) : Fetcher.Factory<AudioArtworkRequest> {
        override fun create(
            data: AudioArtworkRequest,
            options: Options,
            imageLoader: ImageLoader
        ): Fetcher = AudioArtworkFetcher(context.applicationContext, data, options)
    }
}

object AudioImageLoaderProvider {
    @Volatile
    private var instance: ImageLoader? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    fun get(context: Context): ImageLoader {
        return instance ?: synchronized(this) {
            instance ?: ImageLoader.Builder(context.applicationContext)
                .components {
                    add(AudioArtworkKeyer())
                    add(AudioArtworkFetcher.Factory(context.applicationContext))
                }
                .dispatcher(Dispatchers.IO.limitedParallelism(4))
                .bitmapConfig(Bitmap.Config.RGB_565)
                .memoryCache {
                    MemoryCache.Builder(context.applicationContext)
                        .maxSizePercent(0.25)
                        .build()
                }
                .crossfade(false)
                .build()
                .also { instance = it }
        }
    }
}

object MusicUtils {
    fun formatDuration(durationMs: Long): String {
        if (durationMs <= 0L) return "0:00"
        val totalSeconds = durationMs / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return "%d:%02d".format(minutes, seconds)
    }

    fun formatListeningTime(durationMs: Long): String {
        if (durationMs < 1000L) return "0s"
        val totalSeconds = durationMs / 1000L
        if (totalSeconds < 60L) return "${totalSeconds}s"
        val totalMinutes = totalSeconds / 60L
        val remSeconds = totalSeconds % 60L
        if (totalMinutes < 60L) {
            return if (totalMinutes < 10L && remSeconds > 0L) {
                "${totalMinutes}m ${remSeconds}s"
            } else {
                "${totalMinutes}m"
            }
        }
        val hours = totalMinutes / 60L
        val remMinutes = totalMinutes % 60L
        return if (remMinutes > 0L) "${hours}h ${remMinutes}m" else "${hours}h"
    }

    fun matchesQuery(title: String, artist: String, album: String, query: String): Boolean {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return true
        return title.contains(trimmed, ignoreCase = true) ||
            artist.contains(trimmed, ignoreCase = true) ||
            album.contains(trimmed, ignoreCase = true)
    }

    fun filterSongs(songs: List<Song>, query: String): List<Song> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return songs
        return songs.filter { song ->
            matchesQuery(song.title, song.artist, song.album, trimmed)
        }
    }

    fun sortSongs(songs: List<Song>, order: SongSortOrder): List<Song> {
        return when (order) {
            SongSortOrder.TITLE_ASC -> songs.sortedBy { it.title.lowercase() }
            SongSortOrder.DATE_ADDED_DESC -> songs.sortedByDescending { it.dateAdded }
            SongSortOrder.ARTIST_ASC -> songs.sortedWith(
                compareBy<Song> { it.artist.lowercase() }.thenBy { it.title.lowercase() }
            )
            SongSortOrder.DURATION_DESC -> songs.sortedByDescending { it.durationMs }
        }
    }

    fun filterAlbums(albums: List<Album>, query: String): List<Album> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return albums
        return albums.filter { album ->
            album.title.contains(trimmed, ignoreCase = true) ||
                album.artist.contains(trimmed, ignoreCase = true)
        }
    }

    fun sortAlbums(albums: List<Album>, order: AlbumSortOrder): List<Album> {
        return when (order) {
            AlbumSortOrder.TITLE_ASC -> albums.sortedBy { it.title.lowercase() }
            AlbumSortOrder.ARTIST_ASC -> albums.sortedWith(
                compareBy<Album> { it.artist.lowercase() }.thenBy { it.title.lowercase() }
            )
            AlbumSortOrder.TRACK_COUNT_DESC -> albums.sortedWith(
                compareByDescending<Album> { it.songs.size }.thenBy { it.title.lowercase() }
            )
        }
    }
}
