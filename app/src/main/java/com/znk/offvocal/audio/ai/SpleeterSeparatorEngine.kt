package com.znk.offvocal.audio.ai

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import com.znk.offvocal.audio.dsp.SeparatedStems
import com.znk.offvocal.audio.dsp.StreamingISTFTSynthesizer
import com.znk.offvocal.audio.dsp.StreamingSTFTAnalyzer
import com.znk.offvocal.data.models.ModelCatalog
import java.io.File
import java.nio.FloatBuffer
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Local ONNX Runtime engine for Spleeter 2-stems FP16 models (`[2, 1, 512, 1024]`).
 * Ported directly from offvocal's SpleeterSeparatorEngine:
 * - Zero-initialized 512-frame sliding complex STFT ring buffer (instant start, no 12s wait)
 * - Deezer Wiener soft ratio masking (beta = 1.25) with 2-frame cross-inference overlap
 * - 3-bin spectral + temporal mask smoothing and smooth sub-bass preservation (65-95 Hz)
 * - Band extension above 11 kHz keeping stereo cymbals while attenuating centered sibilants
 */
class SpleeterSeparatorEngine(
    private val accompanimentFile: File,
    private val vocalsFile: File
) : AutoCloseable {
    private val nFft = ModelCatalog.SPLEETER_N_FFT
    private val hopLength = ModelCatalog.SPLEETER_HOP_LENGTH
    private val dimF = ModelCatalog.SPLEETER_DIM_F
    private val dimT = ModelCatalog.SPLEETER_DIM_T
    private val numBinsFull = nFft / 2 + 1
    private val crossfadeFrames = 2

    private var env: OrtEnvironment? = null
    private var instSession: OrtSession? = null
    private var vocSession: OrtSession? = null
    private var inputNameInst: String = "x"
    private var inputNameVoc: String = "x"

    private val analyzerL = StreamingSTFTAnalyzer(nFft, hopLength)
    private val analyzerR = StreamingSTFTAnalyzer(nFft, hopLength)
    private val synthInstL = StreamingISTFTSynthesizer(nFft, hopLength)
    private val synthInstR = StreamingISTFTSynthesizer(nFft, hopLength)
    private val synthVocL = StreamingISTFTSynthesizer(nFft, hopLength)
    private val synthVocR = StreamingISTFTSynthesizer(nFft, hopLength)

    // Flat 512-frame sliding complex STFT ring buffer
    private val ringLRe = FloatArray(dimT * numBinsFull)
    private val ringLIm = FloatArray(dimT * numBinsFull)
    private val ringRRe = FloatArray(dimT * numBinsFull)
    private val ringRIm = FloatArray(dimT * numBinsFull)

    // Reusable buffers for [2, 1, dimT, dimF] tensor & outputs
    private val magTensor = FloatArray(2 * dimT * dimF)
    private val accOutMag = FloatArray(2 * dimT * dimF)
    private val vocOutMag = FloatArray(2 * dimT * dimF)

    // Mask smoothing + crossfade state
    private val rawMaskL = FloatArray(dimF) { 1f }
    private val rawMaskR = FloatArray(dimF) { 1f }
    private val smoothMaskL = FloatArray(dimF) { 1f }
    private val smoothMaskR = FloatArray(dimF) { 1f }
    private val prevMaskL = FloatArray(crossfadeFrames * dimF)
    private val prevMaskR = FloatArray(crossfadeFrames * dimF)
    private var hasPrevOverlap = false

    private val subBassWeight = FloatArray(dimF)
    private val upperMinBin: Int
    private val upperMaxBin: Int

    // Scratch arrays per frame
    private val instReL = FloatArray(numBinsFull)
    private val instImL = FloatArray(numBinsFull)
    private val instReR = FloatArray(numBinsFull)
    private val instImR = FloatArray(numBinsFull)
    private val vocReL = FloatArray(numBinsFull)
    private val vocImL = FloatArray(numBinsFull)
    private val vocReR = FloatArray(numBinsFull)
    private val vocImR = FloatArray(numBinsFull)

    private var pendingFrames = 0

    @Volatile
    var lastRtf: Float = 0f
        private set

    @Volatile
    var lastInferenceSec: Float = 0f
        private set

    init {
        val hzPerBin = ModelCatalog.MODEL_SAMPLE_RATE.toFloat() / nFft.toFloat()
        val fullPreserveHz = 65f
        val blendEndHz = 95f
        for (b in 0 until dimF) {
            val freq = b * hzPerBin
            subBassWeight[b] = when {
                freq <= fullPreserveHz -> 1f
                freq < blendEndHz -> 1f - (freq - fullPreserveHz) / (blendEndHz - fullPreserveHz)
                else -> 0f
            }
        }
        upperMinBin = min(dimF - 1, (6000f / hzPerBin).toInt())
        upperMaxBin = min(dimF - 1, (10800f / hzPerBin).toInt())
    }

    /**
     * Loads both ONNX sessions and runs one full warm-up inference.
     * Returns the wall-clock duration in seconds of one dual-model inference.
     */
    fun initialize(): Float {
        val ortEnv = OrtEnvironment.getEnvironment()
        val threads = max(2, min(4, Runtime.getRuntime().availableProcessors() / 2))
        val opts = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(threads)
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
        }
        val inst = ortEnv.createSession(accompanimentFile.absolutePath, opts)
        val voc = ortEnv.createSession(vocalsFile.absolutePath, opts)

        env = ortEnv
        instSession = inst
        vocSession = voc
        inputNameInst = inst.inputNames.firstOrNull() ?: "x"
        inputNameVoc = voc.inputNames.firstOrNull() ?: "x"

        magTensor.fill(0f)
        val startNs = System.nanoTime()
        runBothSessions(ortEnv, inst, voc)
        val elapsedSec = ((System.nanoTime() - startNs) / 1_000_000_000.0).toFloat()
        lastInferenceSec = elapsedSec
        return elapsedSec
    }

    fun reset() {
        analyzerL.reset()
        analyzerR.reset()
        synthInstL.reset()
        synthInstR.reset()
        synthVocL.reset()
        synthVocR.reset()
        ringLRe.fill(0f)
        ringLIm.fill(0f)
        ringRRe.fill(0f)
        ringRIm.fill(0f)
        rawMaskL.fill(1f)
        rawMaskR.fill(1f)
        smoothMaskL.fill(1f)
        smoothMaskR.fill(1f)
        hasPrevOverlap = false
        pendingFrames = 0
    }

    fun process(
        left: FloatArray,
        right: FloatArray,
        count: Int,
        inferenceHopFrames: Int,
        lookaheadFrames: Int
    ): SeparatedStems {
        val ortEnv = env
        val iSess = instSession
        val vSess = vocSession
        if (ortEnv == null || iSess == null || vSess == null || count <= 0) {
            return SeparatedStems(FloatArray(0), FloatArray(0), FloatArray(0), FloatArray(0))
        }

        val framesL = analyzerL.push(left, count)
        val framesR = analyzerR.push(right, count)
        val pushed = min(framesL.size, framesR.size)
        if (pushed > 0) {
            pushFramesToRing(framesL, framesR, pushed)
            pendingFrames += pushed
        }

        if (pendingFrames < inferenceHopFrames) {
            return SeparatedStems(FloatArray(0), FloatArray(0), FloatArray(0), FloatArray(0))
        }

        val newFrames = min(pendingFrames, dimT - 1).coerceAtLeast(1)
        pendingFrames = 0

        packMagnitudeTensor()

        val startNs = System.nanoTime()
        runBothSessions(ortEnv, iSess, vSess)
        val elapsedSec = ((System.nanoTime() - startNs) / 1_000_000_000.0).toFloat()
        val producedSec = (newFrames * hopLength).toFloat() / ModelCatalog.MODEL_SAMPLE_RATE.toFloat()
        lastInferenceSec = elapsedSec
        lastRtf = elapsedSec / producedSec

        val safeLookahead = lookaheadFrames.coerceIn(0, dimT - newFrames)
        val startRingFrame = dimT - safeLookahead - newFrames
        val chStride = dimT * dimF

        val totalOut = newFrames * hopLength
        val outInstL = FloatArray(totalOut)
        val outInstR = FloatArray(totalOut)
        val outVocL = FloatArray(totalOut)
        val outVocR = FloatArray(totalOut)

        for (f in 0 until newFrames) {
            val ringFrame = startRingFrame + f
            val ringOffset = ringFrame * numBinsFull
            val frameTensorOffset = ringFrame * dimF

            val blendPrev = if (hasPrevOverlap && f < crossfadeFrames) {
                (crossfadeFrames - f).toFloat() / (crossfadeFrames + 1).toFloat()
            } else {
                0f
            }
            val blendCurr = 1f - blendPrev
            val prevOff = f * dimF

            var upperMaskSum = 0f
            var upperCount = 0

            // Pass 1: Deezer Wiener soft ratio mask (beta = 1.25 suppresses vocal ghosting)
            for (b in 0 until dimF) {
                val idxL = frameTensorOffset + b
                val idxR = chStride + idxL

                val aL = max(0f, accOutMag[idxL])
                val vL = max(0f, vocOutMag[idxL])
                val pAL = aL * aL
                val pVL = vL * vL
                var mL = (pAL + 1e-10f) / (pAL + 1.25f * pVL + 2e-10f)

                val aR = max(0f, accOutMag[idxR])
                val vR = max(0f, vocOutMag[idxR])
                val pAR = aR * aR
                val pVR = vR * vR
                var mR = (pAR + 1e-10f) / (pAR + 1.25f * pVR + 2e-10f)

                if (blendPrev > 0f) {
                    mL = mL * blendCurr + prevMaskL[prevOff + b] * blendPrev
                    mR = mR * blendCurr + prevMaskR[prevOff + b] * blendPrev
                }

                rawMaskL[b] = mL
                rawMaskR[b] = mR

                if (b in upperMinBin..upperMaxBin) {
                    upperMaskSum += 0.5f * (mL + mR)
                    upperCount++
                }
            }

            // Pass 2: 3-bin spectral + temporal smoothing + sub-bass preservation (< 95 Hz)
            for (b in 0 until dimF) {
                val bPrev = max(0, b - 1)
                val bNext = min(dimF - 1, b + 1)

                val tL = 0.2f * rawMaskL[bPrev] + 0.6f * rawMaskL[b] + 0.2f * rawMaskL[bNext]
                val tR = 0.2f * rawMaskR[bPrev] + 0.6f * rawMaskR[b] + 0.2f * rawMaskR[bNext]

                val sL = smoothMaskL[b] + 0.72f * (tL - smoothMaskL[b])
                val sR = smoothMaskR[b] + 0.72f * (tR - smoothMaskR[b])
                smoothMaskL[b] = sL
                smoothMaskR[b] = sR

                val subW = subBassWeight[b]
                val maskL = subW + (1f - subW) * sL
                val maskR = subW + (1f - subW) * sR

                val oLRe = ringLRe[ringOffset + b]
                val oLIm = ringLIm[ringOffset + b]
                val oRRe = ringRRe[ringOffset + b]
                val oRIm = ringRIm[ringOffset + b]

                instReL[b] = oLRe * maskL
                instImL[b] = oLIm * maskL
                instReR[b] = oRRe * maskR
                instImR[b] = oRIm * maskR

                val vmL = 1f - maskL
                val vmR = 1f - maskR
                vocReL[b] = oLRe * vmL
                vocImL[b] = oLIm * vmL
                vocReR[b] = oRRe * vmR
                vocImR[b] = oRIm * vmR
            }

            // Pass 3: Band extension above 11 kHz (bins 1024..2048)
            val upperInstMask = if (upperCount > 0) upperMaskSum / upperCount else 0.9f
            val midKeep = upperInstMask.coerceIn(0.25f, 1f)
            val sideKeep = (upperInstMask + 0.15f).coerceIn(0.88f, 1f)

            for (b in dimF until numBinsFull) {
                val oLRe = ringLRe[ringOffset + b]
                val oLIm = ringLIm[ringOffset + b]
                val oRRe = ringRRe[ringOffset + b]
                val oRIm = ringRIm[ringOffset + b]

                val midRe = 0.5f * (oLRe + oRRe)
                val midIm = 0.5f * (oLIm + oRIm)
                val sideRe = 0.5f * (oLRe - oRRe)
                val sideIm = 0.5f * (oLIm - oRIm)

                val iLRe = midRe * midKeep + sideRe * sideKeep
                val iLIm = midIm * midKeep + sideIm * sideKeep
                val iRRe = midRe * midKeep - sideRe * sideKeep
                val iRIm = midIm * midKeep - sideIm * sideKeep

                instReL[b] = iLRe
                instImL[b] = iLIm
                instReR[b] = iRRe
                instImR[b] = iRIm

                vocReL[b] = oLRe - iLRe
                vocImL[b] = oLIm - iLIm
                vocReR[b] = oRRe - iRRe
                vocImR[b] = oRIm - iRIm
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

        // Cache lookahead masks for seamless crossfade into next inference
        if (safeLookahead >= crossfadeFrames) {
            val nextBase = startRingFrame + newFrames
            for (f in 0 until crossfadeFrames) {
                val frameOff = (nextBase + f) * dimF
                val dstOff = f * dimF
                for (b in 0 until dimF) {
                    val aL = max(0f, accOutMag[frameOff + b])
                    val vL = max(0f, vocOutMag[frameOff + b])
                    prevMaskL[dstOff + b] = (aL * aL + 1e-10f) / (aL * aL + 1.25f * vL * vL + 2e-10f)

                    val aR = max(0f, accOutMag[chStride + frameOff + b])
                    val vR = max(0f, vocOutMag[chStride + frameOff + b])
                    prevMaskR[dstOff + b] = (aR * aR + 1e-10f) / (aR * aR + 1.25f * vR * vR + 2e-10f)
                }
            }
            hasPrevOverlap = true
        } else {
            hasPrevOverlap = false
        }

        return SeparatedStems(outInstL, outInstR, outVocL, outVocR)
    }

    private fun pushFramesToRing(
        framesL: List<com.znk.offvocal.audio.dsp.StftFrame>,
        framesR: List<com.znk.offvocal.audio.dsp.StftFrame>,
        count: Int
    ) {
        val toCopy = min(count, dimT)
        val startIdx = count - toCopy
        val keep = dimT - toCopy
        if (keep > 0) {
            val shiftSamples = toCopy * numBinsFull
            val keepSamples = keep * numBinsFull
            System.arraycopy(ringLRe, shiftSamples, ringLRe, 0, keepSamples)
            System.arraycopy(ringLIm, shiftSamples, ringLIm, 0, keepSamples)
            System.arraycopy(ringRRe, shiftSamples, ringRRe, 0, keepSamples)
            System.arraycopy(ringRIm, shiftSamples, ringRIm, 0, keepSamples)
        }
        for (i in 0 until toCopy) {
            val fl = framesL[startIdx + i]
            val fr = framesR[startIdx + i]
            val dstOff = (keep + i) * numBinsFull
            System.arraycopy(fl.re, 0, ringLRe, dstOff, numBinsFull)
            System.arraycopy(fl.im, 0, ringLIm, dstOff, numBinsFull)
            System.arraycopy(fr.re, 0, ringRRe, dstOff, numBinsFull)
            System.arraycopy(fr.im, 0, ringRIm, dstOff, numBinsFull)
        }
    }

    private fun packMagnitudeTensor() {
        val chStride = dimT * dimF
        for (t in 0 until dimT) {
            val ringOff = t * numBinsFull
            val dstOff = t * dimF
            for (f in 0 until dimF) {
                magTensor[dstOff + f] = hypot(ringLRe[ringOff + f], ringLIm[ringOff + f])
                magTensor[chStride + dstOff + f] = hypot(ringRRe[ringOff + f], ringRIm[ringOff + f])
            }
        }
    }

    private fun runBothSessions(
        ortEnv: OrtEnvironment,
        inst: OrtSession,
        voc: OrtSession
    ) {
        // Spleeter FP16 ONNX expects 4D input: [batch/channels=2, 1, dimT=512, dimF=1024]
        val shape = longArrayOf(2L, 1L, dimT.toLong(), dimF.toLong())
        OnnxTensor.createTensor(ortEnv, FloatBuffer.wrap(magTensor), shape).use { tensor ->
            inst.run(mapOf(inputNameInst to tensor)).use { res ->
                copyOutputTensor(res[0] as OnnxTensor, accOutMag)
            }
            voc.run(mapOf(inputNameVoc to tensor)).use { res ->
                copyOutputTensor(res[0] as OnnxTensor, vocOutMag)
            }
        }
    }

    private fun copyOutputTensor(tensor: OnnxTensor, dest: FloatArray) {
        val fb = tensor.floatBuffer
        val count = min(fb.remaining(), dest.size)
        fb.get(dest, 0, count)
    }

    override fun close() {
        runCatching { instSession?.close() }
        runCatching { vocSession?.close() }
        instSession = null
        vocSession = null
        env = null
    }
}
