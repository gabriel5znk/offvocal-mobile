package com.znk.offvocal

import com.znk.offvocal.audio.dsp.MixedRadixFFT
import com.znk.offvocal.audio.dsp.StreamingISTFTSynthesizer
import com.znk.offvocal.audio.dsp.StreamingSTFTAnalyzer
import com.znk.offvocal.audio.dsp.StreamingStereoResampler
import com.znk.offvocal.audio.pipeline.StemMixer
import com.znk.offvocal.audio.pipeline.StemRingBuffer
import com.znk.offvocal.domain.model.SeparationMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class DspPipelineTest {
    @Test
    fun fftRoundTrip_powerOfTwoAndBluestein() {
        for (n in listOf(2048, 4096, 5120)) {
            val fft = MixedRadixFFT(n)
            val re = FloatArray(n) { sin(2.0 * PI * 7 * it / n).toFloat() }
            val orig = re.copyOf()
            val im = FloatArray(n)
            fft.forward(re, im)
            fft.inverse(re, im)
            var maxErr = 0f
            for (i in 0 until n) {
                val e = abs(orig[i] - re[i])
                if (e > maxErr) maxErr = e
            }
            assertTrue("FFT round-trip error too large for n=$n: $maxErr", maxErr < 1e-3f)
        }
    }

    @Test
    fun stftRoundTrip_colaOverlapAdd() {
        val nFft = 4096
        val hop = 1024
        val analyzer = StreamingSTFTAnalyzer(nFft, hop)
        val synth = StreamingISTFTSynthesizer(nFft, hop)
        val total = nFft * 4
        val signal = FloatArray(total) { sin(2.0 * PI * 440.0 * it / 44100.0).toFloat() * 0.5f }
        val frames = analyzer.push(signal)
        val out = mutableListOf<Float>()
        for (f in frames) {
            synth.pushFrame(f.re, f.im).forEach { out.add(it) }
        }
        assertTrue(out.size > nFft)
        var maxErr = 0f
        for (i in nFft until out.size - hop) {
            val err = abs(out[i] - signal[i])
            if (err > maxErr) maxErr = err
        }
        assertTrue("STFT/iSTFT reconstruction error too high: $maxErr", maxErr < 0.02f)
    }

    @Test
    fun stemRingBuffer_wrapAndClear() {
        val ring = StemRingBuffer(2048)
        val data = FloatArray(1024) { it.toFloat() }
        assertEquals(1024, ring.write(data, data, data, data, 1024))
        assertEquals(1024, ring.availableToRead())

        val dst = FloatArray(512)
        assertEquals(512, ring.readInto(dst, dst.copyOf(), dst.copyOf(), dst.copyOf(), 512))
        assertEquals(0f, dst[0], 1e-6f)
        assertEquals(512, ring.availableToRead())

        ring.clear()
        assertEquals(0, ring.availableToRead())
    }

    @Test
    fun stemMixer_softLimitsAndAppliesMode() {
        val mixer = StemMixer()
        val inst = FloatArray(4096) { 1.5f }
        val voc = FloatArray(4096) { 0.8f }
        val out = FloatArray(4096 * 2)
        mixer.mixToInterleaved(inst, inst, voc, voc, 4096, SeparationMode.INSTRUMENTAL, 100, out)
        assertTrue("Soft limiter exceeded ceiling", abs(out[out.lastIndex]) <= 0.978f)
    }

    @Test
    fun resampler_48kTo44100_producesExpectedLength() {
        val rs = StreamingStereoResampler(48000, 44100)
        val inFrames = 4800
        val input = FloatArray(inFrames * 2) { 0.25f }
        val out = rs.processInterleaved(input, inFrames)
        val outFrames = out.size / 2
        assertTrue("Unexpected resampled length: $outFrames", outFrames in 4390..4430)
    }
}
