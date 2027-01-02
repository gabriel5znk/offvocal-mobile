package com.znk.offvocal

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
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
import androidx.annotation.StringRes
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
import androidx.compose.runtime.rememberCoroutineScope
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
import com.znk.offvocal.data.library.LibraryGroupingHelper
import com.znk.offvocal.domain.model.KaraokePreferences
import com.znk.offvocal.domain.model.ModelStatus
import com.znk.offvocal.domain.model.PlaylistSummary
import com.znk.offvocal.domain.model.QueueSummary
import com.znk.offvocal.domain.model.Track
import com.znk.offvocal.i18n.LocaleHelper
import com.znk.offvocal.ui.LibraryTab
import com.znk.offvocal.ui.MainViewModel
import com.znk.offvocal.ui.components.MiniPlayerBar
import com.znk.offvocal.ui.screens.LibraryJumpTarget
import com.znk.offvocal.ui.screens.LibraryScreen
import com.znk.offvocal.ui.screens.PlayerScreen
import com.znk.offvocal.ui.screens.PlaylistsScreen
import com.znk.offvocal.ui.screens.QueueScreen
import com.znk.offvocal.ui.screens.SettingsScreen
import com.znk.offvocal.ui.screens.StatsScreen
import com.znk.offvocal.ui.theme.OffVocalTheme
import com.znk.offvocal.ui.widget.WidgetConfigActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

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
                        val libraryTracks by viewModel.libraryTracks.collectAsState()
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
                        val playlistMemberships by viewModel.playlistMemberships.collectAsState()
                        val favoriteIds by viewModel.favoriteIds.collectAsState()
                        val favoriteTracks by viewModel.favoriteTracks.collectAsState()
                        val mostPlayedTracks by viewModel.mostPlayedTracks.collectAsState()
                        val recentlyPlayedTracks by viewModel.recentlyPlayedTracks.collectAsState()
                        val playHistory by viewModel.playHistory.collectAsState()
                        val currentTrackId by viewModel.currentTrackId.collectAsState()
                        val currentItemId by viewModel.currentItemId.collectAsState()
                        val modelStatus by viewModel.modelStatus.collectAsState()

                        val coroutineScope = rememberCoroutineScope()
                        var currentTab by remember { mutableStateOf(MainTab.LIBRARY) }
                        var libraryTab by remember { mutableStateOf(LibraryTab.SONGS) }
                        var showPlayer by remember { mutableStateOf(false) }
                        var showStats by remember { mutableStateOf(false) }
                        var pendingJump by remember { mutableStateOf<LibraryJumpTarget?>(null) }

                        val songsListState = rememberLazyListState()
                        val foldersListState = rememberLazyListState()
                        val albumsGridState = rememberLazyGridState()
                        val artistsListState = rememberLazyListState()
                        val queueListState = rememberLazyListState()

                        val jumpToAlbum: (Track) -> Unit = { track ->
                            showPlayer = false
                            currentTab = MainTab.LIBRARY
                            pendingJump = LibraryJumpTarget.Album(
                                albumKey = LibraryGroupingHelper.albumGroupKey(track),
                                fallbackTitle = track.album
                            )
                        }
                        val jumpToArtist: (Track) -> Unit = { track ->
                            showPlayer = false
                            currentTab = MainTab.LIBRARY
                            pendingJump = LibraryJumpTarget.Artist(track.artist)
                        }
                        val jumpToFolder: (Track) -> Unit = { track ->
                            showPlayer = false
                            currentTab = MainTab.LIBRARY
                            pendingJump = LibraryJumpTarget.Folder(track.folderPath, track.folderName)
                        }

                        BackHandler(enabled = showPlayer || showStats) {
                            if (showPlayer) showPlayer = false
                            else if (showStats) showStats = false
                        }

                        val exportSuccessMsg = stringResource(R.string.stats_export_saved)
                        val exportErrorMsg = stringResource(R.string.stats_export_failed)

                        val exportJsonLauncher = rememberLauncherForActivityResult(
                            ActivityResultContracts.CreateDocument("application/json")
                        ) { uri ->
                            if (uri != null) {
                                coroutineScope.launch {
                                    val ok = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val json = viewModel.buildHistoryJsonExport()
                                            contentResolver.openOutputStream(uri)?.use { out ->
                                                out.write(json.toByteArray(Charsets.UTF_8))
                                            } ?: error("Cannot open stream")
                                            true
                                        }.getOrDefault(false)
                                    }
                                    Toast.makeText(
                                        this@MainActivity,
                                        if (ok) exportSuccessMsg else exportErrorMsg,
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        }

                        val exportCsvLauncher = rememberLauncherForActivityResult(
                            ActivityResultContracts.CreateDocument("text/csv")
                        ) { uri ->
                            if (uri != null) {
                                coroutineScope.launch {
                                    val ok = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val csv = viewModel.buildHistoryCsvExport()
                                            contentResolver.openOutputStream(uri)?.use { out ->
                                                out.write(csv.toByteArray(Charsets.UTF_8))
                                            } ?: error("Cannot open stream")
                                            true
                                        }.getOrDefault(false)
                                    }
                                    Toast.makeText(
                                        this@MainActivity,
                                        if (ok) exportSuccessMsg else exportErrorMsg,
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        }

                        val launchExportJson = {
                            val date = LocalDate.now().toString()
                            exportJsonLauncher.launch("offvocal-history-$date.json")
                        }
                        val launchExportCsv = {
                            val date = LocalDate.now().toString()
                            exportCsvLauncher.launch("offvocal-history-$date.csv")
                        }

                        var pendingM3uExport by remember { mutableStateOf<PlaylistSummary?>(null) }
                        val m3uExportedMsg = stringResource(R.string.playlists_m3u_exported)
                        val m3uExportFailedMsg = stringResource(R.string.playlists_m3u_export_failed)
                        val m3uImportedFormat = stringResource(R.string.playlists_m3u_imported)
                        val m3uEmptyMsg = stringResource(R.string.playlists_m3u_import_empty)
                        val backupSavedMsg = stringResource(R.string.settings_backup_saved)
                        val backupRestoredFormat = stringResource(R.string.settings_backup_restored)
                        val backupFailedMsg = stringResource(R.string.settings_backup_failed)

                        val exportM3uLauncher = rememberLauncherForActivityResult(
                            ActivityResultContracts.CreateDocument("audio/x-mpegurl")
                        ) { uri ->
                            val target = pendingM3uExport
                            pendingM3uExport = null
                            if (uri != null && target != null) {
                                coroutineScope.launch {
                                    val ok = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val m3u = viewModel.exportPlaylistM3u(target.id)
                                            contentResolver.openOutputStream(uri)?.use { out ->
                                                out.write(m3u.toByteArray(Charsets.UTF_8))
                                            } ?: error("Cannot open stream")
                                            true
                                        }.getOrDefault(false)
                                    }
                                    Toast.makeText(
                                        this@MainActivity,
                                        if (ok) m3uExportedMsg else m3uExportFailedMsg,
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        }

                        val importM3uLauncher = rememberLauncherForActivityResult(
                            ActivityResultContracts.OpenDocument()
                        ) { uri ->
                            if (uri != null) {
                                coroutineScope.launch {
                                    val (matched, total) = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val fileName = resolveDocumentDisplayName(uri) ?: "Imported"
                                            val rawBytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                                                ?: ByteArray(0)
                                            if (fileName.endsWith(".mpl", ignoreCase = true)) {
                                                viewModel.importSingleMplPlaylist(fileName, rawBytes)
                                            } else {
                                                val rawText = String(rawBytes, Charsets.UTF_8)
                                                val m3uResult = viewModel.importPlaylistM3u(fileName, rawText)
                                                if (m3uResult.second > 0) m3uResult
                                                else viewModel.importSingleMplPlaylist(fileName, rawBytes)
                                            }
                                        }.getOrDefault(0 to 0)
                                    }
                                    val msg = if (matched > 0) {
                                        String.format(m3uImportedFormat, matched, total)
                                    } else {
                                        m3uEmptyMsg
                                    }
                                    Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
                                }
                            }
                        }

                        val exportBackupLauncher = rememberLauncherForActivityResult(
                            ActivityResultContracts.CreateDocument("application/json")
                        ) { uri ->
                            if (uri != null) {
                                coroutineScope.launch {
                                    val ok = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val json = viewModel.buildFullBackupJson()
                                            contentResolver.openOutputStream(uri)?.use { out ->
                                                out.write(json.toByteArray(Charsets.UTF_8))
                                            } ?: error("Cannot open stream")
                                            true
                                        }.getOrDefault(false)
                                    }
                                    Toast.makeText(
                                        this@MainActivity,
                                        if (ok) backupSavedMsg else backupFailedMsg,
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        }

                        val importBackupLauncher = rememberLauncherForActivityResult(
                            ActivityResultContracts.OpenDocument()
                        ) { uri ->
                            if (uri != null) {
                                coroutineScope.launch {
                                    val summary = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val fileName = resolveDocumentDisplayName(uri).orEmpty()
                                            val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                                                ?: return@runCatching null
                                            val isZip = (bytes.size >= 2 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()) ||
                                                fileName.endsWith(".zip", ignoreCase = true)
                                            if (isZip) {
                                                bytes.inputStream().use { viewModel.restoreMusicoletBackupZip(it) }
                                            } else {
                                                viewModel.restoreFullBackupJson(String(bytes, Charsets.UTF_8))
                                            }
                                        }.getOrNull()
                                    }
                                    val msg = if (summary != null) {
                                        String.format(backupRestoredFormat, summary.first, summary.second, summary.third)
                                    } else {
                                        backupFailedMsg
                                    }
                                    Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
                                }
                            }
                        }

                        val launchExportM3u: (PlaylistSummary) -> Unit = { pl ->
                            pendingM3uExport = pl
                            val safeName = pl.name.replace(Regex("[^\\p{L}\\p{N}._ -]"), "_").ifBlank { "playlist" }
                            exportM3uLauncher.launch("$safeName.m3u8")
                        }
                        val launchImportM3u = {
                            importM3uLauncher.launch(arrayOf("*/*"))
                        }
                        val launchExportBackup = {
                            val date = LocalDate.now().toString()
                            exportBackupLauncher.launch("offvocal-backup-$date.json")
                        }
                        val launchImportBackup = {
                            importBackupLauncher.launch(arrayOf("application/zip", "application/json", "*/*"))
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
                                            playlistMemberships = playlistMemberships,
                                            favoriteIds = favoriteIds,
                                            searchHistory = searchHistory,
                                            sortOrder = sortOrder,
                                            currentTrackId = currentTrackId,
                                            searchQuery = searchQuery,
                                            isSearchOpen = isSearchOpen,
                                            selectedTab = libraryTab,
                                            pendingJump = pendingJump,
                                            songsListState = songsListState,
                                            foldersListState = foldersListState,
                                            albumsGridState = albumsGridState,
                                            artistsListState = artistsListState,
                                            onConsumeJump = { pendingJump = null },
                                            onTabChange = { libraryTab = it },
                                            onSortOrderChange = viewModel::setSortOrder,
                                            onRequestPermission = requestPermissions,
                                            onRefresh = viewModel::refreshLibrary,
                                            onSearchChange = viewModel::setSearchQuery,
                                            onSearchOpenChange = viewModel::setSearchOpen,
                                            onClearSearchHistory = viewModel::clearSearchHistory,
                                            onPickSystemFolder = launchSystemFolderPicker,
                                            onRemoveSelectedFolder = viewModel::removeSelectedFolder,
                                            onPlayFromSource = viewModel::playFromSource,
                                            onPlayInNewQueue = { name, list, shuffle ->
                                                viewModel.playInNewQueue(name, list, 0, shuffle)
                                            },
                                            onPlayNext = viewModel::playNextInActiveQueue,
                                            onPlayNextList = viewModel::playNextTracksInActiveQueue,
                                            onAddToActiveQueue = viewModel::addToActiveQueue,
                                            onAddToQueue = viewModel::addToQueue,
                                            onCreateQueueAndAdd = viewModel::createQueueAndAddTracks,
                                            onAddToPlaylists = viewModel::addTracksToPlaylists,
                                            onRemoveFromPlaylists = viewModel::removeTracksFromPlaylists,
                                            onCreatePlaylistAndAdd = viewModel::createPlaylistAndAddTracks,
                                            onToggleFavorite = viewModel::toggleFavorite
                                        )
                                        MainTab.QUEUES -> QueueScreen(
                                            queues = queues,
                                            activeQueue = activeQueue,
                                            items = queueItems,
                                            playlists = playlists,
                                            playlistMemberships = playlistMemberships,
                                            favoriteIds = favoriteIds,
                                            currentItemId = currentItemId,
                                            queueSearchQuery = queueSearchQuery,
                                            listState = queueListState,
                                            onQueueSearchChange = viewModel::setQueueSearchQuery,
                                            onSwitchQueue = viewModel::switchQueue,
                                            onCreateQueue = { viewModel.createQueue(it, makeActive = true) },
                                            onRenameQueue = viewModel::renameQueue,
                                            onDeleteQueue = viewModel::deleteQueue,
                                            onRemoveDuplicates = viewModel::removeQueueDuplicates,
                                            onToggleShuffle = viewModel::toggleShuffle,
                                            onCycleRepeat = viewModel::cycleRepeatMode,
                                            onSaveQueueAsPlaylist = viewModel::saveQueueAsPlaylist,
                                            onAddToQueue = viewModel::addToQueue,
                                            onCreateQueueAndAdd = viewModel::createQueueAndAddTracks,
                                            onAddToPlaylists = viewModel::addTracksToPlaylists,
                                            onRemoveFromPlaylists = viewModel::removeTracksFromPlaylists,
                                            onCreatePlaylistAndAdd = viewModel::createPlaylistAndAddTracks,
                                            onToggleFavorite = viewModel::toggleFavorite,
                                            onGoToAlbum = jumpToAlbum,
                                            onGoToArtist = jumpToArtist,
                                            onGoToFolder = jumpToFolder,
                                            onPlayItem = viewModel::playQueueItem,
                                            onMoveAfterCurrent = viewModel::moveQueueItemAfterCurrent,
                                            onRemoveItem = viewModel::removeFromQueue,
                                            onRemoveItems = viewModel::removeItemsFromQueue,
                                            onMoveItem = viewModel::moveQueueItem,
                                            onClearQueue = viewModel::clearQueue
                                        )
                                        MainTab.PLAYLISTS -> PlaylistsScreen(
                                            playlists = playlists,
                                            playlistMemberships = playlistMemberships,
                                            queues = queues,
                                            libraryTracks = libraryTracks,
                                            favoriteTracks = favoriteTracks,
                                            mostPlayedTracks = mostPlayedTracks,
                                            recentlyPlayedTracks = recentlyPlayedTracks,
                                            favoriteIds = favoriteIds,
                                            observeTracks = viewModel::observePlaylistTracks,
                                            onCreatePlaylist = viewModel::createPlaylist,
                                            onRenamePlaylist = viewModel::renamePlaylist,
                                            onDeletePlaylist = viewModel::deletePlaylist,
                                            onPlayPlaylist = viewModel::playPlaylist,
                                            onPlayFromSource = viewModel::playFromSource,
                                            onPlayNextTracks = viewModel::playNextTracksInActiveQueue,
                                            onAddToActiveQueue = viewModel::addToActiveQueue,
                                            onAddToQueue = viewModel::addToQueue,
                                            onCreateQueueAndAdd = viewModel::createQueueAndAddTracks,
                                            onAddToPlaylists = viewModel::addTracksToPlaylists,
                                            onRemoveFromPlaylists = viewModel::removeTracksFromPlaylists,
                                            onCreatePlaylistAndAdd = viewModel::createPlaylistAndAddTracks,
                                            onToggleFavorite = viewModel::toggleFavorite,
                                            onRemoveItem = viewModel::removePlaylistItem,
                                            onMoveItem = viewModel::movePlaylistItem,
                                            onOpenStats = { showStats = true },
                                            onImportM3u = launchImportM3u,
                                            onExportPlaylistM3u = launchExportM3u
                                        )
                                        MainTab.SETTINGS -> SettingsScreen(
                                            preferences = preferences,
                                            modelStatus = modelStatus,
                                            playbackStateFlow = viewModel.playbackState,
                                            allTracks = allTracks,
                                            historyCount = playHistory.size,
                                            onOpenStats = { showStats = true },
                                            onExportJson = launchExportJson,
                                            onExportCsv = launchExportCsv,
                                            onExportFullBackup = launchExportBackup,
                                            onImportFullBackup = launchImportBackup,
                                            onImportM3u = launchImportM3u,
                                            onClearHistory = viewModel::clearListeningHistory,
                                            onLanguageChange = viewModel::setLanguage,
                                            onAutoCreateQueuesChange = viewModel::setAutoCreateQueues,
                                            onShowNotifKaraokeChange = viewModel::setShowNotificationKaraokeButton,
                                            onMultiArtistChange = viewModel::setMultiArtistEnabled,
                                            onCrossfadeChange = viewModel::setCrossfadeSec,
                                            onVolumeNormalizationChange = viewModel::setVolumeNormalization,
                                            onOpenWidgetSettings = {
                                                startActivity(Intent(this@MainActivity, WidgetConfigActivity::class.java))
                                            },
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

                            if (showStats) {
                                StatsScreen(
                                    history = playHistory,
                                    allTracks = allTracks,
                                    onExportJson = launchExportJson,
                                    onExportCsv = launchExportCsv,
                                    onClose = { showStats = false }
                                )
                            }

                            if (showPlayer) {
                                PlayerOverlay(
                                    viewModel = viewModel,
                                    preferences = preferences,
                                    modelStatus = modelStatus,
                                    activeQueue = activeQueue,
                                    queues = queues,
                                    playlists = playlists,
                                    playlistMemberships = playlistMemberships,
                                    favoriteIds = favoriteIds,
                                    onClose = { showPlayer = false },
                                    onOpenQueue = {
                                        showPlayer = false
                                        currentTab = MainTab.QUEUES
                                    },
                                    onGoToAlbum = jumpToAlbum,
                                    onGoToArtist = jumpToArtist,
                                    onGoToFolder = jumpToFolder
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun resolveDocumentDisplayName(uri: android.net.Uri): String? {
        return runCatching {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
            }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
    }
}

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
    activeQueue: QueueSummary?,
    queues: List<QueueSummary>,
    playlists: List<PlaylistSummary>,
    playlistMemberships: Map<Long, Set<Long>>,
    favoriteIds: Set<Long>,
    onClose: () -> Unit,
    onOpenQueue: () -> Unit,
    onGoToAlbum: (Track) -> Unit,
    onGoToArtist: (Track) -> Unit,
    onGoToFolder: (Track) -> Unit
) {
    val playbackState by viewModel.playbackState.collectAsState()
    PlayerScreen(
        playbackState = playbackState,
        preferences = preferences,
        modelStatus = modelStatus,
        activeQueue = activeQueue,
        queues = queues,
        playlists = playlists,
        playlistMemberships = playlistMemberships,
        favoriteIds = favoriteIds,
        onClose = onClose,
        onOpenQueue = onOpenQueue,
        onGoToAlbum = onGoToAlbum,
        onGoToArtist = onGoToArtist,
        onGoToFolder = onGoToFolder,
        onTogglePlayPause = viewModel::togglePlayPause,
        onSkipNext = viewModel::skipNext,
        onSkipPrevious = viewModel::skipPrevious,
        onSeekTo = viewModel::seekTo,
        onToggleShuffle = viewModel::toggleShuffle,
        onCycleRepeat = viewModel::cycleRepeatMode,
        onToggleFavorite = viewModel::toggleFavorite,
        onToggleAbLoop = viewModel::toggleAbLoop,
        onClearAbLoop = viewModel::clearAbLoop,
        onAddCurrentToQueue = viewModel::addToQueue,
        onCreateQueueAndAdd = viewModel::createQueueAndAddTracks,
        onAddToPlaylists = viewModel::addTracksToPlaylists,
        onRemoveFromPlaylists = viewModel::removeTracksFromPlaylists,
        onCreatePlaylistAndAdd = viewModel::createPlaylistAndAddTracks,
        onSetSleepMinutes = viewModel::setSleepTimerMinutes,
        onSetSleepAfterTracks = viewModel::setSleepAfterTracks,
        onCancelSleepTimer = viewModel::cancelSleepTimer,
        onModeChange = viewModel::setSeparationMode,
        onReductionChange = viewModel::setReductionPercent,
        onPitchChange = viewModel::setPitchSemitones,
        onSpeedChange = viewModel::setPlaybackSpeed,
        onDownloadModel = viewModel::downloadAiModel
    )
}
