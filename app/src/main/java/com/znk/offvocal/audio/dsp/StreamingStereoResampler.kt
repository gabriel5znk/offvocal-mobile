package com.znk.offvocal.audio.dsp

/**
 * Streaming linear/cubic stereo resampler for converting arbitrary decoder sample rates
 * (e.g. 48000 Hz or 22050 Hz) to/from 44100 Hz.
 */
class StreamingStereoResampler(
    private val inRate: Int,
    private val outRate: Int
) {
    private var prevL = 0f
    private var prevR = 0f
    private var phase = 0.0
    private val step = inRate.toDouble() / outRate.toDouble()

    fun reset() {
        prevL = 0f
        prevR = 0f
        phase = 0.0
    }

    /** Process interleaved stereo samples and return resampled interleaved stereo array. */
    fun processInterleaved(input: FloatArray, frameCount: Int = input.size / 2): FloatArray {
        if (frameCount <= 0) return FloatArray(0)
        if (inRate == outRate) {
            return input.copyOf(frameCount * 2)
        }
        val estimatedOut = ((frameCount / step) + 4).toInt()
        val out = FloatArray(estimatedOut * 2)
        var outFrames = 0

        var localPhase = phase
        while (localPhase < frameCount) {
            val idx = localPhase.toInt()
            val frac = (localPhase - idx).toFloat()
            val l0 = if (idx == 0) prevL else input[(idx - 1) * 2]
            val r0 = if (idx == 0) prevR else input[(idx - 1) * 2 + 1]
            val l1 = input[idx * 2]
            val r1 = input[idx * 2 + 1]
            if (outFrames * 2 + 1 >= out.size) break
            out[outFrames * 2] = l0 + (l1 - l0) * frac
            out[outFrames * 2 + 1] = r0 + (r1 - r0) * frac
            outFrames++
            localPhase += step
        }
        phase = localPhase - frameCount
        prevL = input[(frameCount - 1) * 2]
        prevR = input[(frameCount - 1) * 2 + 1]
        return out.copyOf(outFrames * 2)
    }
}
