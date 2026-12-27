package com.znk.offvocal.audio.decode

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import com.znk.offvocal.R
import java.nio.ByteOrder

data class DecodedPcmChunk(
    val interleavedStereo: FloatArray,
    val frames: Int,
    val sampleRate: Int,
    val presentationTimeUs: Long,
    val endOfStream: Boolean
)

/**
 * Streaming local audio decoder built on MediaExtractor + MediaCodec.
 * Outputs interleaved Float32 stereo PCM without writing any temporary files to disk.
 */
class PcmDecoder(private val context: Context) : AutoCloseable {
    private var extractor: MediaExtractor? = null
    private var codec: MediaCodec? = null
    private var inputDone = false
    private var outputDone = false
    private val bufferInfo = MediaCodec.BufferInfo()

    var sampleRate: Int = 44100
        private set
    var channelCount: Int = 2
        private set
    var durationUs: Long = 0L
        private set
    private var pcmEncoding: Int = AudioFormat.ENCODING_PCM_16BIT

    fun open(uriString: String, startPositionMs: Long = 0L) {
        close()
        val ext = MediaExtractor()
        ext.setDataSource(context, Uri.parse(uriString), null)

        var trackIndex = -1
        var format: MediaFormat? = null
        for (i in 0 until ext.trackCount) {
            val f = ext.getTrackFormat(i)
            val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("audio/")) {
                trackIndex = i
                format = f
                break
            }
        }
        require(trackIndex >= 0 && format != null) { context.getString(R.string.error_no_audio_track) }

        ext.selectTrack(trackIndex)
        val mime = format.getString(MediaFormat.KEY_MIME)!!
        sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
            format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        } else 44100
        channelCount = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
            format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        } else 2
        durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
            format.getLong(MediaFormat.KEY_DURATION)
        } else 0L

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && format.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
            pcmEncoding = format.getInteger(MediaFormat.KEY_PCM_ENCODING)
        } else {
            pcmEncoding = AudioFormat.ENCODING_PCM_16BIT
        }

        val dec = MediaCodec.createDecoderByType(mime)
        dec.configure(format, null, null, 0)
        dec.start()

        extractor = ext
        codec = dec
        inputDone = false
        outputDone = false

        if (startPositionMs > 0L) {
            seekTo(startPositionMs)
        }
    }

    fun seekTo(positionMs: Long) {
        val ext = extractor ?: return
        val dec = codec ?: return
        val targetUs = (positionMs * 1000L).coerceAtLeast(0L)
        ext.seekTo(targetUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
        dec.flush()
        inputDone = false
        outputDone = false
    }

    fun readNextChunk(timeoutUs: Long = 10_000L): DecodedPcmChunk? {
        val ext = extractor ?: return null
        val dec = codec ?: return null
        if (outputDone) {
            return DecodedPcmChunk(FloatArray(0), 0, sampleRate, 0L, true)
        }

        if (!inputDone) {
            val inIdx = dec.dequeueInputBuffer(timeoutUs)
            if (inIdx >= 0) {
                val inputBuf = dec.getInputBuffer(inIdx)
                if (inputBuf != null) {
                    val sampleSize = ext.readSampleData(inputBuf, 0)
                    if (sampleSize < 0) {
                        dec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputDone = true
                    } else {
                        dec.queueInputBuffer(inIdx, 0, sampleSize, ext.sampleTime, 0)
                        ext.advance()
                    }
                }
            }
        }

        val outIdx = dec.dequeueOutputBuffer(bufferInfo, timeoutUs)
        return when {
            outIdx >= 0 -> {
                val outBuf = dec.getOutputBuffer(outIdx)
                val isEos = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                val chunk = if (outBuf != null && bufferInfo.size > 0) {
                    outBuf.position(bufferInfo.offset)
                    outBuf.limit(bufferInfo.offset + bufferInfo.size)
                    outBuf.order(ByteOrder.LITTLE_ENDIAN)
                    convertToStereoFloat(outBuf, channelCount, pcmEncoding, bufferInfo.presentationTimeUs, isEos)
                } else {
                    DecodedPcmChunk(FloatArray(0), 0, sampleRate, bufferInfo.presentationTimeUs, isEos)
                }
                dec.releaseOutputBuffer(outIdx, false)
                if (isEos) outputDone = true
                chunk
            }
            outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                val newFmt = dec.outputFormat
                if (newFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                    sampleRate = newFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                }
                if (newFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                    channelCount = newFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && newFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                    pcmEncoding = newFmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
                }
                null
            }
            else -> null
        }
    }

    private fun convertToStereoFloat(
        buffer: java.nio.ByteBuffer,
        channels: Int,
        encoding: Int,
        ptsUs: Long,
        isEos: Boolean
    ): DecodedPcmChunk {
        val ch = channels.coerceAtLeast(1)
        val out: FloatArray
        val frames: Int
        if (encoding == AudioFormat.ENCODING_PCM_FLOAT) {
            val floatBuf = buffer.asFloatBuffer()
            val totalSamples = floatBuf.remaining()
            frames = totalSamples / ch
            out = FloatArray(frames * 2)
            for (i in 0 until frames) {
                val base = i * ch
                val l = floatBuf.get(base)
                val r = if (ch > 1) floatBuf.get(base + 1) else l
                out[i * 2] = l
                out[i * 2 + 1] = r
            }
        } else {
            val shortBuf = buffer.asShortBuffer()
            val totalSamples = shortBuf.remaining()
            frames = totalSamples / ch
            out = FloatArray(frames * 2)
            val inv = 1f / 32768f
            for (i in 0 until frames) {
                val base = i * ch
                val l = shortBuf.get(base) * inv
                val r = if (ch > 1) shortBuf.get(base + 1) * inv else l
                out[i * 2] = l
                out[i * 2 + 1] = r
            }
        }
        return DecodedPcmChunk(out, frames, sampleRate, ptsUs, isEos)
    }

    override fun close() {
        runCatching { codec?.stop() }
        runCatching { codec?.release() }
        runCatching { extractor?.release() }
        codec = null
        extractor = null
        inputDone = false
        outputDone = false
    }
}
