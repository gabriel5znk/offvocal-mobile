package com.znk.offvocal.audio.pipeline

import android.content.Context
import android.util.Log
import com.znk.offvocal.R
import com.znk.offvocal.audio.ai.SpleeterSeparatorEngine
import com.znk.offvocal.audio.decode.PcmDecoder
import com.znk.offvocal.audio.dsp.StereoFallbackSeparator
import com.znk.offvocal.audio.dsp.StereoPitchShifter
import com.znk.offvocal.audio.dsp.StreamingStereoResampler
import com.znk.offvocal.audio.output.AudioTrackOutput
import com.znk.offvocal.data.models.ModelCatalog
import com.znk.offvocal.data.models.ModelManager
import com.znk.offvocal.domain.model.AudioEngineBackend
import com.znk.offvocal.domain.model.EngineDiagnostics
import com.znk.offvocal.domain.model.FallbackReason
import com.znk.offvocal.domain.model.KaraokePreferences
import com.znk.offvocal.domain.model.LatencyPreset
import com.znk.offvocal.domain.model.PlaybackState
import com.znk.offvocal.domain.model.RepeatMode
import com.znk.offvocal.domain.model.SeparationMode
import com.znk.offvocal.domain.model.SleepTimerState
import com.znk.offvocal.domain.model.Track
import com.znk.offvocal.domain.queue.QueueManager
import com.znk.offvocal.i18n.LocaleHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.sqrt

/**
 * Semi-real-time audio playback engine for local files.
 * Decodes ahead into a bounded RAM StemRingBuffer without caching stems to disk.
 */
class PlaybackController(
    private val context: Context,
    private val queueManager: QueueManager,
    private val modelManager: ModelManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sampleRate = ModelCatalog.MODEL_SAMPLE_RATE
    private val maxRingFrames = sampleRate * 8 // 8 s max in RAM (~5.6 MB, zero disk cache)
    private val stemRing = StemRingBuffer(maxRingFrames)
    private val mixer = StemMixer()
    private val pitchShifter = StereoPitchShifter(sampleRate)
    private val fallbackSeparator = StereoFallbackSeparator(sampleRate)
    private val audioOutput = AudioTrackOutput(sampleRate)

    private var spleeterEngine: SpleeterSeparatorEngine? = null
    private var spleeterLoadAttempted = false
    private var spleeterFallbackReason: FallbackReason? = null

    private var playbackJob: Job? = null
    private var producerJob: Job? = null
    private var sleepTimerJob: Job? = null

    @Volatile
    private var stopAfterCurrentTrack: Boolean = false

    @Volatile
    private var sessionToken: Long = 0L

    @Volatile
    private var activeQueueId: Long = -1L

    @Volatile
    private var activeItemId: Long? = null

    @Volatile
    private var currentPrefs: KaraokePreferences = KaraokePreferences()

    @Volatile
    private var isPaused: Boolean = true

    @Volatile
    private var pendingSeekMs: Long? = null

    @Volatile
    private var consumedFrames: Long = 0L

    @Volatile
    private var startOffsetMs: Long = 0L

    @Volatile
    private var producerEof: Boolean = false

    @Volatile
    private var activePreset: LatencyPreset = LatencyPreset.BALANCED

    @Volatile
    private var consecutiveHighRtf = 0

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    fun updatePreferences(prefs: KaraokePreferences) {
        val oldPreset = currentPrefs.latencyPreset
        val oldPreferAi = currentPrefs.preferAiModel
        currentPrefs = prefs
        if (prefs.latencyPreset != oldPreset) {
            activePreset = prefs.latencyPreset
            consecutiveHighRtf = 0
            spleeterLoadAttempted = false
            spleeterFallbackReason = null
        }
        if (prefs.preferAiModel && !oldPreferAi) {
            spleeterLoadAttempted = false
            spleeterFallbackReason = null
        }
    }

    fun setActiveQueue(queueId: Long, shuffleEnabled: Boolean, repeatMode: RepeatMode) {
        activeQueueId = queueId
        _state.update { it.copy(shuffleEnabled = shuffleEnabled, repeatMode = repeatMode) }
    }

    fun playTrack(queueId: Long, itemId: Long, track: Track, startPositionMs: Long = 0L) {
        activeQueueId = queueId
        activeItemId = itemId
        val token = ++sessionToken
        stopLoops()

        isPaused = false
        startOffsetMs = startPositionMs.coerceAtLeast(0L)
        consumedFrames = 0L
        producerEof = false
        pendingSeekMs = null
        activePreset = currentPrefs.latencyPreset
        consecutiveHighRtf = 0

        stemRing.clear()
        mixer.reset()
        pitchShifter.reset()
        fallbackSeparator.reset()
        spleeterEngine?.reset()
        audioOutput.flush()

        _state.update {
            it.copy(
                currentTrack = track,
                currentItemId = itemId,
                isPlaying = true,
                isBuffering = true,
                positionMs = startOffsetMs,
                durationMs = track.durationMs,
                errorMessage = null
            )
        }

        startPlaybackLoops(track, startOffsetMs, token)
    }

    fun togglePlayPause() {
        val current = _state.value.currentTrack
        if (current == null) {
            scope.launch {
                val queue = queueManager.ensureDefaultQueue()
                activeQueueId = queue.id
                val item = queueManager.getCurrentItem(queue.id) ?: return@launch
                playTrack(queue.id, item.itemId, item.track, queue.positionMs)
            }
            return
        }
        if (playbackJob?.isActive != true || producerJob?.isActive != true) {
            playTrack(activeQueueId, activeItemId ?: -1L, current, _state.value.positionMs)
            return
        }
        isPaused = !isPaused
        if (isPaused) {
            audioOutput.pause()
            persistPosition()
        } else {
            audioOutput.ensureStarted()
        }
        _state.update { it.copy(isPlaying = !isPaused, errorMessage = null) }
    }

    fun pause() {
        if (isPaused && !_state.value.isPlaying) return
        isPaused = true
        audioOutput.pause()
        persistPosition()
        _state.update { it.copy(isPlaying = false, isBuffering = false) }
    }

    fun seekTo(positionMs: Long) {
        val duration = _state.value.durationMs
        val target = if (duration > 0) positionMs.coerceIn(0L, duration) else positionMs.coerceAtLeast(0L)
        pendingSeekMs = target
        startOffsetMs = target
        consumedFrames = 0L
        producerEof = false
        _state.update { it.copy(positionMs = target, isBuffering = !isPaused) }
    }

    fun skipNext(ignoreRepeatOne: Boolean = true) {
        if (activeQueueId <= 0L) return
        scope.launch {
            val next = queueManager.getNextItem(activeQueueId, ignoreRepeatOne = ignoreRepeatOne)
            if (next != null) {
                queueManager.updatePosition(activeQueueId, next.itemId, 0L)
                playTrack(activeQueueId, next.itemId, next.track, 0L)
            } else {
                pause()
            }
        }
    }

    fun skipPrevious() {
        if (activeQueueId <= 0L) return
        if (_state.value.positionMs > 4000L) {
            seekTo(0L)
            return
        }
        scope.launch {
            val prev = queueManager.getPreviousItem(activeQueueId) ?: return@launch
            queueManager.updatePosition(activeQueueId, prev.itemId, 0L)
            playTrack(activeQueueId, prev.itemId, prev.track, 0L)
        }
    }

    fun setSleepTimerMinutes(minutes: Int) {
        cancelSleepTimer()
        if (minutes <= 0) return
        val endMs = System.currentTimeMillis() + minutes * 60_000L
        sleepTimerJob = scope.launch {
            while (isActive) {
                val remMs = endMs - System.currentTimeMillis()
                if (remMs <= 0L) {
                    pause()
                    _state.update { it.copy(sleepTimer = SleepTimerState.Off) }
                    break
                }
                val remMin = ((remMs + 59_999L) / 60_000L).toInt()
                _state.update { it.copy(sleepTimer = SleepTimerState.RemainingMinutes(remMin)) }
                delay(15_000L)
            }
        }
    }

    fun setSleepAtEndOfTrack() {
        cancelSleepTimer()
        stopAfterCurrentTrack = true
        _state.update { it.copy(sleepTimer = SleepTimerState.EndOfTrack) }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        stopAfterCurrentTrack = false
        _state.update { it.copy(sleepTimer = SleepTimerState.Off) }
    }

    fun release() {
        cancelSleepTimer()
        persistPosition()
        sessionToken++
        stopLoops()
        audioOutput.close()
        spleeterEngine?.close()
        spleeterEngine = null
    }

    private fun stopLoops() {
        producerJob?.cancel()
        playbackJob?.cancel()
        producerJob = null
        playbackJob = null
    }

    private fun persistPosition() {
        val qId = activeQueueId
        val itemId = activeItemId
        val pos = _state.value.positionMs
        if (qId > 0L && itemId != null && itemId > 0L) {
            scope.launch {
                queueManager.updatePosition(qId, itemId, pos)
            }
        }
    }

    private fun ensureSpleeterLoadedIfWanted(): SpleeterSeparatorEngine? {
        if (!currentPrefs.preferAiModel) return null
        spleeterEngine?.let { return it }
        if (spleeterLoadAttempted) return null
        if (!modelManager.areModelsReady()) {
            spleeterFallbackReason = FallbackReason.ModelNotDownloaded
            return null
        }
        spleeterLoadAttempted = true
        return try {
            val engine = SpleeterSeparatorEngine(
                accompanimentFile = modelManager.getFile(ModelCatalog.SPLEETER_ACCOMPANIMENT),
                vocalsFile = modelManager.getFile(ModelCatalog.SPLEETER_VOCALS)
            )
            val singleInfSec = engine.initialize()
            // Auto-select the lowest-latency preset that sustains real-time on this CPU
            val ordered = LatencyPreset.ordered
            val startIdx = ordered.indexOf(activePreset).coerceAtLeast(0)
            var chosen: LatencyPreset? = null
            for (i in startIdx until ordered.size) {
                val candidate = ordered[i]
                if (singleInfSec / candidate.hopDurationSec <= 0.75f) {
                    chosen = candidate
                    break
                }
            }
            if (chosen == null) {
                val maxCandidate = ordered.last()
                val bestRtf = singleInfSec / maxCandidate.hopDurationSec
                if (bestRtf <= 0.95f) {
                    chosen = maxCandidate
                } else {
                    spleeterFallbackReason = FallbackReason.InsufficientCpuWarmup(singleInfSec, bestRtf)
                    engine.close()
                    return null
                }
            }
            activePreset = chosen
            spleeterFallbackReason = null
            spleeterEngine = engine
            engine
        } catch (e: Exception) {
            Log.e(TAG, "Error loading Spleeter ONNX", e)
            spleeterFallbackReason = FallbackReason.OnnxInitError(e.message)
            null
        }
    }

    private fun startPlaybackLoops(track: Track, startMs: Long, token: Long) {
        producerJob = scope.launch(Dispatchers.IO) {
            val dec = PcmDecoder(LocaleHelper.applyLanguage(context, currentPrefs.language))
            var resampler: StreamingStereoResampler? = null
            var lastDiagUpdateMs = 0L
            try {
                dec.open(track.uri, startMs)
                resampler = StreamingStereoResampler(dec.sampleRate, sampleRate)
                var currentDecRate = dec.sampleRate

                var leftBuf = FloatArray(0)
                var rightBuf = FloatArray(0)
                var silenceSamples = 0
                val silenceThreshold = 0.001f // ~ -60 dBFS
                val silenceHoldSamples = (sampleRate * 1.5f).toInt()
                var isSilent = false

                while (isActive && sessionToken == token) {
                    val seekTarget = pendingSeekMs
                    if (seekTarget != null) {
                        pendingSeekMs = null
                        stemRing.clear()
                        audioOutput.flush()
                        mixer.reset()
                        pitchShifter.reset()
                        fallbackSeparator.reset()
                        spleeterEngine?.reset()
                        resampler?.reset()
                        dec.seekTo(seekTarget)
                        producerEof = false
                        silenceSamples = 0
                        isSilent = false
                        continue
                    }

                    val targetBufferFrames = ((activePreset.bufferMs / 1000f) * sampleRate).toInt()
                        .coerceIn(sampleRate / 4, maxRingFrames - 4096)

                    if (stemRing.availableToRead() >= targetBufferFrames) {
                        delay(15L)
                        continue
                    }

                    val chunk = dec.readNextChunk(10_000L)
                    if (chunk == null) {
                        delay(4L)
                        continue
                    }
                    if (chunk.endOfStream && chunk.frames == 0) {
                        producerEof = true
                        delay(40L)
                        continue
                    }
                    if (chunk.frames == 0) continue

                    if (chunk.sampleRate != currentDecRate) {
                        currentDecRate = chunk.sampleRate
                        resampler = StreamingStereoResampler(currentDecRate, sampleRate)
                    }

                    val pcmStereo = if (chunk.sampleRate != sampleRate) {
                        resampler?.processInterleaved(chunk.interleavedStereo, chunk.frames)
                            ?: chunk.interleavedStereo
                    } else {
                        chunk.interleavedStereo
                    }
                    val frames = pcmStereo.size / 2
                    if (frames <= 0) continue

                    if (leftBuf.size < frames) {
                        leftBuf = FloatArray(frames)
                        rightBuf = FloatArray(frames)
                    }
                    var sumSq = 0.0
                    for (i in 0 until frames) {
                        val l = pcmStereo[i * 2]
                        val r = pcmStereo[i * 2 + 1]
                        leftBuf[i] = l
                        rightBuf[i] = r
                        sumSq += (l * l + r * r)
                    }
                    val rms = sqrt(sumSq / (frames * 2)).toFloat()
                    if (rms < silenceThreshold) {
                        silenceSamples += frames
                        isSilent = silenceSamples >= silenceHoldSamples
                    } else {
                        silenceSamples = 0
                        isSilent = false
                    }

                    val prefs = currentPrefs
                    val bypassAll = prefs.mode == SeparationMode.FULL_MIX && prefs.pitchSemitones == 0

                    val backend: AudioEngineBackend
                    val rtf: Float
                    if (bypassAll || isSilent) {
                        writeToRingBlocking(token, leftBuf, rightBuf, leftBuf, rightBuf, frames)
                        backend = AudioEngineBackend.BYPASS
                        rtf = 0f
                    } else {
                        val ai = ensureSpleeterLoadedIfWanted()
                        if (ai != null) {
                            val stems = ai.process(
                                left = leftBuf,
                                right = rightBuf,
                                count = frames,
                                inferenceHopFrames = activePreset.inferenceHopFrames,
                                lookaheadFrames = activePreset.lookaheadFrames
                            )
                            if (stems.instL.isNotEmpty()) {
                                writeToRingBlocking(token, stems.instL, stems.instR, stems.vocL, stems.vocR, stems.instL.size)
                            }
                            rtf = ai.lastRtf
                            if (rtf > 0.92f) {
                                consecutiveHighRtf++
                                if (consecutiveHighRtf >= 4) {
                                    degradePresetOrFallback(rtf)
                                }
                            } else {
                                consecutiveHighRtf = 0
                            }
                            backend = AudioEngineBackend.SPLEETER_ONNX
                        } else {
                            val stems = fallbackSeparator.process(leftBuf, rightBuf, frames)
                            if (stems.instL.isNotEmpty()) {
                                writeToRingBlocking(token, stems.instL, stems.instR, stems.vocL, stems.vocR, stems.instL.size)
                            }
                            backend = AudioEngineBackend.STEREO_FALLBACK
                            rtf = 0f
                        }
                    }

                    val now = System.currentTimeMillis()
                    if (now - lastDiagUpdateMs >= 250L && sessionToken == token) {
                        lastDiagUpdateMs = now
                        val fillMs = (stemRing.availableToRead() * 1000L / sampleRate).toInt()
                        val capMs = (targetBufferFrames * 1000L / sampleRate).toInt()
                        _state.update {
                            it.copy(
                                diagnostics = EngineDiagnostics(
                                    backend = backend,
                                    activePreset = activePreset,
                                    measuredRtf = rtf,
                                    bufferFillMs = fillMs,
                                    bufferCapacityMs = capMs,
                                    underrunCount = audioOutput.getUnderrunCount(),
                                    isSilent = isSilent,
                                    fallbackReason = if (backend == AudioEngineBackend.STEREO_FALLBACK) spleeterFallbackReason else null
                                )
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error decoding track: ${track.uri}", e)
                if (sessionToken == token) {
                    isPaused = true
                    val localizedContext = LocaleHelper.applyLanguage(context, currentPrefs.language)
                    val detail = e.message ?: localizedContext.getString(R.string.error_unsupported_format)
                    _state.update {
                        it.copy(
                            isPlaying = false,
                            isBuffering = false,
                            errorMessage = localizedContext.getString(R.string.error_playback_failed, detail)
                        )
                    }
                }
            } finally {
                dec.close()
            }
        }

        playbackJob = scope.launch(Dispatchers.Default) {
            val blockFrames = 1024
            val instL = FloatArray(blockFrames)
            val instR = FloatArray(blockFrames)
            val vocL = FloatArray(blockFrames)
            val vocR = FloatArray(blockFrames)
            val outInterleaved = FloatArray(blockFrames * 2)
            var lastPersistMs = System.currentTimeMillis()
            var lastUiPosUpdateMs = 0L
            var prebuffered = false

            while (isActive && sessionToken == token) {
                if (isPaused) {
                    delay(25L)
                    continue
                }
                if (pendingSeekMs != null) {
                    prebuffered = false
                    delay(10L)
                    continue
                }

                val minStartFrames = if (currentPrefs.mode == SeparationMode.FULL_MIX && currentPrefs.pitchSemitones == 0) {
                    blockFrames * 2
                } else {
                    ((activePreset.bufferMs * 0.35f) / 1000f * sampleRate).toInt().coerceAtLeast(blockFrames * 2)
                }

                if (!prebuffered) {
                    if (stemRing.availableToRead() < minStartFrames && !producerEof) {
                        if (!_state.value.isBuffering) {
                            _state.update { it.copy(isBuffering = true) }
                        }
                        delay(15L)
                        continue
                    }
                    prebuffered = true
                    _state.update { it.copy(isBuffering = false) }
                    audioOutput.ensureStarted()
                }

                val read = stemRing.readInto(instL, instR, vocL, vocR, blockFrames)
                if (read == 0) {
                    if (producerEof) {
                        if (stopAfterCurrentTrack) {
                            stopAfterCurrentTrack = false
                            _state.update { it.copy(sleepTimer = SleepTimerState.Off) }
                            pause()
                        } else {
                            skipNext(ignoreRepeatOne = false)
                        }
                        break
                    }
                    prebuffered = false
                    _state.update { it.copy(isBuffering = true) }
                    delay(15L)
                    continue
                }

                val prefs = currentPrefs
                if (prefs.mode == SeparationMode.FULL_MIX && prefs.pitchSemitones == 0) {
                    for (i in 0 until read) {
                        outInterleaved[i * 2] = instL[i]
                        outInterleaved[i * 2 + 1] = instR[i]
                    }
                } else {
                    mixer.mixToInterleaved(
                        instL = instL,
                        instR = instR,
                        vocL = vocL,
                        vocR = vocR,
                        frames = read,
                        mode = prefs.mode,
                        reductionPercent = prefs.reductionPercent,
                        outputInterleaved = outInterleaved
                    )
                    pitchShifter.processInPlace(outInterleaved, read, prefs.pitchSemitones)
                }

                audioOutput.write(outInterleaved, read * 2)
                consumedFrames += read
                val posMs = startOffsetMs + (consumedFrames * 1000L / sampleRate)

                val now = System.currentTimeMillis()
                if (now - lastUiPosUpdateMs >= 150L) {
                    lastUiPosUpdateMs = now
                    _state.update { it.copy(positionMs = posMs) }
                }
                if (now - lastPersistMs >= 2000L) {
                    lastPersistMs = now
                    persistPosition()
                }
            }
        }
    }

    private suspend fun writeToRingBlocking(
        token: Long,
        instL: FloatArray,
        instR: FloatArray,
        vocL: FloatArray,
        vocR: FloatArray,
        frames: Int
    ) {
        var offset = 0
        while (offset < frames && pendingSeekMs == null && sessionToken == token) {
            val avail = stemRing.availableToWrite()
            if (avail <= 0) {
                delay(10L)
                continue
            }
            val chunk = minOf(avail, frames - offset)
            if (offset == 0) {
                stemRing.write(instL, instR, vocL, vocR, chunk)
            } else {
                stemRing.write(
                    instL.copyOfRange(offset, offset + chunk),
                    instR.copyOfRange(offset, offset + chunk),
                    vocL.copyOfRange(offset, offset + chunk),
                    vocR.copyOfRange(offset, offset + chunk),
                    chunk
                )
            }
            offset += chunk
        }
    }

    private fun degradePresetOrFallback(rtf: Float) {
        consecutiveHighRtf = 0
        val order = LatencyPreset.ordered
        val idx = order.indexOf(activePreset)
        if (idx in 0 until order.lastIndex) {
            activePreset = order[idx + 1]
        } else {
            spleeterFallbackReason = FallbackReason.InsufficientCpuRuntime(rtf)
            spleeterEngine?.close()
            spleeterEngine = null
        }
    }

    companion object {
        private const val TAG = "PlaybackController"
    }
}
