package com.znk.offvocal.audio.dsp

import kotlin.math.PI
import kotlin.math.cos

data class StftFrame(
    val re: FloatArray,
    val im: FloatArray
)

/** Periodic Hann window suitable for COLA overlap-add when hop divides nFft (e.g. 4096 / 1024). */
fun createPeriodicHannWindow(size: Int): FloatArray {
    val window = FloatArray(size)
    val factor = (2.0 * PI) / size.toDouble()
    for (i in 0 until size) {
        window[i] = (0.5 * (1.0 - cos(factor * i))).toFloat()
    }
    return window
}

class StreamingSTFTAnalyzer(
    val nFft: Int,
    val hopLength: Int
) {
    val numBins: Int = nFft / 2 + 1
    private val fft = MixedRadixFFT(nFft)
    private val window = createPeriodicHannWindow(nFft)
    private val re = FloatArray(nFft)
    private val im = FloatArray(nFft)
    private var buffer = FloatArray(nFft * 4)
    private var writePos = 0

    fun reset() {
        writePos = 0
    }

    /** Push mono PCM samples and return all complete STFT frames produced. */
    fun push(samples: FloatArray, count: Int = samples.size): List<StftFrame> {
        ensureCapacity(writePos + count)
        System.arraycopy(samples, 0, buffer, writePos, count)
        writePos += count

        val frames = mutableListOf<StftFrame>()
        var offset = 0
        while (offset + nFft <= writePos) {
            for (i in 0 until nFft) {
                re[i] = buffer[offset + i] * window[i]
                im[i] = 0f
            }
            fft.forward(re, im)
            val outRe = FloatArray(numBins)
            val outIm = FloatArray(numBins)
            System.arraycopy(re, 0, outRe, 0, numBins)
            System.arraycopy(im, 0, outIm, 0, numBins)
            frames.add(StftFrame(outRe, outIm))
            offset += hopLength
        }
        if (offset > 0) {
            val remaining = writePos - offset
            if (remaining > 0) {
                System.arraycopy(buffer, offset, buffer, 0, remaining)
            }
            writePos = remaining
        }
        return frames
    }

    private fun ensureCapacity(needed: Int) {
        if (needed <= buffer.size) return
        var newCap = buffer.size
        while (newCap < needed) newCap *= 2
        buffer = buffer.copyOf(newCap)
    }
}

class StreamingISTFTSynthesizer(
    val nFft: Int,
    val hopLength: Int
) {
    val numBins: Int = nFft / 2 + 1
    private val fft = MixedRadixFFT(nFft)
    private val window = createPeriodicHannWindow(nFft)
    private val re = FloatArray(nFft)
    private val im = FloatArray(nFft)
    private val ola = FloatArray(nFft)
    private val norm = FloatArray(nFft)

    fun reset() {
        ola.fill(0f)
        norm.fill(0f)
    }

    /** Synthesize a single STFT frame and return `hopLength` continuous PCM samples. */
    fun pushFrame(frameRe: FloatArray, frameIm: FloatArray): FloatArray {
        re[0] = frameRe[0]
        im[0] = 0f
        val nyquist = numBins - 1
        re[nyquist] = frameRe[nyquist]
        im[nyquist] = 0f
        for (k in 1 until nyquist) {
            val r = frameRe[k]
            val i = frameIm[k]
            re[k] = r
            im[k] = i
            re[nFft - k] = r
            im[nFft - k] = -i
        }
        fft.inverse(re, im)

        for (i in 0 until nFft) {
            val w = window[i]
            ola[i] += re[i] * w
            norm[i] += w * w
        }

        val out = FloatArray(hopLength)
        for (i in 0 until hopLength) {
            val denom = norm[i]
            out[i] = if (denom > 1e-6f) ola[i] / denom else ola[i]
        }

        val shiftRem = nFft - hopLength
        System.arraycopy(ola, hopLength, ola, 0, shiftRem)
        System.arraycopy(norm, hopLength, norm, 0, shiftRem)
        ola.fill(0f, shiftRem, nFft)
        norm.fill(0f, shiftRem, nFft)
        return out
    }
}
