package com.znk.offvocal.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddToQueue
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.znk.offvocal.R
import com.znk.offvocal.domain.model.PlaylistSummary
import com.znk.offvocal.domain.model.QueueSummary
import com.znk.offvocal.domain.model.Track
import com.znk.offvocal.ui.components.AlbumArtThumb
import com.znk.offvocal.ui.components.PlaylistMembershipDialog
import com.znk.offvocal.ui.components.QueuePickerDialog
import com.znk.offvocal.ui.components.TextInputDialog
import com.znk.offvocal.ui.components.TrackInfoDialog
import com.znk.offvocal.ui.components.formatDuration
import com.znk.offvocal.ui.components.shareTracks
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

private data class SmartPlaylistSpec(
    val sourceKey: String,
    val title: String,
    val tracks: List<Track>
)

@Composable
fun PlaylistsScreen(
    playlists: List<PlaylistSummary>,
    playlistMemberships: Map<Long, Set<Long>>,
    queues: List<QueueSummary>,
    libraryTracks: List<Track>,
    favoriteTracks: List<Track>,
    mostPlayedTracks: List<Track>,
    recentlyPlayedTracks: List<Track>,
    favoriteIds: Set<Long>,
    observeTracks: (Long) -> Flow<List<Pair<Long, Track>>>,
    onCreatePlaylist: (String) -> Unit,
    onRenamePlaylist: (Long, String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onPlayPlaylist: (Long, String, Int, Boolean?) -> Unit,
    onPlayFromSource: (sourceKey: String, queueName: String, tracks: List<Track>, startIndex: Int, forceShuffle: Boolean?) -> Unit,
    onPlayNextTracks: (List<Track>) -> Unit,
    onAddToActiveQueue: (List<Track>) -> Unit,
    onAddToQueue: (Long, List<Track>) -> Unit,
    onCreateQueueAndAdd: (String, List<Track>) -> Unit,
    onAddToPlaylists: (Set<Long>, List<Track>) -> Unit,
    onRemoveFromPlaylists: (Set<Long>, List<Track>) -> Unit,
    onCreatePlaylistAndAdd: (String, List<Track>) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onRemoveItem: (Long) -> Unit,
    onMoveItem: (Long, Int, Int) -> Unit,
    onOpenStats: () -> Unit,
    onImportM3u: () -> Unit,
    onExportPlaylistM3u: (PlaylistSummary) -> Unit
) {
    val context = LocalContext.current
    val shareTitle = stringResource(R.string.action_share)

    var selectedPlaylist by remember { mutableStateOf<PlaylistSummary?>(null) }
    var smartDetailKey by remember { mutableStateOf<String?>(null) }
    var searchFilter by remember { mutableStateOf("") }
    var detailSearch by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<PlaylistSummary?>(null) }
    var actionPlaylist by remember { mutableStateOf<PlaylistSummary?>(null) }
    var actionSmart by remember { mutableStateOf<SmartPlaylistSpec?>(null) }
    var actionTrackItem by remember { mutableStateOf<Pair<Long?, Track>?>(null) }
    var infoTrack by remember { mutableStateOf<Track?>(null) }
    var playlistPickerTracks by remember { mutableStateOf<List<Track>?>(null) }
    var queuePickerTracks by remember { mutableStateOf<List<Track>?>(null) }

    val recentlyAdded = remember(libraryTracks) {
        libraryTracks.sortedByDescending { it.dateAddedSec }.take(50)
    }

    val smartFavTitle = stringResource(R.string.playlists_smart_favorites)
    val smartMostTitle = stringResource(R.string.playlists_smart_most_played)
    val smartRecentPlayedTitle = stringResource(R.string.playlists_smart_recently_played)
    val smartRecentAddedTitle = stringResource(R.string.playlists_smart_recent)
    val smartAllTitle = stringResource(R.string.playlists_smart_all)

    val smartMap = remember(
        favoriteTracks, mostPlayedTracks, recentlyPlayedTracks, recentlyAdded, libraryTracks,
        smartFavTitle, smartMostTitle, smartRecentPlayedTitle, smartRecentAddedTitle, smartAllTitle
    ) {
        mapOf(
            "smart:favorites" to SmartPlaylistSpec("smart:favorites", smartFavTitle, favoriteTracks),
            "smart:most_played" to SmartPlaylistSpec("smart:most_played", smartMostTitle, mostPlayedTracks),
            "smart:recently_played" to SmartPlaylistSpec("smart:recently_played", smartRecentPlayedTitle, recentlyPlayedTracks),
            "smart:recently_added" to SmartPlaylistSpec("smart:recently_added", smartRecentAddedTitle, recentlyAdded),
            "songs:all" to SmartPlaylistSpec("songs:all", smartAllTitle, libraryTracks)
        )
    }

    BackHandler(enabled = selectedPlaylist != null || smartDetailKey != null) {
        selectedPlaylist = null
        smartDetailKey = null
        detailSearch = ""
    }

    val activeSmart = smartDetailKey?.let { smartMap[it] }
    val activeDetail = selectedPlaylist

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            activeSmart != null -> {
                val filteredList = remember(activeSmart.tracks, detailSearch) {
                    val q = detailSearch.trim().lowercase()
                    if (q.isEmpty()) activeSmart.tracks
                    else activeSmart.tracks.filter {
                        it.title.lowercase().contains(q) || it.artist.lowercase().contains(q)
                    }
                }
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp, end = 8.dp, top = 10.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { smartDetailKey = null; detailSearch = "" }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeSmart.title,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = pluralStringResource(R.plurals.song_count, activeSmart.tracks.size, activeSmart.tracks.size),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (activeSmart.tracks.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    onPlayFromSource(activeSmart.sourceKey, activeSmart.title, activeSmart.tracks, 0, true)
                                }
                            ) {
                                Icon(Icons.Rounded.Shuffle, contentDescription = stringResource(R.string.playlists_play_shuffled))
                            }
                            IconButton(
                                onClick = {
                                    onPlayFromSource(activeSmart.sourceKey, activeSmart.title, activeSmart.tracks, 0, false)
                                }
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = stringResource(R.string.playlists_play_all))
                            }
                            IconButton(onClick = { actionSmart = activeSmart }) {
                                Icon(Icons.Rounded.MoreHoriz, contentDescription = stringResource(R.string.action_options))
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    if (filteredList.isEmpty()) {
                        Column(modifier = Modifier.weight(1f).padding(24.dp)) {
                            Text(
                                text = stringResource(R.string.playlists_smart_empty),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(modifier = Modifier.weight(1f)) {
                            itemsIndexed(filteredList, key = { idx, t -> "${t.id}_$idx" }) { idx, track ->
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                onPlayFromSource(activeSmart.sourceKey, activeSmart.title, filteredList, idx, null)
                                            }
                                            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AlbumArtThumb(artRequest = track.artRequest, sizeDp = 42)
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = track.title,
                                                style = MaterialTheme.typography.bodyLarge,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${track.artist}  ·  ${formatDuration(track.durationMs)}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(onClick = { actionTrackItem = null to track }) {
                                            Icon(
                                                Icons.Rounded.MoreHoriz,
                                                contentDescription = stringResource(R.string.action_track_options),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 70.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    InlineSearchField(
                        value = detailSearch,
                        onValueChange = { detailSearch = it },
                        placeholder = stringResource(R.string.library_search_in_list)
                    )
                }
            }

            activeDetail != null -> {
                UserPlaylistDetailView(
                    detail = activeDetail,
                    observeTracks = observeTracks,
                    favoriteIds = favoriteIds,
                    detailSearch = detailSearch,
                    onDetailSearchChange = { detailSearch = it },
                    onBack = { selectedPlaylist = null; detailSearch = "" },
                    onRenameClick = { renameTarget = activeDetail },
                    onDeleteClick = {
                        onDeletePlaylist(activeDetail.id)
                        selectedPlaylist = null
                    },
                    onPlayAll = { onPlayPlaylist(activeDetail.id, activeDetail.name, 0, false) },
                    onPlayShuffled = { onPlayPlaylist(activeDetail.id, activeDetail.name, 0, true) },
                    onPlayIndex = { idx -> onPlayPlaylist(activeDetail.id, activeDetail.name, idx, null) },
                    onMoreTrack = { itemId, track -> actionTrackItem = itemId to track },
                    onManageAllTracks = { all -> playlistPickerTracks = all },
                    onAddAllToQueue = { all -> queuePickerTracks = all },
                    onMoveItem = { from, to -> onMoveItem(activeDetail.id, from, to) }
                )
            }

            else -> {
                val filteredPlaylists = remember(playlists, searchFilter) {
                    val q = searchFilter.trim().lowercase()
                    if (q.isEmpty()) playlists else playlists.filter { it.name.lowercase().contains(q) }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.playlists_title),
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onImportM3u) {
                            Icon(Icons.Rounded.FileUpload, contentDescription = stringResource(R.string.playlists_import_m3u))
                        }
                        IconButton(onClick = onOpenStats) {
                            Icon(Icons.Rounded.BarChart, contentDescription = stringResource(R.string.stats_title))
                        }
                        IconButton(onClick = { showCreateDialog = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.playlists_create))
                        }
                    }

                    LazyColumn(modifier = Modifier.weight(1f)) {
                        if (searchFilter.isBlank()) {
                            item(key = "smart_fav") {
                                SmartPlaylistRow(
                                    icon = Icons.Rounded.Favorite,
                                    title = smartFavTitle,
                                    subtitle = pluralStringResource(R.plurals.song_count, favoriteTracks.size, favoriteTracks.size),
                                    onClick = { smartDetailKey = "smart:favorites"; detailSearch = "" }
                                )
                            }
                            item(key = "smart_most") {
                                SmartPlaylistRow(
                                    icon = Icons.Rounded.BarChart,
                                    title = smartMostTitle,
                                    subtitle = pluralStringResource(R.plurals.song_count, mostPlayedTracks.size, mostPlayedTracks.size),
                                    onClick = { smartDetailKey = "smart:most_played"; detailSearch = "" }
                                )
                            }
                            item(key = "smart_recent_played") {
                                SmartPlaylistRow(
                                    icon = Icons.Rounded.History,
                                    title = smartRecentPlayedTitle,
                                    subtitle = pluralStringResource(R.plurals.song_count, recentlyPlayedTracks.size, recentlyPlayedTracks.size),
                                    onClick = { smartDetailKey = "smart:recently_played"; detailSearch = "" }
                                )
                            }
                            item(key = "smart_recent_added") {
                                SmartPlaylistRow(
                                    icon = Icons.Rounded.Schedule,
                                    title = smartRecentAddedTitle,
                                    subtitle = pluralStringResource(R.plurals.song_count, recentlyAdded.size, recentlyAdded.size),
                                    onClick = { smartDetailKey = "smart:recently_added"; detailSearch = "" }
                                )
                            }
                            item(key = "smart_all") {
                                SmartPlaylistRow(
                                    icon = Icons.Rounded.LibraryMusic,
                                    title = smartAllTitle,
                                    subtitle = pluralStringResource(R.plurals.song_count, libraryTracks.size, libraryTracks.size),
                                    onClick = { smartDetailKey = "songs:all"; detailSearch = "" }
                                )
                            }
                        }

                        item(key = "section_user_playlists") {
                            Text(
                                text = stringResource(R.string.playlists_your_playlists),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 18.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)
                            )
                        }

                        if (filteredPlaylists.isEmpty()) {
                            item(key = "empty_user_playlists") {
                                Text(
                                    text = if (searchFilter.isNotBlank()) {
                                        stringResource(R.string.playlists_empty_search, searchFilter)
                                    } else {
                                        stringResource(R.string.playlists_empty_hint)
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
                                )
                            }
                        } else {
                            items(filteredPlaylists, key = { it.id }) { playlist ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedPlaylist = playlist; detailSearch = "" }
                                        .padding(start = 18.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(16.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = playlist.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = pluralStringResource(R.plurals.song_count, playlist.trackCount, playlist.trackCount),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onPlayPlaylist(playlist.id, playlist.name, 0, false) }) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = stringResource(R.string.playlists_play))
                                    }
                                    IconButton(onClick = { actionPlaylist = playlist }) {
                                        Icon(
                                            Icons.Rounded.MoreHoriz,
                                            contentDescription = stringResource(R.string.action_options),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    InlineSearchField(
                        value = searchFilter,
                        onValueChange = { searchFilter = it },
                        placeholder = stringResource(R.string.playlists_search_placeholder)
                    )
                }
            }
        }
    }

    // --- Hoisted dialogs ---

    actionPlaylist?.let { pl ->
        val plTracks by remember(pl.id) { observeTracks(pl.id) }.collectAsState(initial = emptyList())
        val rawTracks = plTracks.map { it.second }
        AlertDialog(
            onDismissRequest = { actionPlaylist = null },
            title = { Text(pl.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    PlaylistMenuRow(Icons.Rounded.Shuffle, stringResource(R.string.library_shuffle_and_play)) {
                        actionPlaylist = null
                        onPlayPlaylist(pl.id, pl.name, 0, true)
                    }
                    PlaylistMenuRow(Icons.Rounded.PlayArrow, stringResource(R.string.action_play)) {
                        actionPlaylist = null
                        onPlayPlaylist(pl.id, pl.name, 0, false)
                    }
                    if (rawTracks.isNotEmpty()) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        PlaylistMenuRow(Icons.Rounded.SkipNext, stringResource(R.string.library_play_next)) {
                            actionPlaylist = null
                            onPlayNextTracks(rawTracks)
                        }
                        PlaylistMenuRow(Icons.Rounded.AddToQueue, stringResource(R.string.library_add_to_current_queue)) {
                            actionPlaylist = null
                            onAddToActiveQueue(rawTracks)
                        }
                        PlaylistMenuRow(Icons.AutoMirrored.Rounded.QueueMusic, stringResource(R.string.library_add_to_queue_ellipsis)) {
                            actionPlaylist = null
                            queuePickerTracks = rawTracks
                        }
                        PlaylistMenuRow(Icons.AutoMirrored.Rounded.PlaylistAdd, stringResource(R.string.library_manage_playlists_ellipsis)) {
                            actionPlaylist = null
                            playlistPickerTracks = rawTracks
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    if (rawTracks.isNotEmpty()) {
                        PlaylistMenuRow(Icons.Rounded.FileDownload, stringResource(R.string.playlists_export_m3u)) {
                            actionPlaylist = null
                            onExportPlaylistM3u(pl)
                        }
                    }
                    PlaylistMenuRow(Icons.Rounded.Edit, stringResource(R.string.action_rename)) {
                        actionPlaylist = null
                        renameTarget = pl
                    }
                    PlaylistMenuRow(Icons.Rounded.DeleteOutline, stringResource(R.string.action_delete)) {
                        actionPlaylist = null
                        onDeletePlaylist(pl.id)
                        if (selectedPlaylist?.id == pl.id) selectedPlaylist = null
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { actionPlaylist = null }) { Text(stringResource(R.string.action_close)) }
            }
        )
    }

    actionSmart?.let { spec ->
        AlertDialog(
            onDismissRequest = { actionSmart = null },
            title = { Text(spec.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    PlaylistMenuRow(Icons.Rounded.SkipNext, stringResource(R.string.library_play_next)) {
                        actionSmart = null
                        onPlayNextTracks(spec.tracks)
                    }
                    PlaylistMenuRow(Icons.Rounded.AddToQueue, stringResource(R.string.library_add_to_current_queue)) {
                        actionSmart = null
                        onAddToActiveQueue(spec.tracks)
                    }
                    PlaylistMenuRow(Icons.AutoMirrored.Rounded.QueueMusic, stringResource(R.string.library_add_to_queue_ellipsis)) {
                        actionSmart = null
                        queuePickerTracks = spec.tracks
                    }
                    PlaylistMenuRow(Icons.AutoMirrored.Rounded.PlaylistAdd, stringResource(R.string.library_manage_playlists_ellipsis)) {
                        actionSmart = null
                        playlistPickerTracks = spec.tracks
                    }
                    PlaylistMenuRow(Icons.Rounded.Share, shareTitle) {
                        actionSmart = null
                        shareTracks(context, spec.tracks, shareTitle)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { actionSmart = null }) { Text(stringResource(R.string.action_close)) }
            }
        )
    }

    actionTrackItem?.let { (itemId, track) ->
        val isFav = track.id in favoriteIds
        AlertDialog(
            onDismissRequest = { actionTrackItem = null },
            title = { Text(track.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    PlaylistMenuRow(Icons.Rounded.SkipNext, stringResource(R.string.library_play_next)) {
                        actionTrackItem = null
                        onPlayNextTracks(listOf(track))
                    }
                    PlaylistMenuRow(Icons.Rounded.AddToQueue, stringResource(R.string.library_add_to_current_queue)) {
                        actionTrackItem = null
                        onAddToActiveQueue(listOf(track))
                    }
                    PlaylistMenuRow(Icons.AutoMirrored.Rounded.QueueMusic, stringResource(R.string.library_add_to_queue_ellipsis)) {
                        actionTrackItem = null
                        queuePickerTracks = listOf(track)
                    }
                    PlaylistMenuRow(Icons.AutoMirrored.Rounded.PlaylistAdd, stringResource(R.string.library_manage_playlists_ellipsis)) {
                        actionTrackItem = null
                        playlistPickerTracks = listOf(track)
                    }
                    PlaylistMenuRow(
                        if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        stringResource(if (isFav) R.string.action_remove_favorite else R.string.action_add_favorite)
                    ) {
                        actionTrackItem = null
                        onToggleFavorite(track.id)
                    }
                    PlaylistMenuRow(Icons.Rounded.Info, stringResource(R.string.track_info_title)) {
                        actionTrackItem = null
                        infoTrack = track
                    }
                    PlaylistMenuRow(Icons.Rounded.Share, shareTitle) {
                        actionTrackItem = null
                        shareTracks(context, listOf(track), shareTitle)
                    }
                    if (itemId != null) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        PlaylistMenuRow(Icons.Rounded.DeleteOutline, stringResource(R.string.playlists_remove_track)) {
                            actionTrackItem = null
                            onRemoveItem(itemId)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { actionTrackItem = null }) { Text(stringResource(R.string.action_close)) }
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
            title = stringResource(R.string.playlists_new_title),
            placeholder = stringResource(R.string.playlists_name_placeholder),
            confirmLabel = stringResource(R.string.action_create),
            onDismiss = { showCreateDialog = false },
            onConfirm = { name ->
                showCreateDialog = false
                onCreatePlaylist(name)
            }
        )
    }

    renameTarget?.let { target ->
        TextInputDialog(
            title = stringResource(R.string.playlists_rename_title),
            initialValue = target.name,
            placeholder = stringResource(R.string.playlists_name_placeholder),
            confirmLabel = stringResource(R.string.action_save),
            onDismiss = { renameTarget = null },
            onConfirm = { newName ->
                renameTarget = null
                onRenamePlaylist(target.id, newName)
                if (selectedPlaylist?.id == target.id) {
                    selectedPlaylist = target.copy(name = newName)
                }
            }
        )
    }
}

@Composable
private fun UserPlaylistDetailView(
    detail: PlaylistSummary,
    observeTracks: (Long) -> Flow<List<Pair<Long, Track>>>,
    favoriteIds: Set<Long>,
    detailSearch: String,
    onDetailSearchChange: (String) -> Unit,
    onBack: () -> Unit,
    onRenameClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onPlayAll: () -> Unit,
    onPlayShuffled: () -> Unit,
    onPlayIndex: (Int) -> Unit,
    onMoreTrack: (Long, Track) -> Unit,
    onManageAllTracks: (List<Track>) -> Unit,
    onAddAllToQueue: (List<Track>) -> Unit,
    onMoveItem: (Int, Int) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val items by remember(detail.id) { observeTracks(detail.id) }.collectAsState(initial = emptyList())

    var localItems by remember { mutableStateOf(items) }
    var draggedItemId by remember { mutableStateOf<Long?>(null) }
    var dragInitialIdx by remember { mutableIntStateOf(-1) }
    var dragCurrentIdx by remember { mutableIntStateOf(-1) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(items, draggedItemId) {
        if (draggedItemId == null) localItems = items
    }

    val latestOnMove by rememberUpdatedState(onMoveItem)
    val latestLocalItems by rememberUpdatedState(localItems)
    val isSearching = detailSearch.isNotBlank()
    val displayed = remember(localItems, detailSearch) {
        val q = detailSearch.trim().lowercase()
        if (q.isEmpty()) localItems
        else localItems.filter { (_, t) ->
            t.title.lowercase().contains(q) || t.artist.lowercase().contains(q)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 4.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = detail.name,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = pluralStringResource(R.plurals.song_count, items.size, items.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            IconButton(onClick = onRenameClick) {
                Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.action_rename))
            }
            IconButton(onClick = onDeleteClick) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.action_delete))
            }
        }

        if (items.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onPlayShuffled) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.action_shuffle), maxLines = 1)
                }
                TextButton(onClick = onPlayAll) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.action_play), maxLines = 1)
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = { onAddAllToQueue(items.map { it.second }) }) {
                    Icon(
                        Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = stringResource(R.string.library_add_to_queue_title),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { onManageAllTracks(items.map { it.second }) }) {
                    Icon(
                        Icons.AutoMirrored.Rounded.PlaylistAdd,
                        contentDescription = stringResource(R.string.library_manage_playlists_ellipsis),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        if (displayed.isEmpty()) {
            Column(modifier = Modifier.weight(1f).padding(24.dp)) {
                Text(
                    text = stringResource(R.string.playlists_detail_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            val latestDragEnabled by rememberUpdatedState(!isSearching)
            val handleZonePx = with(LocalDensity.current) { 54.dp.toPx() }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .pointerInput(Unit) {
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
                            val start = latestLocalItems.indexOfFirst { it.first == hitId }
                            if (start < 0) return@awaitEachGesture

                            down.consume()
                            draggedItemId = hitId
                            dragInitialIdx = start
                            dragCurrentIdx = start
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
                                    val cur = dragCurrentIdx
                                    val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == hitId }
                                    val rowH = (info?.size ?: hitInfo.size).coerceAtLeast(72)
                                    if (dragOffsetY > rowH * 0.52f && cur in 0 until curList.lastIndex) {
                                        val m = curList.toMutableList()
                                        val moved = m.removeAt(cur)
                                        m.add(cur + 1, moved)
                                        localItems = m
                                        dragCurrentIdx = cur + 1
                                        dragOffsetY -= rowH
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    } else if (dragOffsetY < -rowH * 0.52f && cur > 0 && cur <= curList.lastIndex) {
                                        val m = curList.toMutableList()
                                        val moved = m.removeAt(cur)
                                        m.add(cur - 1, moved)
                                        localItems = m
                                        dragCurrentIdx = cur - 1
                                        dragOffsetY += rowH
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    val vh = listState.layoutInfo.viewportEndOffset - listState.layoutInfo.viewportStartOffset
                                    if (curY < 110f) scope.launch { listState.scrollBy(-22f) }
                                    else if (curY > vh - 110f) scope.launch { listState.scrollBy(22f) }
                                }
                            } finally {
                                val from = dragInitialIdx
                                val to = dragCurrentIdx
                                draggedItemId = null
                                dragOffsetY = 0f
                                dragInitialIdx = -1
                                dragCurrentIdx = -1
                                if (from >= 0 && to >= 0 && from != to) {
                                    latestOnMove(from, to)
                                }
                            }
                        }
                    }
            ) {
                LazyColumn(
                    state = listState,
                    userScrollEnabled = draggedItemId == null,
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(displayed, key = { _, pair -> pair.first }) { index, (itemId, track) ->
                        val isDragging = draggedItemId == itemId
                        val shape = RoundedCornerShape(8.dp)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .zIndex(if (isDragging) 2f else 0f)
                                .graphicsLayer {
                                    translationY = if (isDragging) dragOffsetY else 0f
                                    shadowElevation = if (isDragging) 8f else 0f
                                }
                                .then(
                                    if (isDragging) {
                                        Modifier
                                            .padding(horizontal = 4.dp)
                                            .clip(shape)
                                            .border(BorderStroke(1.dp, MaterialTheme.colorScheme.primary), shape)
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    } else {
                                        Modifier
                                    }
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 6.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.width(42.dp).height(50.dp), contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.DragHandle,
                                        contentDescription = stringResource(R.string.queue_drag_to_reorder),
                                        tint = if (isDragging) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            val realIdx = items.indexOfFirst { it.first == itemId }
                                            onPlayIndex(if (realIdx >= 0) realIdx else index)
                                        },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AlbumArtThumb(artRequest = track.artRequest, sizeDp = 42)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = track.title,
                                            style = MaterialTheme.typography.bodyLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "${track.artist}  ·  ${formatDuration(track.durationMs)}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (track.id in favoriteIds) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Favorite,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                IconButton(onClick = { onMoreTrack(itemId, track) }) {
                                    Icon(
                                        Icons.Rounded.MoreHoriz,
                                        contentDescription = stringResource(R.string.action_track_options),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (!isDragging) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 94.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        InlineSearchField(
            value = detailSearch,
            onValueChange = onDetailSearchChange,
            placeholder = stringResource(R.string.library_search_in_list)
        )
    }
}

@Composable
private fun InlineSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder) },
        singleLine = true,
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) {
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

@Composable
private fun SmartPlaylistRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PlaylistMenuRow(icon: ImageVector, label: String, onClick: () -> Unit) {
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
        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}
