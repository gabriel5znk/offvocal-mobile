package com.znk.offvocal.ui

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.znk.offvocal.BuildConfig
import com.znk.offvocal.OffVocalApp
import com.znk.offvocal.R
import com.znk.offvocal.audio.service.PlaybackService
import com.znk.offvocal.data.db.FavoriteTrackEntity
import com.znk.offvocal.data.db.PlayHistoryEntity
import com.znk.offvocal.data.library.FolderPathMatcher
import com.znk.offvocal.data.library.FullBackupCodec
import com.znk.offvocal.data.library.M3uCodec
import com.znk.offvocal.data.library.MusicoletBackupImporter
import com.znk.offvocal.data.library.RestoredBackupData
import com.znk.offvocal.data.library.StatsAggregator
import com.znk.offvocal.data.library.StatsExporter
import com.znk.offvocal.data.library.StatsPeriod
import com.znk.offvocal.domain.model.AlbumGroup
import com.znk.offvocal.domain.model.AppLanguage
import com.znk.offvocal.domain.model.ArtistGroup
import com.znk.offvocal.domain.model.FolderGroup
import com.znk.offvocal.domain.model.KaraokePreferences
import com.znk.offvocal.domain.model.LatencyPreset
import com.znk.offvocal.domain.model.ModelStatus
import com.znk.offvocal.domain.model.PlaybackState
import com.znk.offvocal.domain.model.PlaylistSummary
import com.znk.offvocal.domain.model.QueueItemModel
import com.znk.offvocal.domain.model.QueueSummary
import com.znk.offvocal.domain.model.RepeatMode
import com.znk.offvocal.domain.model.SeparationMode
import com.znk.offvocal.domain.model.Track
import com.znk.offvocal.domain.model.TrackSortOrder
import com.znk.offvocal.domain.model.WidgetThemeStyle
import com.znk.offvocal.i18n.LocaleHelper
import com.znk.offvocal.ui.widget.OffVocalWidgetProvider
import java.io.InputStream
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LibraryTab(@StringRes val labelRes: Int) {
    SONGS(R.string.library_tab_songs),
    FOLDERS(R.string.library_tab_folders),
    ALBUMS(R.string.library_tab_albums),
    ARTISTS(R.string.library_tab_artists)
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as OffVocalApp
    private val mediaRepo = app.mediaStoreRepository
    private val playlistRepo = app.playlistRepository
    private val libraryMetaDao = app.database.libraryMetaDao()
    private val queueManager = app.queueManager
    private val prefsRepo = app.preferencesRepository
    private val modelManager = app.modelManager
    private val controller = app.playbackController

    private val _allTracks = MutableStateFlow<List<Track>>(emptyList())
    val allTracks: StateFlow<List<Track>> = _allTracks.asStateFlow()

    private val liveTrackMap: StateFlow<Map<Long, Track>> = _allTracks
        .map { list -> list.associateBy { it.id } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isSearchOpen = MutableStateFlow(false)
    val isSearchOpen: StateFlow<Boolean> = _isSearchOpen.asStateFlow()

    private val _queueSearchQuery = MutableStateFlow("")
    val queueSearchQuery: StateFlow<String> = _queueSearchQuery.asStateFlow()

    private val _sortOrder = MutableStateFlow(TrackSortOrder.TITLE_ASC)
    val sortOrder: StateFlow<TrackSortOrder> = _sortOrder.asStateFlow()

    private val _hasAudioPermission = MutableStateFlow(false)
    val hasAudioPermission: StateFlow<Boolean> = _hasAudioPermission.asStateFlow()

    val preferences: StateFlow<KaraokePreferences> = prefsRepo.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), KaraokePreferences())

    val searchHistory: StateFlow<List<String>> = prefsRepo.searchHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val modelStatus: StateFlow<ModelStatus> = modelManager.status
    val playbackState: StateFlow<PlaybackState> = controller.state

    // Isolated IDs so Library/Queue lists do NOT recompose on every 150 ms positionMs tick.
    val currentTrackId: StateFlow<Long?> = controller.state
        .map { it.currentTrack?.id }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val currentItemId: StateFlow<Long?> = controller.state
        .map { it.currentItemId }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val queues: StateFlow<List<QueueSummary>> = queueManager.observeQueues()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val activeQueue: StateFlow<QueueSummary?> = queues
        .map { list -> list.firstOrNull { it.isActive } ?: list.firstOrNull() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // Hydrates queue items with live MediaStore metadata so TrackInfo & artwork are always accurate.
    val activeQueueItems: StateFlow<List<QueueItemModel>> = combine(
        activeQueue.flatMapLatest { queue ->
            if (queue == null) flowOf(emptyList())
            else queueManager.observeQueueItems(queue.id).map { items ->
                if (queue.shuffleEnabled) items.sortedBy { it.shuffleOrder }
                else items.sortedBy { it.sortOrder }
            }
        },
        liveTrackMap
    ) { items, trackById ->
        if (trackById.isEmpty()) items
        else items.map { item ->
            val live = trackById[item.track.id]
            if (live != null) item.copy(track = live) else item
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val playlists: StateFlow<List<PlaylistSummary>> = playlistRepo.observePlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val playlistMemberships: StateFlow<Map<Long, Set<Long>>> = playlistRepo.observePlaylistMemberships()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    private val favoriteIdList: StateFlow<List<Long>> = libraryMetaDao.observeFavoriteIds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val favoriteIds: StateFlow<Set<Long>> = favoriteIdList
        .map { it.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val playHistory: StateFlow<List<PlayHistoryEntity>> = libraryMetaDao.observePlayHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allDeviceFolders: StateFlow<List<FolderGroup>> = _allTracks
        .combine(_hasAudioPermission) { tracks, _ -> mediaRepo.groupByFolder(tracks) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val libraryTracks: StateFlow<List<Track>> = combine(_allTracks, preferences) { tracks, prefs ->
        val selected = prefs.selectedFolderPaths
        if (selected.isEmpty()) emptyList()
        else tracks.filter { FolderPathMatcher.isInsideAnyRoot(it.folderPath, selected) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val filteredTracks: StateFlow<List<Track>> = combine(
        libraryTracks,
        _searchQuery,
        _sortOrder
    ) { folderScoped, query, sort ->
        val q = query.trim().lowercase()
        val matching = if (q.isEmpty()) folderScoped
        else folderScoped.filter {
            it.title.lowercase().contains(q) ||
                it.artist.lowercase().contains(q) ||
                it.album.lowercase().contains(q) ||
                it.folderName.lowercase().contains(q)
        }
        when (sort) {
            TrackSortOrder.TITLE_ASC -> matching.sortedBy { it.title.lowercase() }
            TrackSortOrder.TITLE_DESC -> matching.sortedByDescending { it.title.lowercase() }
            TrackSortOrder.ARTIST_ASC -> matching.sortedWith(compareBy({ it.artist.lowercase() }, { it.title.lowercase() }))
            TrackSortOrder.ALBUM_ASC -> matching.sortedWith(compareBy({ it.album.lowercase() }, { it.title.lowercase() }))
            TrackSortOrder.DATE_ADDED_DESC -> matching.sortedByDescending { it.dateAddedSec }
            TrackSortOrder.DURATION_DESC -> matching.sortedByDescending { it.durationMs }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val favoriteTracks: StateFlow<List<Track>> = combine(favoriteIdList, libraryTracks) { favIds, lib ->
        if (favIds.isEmpty() || lib.isEmpty()) return@combine emptyList()
        val byId = lib.associateBy { it.id }
        favIds.mapNotNull { byId[it] }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val trackStats = libraryMetaDao.observeTrackStats()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val mostPlayedTracks: StateFlow<List<Track>> = combine(trackStats, libraryTracks) { stats, lib ->
        if (stats.isEmpty() || lib.isEmpty()) return@combine emptyList()
        val byId = lib.associateBy { it.id }
        stats.filter { it.playCount > 0 }
            .sortedWith(compareByDescending<com.znk.offvocal.data.db.TrackStatsEntity> { it.playCount }.thenByDescending { it.lastPlayedAt })
            .take(50)
            .mapNotNull { byId[it.mediaStoreId] }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentlyPlayedTracks: StateFlow<List<Track>> = combine(trackStats, libraryTracks) { stats, lib ->
        if (stats.isEmpty() || lib.isEmpty()) return@combine emptyList()
        val byId = lib.associateBy { it.id }
        stats.filter { it.lastPlayedAt > 0L }
            .sortedByDescending { it.lastPlayedAt }
            .take(50)
            .mapNotNull { byId[it.mediaStoreId] }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val folders: StateFlow<List<FolderGroup>> = filteredTracks
        .map { mediaRepo.groupByFolder(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val albums: StateFlow<List<AlbumGroup>> = filteredTracks
        .map { mediaRepo.groupByAlbum(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val artists: StateFlow<List<ArtistGroup>> = combine(filteredTracks, preferences) { tracks, prefs ->
        mediaRepo.groupByArtist(tracks, splitMultiArtists = prefs.multiArtistEnabled)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private fun localizedString(@StringRes resId: Int, vararg args: Any): String {
        val ctx = LocaleHelper.applyLanguage(app, preferences.value.language)
        return if (args.isEmpty()) ctx.getString(resId) else ctx.getString(resId, *args)
    }

    init {
        viewModelScope.launch {
            val defaultQueue = queueManager.ensureDefaultQueue(localizedString(R.string.queue_default_name))
            val repeatMode = RepeatMode.entries
                .firstOrNull { it.name == defaultQueue.repeatMode }
                ?: RepeatMode.OFF
            controller.setActiveQueue(defaultQueue.id, defaultQueue.shuffleEnabled, repeatMode)
        }
        viewModelScope.launch {
            prefsRepo.preferences.collect { prefs ->
                controller.updatePreferences(prefs)
            }
        }
    }

    fun onPermissionResult(granted: Boolean) {
        _hasAudioPermission.value = granted
        if (granted) refreshLibrary()
    }

    fun refreshLibrary() {
        viewModelScope.launch {
            val prefs = preferences.value
            _allTracks.value = mediaRepo.loadTracks(
                minDurationSec = prefs.minDurationSec,
                language = prefs.language
            )
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
        if (query.isNotEmpty()) _isSearchOpen.value = true
    }

    fun setSearchOpen(open: Boolean) {
        _isSearchOpen.value = open
        if (!open) _searchQuery.value = ""
    }

    fun recordSearchQuery(query: String) {
        viewModelScope.launch { prefsRepo.addSearchHistory(query) }
    }

    fun clearSearchHistory() {
        viewModelScope.launch { prefsRepo.clearSearchHistory() }
    }

    fun setQueueSearchQuery(query: String) {
        _queueSearchQuery.value = query
    }

    fun setSortOrder(order: TrackSortOrder) {
        _sortOrder.value = order
    }

    fun setSleepTimerMinutes(minutes: Int) = controller.setSleepTimerMinutes(minutes)
    fun setSleepAtEndOfTrack() = controller.setSleepAtEndOfTrack()
    fun setSleepAfterTracks(count: Int) = controller.setSleepAfterTracks(count)
    fun cancelSleepTimer() = controller.cancelSleepTimer()

    fun toggleAbLoop() = controller.toggleAbLoop()
    fun clearAbLoop() = controller.clearAbLoop()

    fun toggleFavorite(trackId: Long) {
        viewModelScope.launch {
            libraryMetaDao.toggleFavorite(trackId)
        }
    }

    suspend fun buildHistoryCsvExport(): String {
        val rows = libraryMetaDao.getAllPlayHistory()
        return StatsExporter.toCsv(rows)
    }

    suspend fun buildHistoryJsonExport(): String {
        val rows = libraryMetaDao.getAllPlayHistory()
        val recap = StatsAggregator.computeRecap(rows, StatsPeriod.ALL_TIME)
        return StatsExporter.toJson(
            history = rows,
            recap = recap,
            favorites = favoriteTracks.value,
            appVersion = BuildConfig.VERSION_NAME
        )
    }

    fun clearListeningHistory() {
        viewModelScope.launch {
            libraryMetaDao.clearPlayHistory()
            libraryMetaDao.clearTrackStats()
        }
    }

    suspend fun exportPlaylistM3u(playlistId: Long): String {
        val rawTracks = playlistRepo.getPlaylistTracks(playlistId)
        val hydrated = rawTracks.map { liveTrackMap.value[it.id] ?: it }
        return M3uCodec.exportM3u(hydrated)
    }

    suspend fun importPlaylistM3u(playlistName: String, rawM3u: String): Pair<Int, Int> {
        val entries = M3uCodec.parseM3u(rawM3u)
        if (entries.isEmpty()) return 0 to 0
        val matched = M3uCodec.matchTracks(entries, _allTracks.value)
        if (matched.isNotEmpty()) {
            val cleanName = playlistName.substringBeforeLast('.').trim()
                .ifEmpty { localizedString(R.string.playlists_new_default_name) }
            val plId = playlistRepo.createPlaylist(cleanName, localizedString(R.string.playlists_new_default_name))
            playlistRepo.addTracks(plId, matched, skipDuplicates = true)
        }
        return matched.size to entries.size
    }

    suspend fun importSingleMplPlaylist(fileName: String, rawBytes: ByteArray): Pair<Int, Int> {
        val (matched, total) = MusicoletBackupImporter.importSingleMpl(rawBytes, _allTracks.value)
        if (matched.isNotEmpty()) {
            val cleanName = fileName.substringBeforeLast('.').trim()
                .ifEmpty { localizedString(R.string.playlists_new_default_name) }
            val plId = playlistRepo.createPlaylist(cleanName, localizedString(R.string.playlists_new_default_name))
            playlistRepo.addTracks(plId, matched, skipDuplicates = true)
        }
        return matched.size to total
    }

    suspend fun buildFullBackupJson(): String {
        val allPlaylists = playlists.value.map { summary ->
            val raw = playlistRepo.getPlaylistTracks(summary.id)
            summary.name to raw.map { liveTrackMap.value[it.id] ?: it }
        }
        val stats = trackStats.value
        val history = libraryMetaDao.getAllPlayHistory()
        return FullBackupCodec.exportBackupJson(
            appVersion = BuildConfig.VERSION_NAME,
            preferences = preferences.value,
            playlists = allPlaylists,
            favorites = favoriteTracks.value,
            trackStats = stats,
            trackById = liveTrackMap.value,
            playHistory = history
        )
    }

    suspend fun restoreFullBackupJson(rawJson: String): Triple<Int, Int, Int>? {
        val restored = FullBackupCodec.parseBackupJson(rawJson, _allTracks.value) ?: return null
        return applyRestoredBackup(restored)
    }

    suspend fun restoreMusicoletBackupZip(zipStream: InputStream): Triple<Int, Int, Int>? {
        val restored = MusicoletBackupImporter.importBackupZip(app, zipStream, _allTracks.value) ?: return null
        return applyRestoredBackup(restored)
    }

    private suspend fun applyRestoredBackup(restored: RestoredBackupData): Triple<Int, Int, Int> {
        // Restore playlists (create new or append missing tracks into same-named playlist)
        val existingByName = playlists.value.associateBy { it.name.trim().lowercase() }.toMutableMap()
        var restoredPlaylists = 0
        for (pl in restored.playlists) {
            if (pl.tracks.isEmpty()) continue
            val key = pl.name.trim().lowercase()
            val existing = existingByName[key]
            val plId = existing?.id ?: playlistRepo.createPlaylist(pl.name, localizedString(R.string.playlists_new_default_name))
            playlistRepo.addTracks(plId, pl.tracks, skipDuplicates = true)
            restoredPlaylists++
        }

        // Restore favorites
        for (favId in restored.favoriteTrackIds) {
            libraryMetaDao.insertFavorite(FavoriteTrackEntity(mediaStoreId = favId))
        }

        // Merge play counts (keep max count & latest timestamp so restoring never lowers counts)
        for (st in restored.trackStats) {
            val current = libraryMetaDao.getTrackStats(st.mediaStoreId)
            val merged = com.znk.offvocal.data.db.TrackStatsEntity(
                mediaStoreId = st.mediaStoreId,
                playCount = maxOf(current?.playCount ?: 0, st.playCount),
                lastPlayedAt = maxOf(current?.lastPlayedAt ?: 0L, st.lastPlayedAt)
            )
            libraryMetaDao.upsertTrackStats(merged)
        }

        // Merge play history deduplicating by (playedAt, title) and inserting in fast batches
        val existingKeys = libraryMetaDao.getAllPlayHistory()
            .map { "${it.playedAt}|${it.title.lowercase()}" }
            .toHashSet()
        val newHistoryRows = ArrayList<PlayHistoryEntity>(restored.playHistory.size)
        for (row in restored.playHistory) {
            val key = "${row.playedAt}|${row.title.lowercase()}"
            if (existingKeys.add(key)) {
                newHistoryRows.add(row)
            }
        }
        newHistoryRows.chunked(500).forEach { batch ->
            libraryMetaDao.insertPlayHistoryBatch(batch)
        }

        // Restore settings
        restored.settings?.let { s ->
            s.language?.let { prefsRepo.setLanguage(it) }
            s.autoCreateQueues?.let { prefsRepo.setAutoCreateQueues(it) }
            s.showNotificationKaraokeButton?.let { prefsRepo.setShowNotificationKaraokeButton(it) }
            s.multiArtistEnabled?.let { prefsRepo.setMultiArtistEnabled(it) }
            s.crossfadeSec?.let { prefsRepo.setCrossfadeSec(it) }
            s.volumeNormalization?.let { prefsRepo.setVolumeNormalization(it) }
            s.latencyPreset?.let { prefsRepo.setLatencyPreset(it) }
            s.preferAiModel?.let { prefsRepo.setPreferAiModel(it) }
            s.minDurationSec?.let { prefsRepo.setMinDurationSec(it) }
        }

        return Triple(restoredPlaylists, restored.favoriteTrackIds.size, newHistoryRows.size)
    }

    fun saveQueueAsPlaylist(name: String, queueId: Long) {
        viewModelScope.launch {
            val items = activeQueueItems.value.filter { it.queueId == queueId }
            if (items.isEmpty()) return@launch
            val playlistId = playlistRepo.createPlaylist(name, localizedString(R.string.playlists_new_default_name))
            playlistRepo.addTracks(playlistId, items.map { it.track })
        }
    }

    // --- Playback actions with Musicolet automatic multi-queue support ---

    fun playFromSource(
        sourceKey: String,
        queueName: String,
        tracks: List<Track>,
        startIndex: Int = 0,
        forceShuffle: Boolean? = null
    ) {
        if (tracks.isEmpty()) return
        val q = _searchQuery.value.trim()
        if (q.length >= 2) recordSearchQuery(q)
        viewModelScope.launch {
            controller.saveActiveQueuePositionNow()
            val prefs = preferences.value
            val result = queueManager.openOrCreateQueueForSource(
                sourceKey = sourceKey,
                queueName = queueName,
                tracks = tracks,
                startIndex = startIndex,
                forceShuffle = forceShuffle,
                autoCreateQueues = prefs.autoCreateQueues,
                defaultQueueName = localizedString(R.string.queue_default_name)
            ) ?: return@launch
            val (queue, selected) = result
            val repeatMode = RepeatMode.entries.firstOrNull { it.name == queue.repeatMode } ?: RepeatMode.OFF
            val hydrated = liveTrackMap.value[selected.track.id] ?: selected.track
            controller.setActiveQueue(queue.id, queue.shuffleEnabled, repeatMode)
            PlaybackService.ensureStarted(app)
            controller.playTrack(queue.id, selected.itemId, hydrated, 0L)
        }
    }

    fun playInNewQueue(queueName: String, tracks: List<Track>, startIndex: Int = 0, forceShuffle: Boolean? = null) {
        if (tracks.isEmpty()) return
        viewModelScope.launch {
            controller.saveActiveQueuePositionNow()
            val result = queueManager.playInNewQueue(
                name = queueName,
                tracks = tracks,
                startIndex = startIndex,
                forceShuffle = forceShuffle,
                defaultName = localizedString(R.string.queue_new_default_name)
            ) ?: return@launch
            val (queue, selected) = result
            val repeatMode = RepeatMode.entries.firstOrNull { it.name == queue.repeatMode } ?: RepeatMode.OFF
            val hydrated = liveTrackMap.value[selected.track.id] ?: selected.track
            controller.setActiveQueue(queue.id, queue.shuffleEnabled, repeatMode)
            PlaybackService.ensureStarted(app)
            controller.playTrack(queue.id, selected.itemId, hydrated, 0L)
        }
    }

    fun playFromList(tracks: List<Track>, startIndex: Int) {
        val q = _searchQuery.value.trim()
        val (key, name) = if (q.isNotEmpty()) {
            "search:${q.lowercase()}" to localizedString(R.string.queue_source_search, q)
        } else {
            "songs:all" to localizedString(R.string.playlists_smart_all)
        }
        playFromSource(key, name, tracks, startIndex, forceShuffle = null)
    }

    fun playListShuffled(tracks: List<Track>) {
        playFromSource(
            sourceKey = "songs:all",
            queueName = localizedString(R.string.playlists_smart_all),
            tracks = tracks,
            startIndex = 0,
            forceShuffle = true
        )
    }

    fun playNextTracksInActiveQueue(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        viewModelScope.launch {
            val queue = queueManager.ensureDefaultQueue(localizedString(R.string.queue_default_name))
            queueManager.insertNextTracks(queue.id, tracks)
        }
    }

    fun playQueueItem(item: QueueItemModel) {
        viewModelScope.launch {
            val selected = queueManager.selectItem(item.queueId, item.itemId, 0L) ?: return@launch
            val hydrated = liveTrackMap.value[selected.track.id] ?: selected.track
            PlaybackService.ensureStarted(app)
            controller.playTrack(item.queueId, selected.itemId, hydrated, 0L)
        }
    }

    fun togglePlayPause() {
        PlaybackService.ensureStarted(app)
        controller.togglePlayPause()
    }

    fun skipNext() = controller.skipNext(ignoreRepeatOne = true)
    fun skipPrevious() = controller.skipPrevious()
    fun seekTo(positionMs: Long) = controller.seekTo(positionMs)

    fun toggleShuffle() {
        viewModelScope.launch {
            val queue = activeQueue.value ?: queueManager.ensureDefaultQueue(localizedString(R.string.queue_default_name)).let {
                QueueSummary(it.id, it.name, 0, it.currentItemId, it.positionMs, it.shuffleEnabled, RepeatMode.OFF, true)
            }
            val enabled = queueManager.toggleShuffle(queue.id)
            controller.setActiveQueue(queue.id, enabled, queue.repeatMode)
        }
    }

    fun cycleRepeatMode() {
        viewModelScope.launch {
            val queue = activeQueue.value ?: return@launch
            val next = queueManager.cycleRepeatMode(queue.id)
            controller.setActiveQueue(queue.id, queue.shuffleEnabled, next)
        }
    }

    // --- Multi-queue actions ---

    fun createQueue(name: String, makeActive: Boolean = true) {
        viewModelScope.launch {
            if (makeActive) controller.saveActiveQueuePositionNow()
            val id = queueManager.createQueue(
                name = name,
                makeActive = makeActive,
                defaultName = localizedString(R.string.queue_new_default_name)
            )
            if (makeActive) {
                controller.setActiveQueue(id, false, RepeatMode.OFF)
            }
        }
    }

    fun createQueueAndAddTracks(name: String, tracks: List<Track>) {
        viewModelScope.launch {
            val id = queueManager.createQueue(
                name = name,
                makeActive = false,
                defaultName = localizedString(R.string.queue_new_default_name)
            )
            queueManager.appendTracks(id, tracks)
        }
    }

    fun switchQueue(queue: QueueSummary) {
        viewModelScope.launch {
            val wasPlaying = controller.state.value.isPlaying
            controller.saveActiveQueuePositionNow()
            queueManager.switchActiveQueue(queue.id)
            val snapshot = queueManager.getQueueSnapshot(queue.id)
            val repeatMode = RepeatMode.entries.firstOrNull { it.name == snapshot?.repeatMode } ?: queue.repeatMode
            val shuffleEnabled = snapshot?.shuffleEnabled ?: queue.shuffleEnabled
            val savedPos = snapshot?.positionMs ?: queue.positionMs
            controller.setActiveQueue(queue.id, shuffleEnabled, repeatMode)
            val current = queueManager.getCurrentItem(queue.id)
            if (current != null) {
                val hydrated = liveTrackMap.value[current.track.id] ?: current.track
                if (wasPlaying) PlaybackService.ensureStarted(app)
                controller.loadQueuePosition(queue.id, current.itemId, hydrated, savedPos, autoPlay = wasPlaying)
            } else {
                controller.pause()
            }
        }
    }

    fun renameQueue(queueId: Long, newName: String) {
        viewModelScope.launch { queueManager.renameQueue(queueId, newName) }
    }

    fun deleteQueue(queueId: Long) {
        viewModelScope.launch {
            val deletingActive = activeQueue.value?.id == queueId
            queueManager.deleteQueue(queueId)
            if (deletingActive) {
                val nextActive = queueManager.ensureDefaultQueue(localizedString(R.string.queue_default_name))
                val repeatMode = RepeatMode.entries.firstOrNull { it.name == nextActive.repeatMode } ?: RepeatMode.OFF
                controller.setActiveQueue(nextActive.id, nextActive.shuffleEnabled, repeatMode)
                val current = queueManager.getCurrentItem(nextActive.id)
                if (current != null) {
                    val hydrated = liveTrackMap.value[current.track.id] ?: current.track
                    controller.loadQueuePosition(nextActive.id, current.itemId, hydrated, nextActive.positionMs, autoPlay = false)
                } else {
                    controller.pause()
                }
            }
        }
    }

    fun playNextInActiveQueue(track: Track) {
        viewModelScope.launch {
            val queue = queueManager.ensureDefaultQueue(localizedString(R.string.queue_default_name))
            queueManager.insertNext(queue.id, track)
        }
    }

    fun addToActiveQueue(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        viewModelScope.launch {
            val queue = queueManager.ensureDefaultQueue(localizedString(R.string.queue_default_name))
            queueManager.appendTracks(queue.id, tracks)
        }
    }

    fun addToQueue(queueId: Long, tracks: List<Track>) {
        viewModelScope.launch { queueManager.appendTracks(queueId, tracks) }
    }

    fun removeFromQueue(queueId: Long, itemId: Long) {
        viewModelScope.launch { queueManager.removeItem(queueId, itemId) }
    }

    fun removeItemsFromQueue(queueId: Long, itemIds: Set<Long>) {
        if (itemIds.isEmpty()) return
        viewModelScope.launch { queueManager.removeItems(queueId, itemIds) }
    }

    fun moveQueueItem(queueId: Long, fromIndex: Int, toIndex: Int) {
        viewModelScope.launch { queueManager.moveItem(queueId, fromIndex, toIndex) }
    }

    fun moveQueueItemAfterCurrent(queueId: Long, itemId: Long) {
        viewModelScope.launch { queueManager.moveItemAfterCurrent(queueId, itemId) }
    }

    fun removeQueueDuplicates(queueId: Long) {
        viewModelScope.launch { queueManager.removeDuplicates(queueId) }
    }

    fun clearQueue(queueId: Long) {
        viewModelScope.launch {
            queueManager.clearQueue(queueId)
            controller.pause()
        }
    }

    // --- Playlist actions ---

    fun observePlaylistTracks(playlistId: Long): Flow<List<Pair<Long, Track>>> {
        return combine(playlistRepo.observePlaylistTracks(playlistId), liveTrackMap) { items, byId ->
            if (byId.isEmpty()) items
            else items.map { (itemId, track) -> itemId to (byId[track.id] ?: track) }
        }
    }

    fun createPlaylist(name: String) {
        viewModelScope.launch {
            playlistRepo.createPlaylist(name, localizedString(R.string.playlists_new_default_name))
        }
    }

    fun createPlaylistAndAddTracks(name: String, tracks: List<Track>) {
        viewModelScope.launch {
            val id = playlistRepo.createPlaylist(name, localizedString(R.string.playlists_new_default_name))
            if (tracks.isNotEmpty()) {
                playlistRepo.addTracks(id, tracks, skipDuplicates = true)
            }
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        viewModelScope.launch { playlistRepo.renamePlaylist(playlistId, newName) }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch { playlistRepo.deletePlaylist(playlistId) }
    }

    fun addTracksToPlaylist(playlistId: Long, tracks: List<Track>) {
        viewModelScope.launch { playlistRepo.addTracks(playlistId, tracks, skipDuplicates = true) }
    }

    fun addTracksToPlaylists(playlistIds: Set<Long>, tracks: List<Track>) {
        viewModelScope.launch { playlistRepo.addTracksToPlaylists(playlistIds, tracks) }
    }

    fun removeTracksFromPlaylists(playlistIds: Set<Long>, tracks: List<Track>) {
        viewModelScope.launch {
            playlistRepo.removeTracksFromPlaylists(playlistIds, tracks.map { it.id })
        }
    }

    fun removePlaylistItem(itemId: Long) {
        viewModelScope.launch { playlistRepo.removeItem(itemId) }
    }

    fun movePlaylistItem(playlistId: Long, fromIndex: Int, toIndex: Int) {
        viewModelScope.launch { playlistRepo.moveItem(playlistId, fromIndex, toIndex) }
    }

    fun playPlaylist(playlistId: Long, playlistName: String? = null, startIndex: Int = 0, forceShuffle: Boolean? = null) {
        viewModelScope.launch {
            val rawTracks = playlistRepo.getPlaylistTracks(playlistId)
            val tracks = rawTracks.map { liveTrackMap.value[it.id] ?: it }
            if (tracks.isNotEmpty()) {
                val resolvedName = playlistName
                    ?: playlists.value.firstOrNull { it.id == playlistId }?.name
                    ?: localizedString(R.string.playlists_new_default_name)
                playFromSource(
                    sourceKey = "playlist:$playlistId",
                    queueName = resolvedName,
                    tracks = tracks,
                    startIndex = startIndex,
                    forceShuffle = forceShuffle
                )
            }
        }
    }

    // --- Karaoke & Settings actions ---

    fun setSeparationMode(mode: SeparationMode) {
        viewModelScope.launch { prefsRepo.setMode(mode) }
    }

    fun setReductionPercent(percent: Int) {
        viewModelScope.launch { prefsRepo.setReductionPercent(percent) }
    }

    fun setPitchSemitones(semitones: Int) {
        viewModelScope.launch { prefsRepo.setPitchSemitones(semitones) }
    }

    fun setPlaybackSpeed(speed: Float) {
        viewModelScope.launch { prefsRepo.setPlaybackSpeed(speed) }
    }

    fun setLatencyPreset(preset: LatencyPreset) {
        viewModelScope.launch { prefsRepo.setLatencyPreset(preset) }
    }

    fun setPreferAiModel(preferAi: Boolean) {
        viewModelScope.launch { prefsRepo.setPreferAiModel(preferAi) }
    }

    fun setAutoCreateQueues(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setAutoCreateQueues(enabled) }
    }

    fun setShowNotificationKaraokeButton(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setShowNotificationKaraokeButton(enabled) }
    }

    fun setMultiArtistEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setMultiArtistEnabled(enabled) }
    }

    fun setCrossfadeSec(seconds: Int) {
        viewModelScope.launch { prefsRepo.setCrossfadeSec(seconds) }
    }

    fun setVolumeNormalization(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setVolumeNormalization(enabled) }
    }

    fun setWidgetThemeStyle(style: WidgetThemeStyle) {
        viewModelScope.launch {
            prefsRepo.setWidgetThemeStyle(style)
            OffVocalWidgetProvider.requestUpdate(app)
        }
    }

    fun setWidgetOpacityPercent(percent: Int) {
        viewModelScope.launch {
            prefsRepo.setWidgetOpacityPercent(percent)
            OffVocalWidgetProvider.requestUpdate(app)
        }
    }

    fun setWidgetPillCorners(pill: Boolean) {
        viewModelScope.launch {
            prefsRepo.setWidgetPillCorners(pill)
            OffVocalWidgetProvider.requestUpdate(app)
        }
    }

    fun setWidgetShowKaraoke(show: Boolean) {
        viewModelScope.launch {
            prefsRepo.setWidgetShowKaraoke(show)
            OffVocalWidgetProvider.requestUpdate(app)
        }
    }

    fun setMinDurationSec(seconds: Int) {
        viewModelScope.launch {
            prefsRepo.setMinDurationSec(seconds)
            if (_hasAudioPermission.value) refreshLibrary()
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            prefsRepo.setLanguage(language)
            if (_hasAudioPermission.value) {
                val minSec = preferences.value.minDurationSec
                _allTracks.value = mediaRepo.loadTracks(minDurationSec = minSec, language = language)
            }
        }
    }

    fun addSelectedFolder(path: String) {
        val norm = FolderPathMatcher.normalize(path)
        if (norm.isEmpty()) return
        viewModelScope.launch {
            val current = preferences.value.selectedFolderPaths + norm
            prefsRepo.setSelectedFolders(current)
            if (_hasAudioPermission.value) refreshLibrary()
        }
    }

    fun removeSelectedFolder(path: String) {
        viewModelScope.launch {
            val current = preferences.value.selectedFolderPaths - path
            prefsRepo.setSelectedFolders(current)
        }
    }

    fun setSelectedFolders(paths: Set<String>) {
        viewModelScope.launch {
            prefsRepo.setSelectedFolders(paths)
        }
    }

    fun downloadAiModel() {
        viewModelScope.launch { modelManager.downloadRequiredModels(preferences.value.language) }
    }

    fun deleteAiModel() {
        viewModelScope.launch { modelManager.deleteModels() }
    }
}
