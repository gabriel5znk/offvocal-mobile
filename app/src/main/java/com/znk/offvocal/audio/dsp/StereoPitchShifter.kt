package com.znk.offvocal.audio.dsp

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow

/**
 * Lightweight stereo granular overlap-add pitch shifter (-12..+12 semitones)
 * preserving playback tempo. Complete bypass when semitones == 0.
 */
class StereoPitchShifter(
    private val sampleRate: Int = 44100
) {
    private val grainSize = (sampleRate * 0.045f).toInt().coerceAtLeast(512)
    private val bufSize = grainSize * 4
    private val ringL = FloatArray(bufSize)
    private val ringR = FloatArray(bufSize)
    private var writePos = 0
    private var phaseA = 0.0
    private var phaseB = 0.5

    fun reset() {
        ringL.fill(0f)
        ringR.fill(0f)
        writePos = 0
        phaseA = 0.0
        phaseB = 0.5
    }

    fun processInPlace(interleaved: FloatArray, frameCount: Int, semitones: Int) {
        if (semitones == 0 || frameCount <= 0) return
        val ratio = 2.0.pow(semitones.coerceIn(-12, 12) / 12.0)
        val delta = (1.0 - ratio) / grainSize.toDouble()

        for (i in 0 until frameCount) {
            val idxL = i * 2
            val idxR = idxL + 1
            ringL[writePos] = interleaved[idxL]
            ringR[writePos] = interleaved[idxR]

            val delayA = phaseA * grainSize
            val delayB = phaseB * grainSize
            val wA = 0.5 * (1.0 - cos(2.0 * PI * phaseA))
            val wB = 0.5 * (1.0 - cos(2.0 * PI * phaseB))

            val outL = readInterpolated(ringL, delayA) * wA + readInterpolated(ringL, delayB) * wB
            val outR = readInterpolated(ringR, delayA) * wA + readInterpolated(ringR, delayB) * wB
            interleaved[idxL] = outL.toFloat()
            interleaved[idxR] = outR.toFloat()

            writePos = (writePos + 1) % bufSize
            phaseA = (phaseA + delta) % 1.0
            if (phaseA < 0.0) phaseA += 1.0
            phaseB = (phaseA + 0.5) % 1.0
        }
    }

    private fun readInterpolated(ring: FloatArray, delaySamples: Double): Double {
        var pos = writePos - delaySamples
        while (pos < 0.0) pos += bufSize
        while (pos >= bufSize) pos -= bufSize
        val i0 = pos.toInt()
        val i1 = (i0 + 1) % bufSize
        val frac = pos - i0
        return ring[i0] + (ring[i1] - ring[i0]) * frac
    }
}
