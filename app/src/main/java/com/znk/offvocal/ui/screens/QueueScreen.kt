package com.znk.offvocal.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.znk.offvocal.R
import com.znk.offvocal.domain.model.PlaylistSummary
import com.znk.offvocal.domain.model.QueueItemModel
import com.znk.offvocal.domain.model.QueueSummary
import com.znk.offvocal.domain.model.RepeatMode
import com.znk.offvocal.domain.model.Track
import com.znk.offvocal.ui.components.AlbumArtThumb
import com.znk.offvocal.ui.components.FastScrollbar
import com.znk.offvocal.ui.components.MultiSelectTopBar
import com.znk.offvocal.ui.components.PlaylistMembershipDialog
import com.znk.offvocal.ui.components.QueuePickerDialog
import com.znk.offvocal.ui.components.TextInputDialog
import com.znk.offvocal.ui.components.TrackInfoDialog
import com.znk.offvocal.ui.components.formatDuration
import com.znk.offvocal.ui.components.formatTotalDuration
import com.znk.offvocal.ui.components.shareTracks
import kotlinx.coroutines.launch

/**
 * Musicolet-inspired Queue screen with:
 * - Bulletproof window-coordinate drag-and-drop reorder via the left DragHandle (Initial pass so LazyColumn never steals it)
 * - Long-press multi-select mode for batch playlist/queue/remove/share actions
 * - "Play next" (move directly after current track), duplicate removal, and queue switcher with current track preview
 */
@Composable
fun QueueScreen(
    queues: List<QueueSummary>,
    activeQueue: QueueSummary?,
    items: List<QueueItemModel>,
    playlists: List<PlaylistSummary>,
    playlistMemberships: Map<Long, Set<Long>>,
    favoriteIds: Set<Long>,
    currentItemId: Long?,
    queueSearchQuery: String,
    listState: LazyListState,
    onQueueSearchChange: (String) -> Unit,
    onSwitchQueue: (QueueSummary) -> Unit,
    onCreateQueue: (String) -> Unit,
    onRenameQueue: (Long, String) -> Unit,
    onDeleteQueue: (Long) -> Unit,
    onRemoveDuplicates: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSaveQueueAsPlaylist: (String, Long) -> Unit,
    onAddToQueue: (Long, List<Track>) -> Unit,
    onCreateQueueAndAdd: (String, List<Track>) -> Unit,
    onAddToPlaylists: (Set<Long>, List<Track>) -> Unit,
    onRemoveFromPlaylists: (Set<Long>, List<Track>) -> Unit,
    onCreatePlaylistAndAdd: (String, List<Track>) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onGoToAlbum: (Track) -> Unit,
    onGoToArtist: (Track) -> Unit,
    onGoToFolder: (Track) -> Unit,
    onPlayItem: (QueueItemModel) -> Unit,
    onMoveAfterCurrent: (Long, Long) -> Unit,
    onRemoveItem: (Long, Long) -> Unit,
    onRemoveItems: (Long, Set<Long>) -> Unit,
    onMoveItem: (Long, Int, Int) -> Unit,
    onClearQueue: (Long) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val shareTitle = stringResource(R.string.action_share_audio)

    var dropdownExpanded by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showSavePlaylistDialog by remember { mutableStateOf(false) }
    var actionItem by remember { mutableStateOf<Pair<Int, QueueItemModel>?>(null) }
    var infoTrack by remember { mutableStateOf<Track?>(null) }
    var playlistPickerTracks by remember { mutableStateOf<List<Track>?>(null) }
    var queuePickerTracks by remember { mutableStateOf<List<Track>?>(null) }

    // Multi-select state for Queue
    var selectionMode by remember { mutableStateOf(false) }
    var selectedItemIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    fun exitSelectionMode() {
        selectionMode = false
        selectedItemIds = emptySet()
    }

    fun toggleSelectItem(itemId: Long) {
        val next = if (itemId in selectedItemIds) selectedItemIds - itemId else selectedItemIds + itemId
        selectedItemIds = next
        if (next.isEmpty()) selectionMode = false
    }

    BackHandler(enabled = selectionMode) {
        exitSelectionMode()
    }

    // Local visual list for smooth drag-and-drop without Room writes per pixel
    var localItems by remember { mutableStateOf(items) }
    var draggedItemId by remember { mutableStateOf<Long?>(null) }
    var dragInitialIndex by remember { mutableIntStateOf(-1) }
    var dragCurrentIndex by remember { mutableIntStateOf(-1) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(items, draggedItemId) {
        if (draggedItemId == null) {
            localItems = items
        }
    }

    val isSearching = queueSearchQuery.isNotBlank()
    val displayedItems = remember(localItems, queueSearchQuery) {
        val q = queueSearchQuery.trim().lowercase()
        if (q.isEmpty()) localItems
        else localItems.filter {
            it.track.title.lowercase().contains(q) ||
                it.track.artist.lowercase().contains(q) ||
                it.track.album.lowercase().contains(q)
        }
    }

    val selectedTracks = remember(selectedItemIds, localItems) {
        localItems.filter { it.itemId in selectedItemIds }.map { it.track }
    }

    val latestActiveQueue by rememberUpdatedState(activeQueue)
    val latestOnMoveItem by rememberUpdatedState(onMoveItem)
    val latestLocalItems by rememberUpdatedState(localItems)

    val totalDurationMs = remember(items) { items.sumOf { it.track.durationMs } }
    val activeQueuePos = remember(queues, activeQueue) {
        val idx = queues.indexOfFirst { it.id == activeQueue?.id }
        if (idx >= 0) idx + 1 else 1
    }
    val currentTrackPosInFull = remember(localItems, currentItemId) {
        val idx = localItems.indexOfFirst { it.itemId == currentItemId }
        if (idx >= 0) idx + 1 else 0
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (selectionMode) {
            val allSelected = displayedItems.isNotEmpty() && displayedItems.all { it.itemId in selectedItemIds }
            MultiSelectTopBar(
                selectedCount = selectedItemIds.size,
                allSelected = allSelected,
                onClose = ::exitSelectionMode,
                onToggleSelectAll = {
                    selectedItemIds = if (allSelected) emptySet() else displayedItems.map { it.itemId }.toSet()
                }
            )
        } else {
            // Top queue selector bar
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
                        if (queues.size > 1) {
                            Text(
                                text = "${queues.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(end = 6.dp)
                            )
                        }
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
                                    Column {
                                        Text(
                                            text = "${idx + 1}. ${q.name} (${q.trackCount})",
                                            color = if (isCurrentQueue) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        q.currentTrackTitle?.let { trackTitle ->
                                            Text(
                                                text = trackTitle,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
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
                            if (items.size > 1) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.queue_remove_duplicates)) },
                                    onClick = {
                                        dropdownExpanded = false
                                        onRemoveDuplicates(activeQueue.id)
                                    }
                                )
                            }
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

            // Sub-header bar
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
                        text = "$currentTrackPosInFull / ${localItems.size}",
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
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Track list + FastScrollbar + stationary drag-and-drop overlay gesture
        val dragEnabled = !isSearching && !selectionMode
        val latestDragEnabled by rememberUpdatedState(dragEnabled)
        val handleZonePx = with(LocalDensity.current) { 56.dp.toPx() }

        Box(
            modifier = Modifier
                .weight(1f)
                .pointerInput(activeQueue?.id) {
                    awaitEachGesture {
                        val down = awaitFirstDown(
                            requireUnconsumed = false,
                            pass = PointerEventPass.Initial
                        )
                        if (!latestDragEnabled || down.position.x > handleZonePx) return@awaitEachGesture

                        val hitInfo = listState.layoutInfo.visibleItemsInfo.firstOrNull { info ->
                            down.position.y >= info.offset && down.position.y <= info.offset + info.size
                        } ?: return@awaitEachGesture
                        val hitId = hitInfo.key as? Long ?: return@awaitEachGesture
                        val startIdx = latestLocalItems.indexOfFirst { it.itemId == hitId }
                        if (startIdx < 0) return@awaitEachGesture

                        down.consume()
                        draggedItemId = hitId
                        dragInitialIndex = startIdx
                        dragCurrentIndex = startIdx
                        dragOffsetY = 0f
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)

                        var lastY = down.position.y
                        try {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || !change.pressed) break
                                change.consume()

                                val curY = change.position.y
                                val dy = curY - lastY
                                lastY = curY
                                if (dy == 0f) continue

                                dragOffsetY += dy
                                val curList = latestLocalItems
                                val currentIdx = dragCurrentIndex
                                val currentInfo = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == hitId }
                                val itemHeight = (currentInfo?.size ?: hitInfo.size).coerceAtLeast(80)

                                if (dragOffsetY > itemHeight * 0.52f && currentIdx in 0 until curList.lastIndex) {
                                    val mutable = curList.toMutableList()
                                    val moved = mutable.removeAt(currentIdx)
                                    mutable.add(currentIdx + 1, moved)
                                    localItems = mutable
                                    dragCurrentIndex = currentIdx + 1
                                    dragOffsetY -= itemHeight
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                } else if (dragOffsetY < -itemHeight * 0.52f && currentIdx > 0 && currentIdx <= curList.lastIndex) {
                                    val mutable = curList.toMutableList()
                                    val moved = mutable.removeAt(currentIdx)
                                    mutable.add(currentIdx - 1, moved)
                                    localItems = mutable
                                    dragCurrentIndex = currentIdx - 1
                                    dragOffsetY += itemHeight
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }

                                val vh = listState.layoutInfo.viewportEndOffset - listState.layoutInfo.viewportStartOffset
                                if (curY < 110f) {
                                    scope.launch { listState.scrollBy(-24f) }
                                } else if (curY > vh - 110f) {
                                    scope.launch { listState.scrollBy(24f) }
                                }
                            }
                        } finally {
                            val qId = latestActiveQueue?.id
                            val from = dragInitialIndex
                            val to = dragCurrentIndex
                            draggedItemId = null
                            dragOffsetY = 0f
                            dragInitialIndex = -1
                            dragCurrentIndex = -1
                            if (qId != null && from >= 0 && to >= 0 && from != to) {
                                latestOnMoveItem(qId, from, to)
                            }
                        }
                    }
                }
        ) {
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
                    userScrollEnabled = draggedItemId == null,
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(
                        items = displayedItems,
                        key = { _, item -> item.itemId },
                        contentType = { _, _ -> "queue_item" }
                    ) { index, item ->
                        val isCurrent = item.itemId == currentItemId
                        val isDraggingThis = draggedItemId == item.itemId
                        val isSelected = item.itemId in selectedItemIds

                        MusicoletQueueRow(
                            item = item,
                            isCurrent = isCurrent,
                            isFavorite = item.track.id in favoriteIds,
                            selectionMode = selectionMode,
                            isSelected = isSelected,
                            isDragging = isDraggingThis,
                            dragOffsetY = if (isDraggingThis) dragOffsetY else 0f,
                            dragEnabled = dragEnabled,
                            onClick = {
                                if (selectionMode) toggleSelectItem(item.itemId)
                                else onPlayItem(item)
                            },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                selectionMode = true
                                selectedItemIds = selectedItemIds + item.itemId
                            },
                            onMoreClick = {
                                val realIdx = items.indexOfFirst { it.itemId == item.itemId }
                                actionItem = (if (realIdx >= 0) realIdx else index) to item
                            }
                        )
                    }
                }

                if (draggedItemId == null) {
                    FastScrollbar(
                        listState = listState,
                        totalItems = displayedItems.size,
                        sectionLabel = { idx -> "${idx + 1} / ${displayedItems.size}" },
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )
                }
            }
        }

        // Bottom bar: Multi-select actions OR inline queue search
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (selectionMode) {
            QueueMultiSelectBottomBar(
                enabled = selectedItemIds.isNotEmpty(),
                onManagePlaylists = {
                    playlistPickerTracks = selectedTracks
                    exitSelectionMode()
                },
                onAddToQueue = {
                    queuePickerTracks = selectedTracks
                    exitSelectionMode()
                },
                onRemoveSelected = {
                    val qId = activeQueue?.id
                    if (qId != null) onRemoveItems(qId, selectedItemIds)
                    exitSelectionMode()
                },
                onShare = {
                    shareTracks(context, selectedTracks, shareTitle)
                    exitSelectionMode()
                }
            )
        } else {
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
    }

    actionItem?.let { (realIdx, item) ->
        val isCurrent = item.itemId == currentItemId
        val isFav = item.track.id in favoriteIds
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
                    if (!isCurrent) {
                        QueueActionRow(Icons.Rounded.SkipNext, stringResource(R.string.queue_move_play_next)) {
                            actionItem = null
                            onMoveAfterCurrent(item.queueId, item.itemId)
                        }
                    }
                    if (realIdx > 0) {
                        QueueActionRow(Icons.Rounded.ArrowUpward, stringResource(R.string.queue_move_up_one)) {
                            actionItem = null
                            onMoveItem(item.queueId, realIdx, realIdx - 1)
                        }
                    }
                    if (realIdx < items.lastIndex) {
                        QueueActionRow(Icons.Rounded.ArrowDownward, stringResource(R.string.queue_move_down_one)) {
                            actionItem = null
                            onMoveItem(item.queueId, realIdx, realIdx + 1)
                        }
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    QueueActionRow(
                        if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        stringResource(if (isFav) R.string.action_remove_favorite else R.string.action_add_favorite)
                    ) {
                        actionItem = null
                        onToggleFavorite(item.track.id)
                    }
                    QueueActionRow(Icons.AutoMirrored.Rounded.PlaylistAdd, stringResource(R.string.library_manage_playlists_ellipsis)) {
                        actionItem = null
                        playlistPickerTracks = listOf(item.track)
                    }
                    QueueActionRow(Icons.AutoMirrored.Rounded.QueueMusic, stringResource(R.string.library_add_to_queue_ellipsis)) {
                        actionItem = null
                        queuePickerTracks = listOf(item.track)
                    }
                    QueueActionRow(Icons.Rounded.Album, stringResource(R.string.action_go_to_album)) {
                        actionItem = null
                        onGoToAlbum(item.track)
                    }
                    QueueActionRow(Icons.Rounded.Person, stringResource(R.string.action_go_to_artist)) {
                        actionItem = null
                        onGoToArtist(item.track)
                    }
                    QueueActionRow(Icons.Outlined.Folder, stringResource(R.string.action_go_to_folder)) {
                        actionItem = null
                        onGoToFolder(item.track)
                    }
                    QueueActionRow(Icons.Rounded.Info, stringResource(R.string.track_info_title)) {
                        actionItem = null
                        infoTrack = item.track
                    }
                    QueueActionRow(Icons.Rounded.Share, shareTitle) {
                        actionItem = null
                        shareTracks(context, listOf(item.track), shareTitle)
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    QueueActionRow(Icons.Rounded.DeleteOutline, stringResource(R.string.queue_remove_from_queue)) {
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

    infoTrack?.let { target ->
        val plNames = remember(playlists, playlistMemberships, target.id) {
            playlists.filter { playlistMemberships[it.id]?.contains(target.id) == true }.map { it.name }
        }
        TrackInfoDialog(
            track = target,
            playlistNames = plNames,
            onDismiss = { infoTrack = null }
        )
    }

    playlistPickerTracks?.let { targets ->
        PlaylistMembershipDialog(
            tracks = targets,
            playlists = playlists,
            playlistMemberships = playlistMemberships,
            onAddToPlaylists = onAddToPlaylists,
            onRemoveFromPlaylists = onRemoveFromPlaylists,
            onCreatePlaylistAndAdd = onCreatePlaylistAndAdd,
            onDismiss = { playlistPickerTracks = null }
        )
    }

    queuePickerTracks?.let { targets ->
        QueuePickerDialog(
            queues = queues,
            onSelectQueue = { qId -> onAddToQueue(qId, targets) },
            onCreateQueueAndAdd = { name -> onCreateQueueAndAdd(name, targets) },
            onDismiss = { queuePickerTracks = null }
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
private fun QueueMultiSelectBottomBar(
    enabled: Boolean,
    onManagePlaylists: () -> Unit,
    onAddToQueue: () -> Unit,
    onRemoveSelected: () -> Unit,
    onShare: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        QueueSelectBtn(Icons.AutoMirrored.Rounded.PlaylistAdd, stringResource(R.string.multiselect_playlists), enabled, onManagePlaylists)
        QueueSelectBtn(Icons.AutoMirrored.Rounded.QueueMusic, stringResource(R.string.multiselect_add_queue), enabled, onAddToQueue)
        QueueSelectBtn(Icons.Rounded.DeleteOutline, stringResource(R.string.action_remove), enabled, onRemoveSelected)
        QueueSelectBtn(Icons.Rounded.Share, stringResource(R.string.action_share), enabled, onShare)
    }
}

@Composable
private fun QueueSelectBtn(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MusicoletQueueRow(
    item: QueueItemModel,
    isCurrent: Boolean,
    isFavorite: Boolean,
    selectionMode: Boolean,
    isSelected: Boolean,
    isDragging: Boolean,
    dragOffsetY: Float,
    dragEnabled: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMoreClick: () -> Unit
) {
    val rowShape = RoundedCornerShape(8.dp)
    val baseModifier = Modifier
        .fillMaxWidth()
        .zIndex(if (isDragging) 2f else 0f)
        .graphicsLayer {
            translationY = dragOffsetY
            shadowElevation = if (isDragging) 12f else 0f
        }

    val rowModifier = when {
        isDragging -> Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 20.dp, top = 2.dp, bottom = 2.dp)
            .clip(rowShape)
            .border(BorderStroke(1.dp, MaterialTheme.colorScheme.primary), rowShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 4.dp, vertical = 8.dp)
        isSelected -> Modifier
            .fillMaxWidth()
            .padding(end = 22.dp)
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f))
            .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
        isCurrent -> Modifier
            .fillMaxWidth()
            .padding(start = 6.dp, end = 22.dp, top = 4.dp, bottom = 4.dp)
            .clip(rowShape)
            .border(BorderStroke(1.dp, MaterialTheme.colorScheme.primary), rowShape)
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f))
            .padding(horizontal = 4.dp, vertical = 8.dp)
        else -> Modifier
            .fillMaxWidth()
            .padding(end = 22.dp)
            .padding(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
    }

    Column(modifier = baseModifier) {
        Row(
            modifier = rowModifier,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectionMode) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clickable(onClick = onClick),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
            } else {
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(52.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DragHandle,
                        contentDescription = stringResource(R.string.queue_drag_to_reorder),
                        tint = when {
                            !dragEnabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
                            isDragging || isCurrent -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(2.dp))
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .combinedClickable(onClick = onClick, onLongClick = onLongClick),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AlbumArtThumb(artRequest = item.track.artRequest, sizeDp = 48)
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
                        if (isFavorite) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = formatDuration(item.track.durationMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (!selectionMode) {
                IconButton(onClick = onMoreClick) {
                    Icon(
                        imageVector = Icons.Rounded.MoreHoriz,
                        contentDescription = stringResource(R.string.action_track_options),
                        tint = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (!isCurrent && !isDragging) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 94.dp, end = 24.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )
        }
    }
}

@Composable
private fun QueueActionRow(icon: ImageVector, label: String, onClick: () -> Unit) {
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
