package com.znk.offvocal.audio.dsp

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * In-place FFT supporting powers of two (2048, 4096) via radix-2 Cooley-Tukey
 * and arbitrary even sizes (e.g. 5120, 6144) via Bluestein's algorithm.
 */
class MixedRadixFFT(val size: Int) {
    private val isPowerOfTwo: Boolean = size > 0 && (size and (size - 1)) == 0
    private val bitRev: IntArray
    private val cosTable: FloatArray
    private val sinTable: FloatArray

    // Bluestein buffers for non-power-of-two sizes
    private val bluesteinN: Int
    private val chirpRe: FloatArray
    private val chirpIm: FloatArray
    private val kernelRe: FloatArray
    private val kernelIm: FloatArray
    private val workARe: FloatArray
    private val workAIm: FloatArray
    private val workBRe: FloatArray
    private val workBIm: FloatArray
    private val bluesteinFft: MixedRadixFFT?

    init {
        require(size > 1) { "FFT size must be > 1" }
        if (isPowerOfTwo) {
            bitRev = IntArray(size)
            val bits = Integer.numberOfTrailingZeros(size)
            for (i in 0 until size) {
                var x = i
                var r = 0
                repeat(bits) {
                    r = (r shl 1) or (x and 1)
                    x = x ushr 1
                }
                bitRev[i] = r
            }
            cosTable = FloatArray(size / 2)
            sinTable = FloatArray(size / 2)
            for (i in 0 until size / 2) {
                val angle = -2.0 * PI * i / size
                cosTable[i] = cos(angle).toFloat()
                sinTable[i] = sin(angle).toFloat()
            }
            bluesteinN = 0
            chirpRe = FloatArray(0)
            chirpIm = FloatArray(0)
            kernelRe = FloatArray(0)
            kernelIm = FloatArray(0)
            workARe = FloatArray(0)
            workAIm = FloatArray(0)
            workBRe = FloatArray(0)
            workBIm = FloatArray(0)
            bluesteinFft = null
        } else {
            bitRev = IntArray(0)
            cosTable = FloatArray(0)
            sinTable = FloatArray(0)
            var m = 1
            while (m < 2 * size + 1) m = m shl 1
            bluesteinN = m
            chirpRe = FloatArray(size)
            chirpIm = FloatArray(size)
            for (i in 0 until size) {
                val t = ((i.toLong() * i.toLong()) % (2L * size)).toDouble()
                val angle = PI * t / size
                chirpRe[i] = cos(angle).toFloat()
                chirpIm[i] = -sin(angle).toFloat()
            }
            val fft = MixedRadixFFT(bluesteinN)
            bluesteinFft = fft
            kernelRe = FloatArray(bluesteinN)
            kernelIm = FloatArray(bluesteinN)
            kernelRe[0] = chirpRe[0]
            kernelIm[0] = -chirpIm[0]
            for (i in 1 until size) {
                kernelRe[i] = chirpRe[i]
                kernelIm[i] = -chirpIm[i]
                kernelRe[bluesteinN - i] = chirpRe[i]
                kernelIm[bluesteinN - i] = -chirpIm[i]
            }
            fft.fftRadix2(kernelRe, kernelIm, inverse = false)
            workARe = FloatArray(bluesteinN)
            workAIm = FloatArray(bluesteinN)
            workBRe = FloatArray(bluesteinN)
            workBIm = FloatArray(bluesteinN)
        }
    }

    fun forward(re: FloatArray, im: FloatArray) {
        if (isPowerOfTwo) {
            fftRadix2(re, im, inverse = false)
        } else {
            convolveBluestein(re, im, inverse = false)
        }
    }

    fun inverse(re: FloatArray, im: FloatArray) {
        if (isPowerOfTwo) {
            fftRadix2(re, im, inverse = true)
        } else {
            convolveBluestein(re, im, inverse = true)
        }
    }

    private fun fftRadix2(re: FloatArray, im: FloatArray, inverse: Boolean) {
        val n = size
        for (i in 0 until n) {
            val j = bitRev[i]
            if (j > i) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        val sign = if (inverse) -1f else 1f
        var len = 2
        while (len <= n) {
            val half = len ushr 1
            val step = n / len
            var start = 0
            while (start < n) {
                var twIdx = 0
                for (k in 0 until half) {
                    val wr = cosTable[twIdx]
                    val wi = sinTable[twIdx] * sign
                    val even = start + k
                    val odd = even + half
                    val or = re[odd]
                    val oi = im[odd]
                    val tr = wr * or - wi * oi
                    val ti = wr * oi + wi * or
                    re[odd] = re[even] - tr
                    im[odd] = im[even] - ti
                    re[even] += tr
                    im[even] += ti
                    twIdx += step
                }
                start += len
            }
            len = len shl 1
        }
        if (inverse) {
            val invN = 1f / n.toFloat()
            for (i in 0 until n) {
                re[i] *= invN
                im[i] *= invN
            }
        }
    }

    private fun convolveBluestein(re: FloatArray, im: FloatArray, inverse: Boolean) {
        val fft = bluesteinFft ?: return
        val n = size
        workARe.fill(0f)
        workAIm.fill(0f)
        for (i in 0 until n) {
            val xr = re[i]
            val xi = if (inverse) -im[i] else im[i]
            val cr = chirpRe[i]
            val ci = chirpIm[i]
            workARe[i] = xr * cr - xi * ci
            workAIm[i] = xr * ci + xi * cr
        }
        fft.fftRadix2(workARe, workAIm, inverse = false)
        for (i in 0 until bluesteinN) {
            val ar = workARe[i]
            val ai = workAIm[i]
            val br = kernelRe[i]
            val bi = kernelIm[i]
            workBRe[i] = ar * br - ai * bi
            workBIm[i] = ar * bi + ai * br
        }
        fft.fftRadix2(workBRe, workBIm, inverse = true)
        val scale = if (inverse) 1f / n.toFloat() else 1f
        for (i in 0 until n) {
            val yr = workBRe[i]
            val yi = workBIm[i]
            val cr = chirpRe[i]
            val ci = chirpIm[i]
            val outR = yr * cr - yi * ci
            val outI = yr * ci + yi * cr
            re[i] = outR * scale
            im[i] = (if (inverse) -outI else outI) * scale
        }
    }
}
