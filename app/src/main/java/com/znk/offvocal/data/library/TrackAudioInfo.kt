package com.znk.offvocal.data.library

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class TrackAudioInfo(
    val mimeType: String,
    val sampleRateHz: Int,
    val channels: Int,
    val bitrateKbps: Int?
) {
    val codecLabel: String
        get() = when {
            mimeType.contains("mpeg", ignoreCase = true) -> "MP3"
            mimeType.contains("mp4a", ignoreCase = true) -> "AAC / M4A"
            mimeType.contains("flac", ignoreCase = true) -> "FLAC"
            mimeType.contains("opus", ignoreCase = true) -> "Opus"
            mimeType.contains("vorbis", ignoreCase = true) -> "OGG Vorbis"
            mimeType.contains("raw", ignoreCase = true) -> "PCM / WAV"
            else -> mimeType.substringAfter('/').uppercase()
        }
}

suspend fun readTrackAudioInfo(context: Context, uriString: String): TrackAudioInfo? = withContext(Dispatchers.IO) {
    val extractor = MediaExtractor()
    try {
        extractor.setDataSource(context, Uri.parse(uriString), null)
        for (i in 0 until extractor.trackCount) {
            val fmt = extractor.getTrackFormat(i)
            val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("audio/")) {
                val sr = if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE) else 0
                val ch = if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 0
                val br = if (fmt.containsKey(MediaFormat.KEY_BIT_RATE)) fmt.getInteger(MediaFormat.KEY_BIT_RATE) / 1000 else null
                return@withContext TrackAudioInfo(mime, sr, ch, br)
            }
        }
        null
    } catch (_: Exception) {
        null
    } finally {
        runCatching { extractor.release() }
    }
}
