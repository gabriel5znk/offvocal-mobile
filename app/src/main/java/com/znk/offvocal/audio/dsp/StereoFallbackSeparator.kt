package com.znk.offvocal.audio.dsp

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

data class SeparatedStems(
    val instL: FloatArray,
    val instR: FloatArray,
    val vocL: FloatArray,
    val vocR: FloatArray
)

/**
 * Mid/Side spectral fallback separator with harmonic VAD hysteresis
 * and percussive protection in kick/snare (120-420 Hz) and hi-hat (5-12 kHz) bands.
 */
class StereoFallbackSeparator(
    val sampleRate: Int = 44100,
    val nFft: Int = 4096,
    val hopLength: Int = 1024
) {
    private val analyzerL = StreamingSTFTAnalyzer(nFft, hopLength)
    private val analyzerR = StreamingSTFTAnalyzer(nFft, hopLength)
    private val synthInstL = StreamingISTFTSynthesizer(nFft, hopLength)
    private val synthInstR = StreamingISTFTSynthesizer(nFft, hopLength)
    private val synthVocL = StreamingISTFTSynthesizer(nFft, hopLength)
    private val synthVocR = StreamingISTFTSynthesizer(nFft, hopLength)

    private val numBins = nFft / 2 + 1
    private val binHz = sampleRate.toFloat() / nFft.toFloat()
    private val vocalMinBin = (160f / binHz).toInt().coerceIn(1, numBins - 1)
    private val vocalMaxBin = (8500f / binHz).toInt().coerceIn(vocalMinBin + 1, numBins - 1)
    private val percLowStart = (120f / binHz).toInt().coerceIn(1, numBins - 1)
    private val percLowEnd = (420f / binHz).toInt().coerceIn(percLowStart, numBins - 1)
    private val percHighStart = (5000f / binHz).toInt().coerceIn(1, numBins - 1)
    private val percHighEnd = (12000f / binHz).toInt().coerceIn(percHighStart, numBins - 1)

    private val prevMidMag = FloatArray(numBins)
    private val instReL = FloatArray(numBins)
    private val instImL = FloatArray(numBins)
    private val instReR = FloatArray(numBins)
    private val instImR = FloatArray(numBins)
    private val vocReL = FloatArray(numBins)
    private val vocImL = FloatArray(numBins)
    private val vocReR = FloatArray(numBins)
    private val vocImR = FloatArray(numBins)

    private var vadScore = 0f

    fun reset() {
        analyzerL.reset()
        analyzerR.reset()
        synthInstL.reset()
        synthInstR.reset()
        synthVocL.reset()
        synthVocR.reset()
        prevMidMag.fill(0f)
        vadScore = 0f
    }

    fun process(left: FloatArray, right: FloatArray, count: Int = left.size): SeparatedStems {
        val framesL = analyzerL.push(left, count)
        val framesR = analyzerR.push(right, count)
        val frameCount = minOf(framesL.size, framesR.size)
        if (frameCount == 0) {
            return SeparatedStems(FloatArray(0), FloatArray(0), FloatArray(0), FloatArray(0))
        }

        val totalOut = frameCount * hopLength
        val outInstL = FloatArray(totalOut)
        val outInstR = FloatArray(totalOut)
        val outVocL = FloatArray(totalOut)
        val outVocR = FloatArray(totalOut)

        for (f in 0 until frameCount) {
            val fl = framesL[f]
            val fr = framesR[f]

            var vocalBandEnergy = 0f
            var totalSideEnergy = 0f
            var fluxEnergy = 0f

            for (k in 0 until numBins) {
                val midRe = 0.5f * (fl.re[k] + fr.re[k])
                val midIm = 0.5f * (fl.im[k] + fr.im[k])
                val sideRe = 0.5f * (fl.re[k] - fr.re[k])
                val sideIm = 0.5f * (fl.im[k] - fr.im[k])
                val midMag = hypot(midRe, midIm)
                val sideMag = hypot(sideRe, sideIm)

                if (k in vocalMinBin..vocalMaxBin) {
                    vocalBandEnergy += midMag
                    totalSideEnergy += sideMag
                    fluxEnergy += max(0f, midMag - prevMidMag[k])
                }
                prevMidMag[k] = midMag
            }

            val centerDominance = vocalBandEnergy / (vocalBandEnergy + totalSideEnergy + 1e-6f)
            val rawVad = if (centerDominance > 0.58f) 1f else if (centerDominance < 0.42f) 0f else vadScore
            // Hysteresis smoothing
            vadScore = vadScore * 0.72f + rawVad * 0.28f
            val isTransient = fluxEnergy > (vocalBandEnergy * 0.45f)

            for (k in 0 until numBins) {
                val lRe = fl.re[k]
                val lIm = fl.im[k]
                val rRe = fr.re[k]
                val rIm = fr.im[k]
                val midRe = 0.5f * (lRe + rRe)
                val midIm = 0.5f * (lIm + rIm)
                val sideRe = 0.5f * (lRe - rRe)
                val sideIm = 0.5f * (lIm - rIm)
                val midMag = hypot(midRe, midIm)
                val sideMag = hypot(sideRe, sideIm)

                var vocalMask = 0f
                if (k in vocalMinBin..vocalMaxBin) {
                    val panCenter = (midMag - sideMag * 0.9f) / (midMag + sideMag + 1e-6f)
                    vocalMask = panCenter.coerceIn(0f, 1f) * vadScore
                    if (isTransient && (k in percLowStart..percLowEnd || k in percHighStart..percHighEnd)) {
                        vocalMask *= 0.2f
                    }
                    // Smooth taper at vocal band edges
                    val edgeDist = minOf(k - vocalMinBin, vocalMaxBin - k)
                    if (edgeDist < 6) {
                        vocalMask *= (edgeDist / 6f)
                    }
                }
                val instMidGain = 1f - vocalMask

                val keptMidRe = midRe * instMidGain
                val keptMidIm = midIm * instMidGain
                val vocMidRe = midRe * vocalMask
                val vocMidIm = midIm * vocalMask

                // Keep unit side gain so vocal reverb is not amplified.
                instReL[k] = keptMidRe + sideRe
                instImL[k] = keptMidIm + sideIm
                instReR[k] = keptMidRe - sideRe
                instImR[k] = keptMidIm - sideIm

                vocReL[k] = vocMidRe
                vocImL[k] = vocMidIm
                vocReR[k] = vocMidRe
                vocImR[k] = vocMidIm
            }

            val iL = synthInstL.pushFrame(instReL, instImL)
            val iR = synthInstR.pushFrame(instReR, instImR)
            val vL = synthVocL.pushFrame(vocReL, vocImL)
            val vR = synthVocR.pushFrame(vocReR, vocImR)

            val dst = f * hopLength
            System.arraycopy(iL, 0, outInstL, dst, hopLength)
            System.arraycopy(iR, 0, outInstR, dst, hopLength)
            System.arraycopy(vL, 0, outVocL, dst, hopLength)
            System.arraycopy(vR, 0, outVocR, dst, hopLength)
        }

        // Guard against any NaN/Inf.
        for (i in 0 until totalOut) {
            if (!outInstL[i].isFinite()) outInstL[i] = 0f
            if (!outInstR[i].isFinite()) outInstR[i] = 0f
            if (!outVocL[i].isFinite()) outVocL[i] = 0f
            if (!outVocR[i].isFinite()) outVocR[i] = 0f
            if (abs(outInstL[i]) > 4f) outInstL[i] = outInstL[i].coerceIn(-1f, 1f)
            if (abs(outInstR[i]) > 4f) outInstR[i] = outInstR[i].coerceIn(-1f, 1f)
        }

        return SeparatedStems(outInstL, outInstR, outVocL, outVocR)
    }
}
