package com.znk.offvocal.ui

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.znk.offvocal.OffVocalApp
import com.znk.offvocal.R
import com.znk.offvocal.audio.service.PlaybackService
import com.znk.offvocal.data.library.FolderPathMatcher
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
import com.znk.offvocal.domain.model.SeparationMode
import com.znk.offvocal.domain.model.Track
import com.znk.offvocal.domain.model.TrackSortOrder
import com.znk.offvocal.i18n.LocaleHelper
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
    private val queueManager = app.queueManager
    private val prefsRepo = app.preferencesRepository
    private val modelManager = app.modelManager
    private val controller = app.playbackController

    private val _allTracks = MutableStateFlow<List<Track>>(emptyList())
    val allTracks: StateFlow<List<Track>> = _allTracks.asStateFlow()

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

    val activeQueueItems: StateFlow<List<QueueItemModel>> = activeQueue
        .flatMapLatest { queue ->
            if (queue == null) flowOf(emptyList())
            else queueManager.observeQueueItems(queue.id).map { items ->
                if (queue.shuffleEnabled) items.sortedBy { it.shuffleOrder }
                else items.sortedBy { it.sortOrder }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val playlists: StateFlow<List<PlaylistSummary>> = playlistRepo.observePlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allDeviceFolders: StateFlow<List<FolderGroup>> = _allTracks
        .combine(_hasAudioPermission) { tracks, _ -> mediaRepo.groupByFolder(tracks) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val filteredTracks: StateFlow<List<Track>> = combine(
        _allTracks,
        preferences,
        _searchQuery,
        _sortOrder
    ) { tracks, prefs, query, sort ->
        val selected = prefs.selectedFolderPaths
        val folderScoped = if (selected.isEmpty()) {
            emptyList()
        } else {
            tracks.filter { FolderPathMatcher.isInsideAnyRoot(it.folderPath, selected) }
        }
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

    val folders: StateFlow<List<FolderGroup>> = combine(filteredTracks) { (tracks) ->
        mediaRepo.groupByFolder(tracks)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val albums: StateFlow<List<AlbumGroup>> = combine(filteredTracks) { (tracks) ->
        mediaRepo.groupByAlbum(tracks)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val artists: StateFlow<List<ArtistGroup>> = combine(filteredTracks) { (tracks) ->
        mediaRepo.groupByArtist(tracks)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private fun localizedString(@StringRes resId: Int): String {
        return LocaleHelper.applyLanguage(app, preferences.value.language).getString(resId)
    }

    init {
        viewModelScope.launch {
            val defaultQueue = queueManager.ensureDefaultQueue(localizedString(R.string.queue_default_name))
            val repeatMode = com.znk.offvocal.domain.model.RepeatMode.entries
                .firstOrNull { it.name == defaultQueue.repeatMode }
                ?: com.znk.offvocal.domain.model.RepeatMode.OFF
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
    fun cancelSleepTimer() = controller.cancelSleepTimer()

    fun saveQueueAsPlaylist(name: String, queueId: Long) {
        viewModelScope.launch {
            val items = activeQueueItems.value.filter { it.queueId == queueId }
            if (items.isEmpty()) return@launch
            val playlistId = playlistRepo.createPlaylist(name, localizedString(R.string.playlists_new_default_name))
            playlistRepo.addTracks(playlistId, items.map { it.track })
        }
    }

    // --- Playback actions ---

    fun playFromList(tracks: List<Track>, startIndex: Int) {
        if (tracks.isEmpty()) return
        val q = _searchQuery.value.trim()
        if (q.length >= 2) recordSearchQuery(q)
        viewModelScope.launch {
            val queue = queueManager.ensureDefaultQueue(localizedString(R.string.queue_default_name))
            val selected = queueManager.replaceQueueAndSelect(queue.id, tracks, startIndex) ?: return@launch
            PlaybackService.ensureStarted(app)
            controller.playTrack(queue.id, selected.itemId, selected.track, 0L)
        }
    }

    fun playListShuffled(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        viewModelScope.launch {
            val queue = queueManager.ensureDefaultQueue(localizedString(R.string.queue_default_name))
            val selected = queueManager.replaceQueueAndSelect(queue.id, tracks, 0, forceShuffle = true) ?: return@launch
            val repeatMode = com.znk.offvocal.domain.model.RepeatMode.entries
                .firstOrNull { it.name == queue.repeatMode }
                ?: com.znk.offvocal.domain.model.RepeatMode.OFF
            controller.setActiveQueue(queue.id, true, repeatMode)
            PlaybackService.ensureStarted(app)
            controller.playTrack(queue.id, selected.itemId, selected.track, 0L)
        }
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
            PlaybackService.ensureStarted(app)
            controller.playTrack(item.queueId, selected.itemId, selected.track, 0L)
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
                QueueSummary(it.id, it.name, 0, it.currentItemId, it.positionMs, it.shuffleEnabled, com.znk.offvocal.domain.model.RepeatMode.OFF, true)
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
            val id = queueManager.createQueue(
                name = name,
                makeActive = makeActive,
                defaultName = localizedString(R.string.queue_new_default_name)
            )
            if (makeActive) {
                controller.setActiveQueue(id, false, com.znk.offvocal.domain.model.RepeatMode.OFF)
            }
        }
    }

    fun switchQueue(queue: QueueSummary) {
        viewModelScope.launch {
            queueManager.switchActiveQueue(queue.id)
            controller.setActiveQueue(queue.id, queue.shuffleEnabled, queue.repeatMode)
            val current = queueManager.getCurrentItem(queue.id)
            if (current != null) {
                controller.playTrack(queue.id, current.itemId, current.track, queue.positionMs)
                controller.pause()
            }
        }
    }

    fun renameQueue(queueId: Long, newName: String) {
        viewModelScope.launch { queueManager.renameQueue(queueId, newName) }
    }

    fun deleteQueue(queueId: Long) {
        viewModelScope.launch { queueManager.deleteQueue(queueId) }
    }

    fun playNextInActiveQueue(track: Track) {
        viewModelScope.launch {
            val queue = queueManager.ensureDefaultQueue(localizedString(R.string.queue_default_name))
            queueManager.insertNext(queue.id, track)
        }
    }

    fun addToQueue(queueId: Long, tracks: List<Track>) {
        viewModelScope.launch { queueManager.appendTracks(queueId, tracks) }
    }

    fun removeFromQueue(queueId: Long, itemId: Long) {
        viewModelScope.launch { queueManager.removeItem(queueId, itemId) }
    }

    fun moveQueueItem(queueId: Long, fromIndex: Int, toIndex: Int) {
        viewModelScope.launch { queueManager.moveItem(queueId, fromIndex, toIndex) }
    }

    fun clearQueue(queueId: Long) {
        viewModelScope.launch {
            queueManager.clearQueue(queueId)
            controller.pause()
        }
    }

    // --- Playlist actions ---

    fun observePlaylistTracks(playlistId: Long) = playlistRepo.observePlaylistTracks(playlistId)

    fun createPlaylist(name: String) {
        viewModelScope.launch {
            playlistRepo.createPlaylist(name, localizedString(R.string.playlists_new_default_name))
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        viewModelScope.launch { playlistRepo.renamePlaylist(playlistId, newName) }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch { playlistRepo.deletePlaylist(playlistId) }
    }

    fun addTracksToPlaylist(playlistId: Long, tracks: List<Track>) {
        viewModelScope.launch { playlistRepo.addTracks(playlistId, tracks) }
    }

    fun removePlaylistItem(itemId: Long) {
        viewModelScope.launch { playlistRepo.removeItem(itemId) }
    }

    fun movePlaylistItem(playlistId: Long, fromIndex: Int, toIndex: Int) {
        viewModelScope.launch { playlistRepo.moveItem(playlistId, fromIndex, toIndex) }
    }

    fun playPlaylist(playlistId: Long, startIndex: Int = 0) {
        viewModelScope.launch {
            val tracks = playlistRepo.getPlaylistTracks(playlistId)
            if (tracks.isNotEmpty()) {
                val queue = queueManager.ensureDefaultQueue(localizedString(R.string.queue_default_name))
                val selected = queueManager.replaceQueueAndSelect(queue.id, tracks, startIndex) ?: return@launch
                PlaybackService.ensureStarted(app)
                controller.playTrack(queue.id, selected.itemId, selected.track, 0L)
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

    fun setLatencyPreset(preset: LatencyPreset) {
        viewModelScope.launch { prefsRepo.setLatencyPreset(preset) }
    }

    fun setPreferAiModel(preferAi: Boolean) {
        viewModelScope.launch { prefsRepo.setPreferAiModel(preferAi) }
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
