package com.znk.offvocal.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.znk.offvocal.R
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
import com.znk.offvocal.ui.components.SimpleChoiceDialog
import com.znk.offvocal.ui.components.TrackInfoDialog
import com.znk.offvocal.ui.components.TrackRow
import com.znk.offvocal.ui.components.formatTotalDuration
import com.znk.offvocal.ui.localizedLabel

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
    searchHistory: List<String>,
    sortOrder: TrackSortOrder,
    currentTrackId: Long?,
    searchQuery: String,
    isSearchOpen: Boolean,
    selectedTab: LibraryTab,
    songsListState: LazyListState,
    foldersListState: LazyListState,
    albumsGridState: LazyGridState,
    artistsListState: LazyListState,
    onTabChange: (LibraryTab) -> Unit,
    onSortOrderChange: (TrackSortOrder) -> Unit,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSearchOpenChange: (Boolean) -> Unit,
    onClearSearchHistory: () -> Unit,
    onPickSystemFolder: () -> Unit,
    onRemoveSelectedFolder: (String) -> Unit,
    onPlayList: (List<Track>, Int) -> Unit,
    onPlayListShuffled: (List<Track>) -> Unit,
    onPlayNext: (Track) -> Unit,
    onPlayNextList: (List<Track>) -> Unit,
    onAddToQueue: (Long, List<Track>) -> Unit,
    onAddToPlaylist: (Long, List<Track>) -> Unit
) {
    var showFolderPicker by remember { mutableStateOf(false) }
    var showSortDialog by remember { mutableStateOf(false) }
    var drillTitle by remember { mutableStateOf<String?>(null) }
    var drillTracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var drillFilter by remember { mutableStateOf("") }

    // Hoisted dialogs stay mounted regardless of active view (no early returns before them)
    var actionTrack by remember { mutableStateOf<Track?>(null) }
    var infoTrack by remember { mutableStateOf<Track?>(null) }
    var actionGroup by remember { mutableStateOf<Pair<String, List<Track>>?>(null) }
    var queuePickerTracks by remember { mutableStateOf<List<Track>?>(null) }
    var playlistPickerTracks by remember { mutableStateOf<List<Track>?>(null) }

    val searchVisible = isSearchOpen || searchQuery.isNotEmpty()

    BackHandler(enabled = drillTitle != null || searchVisible) {
        if (drillTitle != null) {
            drillTitle = null
            drillTracks = emptyList()
            drillFilter = ""
        } else if (searchVisible) {
            onSearchOpenChange(false)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header or clean underlined search bar
        if (searchVisible && drillTitle == null) {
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
                    IconButton(onClick = { actionGroup = (drillTitle ?: defaultFolderTitle) to drillTracks }) {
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

        // Main body uses structured `when` (no early return!) so all dialogs below always compose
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
                val filteredDrill = remember(drillTracks, drillFilter) {
                    val q = drillFilter.trim().lowercase()
                    if (q.isEmpty()) drillTracks
                    else drillTracks.filter {
                        it.title.lowercase().contains(q) || it.artist.lowercase().contains(q)
                    }
                }
                val drillListState = remember(drillTitle) { LazyListState() }
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.weight(1f)) {
                        TrackListContent(
                            tracks = filteredDrill,
                            currentTrackId = currentTrackId,
                            listState = drillListState,
                            onPlayList = onPlayList,
                            onMoreClick = { actionTrack = it }
                        )
                    }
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

                when (selectedTab) {
                    LibraryTab.SONGS -> TrackListContent(
                        tracks = tracks,
                        currentTrackId = currentTrackId,
                        listState = songsListState,
                        onPlayList = onPlayList,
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
                                    IconButton(onClick = { actionGroup = allFoldersTitle to tracks }) {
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
                                            FolderItemRow(
                                                folder = folder,
                                                onClick = {
                                                    drillTitle = folder.name
                                                    drillTracks = folder.tracks
                                                    drillFilter = ""
                                                },
                                                onMoreClick = { actionGroup = folder.name to folder.tracks }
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
                                items(albums, key = { it.id }, contentType = { "album_grid" }) { album ->
                                    AlbumGridTile(
                                        album = album,
                                        onClick = {
                                            drillTitle = album.name
                                            drillTracks = album.tracks
                                            drillFilter = ""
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
                                        GroupRow(
                                            title = artist.name,
                                            subtitle = pluralStringResource(R.plurals.song_count, artist.tracks.size, artist.tracks.size),
                                            icon = {
                                                Icon(
                                                    Icons.Rounded.Person,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            },
                                            onClick = {
                                                drillTitle = artist.name
                                                drillTracks = artist.tracks
                                                drillFilter = ""
                                            },
                                            onMoreClick = { actionGroup = artist.name to artist.tracks }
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

    // --- All hoisted dialogs ALWAYS reachable regardless of drill-down or search state ---

    actionTrack?.let { selected ->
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
                    IconActionRow(Icons.AutoMirrored.Rounded.QueueMusic, stringResource(R.string.library_add_to_queue_ellipsis)) {
                        actionTrack = null
                        queuePickerTracks = listOf(selected)
                    }
                    IconActionRow(Icons.AutoMirrored.Rounded.PlaylistAdd, stringResource(R.string.library_add_to_playlist_ellipsis)) {
                        actionTrack = null
                        playlistPickerTracks = listOf(selected)
                    }
                    IconActionRow(Icons.Rounded.Info, stringResource(R.string.track_info_title)) {
                        actionTrack = null
                        infoTrack = selected
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { actionTrack = null }) { Text(stringResource(R.string.action_close)) }
            }
        )
    }

    infoTrack?.let { target ->
        TrackInfoDialog(
            track = target,
            onDismiss = { infoTrack = null }
        )
    }

    actionGroup?.let { (groupName, groupTracks) ->
        AlertDialog(
            onDismissRequest = { actionGroup = null },
            title = {
                Column {
                    Text(
                        text = groupName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = pluralStringResource(R.plurals.group_options_subtitle, groupTracks.size, groupTracks.size),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconActionRow(Icons.Rounded.Shuffle, stringResource(R.string.library_shuffle_and_play)) {
                        actionGroup = null
                        onPlayListShuffled(groupTracks)
                    }
                    IconActionRow(Icons.Rounded.PlayArrow, stringResource(R.string.action_play)) {
                        actionGroup = null
                        onPlayList(groupTracks, 0)
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    IconActionRow(Icons.Rounded.SkipNext, stringResource(R.string.library_play_next)) {
                        actionGroup = null
                        onPlayNextList(groupTracks)
                    }
                    IconActionRow(Icons.AutoMirrored.Rounded.QueueMusic, stringResource(R.string.library_add_to_queue_ellipsis)) {
                        actionGroup = null
                        queuePickerTracks = groupTracks
                    }
                    IconActionRow(Icons.AutoMirrored.Rounded.PlaylistAdd, stringResource(R.string.library_add_to_playlists_ellipsis)) {
                        actionGroup = null
                        playlistPickerTracks = groupTracks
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
        SimpleChoiceDialog(
            title = stringResource(R.string.library_add_to_queue_title),
            options = queues.map { it.id to "${it.name} (${it.trackCount})" },
            emptyMessage = stringResource(R.string.library_no_queues_available),
            onDismiss = { queuePickerTracks = null },
            onSelect = { qId ->
                queuePickerTracks = null
                onAddToQueue(qId, targets)
            }
        )
    }

    playlistPickerTracks?.let { targets ->
        SimpleChoiceDialog(
            title = stringResource(R.string.library_add_to_playlist_title),
            options = playlists.map { it.id to "${it.name} (${it.trackCount})" },
            emptyMessage = stringResource(R.string.library_create_playlist_first),
            onDismiss = { playlistPickerTracks = null },
            onSelect = { pId ->
                playlistPickerTracks = null
                onAddToPlaylist(pId, targets)
            }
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

@Composable
private fun FolderItemRow(
    folder: FolderGroup,
    onClick: () -> Unit,
    onMoreClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 18.dp, end = 24.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.Folder,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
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
        IconButton(onClick = onMoreClick) {
            Icon(
                imageVector = Icons.Rounded.MoreHoriz,
                contentDescription = stringResource(R.string.library_folder_options),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AlbumGridTile(
    album: AlbumGroup,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val request = remember(album.albumArtUri) {
        ImageRequest.Builder(context)
            .data(album.albumArtUri)
            .size(300)
            .crossfade(false)
            .build()
    }
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onClick)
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
                text = pluralStringResource(R.plurals.song_count, album.tracks.size, album.tracks.size),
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
private fun TrackListContent(
    tracks: List<Track>,
    currentTrackId: Long?,
    listState: LazyListState,
    onPlayList: (List<Track>, Int) -> Unit,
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
                    onClick = { onPlayList(tracks, index) },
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

@Composable
private fun GroupRow(
    title: String,
    subtitle: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    onMoreClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(start = 16.dp, end = 24.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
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
            IconButton(onClick = onMoreClick) {
                Icon(
                    imageVector = Icons.Rounded.MoreHoriz,
                    contentDescription = stringResource(R.string.action_options),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
