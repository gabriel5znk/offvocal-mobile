package com.znk.offvocal.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.znk.offvocal.R
import com.znk.offvocal.domain.model.AudioEngineBackend
import com.znk.offvocal.domain.model.FallbackReason
import com.znk.offvocal.domain.model.LatencyPreset
import com.znk.offvocal.domain.model.SeparationMode
import com.znk.offvocal.domain.model.SleepTimerState
import com.znk.offvocal.domain.model.TrackSortOrder

@Composable
fun TrackSortOrder.localizedLabel(): String = when (this) {
    TrackSortOrder.TITLE_ASC -> stringResource(R.string.sort_title_asc)
    TrackSortOrder.TITLE_DESC -> stringResource(R.string.sort_title_desc)
    TrackSortOrder.ARTIST_ASC -> stringResource(R.string.sort_artist_asc)
    TrackSortOrder.ALBUM_ASC -> stringResource(R.string.sort_album_asc)
    TrackSortOrder.DATE_ADDED_DESC -> stringResource(R.string.sort_date_added_desc)
    TrackSortOrder.DURATION_DESC -> stringResource(R.string.sort_duration_desc)
}

@Composable
fun SeparationMode.localizedLabel(): String = when (this) {
    SeparationMode.FULL_MIX -> stringResource(R.string.mode_original)
    SeparationMode.INSTRUMENTAL -> stringResource(R.string.mode_instrumental)
    SeparationMode.VOCAL_FOCUS -> stringResource(R.string.mode_vocals_only)
}

@Composable
fun LatencyPreset.localizedLabel(): String = when (this) {
    LatencyPreset.SHORT_DELAY -> stringResource(R.string.preset_short_delay)
    LatencyPreset.BALANCED -> stringResource(R.string.preset_balanced)
    LatencyPreset.LIGHT_CPU -> stringResource(R.string.preset_light_cpu)
    LatencyPreset.LONG_BUFFER -> stringResource(R.string.preset_long_buffer)
}

@Composable
fun LatencyPreset.localizedDescription(): String = when (this) {
    LatencyPreset.SHORT_DELAY -> stringResource(R.string.preset_short_delay_desc)
    LatencyPreset.BALANCED -> stringResource(R.string.preset_balanced_desc)
    LatencyPreset.LIGHT_CPU -> stringResource(R.string.preset_light_cpu_desc)
    LatencyPreset.LONG_BUFFER -> stringResource(R.string.preset_long_buffer_desc)
}

@Composable
fun AudioEngineBackend.localizedLabel(): String = when (this) {
    AudioEngineBackend.BYPASS -> stringResource(R.string.backend_bypass)
    AudioEngineBackend.SPLEETER_ONNX -> stringResource(R.string.backend_spleeter)
    AudioEngineBackend.STEREO_FALLBACK -> stringResource(R.string.backend_stereo_fallback)
}

@Composable
fun AudioEngineBackend.localizedPlainLabel(): String = when (this) {
    AudioEngineBackend.BYPASS -> stringResource(R.string.processing_original)
    AudioEngineBackend.SPLEETER_ONNX -> stringResource(R.string.processing_ai)
    AudioEngineBackend.STEREO_FALLBACK -> stringResource(R.string.processing_fast_stereo)
}

@Composable
fun FallbackReason.localizedText(): String = when (this) {
    FallbackReason.ModelNotDownloaded -> stringResource(R.string.fallback_model_not_downloaded)
    is FallbackReason.InsufficientCpuWarmup -> stringResource(R.string.fallback_cpu_warmup, inferenceSec, rtf)
    is FallbackReason.InsufficientCpuRuntime -> stringResource(R.string.fallback_cpu_runtime, rtf)
    is FallbackReason.OnnxInitError -> detail?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.fallback_onnx_init)
}

@Composable
fun SleepTimerState.localizedBadge(): String? = when (this) {
    SleepTimerState.Off -> null
    SleepTimerState.EndOfTrack -> stringResource(R.string.player_sleep_badge_end)
    is SleepTimerState.RemainingMinutes -> stringResource(R.string.player_sleep_badge_min, minutes)
    is SleepTimerState.RemainingTracks -> pluralStringResource(R.plurals.sleep_tracks_badge, count, count)
}
