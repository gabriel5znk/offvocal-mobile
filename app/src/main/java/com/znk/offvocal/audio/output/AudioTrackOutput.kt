package com.znk.offvocal.audio.output

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack

class AudioTrackOutput(
    private val sampleRate: Int = 44100
) : AutoCloseable {
    private val channelConfig = AudioFormat.CHANNEL_OUT_STEREO
    private var track: AudioTrack? = null
    private var useFloatEncoding = true
    private var pcm16Scratch = ShortArray(0)

    @Synchronized
    fun ensureStarted() {
        val current = track
        if (current != null && current.state == AudioTrack.STATE_INITIALIZED) {
            if (current.playState != AudioTrack.PLAYSTATE_PLAYING) {
                current.play()
            }
            return
        }
        track?.release()
        track = buildTrack(AudioFormat.ENCODING_PCM_FLOAT)?.also {
            useFloatEncoding = true
        } ?: buildTrack(AudioFormat.ENCODING_PCM_16BIT)?.also {
            useFloatEncoding = false
        }
        track?.play()
    }

    private fun buildTrack(encoding: Int): AudioTrack? {
        return try {
            val bytesPerSample = if (encoding == AudioFormat.ENCODING_PCM_FLOAT) 4 else 2
            val rawMin = AudioTrack.getMinBufferSize(sampleRate, channelConfig, encoding)
            if (rawMin <= 0) return null
            val minBufBytes = rawMin.coerceAtLeast(sampleRate / 10 * 2 * bytesPerSample)
            val audioTrack = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(encoding)
                        .setSampleRate(sampleRate)
                        .setChannelMask(channelConfig)
                        .build()
                )
                .setBufferSizeInBytes(minBufBytes * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            if (audioTrack.state == AudioTrack.STATE_INITIALIZED) {
                audioTrack
            } else {
                audioTrack.release()
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun write(interleavedStereo: FloatArray, floatCount: Int): Int {
        val t = track ?: return 0
        if (floatCount <= 0 || t.state != AudioTrack.STATE_INITIALIZED) return 0
        return if (useFloatEncoding) {
            t.write(interleavedStereo, 0, floatCount, AudioTrack.WRITE_BLOCKING)
        } else {
            if (pcm16Scratch.size < floatCount) {
                pcm16Scratch = ShortArray(floatCount)
            }
            for (i in 0 until floatCount) {
                val clamped = interleavedStereo[i].coerceIn(-1f, 1f)
                pcm16Scratch[i] = (clamped * 32767f).toInt().toShort()
            }
            t.write(pcm16Scratch, 0, floatCount, AudioTrack.WRITE_BLOCKING)
        }
    }

    @Synchronized
    fun pause() {
        track?.let {
            if (it.state == AudioTrack.STATE_INITIALIZED && it.playState == AudioTrack.PLAYSTATE_PLAYING) {
                it.pause()
            }
        }
    }

    @Synchronized
    fun flush() {
        track?.let {
            if (it.state == AudioTrack.STATE_INITIALIZED) {
                if (it.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    it.pause()
                }
                it.flush()
            }
        }
    }

    fun getUnderrunCount(): Int = track?.takeIf { it.state == AudioTrack.STATE_INITIALIZED }?.underrunCount ?: 0

    @Synchronized
    override fun close() {
        runCatching {
            track?.let {
                if (it.state == AudioTrack.STATE_INITIALIZED) {
                    it.pause()
                    it.flush()
                }
                it.release()
            }
        }
        track = null
    }
}
