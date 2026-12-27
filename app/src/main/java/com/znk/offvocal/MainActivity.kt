package com.znk.offvocal

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.annotation.StringRes
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.znk.offvocal.data.library.FolderUriResolver
import com.znk.offvocal.domain.model.KaraokePreferences
import com.znk.offvocal.domain.model.ModelStatus
import com.znk.offvocal.domain.model.PlaylistSummary
import com.znk.offvocal.domain.model.QueueSummary
import com.znk.offvocal.i18n.LocaleHelper
import com.znk.offvocal.ui.LibraryTab
import com.znk.offvocal.ui.MainViewModel
import com.znk.offvocal.ui.components.MiniPlayerBar
import com.znk.offvocal.ui.screens.LibraryScreen
import com.znk.offvocal.ui.screens.PlayerScreen
import com.znk.offvocal.ui.screens.PlaylistsScreen
import com.znk.offvocal.ui.screens.QueueScreen
import com.znk.offvocal.ui.screens.SettingsScreen
import com.znk.offvocal.ui.theme.OffVocalTheme

private enum class MainTab(@StringRes val labelRes: Int, val icon: ImageVector) {
    LIBRARY(R.string.tab_library, Icons.Rounded.LibraryMusic),
    QUEUES(R.string.tab_queues, Icons.AutoMirrored.Rounded.QueueMusic),
    PLAYLISTS(R.string.tab_playlists, Icons.AutoMirrored.Rounded.PlaylistPlay),
    SETTINGS(R.string.tab_settings, Icons.Rounded.Settings)
}

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            val preferences by viewModel.preferences.collectAsState()
            val baseContext = LocalContext.current
            val baseConfig = LocalConfiguration.current
            val localizedContext = remember(preferences.language, baseConfig) {
                LocaleHelper.applyLanguage(baseContext, preferences.language)
            }
            val localizedConfig = remember(localizedContext) {
                Configuration(localizedContext.resources.configuration)
            }

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedConfig,
                LocalActivityResultRegistryOwner provides this@MainActivity,
                LocalOnBackPressedDispatcherOwner provides this@MainActivity
            ) {
                OffVocalTheme {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                        contentColor = MaterialTheme.colorScheme.onBackground
                    ) {
                        val hasPermission by viewModel.hasAudioPermission.collectAsState()
                        val allTracks by viewModel.allTracks.collectAsState()
                        val tracks by viewModel.filteredTracks.collectAsState()
                        val folders by viewModel.folders.collectAsState()
                        val albums by viewModel.albums.collectAsState()
                        val artists by viewModel.artists.collectAsState()
                        val searchQuery by viewModel.searchQuery.collectAsState()
                        val isSearchOpen by viewModel.isSearchOpen.collectAsState()
                        val searchHistory by viewModel.searchHistory.collectAsState()
                        val sortOrder by viewModel.sortOrder.collectAsState()
                        val queueSearchQuery by viewModel.queueSearchQuery.collectAsState()
                        val queues by viewModel.queues.collectAsState()
                        val activeQueue by viewModel.activeQueue.collectAsState()
                        val queueItems by viewModel.activeQueueItems.collectAsState()
                        val playlists by viewModel.playlists.collectAsState()
                        val currentTrackId by viewModel.currentTrackId.collectAsState()
                        val currentItemId by viewModel.currentItemId.collectAsState()
                        val modelStatus by viewModel.modelStatus.collectAsState()

                    var currentTab by remember { mutableStateOf(MainTab.LIBRARY) }
                    var libraryTab by remember { mutableStateOf(LibraryTab.SONGS) }
                    var showPlayer by remember { mutableStateOf(false) }

                    // Hoisted scroll states preserve exact position across tabs and PlayerScreen
                    val songsListState = rememberLazyListState()
                    val foldersListState = rememberLazyListState()
                    val albumsGridState = rememberLazyGridState()
                    val artistsListState = rememberLazyListState()
                    val queueListState = rememberLazyListState()

                    BackHandler(enabled = showPlayer) {
                        showPlayer = false
                    }

                    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Manifest.permission.READ_MEDIA_AUDIO
                    } else {
                        Manifest.permission.READ_EXTERNAL_STORAGE
                    }

                    val permissionLauncher = rememberLauncherForActivityResult(
                        ActivityResultContracts.RequestMultiplePermissions()
                    ) { result ->
                        val granted = result[audioPermission] == true
                        viewModel.onPermissionResult(granted)
                    }

                    LaunchedEffect(Unit) {
                        val alreadyGranted = ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            audioPermission
                        ) == PackageManager.PERMISSION_GRANTED
                        viewModel.onPermissionResult(alreadyGranted)
                    }

                    val folderPickerLauncher = rememberLauncherForActivityResult(
                        ActivityResultContracts.OpenDocumentTree()
                    ) { treeUri ->
                        if (treeUri != null) {
                            runCatching {
                                contentResolver.takePersistableUriPermission(
                                    treeUri,
                                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                                )
                            }
                            val resolvedPath = FolderUriResolver.resolveTreeUriToPath(treeUri)
                            if (resolvedPath != null) {
                                viewModel.addSelectedFolder(resolvedPath)
                            }
                        }
                    }

                    val launchSystemFolderPicker = {
                        folderPickerLauncher.launch(null)
                    }

                    val requestPermissions = {
                        val list = mutableListOf(audioPermission)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            list.add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        permissionLauncher.launch(list.toTypedArray())
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                        Scaffold(
                            bottomBar = {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.surface)
                                        .navigationBarsPadding()
                                ) {
                                    MiniPlayerBar(
                                        playbackStateFlow = viewModel.playbackState,
                                        onOpenPlayer = { showPlayer = true },
                                        onTogglePlayPause = viewModel::togglePlayPause,
                                        onSkipNext = viewModel::skipNext
                                    )
                                    CompactBottomBar(
                                        currentTab = currentTab,
                                        onSelectTab = { currentTab = it }
                                    )
                                }
                            }
                        ) { innerPadding ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                            ) {
                                when (currentTab) {
                                    MainTab.LIBRARY -> LibraryScreen(
                                        hasPermission = hasPermission,
                                        allTracks = allTracks,
                                        selectedFolderPaths = preferences.selectedFolderPaths,
                                        tracks = tracks,
                                        folders = folders,
                                        albums = albums,
                                        artists = artists,
                                        queues = queues,
                                        playlists = playlists,
                                        searchHistory = searchHistory,
                                        sortOrder = sortOrder,
                                        currentTrackId = currentTrackId,
                                        searchQuery = searchQuery,
                                        isSearchOpen = isSearchOpen,
                                        selectedTab = libraryTab,
                                        songsListState = songsListState,
                                        foldersListState = foldersListState,
                                        albumsGridState = albumsGridState,
                                        artistsListState = artistsListState,
                                        onTabChange = { libraryTab = it },
                                        onSortOrderChange = viewModel::setSortOrder,
                                        onRequestPermission = requestPermissions,
                                        onRefresh = viewModel::refreshLibrary,
                                        onSearchChange = viewModel::setSearchQuery,
                                        onSearchOpenChange = viewModel::setSearchOpen,
                                        onClearSearchHistory = viewModel::clearSearchHistory,
                                        onPickSystemFolder = launchSystemFolderPicker,
                                        onRemoveSelectedFolder = viewModel::removeSelectedFolder,
                                        onPlayList = viewModel::playFromList,
                                        onPlayListShuffled = viewModel::playListShuffled,
                                        onPlayNext = viewModel::playNextInActiveQueue,
                                        onPlayNextList = viewModel::playNextTracksInActiveQueue,
                                        onAddToQueue = viewModel::addToQueue,
                                        onAddToPlaylist = viewModel::addTracksToPlaylist
                                    )
                                    MainTab.QUEUES -> QueueScreen(
                                        queues = queues,
                                        activeQueue = activeQueue,
                                        items = queueItems,
                                        playlists = playlists,
                                        currentItemId = currentItemId,
                                        queueSearchQuery = queueSearchQuery,
                                        listState = queueListState,
                                        onQueueSearchChange = viewModel::setQueueSearchQuery,
                                        onSwitchQueue = viewModel::switchQueue,
                                        onCreateQueue = { viewModel.createQueue(it, makeActive = true) },
                                        onRenameQueue = viewModel::renameQueue,
                                        onDeleteQueue = viewModel::deleteQueue,
                                        onToggleShuffle = viewModel::toggleShuffle,
                                        onCycleRepeat = viewModel::cycleRepeatMode,
                                        onSaveQueueAsPlaylist = viewModel::saveQueueAsPlaylist,
                                        onAddToPlaylist = { pId, track -> viewModel.addTracksToPlaylist(pId, listOf(track)) },
                                        onPlayItem = viewModel::playQueueItem,
                                        onRemoveItem = viewModel::removeFromQueue,
                                        onMoveItem = viewModel::moveQueueItem,
                                        onClearQueue = viewModel::clearQueue
                                    )
                                    MainTab.PLAYLISTS -> PlaylistsScreen(
                                        playlists = playlists,
                                        libraryTracks = tracks,
                                        observeTracks = viewModel::observePlaylistTracks,
                                        onCreatePlaylist = viewModel::createPlaylist,
                                        onRenamePlaylist = viewModel::renamePlaylist,
                                        onDeletePlaylist = viewModel::deletePlaylist,
                                        onPlayPlaylist = viewModel::playPlaylist,
                                        onPlayTrackList = viewModel::playFromList,
                                        onPlayTrackListShuffled = viewModel::playListShuffled,
                                        onRemoveItem = viewModel::removePlaylistItem,
                                        onMoveItem = viewModel::movePlaylistItem
                                    )
                                    MainTab.SETTINGS -> SettingsScreen(
                                        preferences = preferences,
                                        modelStatus = modelStatus,
                                        allTracks = allTracks,
                                        onLanguageChange = viewModel::setLanguage,
                                        onPickSystemFolder = launchSystemFolderPicker,
                                        onRemoveSelectedFolder = viewModel::removeSelectedFolder,
                                        onPreferAiChange = viewModel::setPreferAiModel,
                                        onPresetChange = viewModel::setLatencyPreset,
                                        onMinDurationChange = viewModel::setMinDurationSec,
                                        onDownloadModel = viewModel::downloadAiModel,
                                        onDeleteModel = viewModel::deleteAiModel
                                    )
                                }
                            }
                        }

                        if (showPlayer) {
                            PlayerOverlay(
                                viewModel = viewModel,
                                preferences = preferences,
                                modelStatus = modelStatus,
                                queues = queues,
                                playlists = playlists,
                                onClose = { showPlayer = false },
                                onOpenQueue = {
                                    showPlayer = false
                                    currentTab = MainTab.QUEUES
                                }
                            )
                        }
                    }
                }
            }
            }
        }
    }
}

/**
 * Compact Musicolet-inspired bottom bar with a crisp top accent line on the active tab.
 */
@Composable
private fun CompactBottomBar(
    currentTab: MainTab,
    onSelectTab: (MainTab) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .background(MaterialTheme.colorScheme.surface),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MainTab.entries.forEach { tab ->
                val selected = currentTab == tab
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .clickable { onSelectTab(tab) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Top
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.55f)
                            .height(2.dp)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary
                                else androidx.compose.ui.graphics.Color.Transparent
                            )
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    val tabLabel = stringResource(tab.labelRes)
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tabLabel,
                        tint = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = tabLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerOverlay(
    viewModel: MainViewModel,
    preferences: KaraokePreferences,
    modelStatus: ModelStatus,
    queues: List<QueueSummary>,
    playlists: List<PlaylistSummary>,
    onClose: () -> Unit,
    onOpenQueue: () -> Unit
) {
    val playbackState by viewModel.playbackState.collectAsState()
    PlayerScreen(
        playbackState = playbackState,
        preferences = preferences,
        modelStatus = modelStatus,
        queues = queues,
        playlists = playlists,
        onClose = onClose,
        onOpenQueue = onOpenQueue,
        onTogglePlayPause = viewModel::togglePlayPause,
        onSkipNext = viewModel::skipNext,
        onSkipPrevious = viewModel::skipPrevious,
        onSeekTo = viewModel::seekTo,
        onToggleShuffle = viewModel::toggleShuffle,
        onCycleRepeat = viewModel::cycleRepeatMode,
        onAddCurrentToQueue = { qId, track -> viewModel.addToQueue(qId, listOf(track)) },
        onAddCurrentToPlaylist = { pId, track -> viewModel.addTracksToPlaylist(pId, listOf(track)) },
        onSetSleepMinutes = viewModel::setSleepTimerMinutes,
        onSetSleepEndOfTrack = viewModel::setSleepAtEndOfTrack,
        onCancelSleepTimer = viewModel::cancelSleepTimer,
        onModeChange = viewModel::setSeparationMode,
        onReductionChange = viewModel::setReductionPercent,
        onPitchChange = viewModel::setPitchSemitones,
        onPresetChange = viewModel::setLatencyPreset,
        onDownloadModel = viewModel::downloadAiModel
    )
}
