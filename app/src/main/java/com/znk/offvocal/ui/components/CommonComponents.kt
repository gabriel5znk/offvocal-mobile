package com.znk.offvocal.ui.components

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.PlaylistRemove
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.znk.offvocal.R
import com.znk.offvocal.data.library.FolderPathMatcher
import com.znk.offvocal.domain.model.PlaybackState
import com.znk.offvocal.domain.model.PlaylistSummary
import com.znk.offvocal.domain.model.QueueSummary
import com.znk.offvocal.domain.model.Track
import com.znk.offvocal.domain.model.TrackArtRequest
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

fun formatDuration(durationMs: Long): String {
    val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%d:%02d".format(min, sec)
}

fun formatTotalDuration(durationMs: Long): String {
    val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
    val hours = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hours > 0L) "%d:%02d:%02d".format(hours, mins, secs) else "%d:%02d".format(mins, secs)
}

private fun Context.findActivity(): Activity? {
    var cur: Context? = this
    while (cur is ContextWrapper) {
        if (cur is Activity) return cur
        cur = cur.baseContext
    }
    return null
}

fun shareTracks(context: Context, tracks: List<Track>, chooserTitle: String) {
    if (tracks.isEmpty()) return
    val uris = ArrayList(tracks.map { Uri.parse(it.uri) })
    val clipData = ClipData.newRawUri(chooserTitle, uris.first()).apply {
        for (i in 1 until uris.size) {
            addItem(ClipData.Item(uris[i]))
        }
    }
    val intent = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).apply {
            type = "audio/*"
            putExtra(Intent.EXTRA_STREAM, uris.first())
            this.clipData = clipData
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "audio/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            this.clipData = clipData
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
    val chooser = Intent.createChooser(intent, chooserTitle).apply {
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val activity = context.findActivity()
    if (activity != null) {
        runCatching { activity.startActivity(chooser) }
    } else {
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(chooser) }
    }
}

@Composable
fun AlbumArtThumb(
    artRequest: TrackArtRequest,
    modifier: Modifier = Modifier,
    sizeDp: Int = 44
) {
    val context = LocalContext.current
    val sizePx = with(LocalDensity.current) { (sizeDp.dp.toPx()).roundToInt().coerceAtLeast(64) }
    val request = remember(artRequest, sizePx) {
        ImageRequest.Builder(context)
            .data(artRequest)
            .size(sizePx)
            .crossfade(false)
            .build()
    }
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size((sizeDp * 0.45f).dp)
        )
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize()
        )
    }
}

/**
 * Lightweight track row supporting normal click, optional long-press multi-select, and favorite indicator.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackRow(
    track: Track,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
    isFavorite: Boolean = false,
    selectionMode: Boolean = false,
    isSelected: Boolean = false,
    onLongClick: (() -> Unit)? = null
) {
    val rowBg = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
    } else {
        MaterialTheme.colorScheme.background
    }
    Column(modifier = modifier.fillMaxWidth().background(rowBg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                )
                .padding(start = 16.dp, end = 24.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectionMode) {
                Icon(
                    imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
            }
            AlbumArtThumb(artRequest = track.artRequest, sizeDp = 44)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (isFavorite) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formatDuration(track.durationMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            if (!selectionMode) {
                IconButton(onClick = onMoreClick) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.action_track_options),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(start = 72.dp, end = 20.dp),
            color = MaterialTheme.colorScheme.outlineVariant
        )
    }
}

/**
 * Top bar shown during multi-select mode in Library.
 */
@Composable
fun MultiSelectTopBar(
    selectedCount: Int,
    allSelected: Boolean,
    onClose: () -> Unit,
    onToggleSelectAll: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onClose) {
            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close))
        }
        Text(
            text = pluralStringResource(R.plurals.selected_song_count, selectedCount, selectedCount),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onToggleSelectAll) {
            Icon(
                imageVector = Icons.Rounded.SelectAll,
                contentDescription = stringResource(R.string.action_select_all),
                tint = if (allSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/**
 * Bottom action strip shown during multi-select mode for batch queue/playlist/share operations.
 */
@Composable
fun MultiSelectBottomActions(
    enabled: Boolean,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onManagePlaylists: () -> Unit,
    onShare: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MultiSelectActionButton(
                icon = Icons.Rounded.SkipNext,
                label = stringResource(R.string.multiselect_play_next),
                enabled = enabled,
                onClick = onPlayNext
            )
            MultiSelectActionButton(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                label = stringResource(R.string.multiselect_add_queue),
                enabled = enabled,
                onClick = onAddToQueue
            )
            MultiSelectActionButton(
                icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                label = stringResource(R.string.multiselect_playlists),
                enabled = enabled,
                onClick = onManagePlaylists
            )
            MultiSelectActionButton(
                icon = Icons.Rounded.Share,
                label = stringResource(R.string.action_share),
                enabled = enabled,
                onClick = onShare
            )
        }
    }
}

@Composable
private fun MultiSelectActionButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val tint = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = tint, maxLines = 1)
    }
}

/**
 * Musicolet-inspired Playlist Membership Dialog:
 * - Two clear modes: Add to playlists / Remove from playlists
 * - Checkboxes with live membership indicators (how many of the target tracks are already in each playlist)
 * - Inline "+ New playlist" button right inside the dialog so users never have to switch tabs first
 */
@Composable
fun PlaylistMembershipDialog(
    tracks: List<Track>,
    playlists: List<PlaylistSummary>,
    playlistMemberships: Map<Long, Set<Long>>,
    onAddToPlaylists: (Set<Long>, List<Track>) -> Unit,
    onRemoveFromPlaylists: (Set<Long>, List<Track>) -> Unit,
    onCreatePlaylistAndAdd: (String, List<Track>) -> Unit,
    onDismiss: () -> Unit
) {
    var removeMode by remember { mutableStateOf(false) }
    var checkedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showInlineCreate by remember { mutableStateOf(false) }

    val targetIds = remember(tracks) { tracks.map { it.id }.toSet() }

    val visiblePlaylists = remember(playlists, playlistMemberships, targetIds, removeMode) {
        if (!removeMode) {
            playlists
        } else {
            playlists.filter { pl ->
                val members = playlistMemberships[pl.id].orEmpty()
                targetIds.any { it in members }
            }
        }
    }

    val headerText = if (tracks.size == 1) {
        tracks.first().title
    } else {
        pluralStringResource(R.plurals.song_count, tracks.size, tracks.size)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = headerText,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PlaylistModeTab(
                        icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        label = stringResource(R.string.playlist_dialog_tab_add),
                        selected = !removeMode,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (removeMode) {
                                removeMode = false
                                checkedIds = emptySet()
                            }
                        }
                    )
                    PlaylistModeTab(
                        icon = Icons.Rounded.PlaylistRemove,
                        label = stringResource(R.string.playlist_dialog_tab_remove),
                        selected = removeMode,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (!removeMode) {
                                removeMode = true
                                checkedIds = emptySet()
                            }
                        }
                    )
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (visiblePlaylists.isEmpty()) {
                    Text(
                        text = if (removeMode) {
                            stringResource(R.string.playlist_dialog_none_containing)
                        } else {
                            stringResource(R.string.playlist_dialog_empty_create_hint)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp)
                    ) {
                        items(visiblePlaylists, key = { it.id }) { pl ->
                            val members = playlistMemberships[pl.id].orEmpty()
                            val matchCount = targetIds.count { it in members }
                            val isChecked = pl.id in checkedIds
                            val statusText = when {
                                tracks.size == 1 && matchCount > 0 -> stringResource(R.string.playlist_dialog_already_in)
                                tracks.size > 1 && matchCount == targetIds.size -> stringResource(R.string.playlist_dialog_all_in)
                                tracks.size > 1 && matchCount > 0 -> stringResource(R.string.playlist_dialog_partial_in, matchCount, targetIds.size)
                                else -> pluralStringResource(R.plurals.song_count, pl.trackCount, pl.trackCount)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        checkedIds = if (isChecked) checkedIds - pl.id else checkedIds + pl.id
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checked ->
                                        checkedIds = if (checked) checkedIds + pl.id else checkedIds - pl.id
                                    }
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = pl.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = statusText,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (matchCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                if (!removeMode) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { showInlineCreate = true },
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.playlist_dialog_new_playlist))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (checkedIds.isNotEmpty()) {
                        if (removeMode) {
                            onRemoveFromPlaylists(checkedIds, tracks)
                        } else {
                            onAddToPlaylists(checkedIds, tracks)
                        }
                    }
                    onDismiss()
                },
                enabled = checkedIds.isNotEmpty()
            ) {
                Text(
                    if (removeMode) stringResource(R.string.action_remove)
                    else stringResource(R.string.action_add)
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )

    if (showInlineCreate) {
        TextInputDialog(
            title = stringResource(R.string.playlists_new_title),
            placeholder = stringResource(R.string.playlists_name_placeholder),
            confirmLabel = stringResource(R.string.playlist_dialog_create_and_add),
            onDismiss = { showInlineCreate = false },
            onConfirm = { name ->
                showInlineCreate = false
                onCreatePlaylistAndAdd(name, tracks)
                onDismiss()
            }
        )
    }
}

@Composable
private fun PlaylistModeTab(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(6.dp)
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    val bgColor = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f) else MaterialTheme.colorScheme.surfaceContainerLow
    val contentColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = modifier
            .clip(shape)
            .border(BorderStroke(1.dp, borderColor), shape)
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Queue picker dialog with inline "+ New queue" creation.
 */
@Composable
fun QueuePickerDialog(
    queues: List<QueueSummary>,
    onSelectQueue: (Long) -> Unit,
    onCreateQueueAndAdd: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var showCreateQueue by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.library_add_to_queue_title)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (queues.isEmpty()) {
                    Text(
                        text = stringResource(R.string.library_no_queues_available),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                    ) {
                        items(queues, key = { it.id }) { q ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSelectQueue(q.id)
                                        onDismiss()
                                    }
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                    contentDescription = null,
                                    tint = if (q.isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${q.name} (${q.trackCount})",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = if (q.isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    q.currentTrackTitle?.let { currentTitle ->
                                        Text(
                                            text = currentTitle,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { showCreateQueue = true },
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.queue_new_title))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        }
    )

    if (showCreateQueue) {
        TextInputDialog(
            title = stringResource(R.string.queue_new_title),
            placeholder = stringResource(R.string.queue_new_placeholder),
            confirmLabel = stringResource(R.string.action_create),
            onDismiss = { showCreateQueue = false },
            onConfirm = { name ->
                showCreateQueue = false
                onCreateQueueAndAdd(name)
                onDismiss()
            }
        )
    }
}

/**
 * Fast scrollbar overlay for LazyColumn with drag scrubbing and floating section indicator.
 */
@Composable
fun FastScrollbar(
    listState: LazyListState,
    totalItems: Int,
    sectionLabel: (Int) -> String,
    modifier: Modifier = Modifier
) {
    if (totalItems < 20) return
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var trackHeightPx by remember { mutableIntStateOf(1) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val thumbHeightDp = 48.dp
    val thumbHeightPx = with(density) { thumbHeightDp.toPx() }

    val scrollFraction by remember(listState, totalItems) {
        derivedStateOf {
            val visibleCount = listState.layoutInfo.visibleItemsInfo.size.coerceAtLeast(1)
            val maxScrollIndex = (totalItems - visibleCount).coerceAtLeast(1)
            (listState.firstVisibleItemIndex.toFloat() / maxScrollIndex.toFloat()).coerceIn(0f, 1f)
        }
    }

    val activeFraction = if (isDragging) dragFraction else scrollFraction
    val maxOffsetPx = (trackHeightPx - thumbHeightPx).coerceAtLeast(1f)
    val thumbOffsetPx = (activeFraction * maxOffsetPx).roundToInt()

    val currentTargetIndex = (activeFraction * (totalItems - 1)).roundToInt().coerceIn(0, totalItems - 1)

    Box(
        modifier = modifier
            .fillMaxHeight()
            .padding(vertical = 8.dp)
            .onSizeChanged { trackHeightPx = it.height.coerceAtLeast(1) },
        contentAlignment = Alignment.TopEnd
    ) {
        if (isDragging) {
            val label = sectionLabel(currentTargetIndex)
            if (label.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .offset { IntOffset(x = with(density) { (-34).dp.roundToPx() }, y = thumbOffsetPx) }
                        .background(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(6.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(24.dp)
                .pointerInput(totalItems) {
                    detectTapGestures { offset ->
                        val frac = ((offset.y - thumbHeightPx / 2f) / maxOffsetPx).coerceIn(0f, 1f)
                        val target = (frac * (totalItems - 1)).roundToInt().coerceIn(0, totalItems - 1)
                        scope.launch { listState.scrollToItem(target) }
                    }
                }
                .pointerInput(totalItems) {
                    detectVerticalDragGestures(
                        onDragStart = { startOffset ->
                            isDragging = true
                            val frac = ((startOffset.y - thumbHeightPx / 2f) / maxOffsetPx).coerceIn(0f, 1f)
                            dragFraction = frac
                            val target = (frac * (totalItems - 1)).roundToInt().coerceIn(0, totalItems - 1)
                            scope.launch { listState.scrollToItem(target) }
                        },
                        onDragEnd = { isDragging = false },
                        onDragCancel = { isDragging = false },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            val frac = ((change.position.y - thumbHeightPx / 2f) / maxOffsetPx).coerceIn(0f, 1f)
                            dragFraction = frac
                            val target = (frac * (totalItems - 1)).roundToInt().coerceIn(0, totalItems - 1)
                            scope.launch { listState.scrollToItem(target) }
                        }
                    )
                },
            contentAlignment = Alignment.TopEnd
        ) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(x = 0, y = thumbOffsetPx) }
                    .padding(end = 3.dp)
                    .width(if (isDragging) 8.dp else 5.dp)
                    .height(thumbHeightDp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        if (isDragging) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline
                    )
            )
        }
    }
}

/**
 * Collects playbackState internally so positionMs updates never trigger recomposition
 * of LibraryScreen or QueueScreen.
 */
@Composable
fun MiniPlayerBar(
    playbackStateFlow: StateFlow<PlaybackState>,
    onOpenPlayer: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val playbackState by playbackStateFlow.collectAsState()
    val track = playbackState.currentTrack ?: return
    val progress = if (playbackState.durationMs > 0L) {
        (playbackState.positionMs.toFloat() / playbackState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenPlayer),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AlbumArtThumb(artRequest = track.artRequest, sizeDp = 40)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onTogglePlayPause) {
                    Icon(
                        imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(if (playbackState.isPlaying) R.string.action_pause else R.string.action_play),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = onSkipNext) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = stringResource(R.string.action_next),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
fun TextInputDialog(
    title: String,
    initialValue: String = "",
    placeholder: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember(initialValue) { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                placeholder = { Text(placeholder) },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = { if (text.isNotBlank()) onConfirm(text.trim()) },
                enabled = text.isNotBlank()
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@Composable
fun FolderSelectorDialog(
    selectedPaths: Set<String>,
    allTracks: List<Track>,
    onPickSystemFolder: () -> Unit,
    onRemoveFolder: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sortedRoots = remember(selectedPaths) { selectedPaths.sorted() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.folders_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.folders_dialog_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (sortedRoots.isEmpty()) {
                    Text(
                        text = stringResource(R.string.folders_dialog_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        sortedRoots.forEach { rootPath ->
                            val count = allTracks.count {
                                FolderPathMatcher.isInsideAnyRoot(it.folderPath, setOf(rootPath))
                            }
                            val displayName = rootPath.substringAfterLast('/').ifBlank { rootPath }
                            val countLabel = pluralStringResource(R.plurals.song_count, count, count)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.folders_dialog_item, displayName, countLabel),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = rootPath,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                TextButton(onClick = { onRemoveFolder(rootPath) }) {
                                    Text(stringResource(R.string.action_remove))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onPickSystemFolder) {
                Text(stringResource(R.string.folders_dialog_pick))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        }
    )
}

@Composable
fun TrackInfoDialog(
    track: Track,
    playlistNames: List<String> = emptyList(),
    processingSummary: String? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var audioInfo by remember(track.uri) { mutableStateOf<com.znk.offvocal.data.library.TrackAudioInfo?>(null) }

    LaunchedEffect(track.uri) {
        audioInfo = com.znk.offvocal.data.library.readTrackAudioInfo(context, track.uri)
    }

    val sizeMb = if (track.sizeBytes > 0L) {
        "%.2f MB".format(track.sizeBytes / (1024.0 * 1024.0))
    } else null

    val monoLabel = stringResource(R.string.track_info_mono)
    val stereoLabel = stringResource(R.string.track_info_stereo)
    val readingLabel = stringResource(R.string.track_info_reading)

    val audioFormatText = audioInfo?.let { info ->
        buildString {
            append(info.codecLabel)
            if (info.sampleRateHz > 0) append(" · ${info.sampleRateHz / 1000.0} kHz")
            if (info.bitrateKbps != null && info.bitrateKbps > 0) append(" · ${info.bitrateKbps} kbps")
            if (info.channels > 0) append(if (info.channels == 1) " · $monoLabel" else " · $stereoLabel")
        }
    } ?: readingLabel

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.track_info_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoLine(stringResource(R.string.track_info_label_title), track.title)
                InfoLine(stringResource(R.string.track_info_label_artist), track.artist)
                InfoLine(stringResource(R.string.track_info_label_album), track.album)
                if (track.year > 0) {
                    InfoLine(stringResource(R.string.track_info_label_year), track.year.toString())
                }
                InfoLine(stringResource(R.string.track_info_label_duration), formatDuration(track.durationMs))
                InfoLine(stringResource(R.string.track_info_label_audio), audioFormatText)
                if (sizeMb != null) InfoLine(stringResource(R.string.track_info_label_size), sizeMb)
                InfoLine(stringResource(R.string.track_info_label_folder), track.folderPath)
                if (playlistNames.isNotEmpty()) {
                    InfoLine(
                        stringResource(R.string.track_info_label_playlists),
                        playlistNames.joinToString(", ")
                    )
                }
                if (!processingSummary.isNullOrBlank()) {
                    InfoLine(stringResource(R.string.track_info_label_processing), processingSummary)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        }
    )
}

@Composable
private fun InfoLine(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
