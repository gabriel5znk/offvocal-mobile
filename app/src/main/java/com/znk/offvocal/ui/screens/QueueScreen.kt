package com.znk.offvocal.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.znk.offvocal.R
import com.znk.offvocal.domain.model.PlaylistSummary
import com.znk.offvocal.domain.model.QueueItemModel
import com.znk.offvocal.domain.model.QueueSummary
import com.znk.offvocal.domain.model.RepeatMode
import com.znk.offvocal.domain.model.Track
import com.znk.offvocal.ui.components.AlbumArtThumb
import com.znk.offvocal.ui.components.FastScrollbar
import com.znk.offvocal.ui.components.SimpleChoiceDialog
import com.znk.offvocal.ui.components.TextInputDialog
import com.znk.offvocal.ui.components.formatDuration
import com.znk.offvocal.ui.components.formatTotalDuration
import kotlinx.coroutines.launch

/**
 * Musicolet-inspired Queue screen:
 * - Top dropdown switcher for multiple independent queues (with index, name, create/rename/delete)
 * - Stats bar showing current index / total count, total duration, jump-to-current, shuffle, repeat, and save as playlist
 * - Displays tracks in actual playback order (shuffled order when Shuffle is enabled)
 * - Highlighted active track row with crisp accent border, 3-line info (title, artist, album) + duration
 * - Fast scrollbar on the right and inline "Buscar en esta cola..." at the bottom
 */
@Composable
fun QueueScreen(
    queues: List<QueueSummary>,
    activeQueue: QueueSummary?,
    items: List<QueueItemModel>,
    playlists: List<PlaylistSummary>,
    currentItemId: Long?,
    queueSearchQuery: String,
    listState: LazyListState,
    onQueueSearchChange: (String) -> Unit,
    onSwitchQueue: (QueueSummary) -> Unit,
    onCreateQueue: (String) -> Unit,
    onRenameQueue: (Long, String) -> Unit,
    onDeleteQueue: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSaveQueueAsPlaylist: (String, Long) -> Unit,
    onAddToPlaylist: (Long, Track) -> Unit,
    onPlayItem: (QueueItemModel) -> Unit,
    onRemoveItem: (Long, Long) -> Unit,
    onMoveItem: (Long, Int, Int) -> Unit,
    onClearQueue: (Long) -> Unit
) {
    val scope = rememberCoroutineScope()
    var dropdownExpanded by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showSavePlaylistDialog by remember { mutableStateOf(false) }
    var actionItem by remember { mutableStateOf<Pair<Int, QueueItemModel>?>(null) }
    var playlistPickerTrack by remember { mutableStateOf<Track?>(null) }

    val displayedItems = remember(items, queueSearchQuery) {
        val q = queueSearchQuery.trim().lowercase()
        if (q.isEmpty()) items
        else items.filter {
            it.track.title.lowercase().contains(q) ||
                it.track.artist.lowercase().contains(q) ||
                it.track.album.lowercase().contains(q)
        }
    }

    val totalDurationMs = remember(items) { items.sumOf { it.track.durationMs } }
    val activeQueuePos = remember(queues, activeQueue) {
        val idx = queues.indexOfFirst { it.id == activeQueue?.id }
        if (idx >= 0) idx + 1 else 1
    }
    val currentTrackPosInFull = remember(items, currentItemId) {
        val idx = items.indexOfFirst { it.itemId == currentItemId }
        if (idx >= 0) idx + 1 else 0
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Top queue selector bar (Musicolet style)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .clickable { dropdownExpanded = true }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (activeQueue != null) "$activeQueuePos. ${activeQueue.name}" else stringResource(R.string.queue_none),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = stringResource(R.string.queue_switch),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                DropdownMenu(
                    expanded = dropdownExpanded,
                    onDismissRequest = { dropdownExpanded = false }
                ) {
                    queues.forEachIndexed { idx, q ->
                        val isCurrentQueue = q.id == activeQueue?.id
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "${idx + 1}. ${q.name} (${q.trackCount})",
                                    color = if (isCurrentQueue) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            onClick = {
                                dropdownExpanded = false
                                onSwitchQueue(q)
                            }
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.queue_new_ellipsis)) },
                        onClick = {
                            dropdownExpanded = false
                            showCreateDialog = true
                        }
                    )
                    if (activeQueue != null) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.queue_rename_ellipsis)) },
                            onClick = {
                                dropdownExpanded = false
                                showRenameDialog = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.queue_delete_current)) },
                            onClick = {
                                dropdownExpanded = false
                                onDeleteQueue(activeQueue.id)
                            }
                        )
                    }
                }
            }

            IconButton(onClick = { showCreateDialog = true }) {
                Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.queue_new_title))
            }
            if (activeQueue != null && items.isNotEmpty()) {
                IconButton(onClick = { onClearQueue(activeQueue.id) }) {
                    Icon(
                        Icons.Rounded.DeleteSweep,
                        contentDescription = stringResource(R.string.queue_clear),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Sub-header bar: jump to current + shuffle + repeat | position / total & duration | save as playlist
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    val targetIdx = displayedItems.indexOfFirst { it.itemId == currentItemId }
                    if (targetIdx >= 0) {
                        scope.launch { listState.scrollToItem((targetIdx - 1).coerceAtLeast(0)) }
                    }
                },
                enabled = currentItemId != null && displayedItems.isNotEmpty()
            ) {
                Icon(
                    imageVector = Icons.Rounded.MyLocation,
                    contentDescription = stringResource(R.string.queue_jump_current),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(onClick = onToggleShuffle) {
                val shuffleOn = activeQueue?.shuffleEnabled == true
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = stringResource(R.string.action_shuffle),
                    tint = if (shuffleOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(onClick = onCycleRepeat) {
                val repeat = activeQueue?.repeatMode ?: RepeatMode.OFF
                val icon = if (repeat == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat
                val tint = if (repeat != RepeatMode.OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                Icon(imageVector = icon, contentDescription = stringResource(R.string.action_repeat), tint = tint)
            }

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "$currentTrackPosInFull / ${items.size}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (activeQueue?.shuffleEnabled == true) {
                        stringResource(R.string.queue_duration_shuffled, formatTotalDuration(totalDurationMs))
                    } else {
                        formatTotalDuration(totalDurationMs)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(
                onClick = { showSavePlaylistDialog = true },
                enabled = activeQueue != null && items.isNotEmpty()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Save,
                    contentDescription = stringResource(R.string.queue_save_as_playlist),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Track list + FastScrollbar
        Box(modifier = Modifier.weight(1f)) {
            if (displayedItems.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Top
                ) {
                    Text(
                        text = if (queueSearchQuery.isNotBlank()) {
                            stringResource(R.string.queue_empty_search, queueSearchQuery)
                        } else {
                            stringResource(R.string.queue_empty)
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (queueSearchQuery.isBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.queue_empty_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(
                        items = displayedItems,
                        key = { _, item -> item.itemId },
                        contentType = { _, _ -> "queue_item" }
                    ) { index, item ->
                        val isCurrent = item.itemId == currentItemId
                        MusicoletQueueRow(
                            item = item,
                            isCurrent = isCurrent,
                            onClick = { onPlayItem(item) },
                            onMoreClick = {
                                val realIdx = items.indexOfFirst { it.itemId == item.itemId }
                                actionItem = (if (realIdx >= 0) realIdx else index) to item
                            }
                        )
                    }
                }

                FastScrollbar(
                    listState = listState,
                    totalItems = displayedItems.size,
                    sectionLabel = { idx -> "${idx + 1} / ${displayedItems.size}" },
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
        }

        // Bottom inline search inside queue (Musicolet style)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        OutlinedTextField(
            value = queueSearchQuery,
            onValueChange = onQueueSearchChange,
            placeholder = { Text(stringResource(R.string.queue_search_placeholder)) },
            singleLine = true,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            trailingIcon = {
                if (queueSearchQuery.isNotEmpty()) {
                    IconButton(onClick = { onQueueSearchChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.library_clear_search))
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }

    actionItem?.let { (realIdx, item) ->
        AlertDialog(
            onDismissRequest = { actionItem = null },
            title = {
                Text(
                    text = item.track.title,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (realIdx > 0) {
                        QueueActionRow(stringResource(R.string.queue_move_up_one)) {
                            actionItem = null
                            onMoveItem(item.queueId, realIdx, realIdx - 1)
                        }
                    }
                    if (realIdx < items.lastIndex) {
                        QueueActionRow(stringResource(R.string.queue_move_down_one)) {
                            actionItem = null
                            onMoveItem(item.queueId, realIdx, realIdx + 1)
                        }
                    }
                    QueueActionRow(stringResource(R.string.library_add_to_playlist_ellipsis)) {
                        actionItem = null
                        playlistPickerTrack = item.track
                    }
                    QueueActionRow(stringResource(R.string.queue_remove_from_queue)) {
                        actionItem = null
                        onRemoveItem(item.queueId, item.itemId)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { actionItem = null }) { Text(stringResource(R.string.action_close)) }
            }
        )
    }

    playlistPickerTrack?.let { target ->
        SimpleChoiceDialog(
            title = stringResource(R.string.library_add_to_playlist_title),
            options = playlists.map { it.id to "${it.name} (${it.trackCount})" },
            emptyMessage = stringResource(R.string.library_create_playlist_first),
            onDismiss = { playlistPickerTrack = null },
            onSelect = { pId ->
                playlistPickerTrack = null
                onAddToPlaylist(pId, target)
            }
        )
    }

    if (showCreateDialog) {
        TextInputDialog(
            title = stringResource(R.string.queue_new_title),
            placeholder = stringResource(R.string.queue_new_placeholder),
            confirmLabel = stringResource(R.string.action_create),
            onDismiss = { showCreateDialog = false },
            onConfirm = { name ->
                showCreateDialog = false
                onCreateQueue(name)
            }
        )
    }

    if (showRenameDialog && activeQueue != null) {
        TextInputDialog(
            title = stringResource(R.string.queue_rename_title),
            initialValue = activeQueue.name,
            placeholder = stringResource(R.string.queue_name_placeholder),
            confirmLabel = stringResource(R.string.action_save),
            onDismiss = { showRenameDialog = false },
            onConfirm = { name ->
                showRenameDialog = false
                onRenameQueue(activeQueue.id, name)
            }
        )
    }

    if (showSavePlaylistDialog && activeQueue != null) {
        TextInputDialog(
            title = stringResource(R.string.queue_save_playlist_title),
            initialValue = activeQueue.name,
            placeholder = stringResource(R.string.playlists_name_placeholder),
            confirmLabel = stringResource(R.string.action_save),
            onDismiss = { showSavePlaylistDialog = false },
            onConfirm = { name ->
                showSavePlaylistDialog = false
                onSaveQueueAsPlaylist(name, activeQueue.id)
            }
        )
    }
}

@Composable
private fun MusicoletQueueRow(
    item: QueueItemModel,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onMoreClick: () -> Unit
) {
    val rowShape = RoundedCornerShape(8.dp)
    val rowModifier = if (isCurrent) {
        Modifier
            .fillMaxWidth()
            .padding(start = 6.dp, end = 22.dp, top = 4.dp, bottom = 4.dp)
            .clip(rowShape)
            .border(BorderStroke(1.dp, MaterialTheme.colorScheme.primary), rowShape)
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp)
    } else {
        Modifier
            .fillMaxWidth()
            .padding(end = 22.dp)
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = rowModifier,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.DragHandle,
                contentDescription = null,
                tint = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            AlbumArtThumb(uri = item.track.albumArtUri, sizeDp = 48)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.track.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.track.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.track.album,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formatDuration(item.track.durationMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onMoreClick) {
                Icon(
                    imageVector = Icons.Rounded.MoreHoriz,
                    contentDescription = stringResource(R.string.action_track_options),
                    tint = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (!isCurrent) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 88.dp, end = 24.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )
        }
    }
}

@Composable
private fun QueueActionRow(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
    }
}
