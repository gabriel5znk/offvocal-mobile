package com.znk.offvocal.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.znk.offvocal.R
import com.znk.offvocal.data.library.LyricsLoader
import com.znk.offvocal.data.library.LyricsParser
import com.znk.offvocal.data.library.saveTrackArtworkToGallery
import com.znk.offvocal.domain.model.AudioEngineBackend
import com.znk.offvocal.domain.model.KaraokePreferences
import com.znk.offvocal.domain.model.ModelStatus
import com.znk.offvocal.domain.model.PlaybackState
import com.znk.offvocal.domain.model.PlaylistSummary
import com.znk.offvocal.domain.model.QueueSummary
import com.znk.offvocal.domain.model.RepeatMode
import com.znk.offvocal.domain.model.SeparationMode
import com.znk.offvocal.domain.model.Track
import com.znk.offvocal.domain.model.TrackLyrics
import com.znk.offvocal.ui.components.PlaylistMembershipDialog
import com.znk.offvocal.ui.components.QueuePickerDialog
import com.znk.offvocal.ui.components.TrackInfoDialog
import com.znk.offvocal.ui.components.formatDuration
import com.znk.offvocal.ui.components.shareTracks
import com.znk.offvocal.ui.localizedBadge
import com.znk.offvocal.ui.localizedLabel
import com.znk.offvocal.ui.localizedPlainLabel
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun PlayerScreen(
    playbackState: PlaybackState,
    preferences: KaraokePreferences,
    modelStatus: ModelStatus,
    activeQueue: QueueSummary?,
    queues: List<QueueSummary>,
    playlists: List<PlaylistSummary>,
    playlistMemberships: Map<Long, Set<Long>>,
    favoriteIds: Set<Long>,
    onClose: () -> Unit,
    onOpenQueue: () -> Unit,
    onGoToAlbum: (Track) -> Unit,
    onGoToArtist: (Track) -> Unit,
    onGoToFolder: (Track) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onToggleAbLoop: () -> Unit,
    onClearAbLoop: () -> Unit,
    onAddCurrentToQueue: (Long, List<Track>) -> Unit,
    onCreateQueueAndAdd: (String, List<Track>) -> Unit,
    onAddToPlaylists: (Set<Long>, List<Track>) -> Unit,
    onRemoveFromPlaylists: (Set<Long>, List<Track>) -> Unit,
    onCreatePlaylistAndAdd: (String, List<Track>) -> Unit,
    onSetSleepMinutes: (Int) -> Unit,
    onSetSleepAfterTracks: (Int) -> Unit,
    onCancelSleepTimer: () -> Unit,
    onModeChange: (SeparationMode) -> Unit,
    onReductionChange: (Int) -> Unit,
    onPitchChange: (Int) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onDownloadModel: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shareTitle = stringResource(R.string.action_share_audio)
    val track = playbackState.currentTrack
    val isFavorite = track != null && track.id in favoriteIds

    var draggingSeek by remember { mutableStateOf(false) }
    var dragPosition by remember { mutableFloatStateOf(0f) }
    var showLyrics by remember { mutableStateOf(false) }
    var showFullscreenCover by remember { mutableStateOf(false) }
    var showAudioAdjustments by remember { mutableStateOf(false) }
    var loadedLyrics by remember { mutableStateOf<TrackLyrics?>(null) }
    var lyricsLoading by remember { mutableStateOf(false) }
    var showTrackInfo by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showQueuePicker by remember { mutableStateOf(false) }
    var showPlaylistPicker by remember { mutableStateOf(false) }

    val hasPitchOrSpeedModified = preferences.pitchSemitones != 0 || abs(preferences.playbackSpeed - 1.0f) > 0.01f

    LaunchedEffect(track?.id, showLyrics) {
        if (track == null) {
            loadedLyrics = null
            return@LaunchedEffect
        }
        if (showLyrics) {
            lyricsLoading = true
            loadedLyrics = LyricsLoader.loadForTrack(context, track)
            lyricsLoading = false
        }
    }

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
                .padding(bottom = 24.dp)
        ) {
            // Top bar with active queue context
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.player_close),
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenQueue() }
                        .padding(vertical = 4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.player_now_playing),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1
                    )
                    if (activeQueue != null) {
                        Text(
                            text = activeQueue.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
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
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.small)
                        .padding(12.dp)
                )
            }

            // Large, prominent album artwork (tap to view fullscreen & download) or Lyrics panel
            if (track != null) {
                if (showLyrics) {
                    LyricsPanel(
                        lyrics = loadedLyrics,
                        isLoading = lyricsLoading,
                        positionMs = playbackState.positionMs,
                        onSeekTo = onSeekTo,
                        onClose = { showLyrics = false },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .aspectRatio(1f)
                    )
                } else {
                    val coverRequest = remember(track.artRequest) {
                        ImageRequest.Builder(context)
                            .data(track.artRequest)
                            .size(960)
                            .crossfade(false)
                            .build()
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .clickable { showFullscreenCover = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(72.dp)
                        )
                        AsyncImage(
                            model = coverRequest,
                            contentDescription = stringResource(R.string.player_view_cover_fullscreen),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Track metadata + Favorite button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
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
                    IconButton(onClick = { onToggleFavorite(track.id) }) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = stringResource(
                                if (isFavorite) R.string.action_remove_favorite else R.string.action_add_favorite
                            ),
                            tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Text(
                    text = stringResource(R.string.player_empty_hint),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(20.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Utility action row: Info, Lyrics, Playlist, A-B Loop, More | Repeat, Shuffle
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
                    onClick = { showLyrics = !showLyrics },
                    enabled = track != null
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lyrics,
                        contentDescription = stringResource(R.string.player_lyrics),
                        tint = if (showLyrics) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { showPlaylistPicker = true },
                    enabled = track != null
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        contentDescription = stringResource(R.string.library_manage_playlists_ellipsis),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val abActive = playbackState.abLoopStartMs != null
                val abLabel = when {
                    playbackState.abLoopStartMs != null && playbackState.abLoopEndMs != null -> "A–B"
                    playbackState.abLoopStartMs != null -> "A…"
                    else -> "A–B"
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(enabled = track != null, onClick = onToggleAbLoop)
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = abLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (abActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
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

            // Compact A-B loop indicator strip when active
            if (playbackState.abLoopStartMs != null) {
                val startStr = formatDuration(playbackState.abLoopStartMs)
                val endMs = playbackState.abLoopEndMs
                val abStatusText = if (endMs != null) {
                    stringResource(R.string.player_ab_active, startStr, formatDuration(endMs))
                } else {
                    stringResource(R.string.player_ab_mark_b, startStr)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = abStatusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onClearAbLoop) {
                        Text(stringResource(R.string.action_clear))
                    }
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

            Spacer(modifier = Modifier.height(4.dp))

            // Transport controls with -10s / +10s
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

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(12.dp))

            // Compact, clean Vocal Separation + collapsible Pitch & Speed section
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.player_vocal_separation),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (preferences.mode != SeparationMode.FULL_MIX) {
                            val plainStatus = when (playbackState.diagnostics.backend) {
                                AudioEngineBackend.SPLEETER_ONNX -> stringResource(R.string.processing_ai)
                                AudioEngineBackend.STEREO_FALLBACK -> stringResource(R.string.processing_fast_stereo)
                                AudioEngineBackend.BYPASS -> ""
                            }
                            if (plainStatus.isNotEmpty()) {
                                Text(
                                    text = plainStatus,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Clean toggle button for Pitch & Speed (shows active values if modified)
                    val tuneLabel = if (hasPitchOrSpeedModified) {
                        val parts = buildList {
                            if (preferences.pitchSemitones != 0) {
                                add(if (preferences.pitchSemitones > 0) "+${preferences.pitchSemitones} st" else "${preferences.pitchSemitones} st")
                            }
                            if (abs(preferences.playbackSpeed - 1.0f) > 0.01f) {
                                add("%.2fx".format(preferences.playbackSpeed))
                            }
                        }
                        parts.joinToString(" · ")
                    } else {
                        stringResource(R.string.player_pitch_speed_button)
                    }
                    val tuneHighlighted = showAudioAdjustments || hasPitchOrSpeedModified
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .border(
                                BorderStroke(
                                    1.dp,
                                    if (tuneHighlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                RoundedCornerShape(6.dp)
                            )
                            .background(
                                if (tuneHighlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                                else MaterialTheme.colorScheme.surfaceContainerLow
                            )
                            .clickable { showAudioAdjustments = !showAudioAdjustments }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = if (tuneHighlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = tuneLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (tuneHighlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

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

                if (modelStatus is ModelStatus.NotDownloaded && preferences.mode != SeparationMode.FULL_MIX) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.small)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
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

                // Expandable Pitch & Speed controls (hidden by default for a clean daily player)
                AnimatedVisibility(visible = showAudioAdjustments) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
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

                        Spacer(modifier = Modifier.height(6.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.player_speed_label),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            if (abs(preferences.playbackSpeed - 1.0f) > 0.01f) {
                                TextButton(onClick = { onSpeedChange(1.0f) }) {
                                    Text("1.0x")
                                }
                            }
                            IconButton(
                                onClick = { onSpeedChange((preferences.playbackSpeed - 0.05f).coerceAtLeast(0.5f)) },
                                enabled = preferences.playbackSpeed > 0.51f
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = stringResource(R.string.player_speed_down), tint = MaterialTheme.colorScheme.onSurface)
                            }
                            Text(
                                text = "%.2fx".format(preferences.playbackSpeed),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            IconButton(
                                onClick = { onSpeedChange((preferences.playbackSpeed + 0.05f).coerceAtMost(2.0f)) },
                                enabled = preferences.playbackSpeed < 1.99f
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.player_speed_up), tint = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                        Slider(
                            value = preferences.playbackSpeed,
                            onValueChange = { raw ->
                                val snapped = ((raw * 20f).roundToInt() / 20f).coerceIn(0.5f, 2.0f)
                                if (abs(snapped - preferences.playbackSpeed) > 0.001f) {
                                    onSpeedChange(snapped)
                                }
                            },
                            valueRange = 0.5f..2.0f
                        )
                    }
                }
            }
        }
    }

    // Fullscreen Cover Viewer with Download to Gallery
    if (showFullscreenCover && track != null) {
        val savedMsg = stringResource(R.string.player_cover_saved)
        val failedMsg = stringResource(R.string.player_cover_save_failed)
        FullscreenCoverDialog(
            track = track,
            onDownload = {
                scope.launch {
                    val ok = saveTrackArtworkToGallery(context, track)
                    Toast.makeText(context, if (ok) savedMsg else failedMsg, Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { showFullscreenCover = false }
        )
    }

    if (showTrackInfo && track != null) {
        val plNames = remember(playlists, playlistMemberships, track.id) {
            playlists.filter { playlistMemberships[it.id]?.contains(track.id) == true }.map { it.name }
        }
        TrackInfoDialog(
            track = track,
            playlistNames = plNames,
            processingSummary = playbackState.diagnostics.backend.localizedPlainLabel(),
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
                    PlayerMenuRow(Icons.AutoMirrored.Rounded.QueueMusic, stringResource(R.string.player_go_to_queue)) {
                        showMoreMenu = false
                        onOpenQueue()
                    }
                    PlayerMenuRow(Icons.Rounded.Timer, stringResource(R.string.player_sleep_timer_ellipsis)) {
                        showMoreMenu = false
                        showSleepTimerDialog = true
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    PlayerMenuRow(Icons.Rounded.Album, stringResource(R.string.action_go_to_album)) {
                        showMoreMenu = false
                        onGoToAlbum(track)
                    }
                    PlayerMenuRow(Icons.Rounded.Person, stringResource(R.string.action_go_to_artist)) {
                        showMoreMenu = false
                        onGoToArtist(track)
                    }
                    PlayerMenuRow(Icons.Outlined.Folder, stringResource(R.string.action_go_to_folder)) {
                        showMoreMenu = false
                        onGoToFolder(track)
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    PlayerMenuRow(Icons.AutoMirrored.Rounded.QueueMusic, stringResource(R.string.library_add_to_queue_ellipsis)) {
                        showMoreMenu = false
                        showQueuePicker = true
                    }
                    PlayerMenuRow(Icons.AutoMirrored.Rounded.PlaylistAdd, stringResource(R.string.library_manage_playlists_ellipsis)) {
                        showMoreMenu = false
                        showPlaylistPicker = true
                    }
                    PlayerMenuRow(Icons.Rounded.Info, stringResource(R.string.track_info_title)) {
                        showMoreMenu = false
                        showTrackInfo = true
                    }
                    PlayerMenuRow(Icons.Rounded.Share, shareTitle) {
                        showMoreMenu = false
                        shareTracks(context, listOf(track), shareTitle)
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
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    PlayerMenuRow(Icons.Rounded.Timer, stringResource(R.string.player_sleep_end_of_track)) {
                        showSleepTimerDialog = false
                        onSetSleepAfterTracks(1)
                    }
                    listOf(3, 5, 10).forEach { count ->
                        PlayerMenuRow(
                            Icons.Rounded.Timer,
                            pluralStringResource(R.plurals.sleep_after_tracks, count, count)
                        ) {
                            showSleepTimerDialog = false
                            onSetSleepAfterTracks(count)
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    listOf(5, 15, 30, 45, 60).forEach { mins ->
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
        QueuePickerDialog(
            queues = queues,
            onSelectQueue = { qId -> onAddCurrentToQueue(qId, listOf(track)) },
            onCreateQueueAndAdd = { name -> onCreateQueueAndAdd(name, listOf(track)) },
            onDismiss = { showQueuePicker = false }
        )
    }

    if (showPlaylistPicker && track != null) {
        PlaylistMembershipDialog(
            tracks = listOf(track),
            playlists = playlists,
            playlistMemberships = playlistMemberships,
            onAddToPlaylists = onAddToPlaylists,
            onRemoveFromPlaylists = onRemoveFromPlaylists,
            onCreatePlaylistAndAdd = onCreatePlaylistAndAdd,
            onDismiss = { showPlaylistPicker = false }
        )
    }
}

@Composable
private fun FullscreenCoverDialog(
    track: Track,
    onDownload: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val fullRequest = remember(track.artRequest) {
        ImageRequest.Builder(context)
            .data(track.artRequest)
            .size(1600)
            .crossfade(false)
            .build()
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.25f),
                    modifier = Modifier.size(96.dp)
                )
                AsyncImage(
                    model = fullRequest,
                    contentDescription = track.album,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = Color.White
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.album,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDownload) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = stringResource(R.string.player_download_cover),
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun LyricsPanel(
    lyrics: TrackLyrics?,
    isLoading: Boolean,
    positionMs: Long,
    onSeekTo: (Long) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(10.dp)
    val listState = rememberLazyListState()
    val activeIdx = remember(lyrics, positionMs) {
        if (lyrics != null && lyrics.isSynced) {
            LyricsParser.activeLineIndex(lyrics.lines, positionMs)
        } else {
            -1
        }
    }

    LaunchedEffect(activeIdx) {
        if (activeIdx >= 0) {
            val target = (activeIdx - 2).coerceAtLeast(0)
            listState.animateScrollToItem(target)
        }
    }

    Column(
        modifier = modifier
            .clip(shape)
            .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.player_lyrics),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onClose) {
                Text(stringResource(R.string.player_show_artwork))
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(8.dp))

        when {
            isLoading -> {
                Text(
                    text = stringResource(R.string.player_lyrics_loading),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            lyrics == null || lyrics.lines.isEmpty() -> {
                Text(
                    text = stringResource(R.string.player_lyrics_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            else -> {
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(lyrics.lines) { idx, line ->
                        val isActive = idx == activeIdx
                        Text(
                            text = line.text,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = when {
                                !lyrics.isSynced -> MaterialTheme.colorScheme.onSurface
                                isActive -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (line.timeMs != null) {
                                        Modifier.clickable { onSeekTo(line.timeMs) }
                                    } else {
                                        Modifier
                                    }
                                )
                                .padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }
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
            .padding(vertical = 10.dp, horizontal = 4.dp),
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
