package com.znk.offvocal.data.library

import com.znk.offvocal.data.db.PlaylistDao
import com.znk.offvocal.data.db.PlaylistEntity
import com.znk.offvocal.data.db.PlaylistItemEntity
import com.znk.offvocal.domain.model.PlaylistSummary
import com.znk.offvocal.domain.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class PlaylistRepository(private val playlistDao: PlaylistDao) {

    fun observePlaylists(): Flow<List<PlaylistSummary>> {
        return playlistDao.observePlaylists().map { list ->
            list.map { PlaylistSummary(id = it.id, name = it.name, trackCount = it.trackCount) }
        }
    }

    fun observePlaylistMemberships(): Flow<Map<Long, Set<Long>>> {
        return playlistDao.observeAllMemberships().map { rows ->
            val result = HashMap<Long, MutableSet<Long>>()
            for (row in rows) {
                result.getOrPut(row.playlistId) { HashSet() }.add(row.mediaStoreId)
            }
            result
        }
    }

    fun observePlaylistTracks(playlistId: Long): Flow<List<Pair<Long, Track>>> {
        return playlistDao.observePlaylistItems(playlistId).map { items ->
            items.map { item -> item.id to item.toTrack() }
        }
    }

    suspend fun getPlaylistTracks(playlistId: Long): List<Track> {
        return playlistDao.getPlaylistItems(playlistId).map { it.toTrack() }
    }

    suspend fun createPlaylist(name: String, defaultName: String = "New playlist"): Long {
        val trimmed = name.trim().ifEmpty { defaultName }
        return playlistDao.insertPlaylist(PlaylistEntity(name = trimmed))
    }

    suspend fun renamePlaylist(playlistId: Long, name: String) {
        val trimmed = name.trim()
        if (trimmed.isNotEmpty()) {
            playlistDao.renamePlaylist(playlistId, trimmed)
        }
    }

    suspend fun deletePlaylist(playlistId: Long) {
        playlistDao.deletePlaylist(playlistId)
    }

    suspend fun addTracks(playlistId: Long, tracks: List<Track>, skipDuplicates: Boolean = true) {
        if (tracks.isEmpty()) return
        val existingIds = if (skipDuplicates) {
            playlistDao.getExistingMediaStoreIds(playlistId).toHashSet()
        } else {
            emptySet()
        }
        val uniqueNew = ArrayList<Track>(tracks.size)
        val seenInBatch = HashSet<Long>(tracks.size)
        for (track in tracks) {
            if (skipDuplicates && (track.id in existingIds || !seenInBatch.add(track.id))) continue
            uniqueNew.add(track)
        }
        if (uniqueNew.isEmpty()) return

        val maxSort = playlistDao.getMaxSortOrder(playlistId)
        val entities = uniqueNew.mapIndexed { idx, track ->
            PlaylistItemEntity(
                playlistId = playlistId,
                mediaStoreId = track.id,
                uri = track.uri,
                title = track.title,
                artist = track.artist,
                album = track.album,
                albumId = track.albumId,
                durationMs = track.durationMs,
                folderPath = track.folderPath,
                folderName = track.folderName,
                sortOrder = maxSort + 1 + idx
            )
        }
        playlistDao.insertItems(entities)
    }

    suspend fun addTracksToPlaylists(playlistIds: Collection<Long>, tracks: List<Track>) {
        if (playlistIds.isEmpty() || tracks.isEmpty()) return
        for (playlistId in playlistIds) {
            addTracks(playlistId, tracks, skipDuplicates = true)
        }
    }

    suspend fun removeTracksFromPlaylists(playlistIds: Collection<Long>, mediaStoreIds: List<Long>) {
        if (playlistIds.isEmpty() || mediaStoreIds.isEmpty()) return
        val distinctIds = mediaStoreIds.distinct()
        for (playlistId in playlistIds) {
            // Chunk to stay safely below SQLite's 999 bind-parameter limit.
            distinctIds.chunked(500).forEach { chunk ->
                playlistDao.deleteTracksFromPlaylist(playlistId, chunk)
            }
            val remaining = playlistDao.getPlaylistItems(playlistId).sortedBy { it.sortOrder }
                .mapIndexed { idx, item -> item.copy(sortOrder = idx) }
            if (remaining.isNotEmpty()) {
                playlistDao.updateItems(remaining)
            }
        }
    }

    suspend fun removeItem(itemId: Long) {
        playlistDao.deleteItem(itemId)
    }

    suspend fun moveItem(playlistId: Long, fromIndex: Int, toIndex: Int) {
        val items = playlistDao.getPlaylistItems(playlistId).sortedBy { it.sortOrder }.toMutableList()
        if (fromIndex !in items.indices || toIndex !in items.indices || fromIndex == toIndex) return
        val moved = items.removeAt(fromIndex)
        items.add(toIndex, moved)
        playlistDao.updateItems(items.mapIndexed { idx, item -> item.copy(sortOrder = idx) })
    }
}

private fun PlaylistItemEntity.toTrack(): Track = Track(
    id = mediaStoreId,
    uri = uri,
    title = title,
    artist = artist,
    album = album,
    albumId = albumId,
    durationMs = durationMs,
    folderPath = folderPath,
    folderName = folderName,
    dateAddedSec = 0L,
    sizeBytes = 0L
)
