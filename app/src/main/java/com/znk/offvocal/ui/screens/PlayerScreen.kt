package com.znk.offvocal.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.znk.offvocal.R
import com.znk.offvocal.domain.model.KaraokePreferences
import com.znk.offvocal.domain.model.LatencyPreset
import com.znk.offvocal.domain.model.ModelStatus
import com.znk.offvocal.domain.model.PlaybackState
import com.znk.offvocal.domain.model.PlaylistSummary
import com.znk.offvocal.domain.model.QueueSummary
import com.znk.offvocal.domain.model.RepeatMode
import com.znk.offvocal.domain.model.SeparationMode
import com.znk.offvocal.domain.model.Track
import com.znk.offvocal.ui.components.SimpleChoiceDialog
import com.znk.offvocal.ui.components.TrackInfoDialog
import com.znk.offvocal.ui.components.formatDuration
import com.znk.offvocal.ui.localizedBadge
import com.znk.offvocal.ui.localizedLabel
import com.znk.offvocal.ui.localizedText
import kotlin.math.roundToInt

@Composable
fun PlayerScreen(
    playbackState: PlaybackState,
    preferences: KaraokePreferences,
    modelStatus: ModelStatus,
    queues: List<QueueSummary>,
    playlists: List<PlaylistSummary>,
    onClose: () -> Unit,
    onOpenQueue: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onAddCurrentToQueue: (Long, Track) -> Unit,
    onAddCurrentToPlaylist: (Long, Track) -> Unit,
    onSetSleepMinutes: (Int) -> Unit,
    onSetSleepEndOfTrack: () -> Unit,
    onCancelSleepTimer: () -> Unit,
    onModeChange: (SeparationMode) -> Unit,
    onReductionChange: (Int) -> Unit,
    onPitchChange: (Int) -> Unit,
    onPresetChange: (LatencyPreset) -> Unit,
    onDownloadModel: () -> Unit
) {
    val track = playbackState.currentTrack
    var draggingSeek by remember { mutableStateOf(false) }
    var dragPosition by remember { mutableFloatStateOf(0f) }
    var showDiagnostics by remember { mutableStateOf(false) }
    var showTrackInfo by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showQueuePicker by remember { mutableStateOf(false) }
    var showPlaylistPicker by remember { mutableStateOf(false) }

    val duration = playbackState.durationMs.coerceAtLeast(1L)
    val sliderValue = if (draggingSeek) {
        dragPosition
    } else {
        (playbackState.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 28.dp)
        ) {
            // Clean minimal top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.player_close),
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Text(
                    text = stringResource(R.string.player_now_playing),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                val sleepBadge = playbackState.sleepTimer.localizedBadge()
                sleepBadge?.let { sleep ->
                    TextButton(onClick = { showSleepTimerDialog = true }) {
                        Text(
                            text = sleep,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                if (playbackState.isBuffering && playbackState.isPlaying) {
                    Text(
                        text = stringResource(R.string.player_buffering),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 14.dp)
                    )
                }
            }

            playbackState.errorMessage?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.small)
                        .padding(12.dp)
                )
            }

            // Large crisp album artwork inspired by Musicolet Now Playing
            if (track != null) {
                val context = LocalContext.current
                val coverRequest = remember(track.albumArtUri) {
                    ImageRequest.Builder(context)
                        .data(track.albumArtUri)
                        .size(720)
                        .crossfade(false)
                        .build()
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 36.dp, vertical = 8.dp)
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(64.dp)
                    )
                    AsyncImage(
                        model = coverRequest,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Track metadata (clean left-aligned hierarchy)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                ) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "${track.artist}  ·  ${track.album}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Text(
                    text = stringResource(R.string.player_empty_hint),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(20.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Utility action row above seek bar (Musicolet layout: Info, PlaylistAdd, More | Repeat, Shuffle)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { showTrackInfo = true },
                    enabled = track != null
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = stringResource(R.string.track_info_title),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { showPlaylistPicker = true },
                    enabled = track != null
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        contentDescription = stringResource(R.string.library_add_to_playlist_title),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { showMoreMenu = true },
                    enabled = track != null
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreHoriz,
                        contentDescription = stringResource(R.string.player_more_options),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onCycleRepeat) {
                    val icon = if (playbackState.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat
                    val tint = if (playbackState.repeatMode != RepeatMode.OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    Icon(imageVector = icon, contentDescription = stringResource(R.string.action_repeat), tint = tint)
                }
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = stringResource(R.string.action_shuffle),
                        tint = if (playbackState.shuffleEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Seek bar with side timestamps
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatDuration(if (draggingSeek) (dragPosition * duration).toLong() else playbackState.positionMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = sliderValue,
                    onValueChange = {
                        draggingSeek = true
                        dragPosition = it
                    },
                    onValueChangeFinished = {
                        draggingSeek = false
                        onSeekTo((dragPosition * duration).toLong())
                    },
                    enabled = track != null,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                )
                Text(
                    text = formatDuration(playbackState.durationMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Transport controls with Musicolet-style -10s and +10s buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onSkipPrevious, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = stringResource(R.string.action_previous),
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(30.dp)
                    )
                }
                IconButton(
                    onClick = { onSeekTo((playbackState.positionMs - 10_000L).coerceAtLeast(0L)) },
                    enabled = track != null,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FastRewind,
                        contentDescription = stringResource(R.string.player_rewind_10s),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(26.dp)
                    )
                }
                FilledIconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier.size(62.dp),
                    shape = MaterialTheme.shapes.large,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(if (playbackState.isPlaying) R.string.action_pause else R.string.action_play),
                        modifier = Modifier.size(34.dp)
                    )
                }
                IconButton(
                    onClick = { onSeekTo((playbackState.positionMs + 10_000L).coerceAtMost(duration)) },
                    enabled = track != null,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FastForward,
                        contentDescription = stringResource(R.string.player_forward_10s),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(26.dp)
                    )
                }
                IconButton(onClick = onSkipNext, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = stringResource(R.string.action_next),
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(14.dp))

            // Karaoke controls section
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Text(
                    text = stringResource(R.string.player_vocal_separation),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SeparationMode.entries.forEach { mode ->
                        val selected = preferences.mode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                    shape = MaterialTheme.shapes.small
                                )
                                .clickable { onModeChange(mode) }
                                .padding(vertical = 11.dp, horizontal = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.localizedLabel(),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (preferences.mode != SeparationMode.FULL_MIX) {
                    Spacer(modifier = Modifier.height(14.dp))
                    val label = if (preferences.mode == SeparationMode.INSTRUMENTAL) {
                        stringResource(R.string.player_vocal_attenuation)
                    } else {
                        stringResource(R.string.player_instrumental_attenuation)
                    }
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = "${preferences.reductionPercent}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = preferences.reductionPercent.toFloat(),
                        onValueChange = { raw ->
                            val snapped = ((raw / 5f).roundToInt() * 5).coerceIn(0, 100)
                            if (snapped != preferences.reductionPercent) {
                                onReductionChange(snapped)
                            }
                        },
                        valueRange = 0f..100f
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.player_pitch_label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    if (preferences.pitchSemitones != 0) {
                        TextButton(onClick = { onPitchChange(0) }) {
                            Text("0 st")
                        }
                    }
                    IconButton(
                        onClick = { onPitchChange((preferences.pitchSemitones - 1).coerceAtLeast(-12)) },
                        enabled = preferences.pitchSemitones > -12
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = stringResource(R.string.player_pitch_down), tint = MaterialTheme.colorScheme.onSurface)
                    }
                    Text(
                        text = if (preferences.pitchSemitones > 0) "+${preferences.pitchSemitones} st" else "${preferences.pitchSemitones} st",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    IconButton(
                        onClick = { onPitchChange((preferences.pitchSemitones + 1).coerceAtMost(12)) },
                        enabled = preferences.pitchSemitones < 12
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.player_pitch_up), tint = MaterialTheme.colorScheme.onSurface)
                    }
                }
                Slider(
                    value = preferences.pitchSemitones.toFloat(),
                    onValueChange = { raw ->
                        val st = raw.roundToInt().coerceIn(-12, 12)
                        if (st != preferences.pitchSemitones) {
                            onPitchChange(st)
                        }
                    },
                    valueRange = -12f..12f
                )

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.player_ram_buffer),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LatencyPreset.ordered.forEach { preset ->
                        val selected = preferences.latencyPreset == preset
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                    shape = MaterialTheme.shapes.small
                                )
                                .clickable { onPresetChange(preset) }
                                .padding(vertical = 9.dp, horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${preset.bufferMs / 1000f} s",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                if (modelStatus is ModelStatus.NotDownloaded && preferences.mode != SeparationMode.FULL_MIX) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.small)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.player_fallback_banner),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(onClick = onDownloadModel) {
                            Text(stringResource(R.string.action_download))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showDiagnostics = !showDiagnostics }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.player_diagnostics_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = if (showDiagnostics) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (showDiagnostics) {
                    val diag = playbackState.diagnostics
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.small)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        DiagnosticRow(stringResource(R.string.player_diag_engine), diag.backend.localizedLabel())
                        DiagnosticRow(stringResource(R.string.player_diag_preset), diag.activePreset.localizedLabel())
                        DiagnosticRow(stringResource(R.string.player_diag_buffer), "${diag.bufferFillMs} / ${diag.bufferCapacityMs} ms")
                        DiagnosticRow(stringResource(R.string.player_diag_rtf), if (diag.measuredRtf > 0f) "%.2f".format(diag.measuredRtf) else "-")
                        DiagnosticRow(stringResource(R.string.player_diag_underruns), diag.underrunCount.toString())
                        diag.fallbackReason?.let { reason ->
                            DiagnosticRow(stringResource(R.string.player_diag_fallback_reason), reason.localizedText())
                        }
                    }
                }
            }
        }
    }

    if (showTrackInfo && track != null) {
        val diag = playbackState.diagnostics
        val backendLabel = diag.backend.localizedLabel()
        val engineSummary = buildString {
            append(backendLabel)
            if (diag.measuredRtf > 0f) append(" · RTF ${"%.2f".format(diag.measuredRtf)}")
        }
        TrackInfoDialog(
            track = track,
            engineSummary = engineSummary,
            onDismiss = { showTrackInfo = false }
        )
    }

    if (showMoreMenu && track != null) {
        AlertDialog(
            onDismissRequest = { showMoreMenu = false },
            title = {
                Text(
                    text = track.title,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    PlayerMenuRow(Icons.Rounded.Info, stringResource(R.string.track_info_title)) {
                        showMoreMenu = false
                        showTrackInfo = true
                    }
                    PlayerMenuRow(Icons.AutoMirrored.Rounded.QueueMusic, stringResource(R.string.player_go_to_queue)) {
                        showMoreMenu = false
                        onOpenQueue()
                    }
                    PlayerMenuRow(Icons.AutoMirrored.Rounded.QueueMusic, stringResource(R.string.library_add_to_queue_ellipsis)) {
                        showMoreMenu = false
                        showQueuePicker = true
                    }
                    PlayerMenuRow(Icons.AutoMirrored.Rounded.PlaylistAdd, stringResource(R.string.library_add_to_playlist_ellipsis)) {
                        showMoreMenu = false
                        showPlaylistPicker = true
                    }
                    PlayerMenuRow(Icons.Rounded.Timer, stringResource(R.string.player_sleep_timer_ellipsis)) {
                        showMoreMenu = false
                        showSleepTimerDialog = true
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMoreMenu = false }) { Text(stringResource(R.string.action_close)) }
            }
        )
    }

    if (showSleepTimerDialog) {
        val activeSleepBadge = playbackState.sleepTimer.localizedBadge()
        AlertDialog(
            onDismissRequest = { showSleepTimerDialog = false },
            title = { Text(stringResource(R.string.player_sleep_timer_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (activeSleepBadge != null) {
                        PlayerMenuRow(Icons.Rounded.Timer, stringResource(R.string.player_sleep_turn_off, activeSleepBadge)) {
                            showSleepTimerDialog = false
                            onCancelSleepTimer()
                        }
                    }
                    PlayerMenuRow(Icons.Rounded.Timer, stringResource(R.string.player_sleep_end_of_track)) {
                        showSleepTimerDialog = false
                        onSetSleepEndOfTrack()
                    }
                    listOf(15, 30, 45, 60).forEach { mins ->
                        PlayerMenuRow(Icons.Rounded.Timer, pluralStringResource(R.plurals.sleep_in_minutes, mins, mins)) {
                            showSleepTimerDialog = false
                            onSetSleepMinutes(mins)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSleepTimerDialog = false }) { Text(stringResource(R.string.action_close)) }
            }
        )
    }

    if (showQueuePicker && track != null) {
        SimpleChoiceDialog(
            title = stringResource(R.string.library_add_to_queue_title),
            options = queues.map { it.id to "${it.name} (${it.trackCount})" },
            emptyMessage = stringResource(R.string.library_no_queues_available),
            onDismiss = { showQueuePicker = false },
            onSelect = { qId ->
                showQueuePicker = false
                onAddCurrentToQueue(qId, track)
            }
        )
    }

    if (showPlaylistPicker && track != null) {
        SimpleChoiceDialog(
            title = stringResource(R.string.library_add_to_playlist_title),
            options = playlists.map { it.id to "${it.name} (${it.trackCount})" },
            emptyMessage = stringResource(R.string.library_create_playlist_first),
            onDismiss = { showPlaylistPicker = false },
            onSelect = { pId ->
                showPlaylistPicker = false
                onAddCurrentToPlaylist(pId, track)
            }
        )
    }
}

@Composable
private fun PlayerMenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(120.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
