package com.znk.offvocal.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.rounded.AddToQueue
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.znk.offvocal.R
import com.znk.offvocal.data.library.LibraryGroupingHelper
import com.znk.offvocal.domain.model.AlbumGroup
import com.znk.offvocal.domain.model.ArtistGroup
import com.znk.offvocal.domain.model.FolderGroup
import com.znk.offvocal.domain.model.PlaylistSummary
import com.znk.offvocal.domain.model.QueueSummary
import com.znk.offvocal.domain.model.Track
import com.znk.offvocal.domain.model.TrackSortOrder
import com.znk.offvocal.ui.LibraryTab
import com.znk.offvocal.ui.components.FastScrollbar
import com.znk.offvocal.ui.components.FolderSelectorDialog
import com.znk.offvocal.ui.components.MultiSelectBottomActions
import com.znk.offvocal.ui.components.MultiSelectTopBar
import com.znk.offvocal.ui.components.PlaylistMembershipDialog
import com.znk.offvocal.ui.components.QueuePickerDialog
import com.znk.offvocal.ui.components.TrackInfoDialog
import com.znk.offvocal.ui.components.TrackRow
import com.znk.offvocal.ui.components.formatTotalDuration
import com.znk.offvocal.ui.components.shareTracks
import com.znk.offvocal.ui.localizedLabel

sealed class LibraryJumpTarget {
    data class Album(val albumKey: String, val fallbackTitle: String) : LibraryJumpTarget()
    data class Artist(val artistName: String) : LibraryJumpTarget()
    data class Folder(val folderPath: String, val folderName: String) : LibraryJumpTarget()
}

private data class GroupActionContext(
    val sourceKey: String,
    val name: String,
    val tracks: List<Track>
)

@Composable
fun LibraryScreen(
    hasPermission: Boolean,
    allTracks: List<Track>,
    selectedFolderPaths: Set<String>,
    tracks: List<Track>,
    folders: List<FolderGroup>,
    albums: List<AlbumGroup>,
    artists: List<ArtistGroup>,
    queues: List<QueueSummary>,
    playlists: List<PlaylistSummary>,
    playlistMemberships: Map<Long, Set<Long>>,
    favoriteIds: Set<Long>,
    searchHistory: List<String>,
    sortOrder: TrackSortOrder,
    currentTrackId: Long?,
    searchQuery: String,
    isSearchOpen: Boolean,
    selectedTab: LibraryTab,
    pendingJump: LibraryJumpTarget?,
    songsListState: LazyListState,
    foldersListState: LazyListState,
    albumsGridState: LazyGridState,
    artistsListState: LazyListState,
    onConsumeJump: () -> Unit,
    onTabChange: (LibraryTab) -> Unit,
    onSortOrderChange: (TrackSortOrder) -> Unit,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSearchOpenChange: (Boolean) -> Unit,
    onClearSearchHistory: () -> Unit,
    onPickSystemFolder: () -> Unit,
    onRemoveSelectedFolder: (String) -> Unit,
    onPlayFromSource: (sourceKey: String, queueName: String, tracks: List<Track>, startIndex: Int, forceShuffle: Boolean?) -> Unit,
    onPlayInNewQueue: (queueName: String, tracks: List<Track>, forceShuffle: Boolean?) -> Unit,
    onPlayNext: (Track) -> Unit,
    onPlayNextList: (List<Track>) -> Unit,
    onAddToActiveQueue: (List<Track>) -> Unit,
    onAddToQueue: (Long, List<Track>) -> Unit,
    onCreateQueueAndAdd: (String, List<Track>) -> Unit,
    onAddToPlaylists: (Set<Long>, List<Track>) -> Unit,
    onRemoveFromPlaylists: (Set<Long>, List<Track>) -> Unit,
    onCreatePlaylistAndAdd: (String, List<Track>) -> Unit,
    onToggleFavorite: (Long) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val shareTitle = stringResource(R.string.action_share)
    val allSongsTitle = stringResource(R.string.playlists_smart_all)

    var showFolderPicker by remember { mutableStateOf(false) }
    var showSortDialog by remember { mutableStateOf(false) }
    var drillSourceKey by remember { mutableStateOf<String?>(null) }
    var drillTitle by remember { mutableStateOf<String?>(null) }
    var drillTracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var drillFilter by remember { mutableStateOf("") }

    // Multi-select state
    var selectionMode by remember { mutableStateOf(false) }
    var selectedTrackIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    // Hoisted dialogs stay mounted regardless of active view
    var actionTrack by remember { mutableStateOf<Track?>(null) }
    var infoTrack by remember { mutableStateOf<Track?>(null) }
    var actionGroup by remember { mutableStateOf<GroupActionContext?>(null) }
    var queuePickerTracks by remember { mutableStateOf<List<Track>?>(null) }
    var playlistPickerTracks by remember { mutableStateOf<List<Track>?>(null) }

    fun openAlbumJump(track: Track) {
        val key = LibraryGroupingHelper.albumGroupKey(track)
        val match = albums.firstOrNull { it.key == key }
        if (match != null) {
            onSearchOpenChange(false)
            onTabChange(LibraryTab.ALBUMS)
            drillSourceKey = "album:${match.key}"
            drillTitle = match.name
            drillTracks = match.tracks
            drillFilter = ""
        }
    }

    fun openArtistJump(track: Track) {
        val match = artists.firstOrNull { it.name.equals(track.artist, ignoreCase = true) }
        if (match != null) {
            onSearchOpenChange(false)
            onTabChange(LibraryTab.ARTISTS)
            drillSourceKey = "artist:${match.name}"
            drillTitle = match.name
            drillTracks = match.tracks
            drillFilter = ""
        }
    }

    fun openFolderJump(track: Track) {
        val match = folders.firstOrNull { it.path == track.folderPath }
        if (match != null) {
            onSearchOpenChange(false)
            onTabChange(LibraryTab.FOLDERS)
            drillSourceKey = "folder:${match.path}"
            drillTitle = match.name
            drillTracks = match.tracks
            drillFilter = ""
        }
    }

    // Consume external jump targets coming from PlayerScreen / QueueScreen
    LaunchedEffect(pendingJump, albums, artists, folders) {
        val jump = pendingJump ?: return@LaunchedEffect
        when (jump) {
            is LibraryJumpTarget.Album -> {
                val match = albums.firstOrNull { it.key == jump.albumKey }
                if (match != null) {
                    onSearchOpenChange(false)
                    onTabChange(LibraryTab.ALBUMS)
                    drillSourceKey = "album:${match.key}"
                    drillTitle = match.name
                    drillTracks = match.tracks
                    drillFilter = ""
                }
            }
            is LibraryJumpTarget.Artist -> {
                val match = artists.firstOrNull { it.name.equals(jump.artistName, ignoreCase = true) }
                if (match != null) {
                    onSearchOpenChange(false)
                    onTabChange(LibraryTab.ARTISTS)
                    drillSourceKey = "artist:${match.name}"
                    drillTitle = match.name
                    drillTracks = match.tracks
                    drillFilter = ""
                }
            }
            is LibraryJumpTarget.Folder -> {
                val match = folders.firstOrNull { it.path == jump.folderPath }
                if (match != null) {
                    onSearchOpenChange(false)
                    onTabChange(LibraryTab.FOLDERS)
                    drillSourceKey = "folder:${match.path}"
                    drillTitle = match.name
                    drillTracks = match.tracks
                    drillFilter = ""
                }
            }
        }
        selectionMode = false
        selectedTrackIds = emptySet()
        onConsumeJump()
    }

    val searchVisible = isSearchOpen || searchQuery.isNotEmpty()
    val activeSelectableTracks = remember(drillTitle, drillTracks, drillFilter, tracks) {
        if (drillTitle != null) {
            val q = drillFilter.trim().lowercase()
            if (q.isEmpty()) drillTracks
            else drillTracks.filter { it.title.lowercase().contains(q) || it.artist.lowercase().contains(q) }
        } else {
            tracks
        }
    }
    val selectedTracksList = remember(selectedTrackIds, activeSelectableTracks, allTracks) {
        val map = (activeSelectableTracks + allTracks).associateBy { it.id }
        selectedTrackIds.mapNotNull { map[it] }
    }

    fun exitSelectionMode() {
        selectionMode = false
        selectedTrackIds = emptySet()
    }

    fun toggleTrackSelection(track: Track) {
        val next = if (track.id in selectedTrackIds) selectedTrackIds - track.id else selectedTrackIds + track.id
        selectedTrackIds = next
        if (next.isEmpty()) selectionMode = false
    }

    fun toggleGroupSelection(groupTracks: List<Track>, startSelection: Boolean = false) {
        val ids = groupTracks.map { it.id }.toSet()
        if (ids.isEmpty()) return
        if (startSelection) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            selectionMode = true
            selectedTrackIds = selectedTrackIds + ids
            return
        }
        val allIn = ids.all { it in selectedTrackIds }
        val next = if (allIn) selectedTrackIds - ids else selectedTrackIds + ids
        selectedTrackIds = next
        if (next.isEmpty()) selectionMode = false
    }

    BackHandler(enabled = selectionMode || drillTitle != null || searchVisible) {
        when {
            selectionMode -> exitSelectionMode()
            drillTitle != null -> {
                drillSourceKey = null
                drillTitle = null
                drillTracks = emptyList()
                drillFilter = ""
            }
            searchVisible -> onSearchOpenChange(false)
        }
    }

    val searchSourceName = if (searchQuery.isNotBlank()) {
        stringResource(R.string.queue_source_search, searchQuery.trim())
    } else {
        allSongsTitle
    }
    val songsSourceKey = if (searchQuery.isNotBlank()) "search:${searchQuery.trim().lowercase()}" else "songs:all"

    Column(modifier = Modifier.fillMaxSize()) {
        // Header: MultiSelect bar OR Search bar OR Title / Drill-down bar
        if (selectionMode) {
            val allSelected = activeSelectableTracks.isNotEmpty() &&
                activeSelectableTracks.all { it.id in selectedTrackIds }
            MultiSelectTopBar(
                selectedCount = selectedTrackIds.size,
                allSelected = allSelected,
                onClose = ::exitSelectionMode,
                onToggleSelectAll = {
                    selectedTrackIds = if (allSelected) {
                        emptySet()
                    } else {
                        activeSelectableTracks.map { it.id }.toSet()
                    }
                }
            )
        } else if (searchVisible && drillTitle == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { onSearchOpenChange(false) }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.library_close_search))
                }
                TextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text(stringResource(R.string.library_search_placeholder)) },
                    singleLine = true,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = MaterialTheme.colorScheme.primary,
                        unfocusedIndicatorColor = MaterialTheme.colorScheme.outline
                    ),
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.library_clear_search))
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
            if (searchQuery.isNotEmpty()) {
                Text(
                    text = pluralStringResource(R.plurals.search_results_count, tracks.size, tracks.size, searchQuery),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }
        } else {
            val defaultFolderTitle = stringResource(R.string.library_folder_default_title)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (drillTitle != null) {
                    IconButton(onClick = {
                        drillSourceKey = null
                        drillTitle = null
                        drillTracks = emptyList()
                        drillFilter = ""
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = drillTitle ?: "",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val dur = remember(drillTracks) { drillTracks.sumOf { it.durationMs } }
                        val songCountLabel = pluralStringResource(R.plurals.song_count, drillTracks.size, drillTracks.size)
                        Text(
                            text = "$songCountLabel  ·  ${formatTotalDuration(dur)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = {
                            actionGroup = GroupActionContext(
                                sourceKey = drillSourceKey ?: "group:${drillTitle ?: defaultFolderTitle}",
                                name = drillTitle ?: defaultFolderTitle,
                                tracks = drillTracks
                            )
                        }
                    ) {
                        Icon(Icons.Rounded.MoreHoriz, contentDescription = stringResource(R.string.library_folder_options))
                    }
                } else {
                    Text(
                        text = stringResource(R.string.library_title),
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.weight(1f)
                    )
                    if (hasPermission && selectedFolderPaths.isNotEmpty()) {
                        IconButton(onClick = { showSortDialog = true }) {
                            Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = stringResource(R.string.action_sort))
                        }
                    }
                    if (hasPermission) {
                        IconButton(onClick = { showFolderPicker = true }) {
                            Icon(
                                imageVector = Icons.Rounded.CreateNewFolder,
                                contentDescription = stringResource(R.string.library_choose_music_folders),
                                tint = if (selectedFolderPaths.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    IconButton(onClick = { onSearchOpenChange(true) }) {
                        Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.action_search))
                    }
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.action_refresh_library))
                    }
                }
            }
        }

        // Main body
        Box(modifier = Modifier.weight(1f)) {
            when {
                !hasPermission -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp, vertical = 40.dp),
                        verticalArrangement = Arrangement.Top,
                        horizontalAlignment = Alignment.Start
                    ) {
                        Text(
                            text = stringResource(R.string.library_permission_title),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.library_permission_desc),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Button(onClick = onRequestPermission, shape = MaterialTheme.shapes.medium) {
                            Text(stringResource(R.string.library_permission_allow))
                        }
                    }
                }

                selectedFolderPaths.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp, vertical = 32.dp),
                        verticalArrangement = Arrangement.Top,
                        horizontalAlignment = Alignment.Start
                    ) {
                        Text(
                            text = stringResource(R.string.library_empty_folder_title),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.library_empty_folder_desc),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Button(
                            onClick = onPickSystemFolder,
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Text(stringResource(R.string.library_select_device_folder))
                        }
                    }
                }

                drillTitle != null -> {
                    val drillListState = remember(drillTitle) { LazyListState() }
                    val currentSourceKey = drillSourceKey ?: "group:${drillTitle}"
                    val currentSourceName = drillTitle ?: allSongsTitle
                    Column(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.weight(1f)) {
                            TrackListContent(
                                tracks = activeSelectableTracks,
                                currentTrackId = currentTrackId,
                                favoriteIds = favoriteIds,
                                selectionMode = selectionMode,
                                selectedIds = selectedTrackIds,
                                listState = drillListState,
                                onTrackClick = { idx, track ->
                                    if (selectionMode) {
                                        toggleTrackSelection(track)
                                    } else {
                                        onPlayFromSource(currentSourceKey, currentSourceName, activeSelectableTracks, idx, null)
                                    }
                                },
                                onTrackLongClick = { track ->
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    selectionMode = true
                                    selectedTrackIds = selectedTrackIds + track.id
                                },
                                onMoreClick = { actionTrack = it }
                            )
                        }
                        if (!selectionMode) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            OutlinedTextField(
                                value = drillFilter,
                                onValueChange = { drillFilter = it },
                                placeholder = { Text(stringResource(R.string.library_search_in_list)) },
                                singleLine = true,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                trailingIcon = {
                                    if (drillFilter.isNotEmpty()) {
                                        IconButton(onClick = { drillFilter = "" }) {
                                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_clear))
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
                }

                searchVisible && searchQuery.isEmpty() -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (searchHistory.isEmpty()) {
                            EmptyLibraryState(stringResource(R.string.library_search_empty_hint))
                        } else {
                            LazyColumn(modifier = Modifier.weight(1f)) {
                                items(searchHistory, key = { it }) { pastQuery ->
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onSearchChange(pastQuery) }
                                                .padding(horizontal = 16.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.History,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(modifier = Modifier.width(16.dp))
                                            Text(
                                                text = pastQuery,
                                                style = MaterialTheme.typography.bodyLarge,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                OutlinedButton(
                                    onClick = onClearSearchHistory,
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text(stringResource(R.string.library_clear_search_history))
                                }
                            }
                        }
                    }
                }

                else -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (!selectionMode) {
                            TabRow(
                                selectedTabIndex = selectedTab.ordinal,
                                containerColor = MaterialTheme.colorScheme.background,
                                contentColor = MaterialTheme.colorScheme.primary
                            ) {
                                LibraryTab.entries.forEach { tab ->
                                    Tab(
                                        selected = selectedTab == tab,
                                        onClick = { onTabChange(tab) },
                                        text = {
                                            Text(
                                                text = stringResource(tab.labelRes),
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        when (selectedTab) {
                            LibraryTab.SONGS -> TrackListContent(
                                tracks = tracks,
                                currentTrackId = currentTrackId,
                                favoriteIds = favoriteIds,
                                selectionMode = selectionMode,
                                selectedIds = selectedTrackIds,
                                listState = songsListState,
                                onTrackClick = { idx, track ->
                                    if (selectionMode) {
                                        toggleTrackSelection(track)
                                    } else {
                                        onPlayFromSource(songsSourceKey, searchSourceName, tracks, idx, null)
                                    }
                                },
                                onTrackLongClick = { track ->
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    selectionMode = true
                                    selectedTrackIds = selectedTrackIds + track.id
                                },
                                onMoreClick = { actionTrack = it }
                            )
                            LibraryTab.FOLDERS -> {
                                if (folders.isEmpty()) {
                                    EmptyLibraryState(stringResource(R.string.library_empty_folders))
                                } else {
                                    val totalDurationMs = remember(tracks) { tracks.sumOf { it.durationMs } }
                                    val internalStorageLabel = stringResource(R.string.library_internal_storage)
                                    val allFoldersTitle = stringResource(R.string.library_all_folders_title)
                                    val rootSummary = remember(selectedFolderPaths, internalStorageLabel) {
                                        selectedFolderPaths.firstOrNull()
                                            ?.replace("/storage/emulated/0", internalStorageLabel)
                                            ?.replace("/", " > ") ?: ""
                                    }
                                    val foldersCountLabel = pluralStringResource(R.plurals.folder_count, folders.size, folders.size)
                                    val tracksCountLabel = pluralStringResource(R.plurals.song_count, tracks.size, tracks.size)
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                if (rootSummary.isNotEmpty()) {
                                                    Text(
                                                        text = rootSummary,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                }
                                                Text(
                                                    text = stringResource(
                                                        R.string.library_folders_summary,
                                                        foldersCountLabel,
                                                        tracksCountLabel,
                                                        formatTotalDuration(totalDurationMs)
                                                    ),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    actionGroup = GroupActionContext("songs:all", allFoldersTitle, tracks)
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.MoreHoriz,
                                                    contentDescription = stringResource(R.string.library_all_folders_options)
                                                )
                                            }
                                        }
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                        Box(modifier = Modifier.weight(1f)) {
                                            LazyColumn(state = foldersListState, modifier = Modifier.fillMaxSize()) {
                                                items(folders, key = { it.path }, contentType = { "folder" }) { folder ->
                                                    val folderSelected = selectionMode &&
                                                        folder.tracks.isNotEmpty() &&
                                                        folder.tracks.all { it.id in selectedTrackIds }
                                                    FolderItemRow(
                                                        folder = folder,
                                                        selectionMode = selectionMode,
                                                        isSelected = folderSelected,
                                                        onClick = {
                                                            if (selectionMode) {
                                                                toggleGroupSelection(folder.tracks)
                                                            } else {
                                                                drillSourceKey = "folder:${folder.path}"
                                                                drillTitle = folder.name
                                                                drillTracks = folder.tracks
                                                                drillFilter = ""
                                                            }
                                                        },
                                                        onLongClick = {
                                                            toggleGroupSelection(folder.tracks, startSelection = true)
                                                        },
                                                        onMoreClick = {
                                                            actionGroup = GroupActionContext(
                                                                sourceKey = "folder:${folder.path}",
                                                                name = folder.name,
                                                                tracks = folder.tracks
                                                            )
                                                        }
                                                    )
                                                }
                                            }
                                            FastScrollbar(
                                                listState = foldersListState,
                                                totalItems = folders.size,
                                                sectionLabel = { idx -> folders.getOrNull(idx)?.name?.firstOrNull()?.uppercase() ?: "" },
                                                modifier = Modifier.align(Alignment.CenterEnd)
                                            )
                                        }
                                    }
                                }
                            }
                            LibraryTab.ALBUMS -> {
                                if (albums.isEmpty()) {
                                    EmptyLibraryState(stringResource(R.string.library_empty_albums))
                                } else {
                                    LazyVerticalGrid(
                                        state = albumsGridState,
                                        columns = GridCells.Fixed(3),
                                        contentPadding = PaddingValues(10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        items(albums, key = { it.key }, contentType = { "album_grid" }) { album ->
                                            val albumSelected = selectionMode &&
                                                album.tracks.isNotEmpty() &&
                                                album.tracks.all { it.id in selectedTrackIds }
                                            AlbumGridTile(
                                                album = album,
                                                selectionMode = selectionMode,
                                                isSelected = albumSelected,
                                                onClick = {
                                                    if (selectionMode) {
                                                        toggleGroupSelection(album.tracks)
                                                    } else {
                                                        drillSourceKey = "album:${album.key}"
                                                        drillTitle = album.name
                                                        drillTracks = album.tracks
                                                        drillFilter = ""
                                                    }
                                                },
                                                onLongClick = {
                                                    toggleGroupSelection(album.tracks, startSelection = true)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                            LibraryTab.ARTISTS -> {
                                if (artists.isEmpty()) {
                                    EmptyLibraryState(stringResource(R.string.library_empty_artists))
                                } else {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        LazyColumn(state = artistsListState, modifier = Modifier.fillMaxSize()) {
                                            items(artists, key = { it.name }, contentType = { "artist" }) { artist ->
                                                val artistSelected = selectionMode &&
                                                    artist.tracks.isNotEmpty() &&
                                                    artist.tracks.all { it.id in selectedTrackIds }
                                                GroupRow(
                                                    title = artist.name,
                                                    subtitle = pluralStringResource(R.plurals.song_count, artist.tracks.size, artist.tracks.size),
                                                    selectionMode = selectionMode,
                                                    isSelected = artistSelected,
                                                    icon = {
                                                        Icon(
                                                            Icons.Rounded.Person,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    },
                                                    onClick = {
                                                        if (selectionMode) {
                                                            toggleGroupSelection(artist.tracks)
                                                        } else {
                                                            drillSourceKey = "artist:${artist.name}"
                                                            drillTitle = artist.name
                                                            drillTracks = artist.tracks
                                                            drillFilter = ""
                                                        }
                                                    },
                                                    onLongClick = {
                                                        toggleGroupSelection(artist.tracks, startSelection = true)
                                                    },
                                                    onMoreClick = {
                                                        actionGroup = GroupActionContext(
                                                            sourceKey = "artist:${artist.name}",
                                                            name = artist.name,
                                                            tracks = artist.tracks
                                                        )
                                                    }
                                                )
                                            }
                                        }
                                        FastScrollbar(
                                            listState = artistsListState,
                                            totalItems = artists.size,
                                            sectionLabel = { idx -> artists.getOrNull(idx)?.name?.firstOrNull()?.uppercase() ?: "" },
                                            modifier = Modifier.align(Alignment.CenterEnd)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (selectionMode) {
            MultiSelectBottomActions(
                enabled = selectedTracksList.isNotEmpty(),
                onPlayNext = {
                    onPlayNextList(selectedTracksList)
                    exitSelectionMode()
                },
                onAddToQueue = {
                    queuePickerTracks = selectedTracksList
                    exitSelectionMode()
                },
                onManagePlaylists = {
                    playlistPickerTracks = selectedTracksList
                    exitSelectionMode()
                },
                onShare = {
                    shareTracks(context, selectedTracksList, shareTitle)
                    exitSelectionMode()
                }
            )
        }
    }

    // --- Hoisted dialogs ---

    actionTrack?.let { selected ->
        val isFav = selected.id in favoriteIds
        AlertDialog(
            onDismissRequest = { actionTrack = null },
            title = {
                Text(
                    text = selected.title,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconActionRow(Icons.Rounded.SkipNext, stringResource(R.string.library_play_next)) {
                        actionTrack = null
                        onPlayNext(selected)
                    }
                    IconActionRow(Icons.Rounded.AddToQueue, stringResource(R.string.library_add_to_current_queue)) {
                        actionTrack = null
                        onAddToActiveQueue(listOf(selected))
                    }
                    IconActionRow(Icons.AutoMirrored.Rounded.QueueMusic, stringResource(R.string.library_add_to_queue_ellipsis)) {
                        actionTrack = null
                        queuePickerTracks = listOf(selected)
                    }
                    IconActionRow(Icons.AutoMirrored.Rounded.PlaylistAdd, stringResource(R.string.library_manage_playlists_ellipsis)) {
                        actionTrack = null
                        playlistPickerTracks = listOf(selected)
                    }
                    IconActionRow(
                        if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        stringResource(if (isFav) R.string.action_remove_favorite else R.string.action_add_favorite)
                    ) {
                        actionTrack = null
                        onToggleFavorite(selected.id)
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    IconActionRow(Icons.Rounded.Album, stringResource(R.string.action_go_to_album)) {
                        actionTrack = null
                        openAlbumJump(selected)
                    }
                    IconActionRow(Icons.Rounded.Person, stringResource(R.string.action_go_to_artist)) {
                        actionTrack = null
                        openArtistJump(selected)
                    }
                    IconActionRow(Icons.Outlined.Folder, stringResource(R.string.action_go_to_folder)) {
                        actionTrack = null
                        openFolderJump(selected)
                    }
                    IconActionRow(Icons.Rounded.Info, stringResource(R.string.track_info_title)) {
                        actionTrack = null
                        infoTrack = selected
                    }
                    IconActionRow(Icons.Rounded.Share, shareTitle) {
                        actionTrack = null
                        shareTracks(context, listOf(selected), shareTitle)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { actionTrack = null }) { Text(stringResource(R.string.action_close)) }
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

    actionGroup?.let { group ->
        AlertDialog(
            onDismissRequest = { actionGroup = null },
            title = {
                Column {
                    Text(
                        text = group.name,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = pluralStringResource(R.plurals.group_options_subtitle, group.tracks.size, group.tracks.size),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconActionRow(Icons.Rounded.Shuffle, stringResource(R.string.library_shuffle_and_play)) {
                        actionGroup = null
                        onPlayFromSource(group.sourceKey, group.name, group.tracks, 0, true)
                    }
                    IconActionRow(Icons.Rounded.PlayArrow, stringResource(R.string.action_play)) {
                        actionGroup = null
                        onPlayFromSource(group.sourceKey, group.name, group.tracks, 0, false)
                    }
                    IconActionRow(Icons.Rounded.QueuePlayNext, stringResource(R.string.library_play_in_new_queue)) {
                        actionGroup = null
                        onPlayInNewQueue(group.name, group.tracks, null)
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    IconActionRow(Icons.Rounded.SkipNext, stringResource(R.string.library_play_next)) {
                        actionGroup = null
                        onPlayNextList(group.tracks)
                    }
                    IconActionRow(Icons.Rounded.AddToQueue, stringResource(R.string.library_add_to_current_queue)) {
                        actionGroup = null
                        onAddToActiveQueue(group.tracks)
                    }
                    IconActionRow(Icons.AutoMirrored.Rounded.QueueMusic, stringResource(R.string.library_add_to_queue_ellipsis)) {
                        actionGroup = null
                        queuePickerTracks = group.tracks
                    }
                    IconActionRow(Icons.AutoMirrored.Rounded.PlaylistAdd, stringResource(R.string.library_manage_playlists_ellipsis)) {
                        actionGroup = null
                        playlistPickerTracks = group.tracks
                    }
                    IconActionRow(Icons.Rounded.CheckBox, stringResource(R.string.library_select_all_group_songs)) {
                        actionGroup = null
                        drillSourceKey = group.sourceKey
                        drillTitle = group.name
                        drillTracks = group.tracks
                        drillFilter = ""
                        selectionMode = true
                        selectedTrackIds = group.tracks.map { it.id }.toSet()
                    }
                    IconActionRow(Icons.Rounded.Share, shareTitle) {
                        actionGroup = null
                        shareTracks(context, group.tracks, shareTitle)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { actionGroup = null }) { Text(stringResource(R.string.action_close)) }
            }
        )
    }

    if (showSortDialog) {
        AlertDialog(
            onDismissRequest = { showSortDialog = false },
            title = { Text(stringResource(R.string.library_sort_title)) },
            text = {
                Column {
                    TrackSortOrder.entries.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showSortDialog = false
                                    onSortOrderChange(option)
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = sortOrder == option,
                                onClick = {
                                    showSortDialog = false
                                    onSortOrderChange(option)
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = option.localizedLabel(), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSortDialog = false }) { Text(stringResource(R.string.action_close)) }
            }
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

    if (showFolderPicker) {
        FolderSelectorDialog(
            selectedPaths = selectedFolderPaths,
            allTracks = allTracks,
            onPickSystemFolder = {
                showFolderPicker = false
                onPickSystemFolder()
            },
            onRemoveFolder = onRemoveSelectedFolder,
            onDismiss = { showFolderPicker = false }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderItemRow(
    folder: FolderGroup,
    selectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMoreClick: () -> Unit
) {
    val bg = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f) else Color.Transparent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bg)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = 18.dp, end = 24.dp, top = 12.dp, bottom = 12.dp),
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
        Icon(
            imageVector = Icons.Outlined.Folder,
            contentDescription = null,
            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(26.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = folder.name,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = pluralStringResource(R.plurals.song_count, folder.tracks.size, folder.tracks.size),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (!selectionMode) {
            IconButton(onClick = onMoreClick) {
                Icon(
                    imageVector = Icons.Rounded.MoreHoriz,
                    contentDescription = stringResource(R.string.library_folder_options),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlbumGridTile(
    album: AlbumGroup,
    selectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val context = LocalContext.current
    val coverReq = album.coverArtRequest
    val request = remember(coverReq) {
        ImageRequest.Builder(context)
            .data(coverReq)
            .size(300)
            .crossfade(false)
            .build()
    }
    val shape = RoundedCornerShape(8.dp)
    val borderColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor), shape)
            .background(
                if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                else MaterialTheme.colorScheme.surfaceContainerLow
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(32.dp)
            )
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            if (selectionMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                        .padding(2.dp)
                ) {
                    Icon(
                        imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(
                text = album.name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = album.artist,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun IconActionRow(icon: ImageVector, label: String, onClick: () -> Unit) {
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

@Composable
private fun TrackListContent(
    tracks: List<Track>,
    currentTrackId: Long?,
    favoriteIds: Set<Long>,
    selectionMode: Boolean,
    selectedIds: Set<Long>,
    listState: LazyListState,
    onTrackClick: (Int, Track) -> Unit,
    onTrackLongClick: (Track) -> Unit,
    onMoreClick: (Track) -> Unit
) {
    if (tracks.isEmpty()) {
        EmptyLibraryState(stringResource(R.string.library_empty_tracks))
        return
    }
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
            itemsIndexed(
                items = tracks,
                key = { _, track -> track.id },
                contentType = { _, _ -> "track" }
            ) { index, track ->
                TrackRow(
                    track = track,
                    isCurrent = track.id == currentTrackId,
                    isFavorite = track.id in favoriteIds,
                    selectionMode = selectionMode,
                    isSelected = track.id in selectedIds,
                    onClick = { onTrackClick(index, track) },
                    onLongClick = { onTrackLongClick(track) },
                    onMoreClick = { onMoreClick(track) }
                )
            }
        }
        FastScrollbar(
            listState = listState,
            totalItems = tracks.size,
            sectionLabel = { idx ->
                val ch = tracks.getOrNull(idx)?.title?.trim()?.firstOrNull()
                if (ch != null && ch.isLetter()) ch.uppercase() else "#"
            },
            modifier = Modifier.align(Alignment.CenterEnd)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GroupRow(
    title: String,
    subtitle: String,
    selectionMode: Boolean,
    isSelected: Boolean,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMoreClick: () -> Unit
) {
    val bg = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f) else Color.Transparent
    Column(modifier = Modifier.fillMaxWidth().background(bg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(start = 16.dp, end = 24.dp, top = 12.dp, bottom = 12.dp),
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
            icon()
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!selectionMode) {
                IconButton(onClick = onMoreClick) {
                    Icon(
                        imageVector = Icons.Rounded.MoreHoriz,
                        contentDescription = stringResource(R.string.action_options),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(start = 60.dp, end = 20.dp),
            color = MaterialTheme.colorScheme.outlineVariant
        )
    }
}

@Composable
private fun EmptyLibraryState(message: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Top,
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
