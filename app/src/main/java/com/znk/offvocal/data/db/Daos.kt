package com.znk.offvocal.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class QueueWithCount(
    val id: Long,
    val name: String,
    val currentItemId: Long?,
    val positionMs: Long,
    val shuffleEnabled: Boolean,
    val repeatMode: String,
    val isActive: Boolean,
    val sourceKey: String?,
    val currentTrackTitle: String?,
    val trackCount: Int
)

data class PlaylistWithCount(
    val id: Long,
    val name: String,
    val trackCount: Int
)

data class PlaylistMembershipRow(
    val playlistId: Long,
    val mediaStoreId: Long
)

@Dao
interface QueueDao {
    @Query(
        """
        SELECT q.id, q.name, q.currentItemId, q.positionMs, q.shuffleEnabled, q.repeatMode, q.isActive,
               q.sourceKey,
               (SELECT qi2.title FROM queue_items qi2 WHERE qi2.id = q.currentItemId LIMIT 1) AS currentTrackTitle,
               COUNT(qi.id) AS trackCount
        FROM queues q
        LEFT JOIN queue_items qi ON qi.queueId = q.id
        GROUP BY q.id
        ORDER BY q.createdAt ASC
        """
    )
    fun observeQueues(): Flow<List<QueueWithCount>>

    @Query("SELECT * FROM queues ORDER BY createdAt ASC")
    suspend fun getAllQueues(): List<QueueEntity>

    @Query("SELECT * FROM queues WHERE id = :queueId LIMIT 1")
    suspend fun getQueue(queueId: Long): QueueEntity?

    @Query("SELECT * FROM queues WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveQueue(): QueueEntity?

    @Query("SELECT * FROM queues WHERE sourceKey = :sourceKey LIMIT 1")
    suspend fun getQueueBySourceKey(sourceKey: String): QueueEntity?

    @Insert
    suspend fun insertQueue(queue: QueueEntity): Long

    @Update
    suspend fun updateQueue(queue: QueueEntity)

    @Query("UPDATE queues SET isActive = CASE WHEN id = :queueId THEN 1 ELSE 0 END, updatedAt = :now")
    suspend fun setActiveQueue(queueId: Long, now: Long = System.currentTimeMillis())

    @Query("UPDATE queues SET name = :name, updatedAt = :now WHERE id = :queueId")
    suspend fun renameQueue(queueId: Long, name: String, now: Long = System.currentTimeMillis())

    @Query("UPDATE queues SET name = :name, sourceKey = :sourceKey, updatedAt = :now WHERE id = :queueId")
    suspend fun updateQueueIdentity(queueId: Long, name: String, sourceKey: String?, now: Long = System.currentTimeMillis())

    @Query("UPDATE queues SET currentItemId = :itemId, positionMs = :positionMs, updatedAt = :now WHERE id = :queueId")
    suspend fun updatePlaybackPosition(queueId: Long, itemId: Long?, positionMs: Long, now: Long = System.currentTimeMillis())

    @Query("UPDATE queues SET shuffleEnabled = :enabled, updatedAt = :now WHERE id = :queueId")
    suspend fun updateShuffleEnabled(queueId: Long, enabled: Boolean, now: Long = System.currentTimeMillis())

    @Query("UPDATE queues SET repeatMode = :mode, updatedAt = :now WHERE id = :queueId")
    suspend fun updateRepeatMode(queueId: Long, mode: String, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM queues WHERE id = :queueId")
    suspend fun deleteQueue(queueId: Long)

    @Query("SELECT * FROM queue_items WHERE queueId = :queueId ORDER BY sortOrder ASC")
    fun observeQueueItems(queueId: Long): Flow<List<QueueItemEntity>>

    @Query("SELECT * FROM queue_items WHERE queueId = :queueId ORDER BY sortOrder ASC")
    suspend fun getQueueItems(queueId: Long): List<QueueItemEntity>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM queue_items WHERE queueId = :queueId")
    suspend fun getMaxSortOrder(queueId: Long): Int

    @Insert
    suspend fun insertItems(items: List<QueueItemEntity>): List<Long>

    @Update
    suspend fun updateItems(items: List<QueueItemEntity>)

    @Query("DELETE FROM queue_items WHERE id = :itemId")
    suspend fun deleteItem(itemId: Long)

    @Query("DELETE FROM queue_items WHERE id IN (:itemIds)")
    suspend fun deleteItems(itemIds: List<Long>)

    @Query("DELETE FROM queue_items WHERE queueId = :queueId")
    suspend fun clearQueueItems(queueId: Long)
}

@Dao
interface PlaylistDao {
    @Query(
        """
        SELECT p.id, p.name, COUNT(pi.id) AS trackCount
        FROM playlists p
        LEFT JOIN playlist_items pi ON pi.playlistId = p.id
        GROUP BY p.id
        ORDER BY p.name COLLATE NOCASE ASC
        """
    )
    fun observePlaylists(): Flow<List<PlaylistWithCount>>

    @Query("SELECT playlistId, mediaStoreId FROM playlist_items")
    fun observeAllMemberships(): Flow<List<PlaylistMembershipRow>>

    @Query("SELECT * FROM playlists WHERE id = :playlistId LIMIT 1")
    suspend fun getPlaylist(playlistId: Long): PlaylistEntity?

    @Insert
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name, updatedAt = :now WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, name: String, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("SELECT * FROM playlist_items WHERE playlistId = :playlistId ORDER BY sortOrder ASC")
    fun observePlaylistItems(playlistId: Long): Flow<List<PlaylistItemEntity>>

    @Query("SELECT * FROM playlist_items WHERE playlistId = :playlistId ORDER BY sortOrder ASC")
    suspend fun getPlaylistItems(playlistId: Long): List<PlaylistItemEntity>

    @Query("SELECT mediaStoreId FROM playlist_items WHERE playlistId = :playlistId")
    suspend fun getExistingMediaStoreIds(playlistId: Long): List<Long>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM playlist_items WHERE playlistId = :playlistId")
    suspend fun getMaxSortOrder(playlistId: Long): Int

    @Insert
    suspend fun insertItems(items: List<PlaylistItemEntity>)

    @Update
    suspend fun updateItems(items: List<PlaylistItemEntity>)

    @Query("DELETE FROM playlist_items WHERE id = :itemId")
    suspend fun deleteItem(itemId: Long)

    @Query("DELETE FROM playlist_items WHERE playlistId = :playlistId AND mediaStoreId IN (:mediaStoreIds)")
    suspend fun deleteTracksFromPlaylist(playlistId: Long, mediaStoreIds: List<Long>)
}

@Dao
interface LibraryMetaDao {
    @Query("SELECT mediaStoreId FROM favorite_tracks ORDER BY addedAt DESC")
    fun observeFavoriteIds(): Flow<List<Long>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorite_tracks WHERE mediaStoreId = :mediaStoreId)")
    suspend fun isFavorite(mediaStoreId: Long): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(entity: FavoriteTrackEntity)

    @Query("DELETE FROM favorite_tracks WHERE mediaStoreId = :mediaStoreId")
    suspend fun deleteFavorite(mediaStoreId: Long)

    @Query("SELECT * FROM track_stats ORDER BY lastPlayedAt DESC")
    fun observeTrackStats(): Flow<List<TrackStatsEntity>>

    @Query("SELECT * FROM track_stats WHERE mediaStoreId = :mediaStoreId LIMIT 1")
    suspend fun getTrackStats(mediaStoreId: Long): TrackStatsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrackStats(entity: TrackStatsEntity)

    @Insert
    suspend fun insertPlayHistory(entry: PlayHistoryEntity): Long

    @Insert
    suspend fun insertPlayHistoryBatch(entries: List<PlayHistoryEntity>)

    @Query("SELECT * FROM play_history ORDER BY playedAt DESC")
    fun observePlayHistory(): Flow<List<PlayHistoryEntity>>

    @Query("SELECT * FROM play_history ORDER BY playedAt DESC")
    suspend fun getAllPlayHistory(): List<PlayHistoryEntity>

    @Query("DELETE FROM play_history")
    suspend fun clearPlayHistory()

    @Query("DELETE FROM track_stats")
    suspend fun clearTrackStats()

    suspend fun toggleFavorite(mediaStoreId: Long, now: Long = System.currentTimeMillis()): Boolean {
        return if (isFavorite(mediaStoreId)) {
            deleteFavorite(mediaStoreId)
            false
        } else {
            insertFavorite(FavoriteTrackEntity(mediaStoreId = mediaStoreId, addedAt = now))
            true
        }
    }

    suspend fun recordTrackPlayed(mediaStoreId: Long, now: Long = System.currentTimeMillis()) {
        val current = getTrackStats(mediaStoreId)
        val updated = TrackStatsEntity(
            mediaStoreId = mediaStoreId,
            playCount = (current?.playCount ?: 0) + 1,
            lastPlayedAt = now
        )
        upsertTrackStats(updated)
    }
}
