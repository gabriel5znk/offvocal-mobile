package com.znk.offvocal.data.library

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.znk.offvocal.domain.model.LyricLine
import com.znk.offvocal.domain.model.Track
import com.znk.offvocal.domain.model.TrackLyrics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.charset.Charset

/**
 * Pure LRC and plain-text lyrics parser (unit-testable on JVM).
 */
object LyricsParser {
    private val TIMESTAMP_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val OFFSET_REGEX = Regex("""\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)
    private val META_TAG_REGEX = Regex("""^\[[a-zA-Z]+:.*]$""")

    fun parse(raw: String, fromFile: Boolean): TrackLyrics? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null

        var offsetMs = 0L
        OFFSET_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.toLongOrNull()?.let {
            offsetMs = it
        }

        val timedLines = mutableListOf<LyricLine>()
        val rawLines = trimmed.lines()

        for (line in rawLines) {
            val clean = line.trim()
            if (clean.isEmpty()) continue
            val matches = TIMESTAMP_REGEX.findAll(clean).toList()
            if (matches.isNotEmpty()) {
                val text = TIMESTAMP_REGEX.replace(clean, "").trim()
                for (m in matches) {
                    val mins = m.groupValues[1].toLongOrNull() ?: continue
                    val secs = m.groupValues[2].toLongOrNull() ?: continue
                    val fracRaw = m.groupValues[3]
                    val millis = when (fracRaw.length) {
                        0 -> 0L
                        1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                        2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                        else -> fracRaw.take(3).toLongOrNull() ?: 0L
                    }
                    val totalMs = ((mins * 60L + secs) * 1000L + millis + offsetMs).coerceAtLeast(0L)
                    if (text.isNotEmpty()) {
                        timedLines.add(LyricLine(timeMs = totalMs, text = text))
                    }
                }
            }
        }

        if (timedLines.isNotEmpty()) {
            return TrackLyrics(
                lines = timedLines.sortedBy { it.timeMs ?: 0L },
                isSynced = true,
                fromFile = fromFile
            )
        }

        val plainLines = rawLines
            .map { it.trim() }
            .filter { it.isNotEmpty() && !META_TAG_REGEX.matches(it) }
            .map { LyricLine(timeMs = null, text = it) }

        return if (plainLines.isEmpty()) null else TrackLyrics(
            lines = plainLines,
            isSynced = false,
            fromFile = fromFile
        )
    }

    fun activeLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        var active = -1
        for (i in lines.indices) {
            val t = lines[i].timeMs ?: continue
            if (t <= positionMs) active = i else break
        }
        return active
    }
}

/**
 * Loads local offline lyrics with zero external dependencies:
 * 1) Matching sidecar `.lrc` or `.txt` file next to the audio file.
 * 2) Embedded ID3v2 `USLT` unsynchronized lyrics frame inside MP3 headers.
 */
object LyricsLoader {
    suspend fun loadForTrack(context: Context, track: Track): TrackLyrics? = withContext(Dispatchers.IO) {
        // 1. Check matching .lrc or .txt file next to the audio file
        val audioPath = queryFilePath(context, Uri.parse(track.uri))
        if (!audioPath.isNullOrBlank()) {
            val audioFile = File(audioPath)
            val baseName = audioFile.nameWithoutExtension
            val parent = audioFile.parentFile
            if (parent != null && parent.isDirectory && parent.canRead()) {
                for (ext in listOf("lrc", "LRC", "txt", "TXT")) {
                    val sidecar = File(parent, "$baseName.$ext")
                    if (sidecar.isFile && sidecar.length() in 4L..512_000L) {
                        val content = runCatching { sidecar.readText(Charsets.UTF_8) }.getOrNull()
                        if (!content.isNullOrBlank()) {
                            LyricsParser.parse(content, fromFile = true)?.let { return@withContext it }
                        }
                    }
                }
            }
        }

        // 2. Fallback: extract ID3v2 USLT frame from the audio stream header
        val embedded = extractId3v2Uslt(context, Uri.parse(track.uri))
        if (!embedded.isNullOrBlank()) {
            LyricsParser.parse(embedded, fromFile = false)?.let { return@withContext it }
        }

        null
    }

    private fun queryFilePath(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(MediaStore.Audio.Media.DATA),
                null,
                null,
                null
            )?.use { c ->
                val idx = c.getColumnIndex(MediaStore.Audio.Media.DATA)
                if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
            }
        }.getOrNull()
    }

    private fun extractId3v2Uslt(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val header = ByteArray(10)
                if (stream.read(header) < 10) return@use null
                if (header[0] != 'I'.code.toByte() || header[1] != 'D'.code.toByte() || header[2] != '3'.code.toByte()) {
                    return@use null
                }
                val majorVersion = header[3].toInt() and 0xFF
                if (majorVersion !in 3..4) return@use null
                val tagSize = ((header[6].toInt() and 0x7F) shl 21) or
                    ((header[7].toInt() and 0x7F) shl 14) or
                    ((header[8].toInt() and 0x7F) shl 7) or
                    (header[9].toInt() and 0x7F)
                val maxRead = tagSize.coerceAtMost(2 * 1024 * 1024)
                val buf = ByteArray(maxRead)
                var totalRead = 0
                while (totalRead < maxRead) {
                    val r = stream.read(buf, totalRead, maxRead - totalRead)
                    if (r <= 0) break
                    totalRead += r
                }

                var pos = 0
                while (pos + 10 <= totalRead) {
                    val frameId = String(buf, pos, 4, Charsets.ISO_8859_1)
                    if (frameId[0] == '\u0000') break
                    val frameSize = if (majorVersion == 4) {
                        ((buf[pos + 4].toInt() and 0x7F) shl 21) or
                            ((buf[pos + 5].toInt() and 0x7F) shl 14) or
                            ((buf[pos + 6].toInt() and 0x7F) shl 7) or
                            (buf[pos + 7].toInt() and 0x7F)
                    } else {
                        ((buf[pos + 4].toInt() and 0xFF) shl 24) or
                            ((buf[pos + 5].toInt() and 0xFF) shl 16) or
                            ((buf[pos + 6].toInt() and 0xFF) shl 8) or
                            (buf[pos + 7].toInt() and 0xFF)
                    }
                    val dataStart = pos + 10
                    if (frameSize <= 0 || dataStart + frameSize > totalRead) break
                    if (frameId == "USLT" && frameSize > 4) {
                        return@use decodeUsltPayload(buf, dataStart, frameSize)
                    }
                    pos = dataStart + frameSize
                }
                null
            }
        }.getOrNull()
    }

    private fun decodeUsltPayload(buf: ByteArray, offset: Int, length: Int): String? {
        val encoding = buf[offset].toInt() and 0xFF
        // Skip encoding (1 byte) + language code (3 bytes)
        var cursor = offset + 4
        val end = offset + length
        if (cursor >= end) return null

        val charset: Charset
        val isTwoByteNull: Boolean
        when (encoding) {
            0 -> {
                charset = Charsets.ISO_8859_1
                isTwoByteNull = false
            }
            1 -> {
                charset = Charsets.UTF_16
                isTwoByteNull = true
            }
            2 -> {
                charset = Charsets.UTF_16BE
                isTwoByteNull = true
            }
            else -> {
                charset = Charsets.UTF_8
                isTwoByteNull = false
            }
        }

        // Skip content descriptor terminated by null byte(s)
        if (isTwoByteNull) {
            while (cursor + 1 < end) {
                if (buf[cursor].toInt() == 0 && buf[cursor + 1].toInt() == 0) {
                    cursor += 2
                    break
                }
                cursor += 2
            }
        } else {
            while (cursor < end) {
                if (buf[cursor].toInt() == 0) {
                    cursor += 1
                    break
                }
                cursor += 1
            }
        }

        if (cursor >= end) return null
        return String(buf, cursor, end - cursor, charset)
            .replace("\u0000", "")
            .trim()
            .takeIf { it.isNotEmpty() }
    }
}
