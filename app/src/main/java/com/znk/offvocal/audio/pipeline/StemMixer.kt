package com.znk.offvocal.audio.pipeline

import com.znk.offvocal.domain.model.SeparationMode
import kotlin.math.abs
import kotlin.math.tanh

/**
 * Mixes instrumental and vocal stems according to karaoke mode and reduction (0..100% in 5% steps),
 * with soft-clip limiting near -0.2 dBFS (~0.977).
 */
class StemMixer {
    private val limiterThreshold = 0.92f
    private val limiterCeiling = 0.977f
    private var currentVocGain = 0f
    private var currentInstGain = 1f

    fun reset() {
        currentVocGain = 0f
        currentInstGain = 1f
    }

    fun mixToInterleaved(
        instL: FloatArray,
        instR: FloatArray,
        vocL: FloatArray,
        vocR: FloatArray,
        frames: Int,
        mode: SeparationMode,
        reductionPercent: Int,
        outputInterleaved: FloatArray
    ) {
        val snapped = (reductionPercent.coerceIn(0, 100) / 5) * 5
        val atten = snapped / 100f
        val (targetInst, targetVoc) = when (mode) {
            SeparationMode.FULL_MIX -> 1f to 1f
            SeparationMode.INSTRUMENTAL -> 1f to (1f - atten)
            SeparationMode.VOCAL_FOCUS -> (1f - atten) to 1f
        }

        val smoothing = 0.002f
        for (i in 0 until frames) {
            currentInstGain += (targetInst - currentInstGain) * smoothing
            currentVocGain += (targetVoc - currentVocGain) * smoothing
            val l = softLimit(instL[i] * currentInstGain + vocL[i] * currentVocGain)
            val r = softLimit(instR[i] * currentInstGain + vocR[i] * currentVocGain)
            outputInterleaved[i * 2] = l
            outputInterleaved[i * 2 + 1] = r
        }
    }

    private fun softLimit(sample: Float): Float {
        if (!sample.isFinite()) return 0f
        val a = abs(sample)
        if (a <= limiterThreshold) return sample
        val sign = if (sample < 0f) -1f else 1f
        val excess = a - limiterThreshold
        val span = limiterCeiling - limiterThreshold
        return sign * (limiterThreshold + span * tanh(excess / span))
    }
}
