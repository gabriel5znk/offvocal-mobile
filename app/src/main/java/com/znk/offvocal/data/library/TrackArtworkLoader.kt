package com.znk.offvocal.data.library

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Size
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.key.Keyer
import coil.request.Options
import coil.size.pxOrElse
import com.znk.offvocal.domain.model.Track
import com.znk.offvocal.domain.model.TrackArtRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

private val FOLDER_COVER_NAMES = listOf(
    "cover.jpg", "cover.jpeg", "cover.png", "cover.webp",
    "folder.jpg", "folder.jpeg", "folder.png",
    "front.jpg", "front.jpeg", "front.png",
    "album.jpg", "album.jpeg", "album.png"
)

/**
 * Loads artwork strictly for the specific audio file first (embedded ID3/MP4/FLAC picture),
 * then checks cover files inside that track's own folder, then Android 10+ per-URI thumbnail.
 * Avoids MediaStore's deprecated shared albumart/$albumId URI on Android 10+ which mixes covers
 * when albums share a normalized MediaStore album_key (e.g., "Álbum" vs "The Album").
 */
suspend fun loadTrackArtworkBitmap(
    context: Context,
    request: TrackArtRequest,
    maxDimPx: Int
): Bitmap? = withContext(Dispatchers.IO) {
    val targetPx = maxDimPx.coerceIn(64, 2048)

    if (request.trackUri.isNotBlank()) {
        val embedded = extractEmbeddedBitmap(context, Uri.parse(request.trackUri), targetPx)
        if (embedded != null) return@withContext embedded
    }

    if (request.folderPath.isNotBlank()) {
        val folderArt = loadFolderCoverBitmap(request.folderPath, targetPx)
        if (folderArt != null) return@withContext folderArt
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && request.trackUri.isNotBlank()) {
        val thumb = runCatching {
            context.contentResolver.loadThumbnail(
                Uri.parse(request.trackUri),
                Size(targetPx, targetPx),
                null
            )
        }.getOrNull()
        if (thumb != null) return@withContext thumb
    }

    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q && request.albumId > 0L) {
        val legacyUri = Uri.parse("content://media/external/audio/albumart/${request.albumId}")
        val legacy = decodeStreamDownsampled(context, legacyUri, targetPx)
        if (legacy != null) return@withContext legacy
    }

    null
}

/**
 * Saves the track's full-resolution cover image to Pictures/OffVocal in the device Gallery.
 * Preserves original embedded/folder image bytes whenever possible with zero quality loss.
 */
suspend fun saveTrackArtworkToGallery(
    context: Context,
    track: Track
): Boolean = withContext(Dispatchers.IO) {
    val rawBytes: ByteArray = extractRawEmbeddedBytes(context, Uri.parse(track.uri))
        ?: readFolderCoverBytes(track.folderPath)
        ?: loadTrackArtworkBitmap(context, track.artRequest, 1600)?.let { bmp ->
            ByteArrayOutputStream().use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 95, out)
                out.toByteArray()
            }
        }
        ?: return@withContext false

    val isPng = rawBytes.size >= 4 &&
        rawBytes[0] == 0x89.toByte() &&
        rawBytes[1] == 0x50.toByte() &&
        rawBytes[2] == 0x4E.toByte() &&
        rawBytes[3] == 0x47.toByte()
    val ext = if (isPng) "png" else "jpg"
    val mime = if (isPng) "image/png" else "image/jpeg"

    val baseRaw = "${track.artist}_${track.album}".ifBlank { track.title }
    val safeBase = baseRaw
        .replace(Regex("[^\\p{L}\\p{N}._ -]"), "_")
        .trim()
        .replace(Regex("\\s+"), "_")
        .take(64)
        .ifBlank { "cover_${track.id}" }
    val fileName = "${safeBase}_${System.currentTimeMillis() % 100_000}.$ext"

    return@withContext runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, mime)
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/OffVocal")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@runCatching false
            resolver.openOutputStream(uri)?.use { out ->
                out.write(rawBytes)
            } ?: return@runCatching false
            val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
            true
        } else {
            @Suppress("DEPRECATION")
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                "OffVocal"
            )
            if (!dir.exists()) dir.mkdirs()
            val outFile = File(dir, fileName)
            outFile.writeBytes(rawBytes)
            MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), arrayOf(mime), null)
            true
        }
    }.getOrDefault(false)
}

private fun extractRawEmbeddedBytes(context: Context, uri: Uri): ByteArray? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        retriever.embeddedPicture
    } catch (_: Exception) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}

private fun readFolderCoverBytes(folderPath: String): ByteArray? {
    if (folderPath.isBlank()) return null
    val dir = File(folderPath)
    if (!dir.isDirectory || !dir.canRead()) return null
    for (name in FOLDER_COVER_NAMES) {
        val file = File(dir, name)
        if (file.isFile && file.length() in 100L..12_000_000L) {
            return runCatching { file.readBytes() }.getOrNull()
        }
    }
    return null
}

private fun extractEmbeddedBitmap(context: Context, uri: Uri, maxDimPx: Int): Bitmap? {
    val bytes = extractRawEmbeddedBytes(context, uri) ?: return null
    return decodeBytesDownsampled(bytes, maxDimPx)
}

private fun loadFolderCoverBitmap(folderPath: String, maxDimPx: Int): Bitmap? {
    val dir = File(folderPath)
    if (!dir.isDirectory || !dir.canRead()) return null
    for (name in FOLDER_COVER_NAMES) {
        val file = File(dir, name)
        if (file.isFile && file.length() in 100L..12_000_000L) {
            return decodeFileDownsampled(file, maxDimPx)
        }
    }
    return null
}

private fun decodeBytesDownsampled(bytes: ByteArray, maxDimPx: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val opts = BitmapFactory.Options().apply {
        inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimPx)
        inPreferredConfig = if (maxDimPx >= 1000) Bitmap.Config.ARGB_8888 else Bitmap.Config.RGB_565
    }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
}

private fun decodeFileDownsampled(file: File, maxDimPx: Int): Bitmap? {
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimPx)
            inPreferredConfig = if (maxDimPx >= 1000) Bitmap.Config.ARGB_8888 else Bitmap.Config.RGB_565
        }
        BitmapFactory.decodeFile(file.absolutePath, opts)
    }.getOrNull()
}

private fun decodeStreamDownsampled(context: Context, uri: Uri, maxDimPx: Int): Bitmap? {
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimPx)
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        }
    }.getOrNull()
}

private fun calculateInSampleSize(width: Int, height: Int, reqDim: Int): Int {
    var inSampleSize = 1
    val largest = maxOf(width, height)
    while (largest / (inSampleSize * 2) >= reqDim) {
        inSampleSize *= 2
    }
    return inSampleSize.coerceAtLeast(1)
}

class TrackArtKeyer : Keyer<TrackArtRequest> {
    override fun key(data: TrackArtRequest, options: Options): String {
        val w = options.size.width.pxOrElse { 256 }
        val h = options.size.height.pxOrElse { 256 }
        return "track_art:${data.trackUri}:${maxOf(w, h)}"
    }
}

class TrackArtworkFetcher(
    private val context: Context,
    private val data: TrackArtRequest,
    private val options: Options
) : Fetcher {
    override suspend fun fetch(): FetchResult? {
        val w = options.size.width.pxOrElse { 256 }
        val h = options.size.height.pxOrElse { 256 }
        val targetPx = maxOf(w, h).coerceIn(64, 2048)
        val bitmap = loadTrackArtworkBitmap(context, data, targetPx) ?: return null
        return DrawableResult(
            drawable = BitmapDrawable(context.resources, bitmap),
            isSampled = true,
            dataSource = DataSource.DISK
        )
    }

    class Factory(private val context: Context) : Fetcher.Factory<TrackArtRequest> {
        override fun create(
            data: TrackArtRequest,
            options: Options,
            imageLoader: ImageLoader
        ): Fetcher = TrackArtworkFetcher(context.applicationContext, data, options)
    }
}
