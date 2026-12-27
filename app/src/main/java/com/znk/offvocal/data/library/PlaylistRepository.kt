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

    suspend fun addTracks(playlistId: Long, tracks: List<Track>) {
        if (tracks.isEmpty()) return
        val maxSort = playlistDao.getMaxSortOrder(playlistId)
        val entities = tracks.mapIndexed { idx, track ->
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
