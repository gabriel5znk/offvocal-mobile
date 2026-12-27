package com.znk.offvocal.domain.queue

import com.znk.offvocal.data.db.QueueDao
import com.znk.offvocal.data.db.QueueEntity
import com.znk.offvocal.data.db.QueueItemEntity
import com.znk.offvocal.domain.model.QueueItemModel
import com.znk.offvocal.domain.model.QueueSummary
import com.znk.offvocal.domain.model.RepeatMode
import com.znk.offvocal.domain.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.random.Random

/** Pure shuffle helper so queue ordering can be unit-tested cleanly. */
object ShufflePlanner {
    fun buildShuffleOrder(
        itemIds: List<Long>,
        currentItemId: Long?,
        random: Random = Random.Default
    ): Map<Long, Int> {
        if (itemIds.isEmpty()) return emptyMap()
        val result = LinkedHashMap<Long, Int>(itemIds.size)
        val pool = itemIds.toMutableList()
        if (currentItemId != null && pool.remove(currentItemId)) {
            result[currentItemId] = 0
        }
        // Fisher-Yates shuffle
        for (i in pool.size - 1 downTo 1) {
            val j = random.nextInt(i + 1)
            val tmp = pool[i]
            pool[i] = pool[j]
            pool[j] = tmp
        }
        val offset = result.size
        pool.forEachIndexed { idx, id ->
            result[id] = offset + idx
        }
        return result
    }

    fun nextItemId(
        orderedIds: List<Long>,
        currentItemId: Long?,
        repeatMode: RepeatMode
    ): Long? {
        if (orderedIds.isEmpty()) return null
        if (currentItemId == null) return orderedIds.first()
        val index = orderedIds.indexOf(currentItemId)
        if (index == -1) return orderedIds.first()
        if (repeatMode == RepeatMode.ONE) return currentItemId
        return if (index + 1 < orderedIds.size) {
            orderedIds[index + 1]
        } else if (repeatMode == RepeatMode.QUEUE) {
            orderedIds.first()
        } else {
            null
        }
    }

    fun previousItemId(
        orderedIds: List<Long>,
        currentItemId: Long?,
        repeatMode: RepeatMode
    ): Long? {
        if (orderedIds.isEmpty()) return null
        if (currentItemId == null) return orderedIds.first()
        val index = orderedIds.indexOf(currentItemId)
        if (index == -1) return orderedIds.first()
        return if (index - 1 >= 0) {
            orderedIds[index - 1]
        } else if (repeatMode == RepeatMode.QUEUE) {
            orderedIds.last()
        } else {
            orderedIds.first()
        }
    }
}

class QueueManager(private val queueDao: QueueDao) {

    fun observeQueues(): Flow<List<QueueSummary>> {
        return queueDao.observeQueues().map { list ->
            list.map { q ->
                QueueSummary(
                    id = q.id,
                    name = q.name,
                    trackCount = q.trackCount,
                    currentItemId = q.currentItemId,
                    positionMs = q.positionMs,
                    shuffleEnabled = q.shuffleEnabled,
                    repeatMode = RepeatMode.entries.firstOrNull { it.name == q.repeatMode } ?: RepeatMode.OFF,
                    isActive = q.isActive
                )
            }
        }
    }

    fun observeQueueItems(queueId: Long): Flow<List<QueueItemModel>> {
        return queueDao.observeQueueItems(queueId).map { items ->
            items.map { it.toModel() }
        }
    }

    suspend fun ensureDefaultQueue(defaultName: String = "Main queue"): QueueEntity {
        val active = queueDao.getActiveQueue()
        if (active != null) return active
        val existing = queueDao.getAllQueues().firstOrNull()
        if (existing != null) {
            queueDao.setActiveQueue(existing.id)
            return existing.copy(isActive = true)
        }
        val id = queueDao.insertQueue(
            QueueEntity(name = defaultName, isActive = true)
        )
        return queueDao.getQueue(id)!!
    }

    suspend fun createQueue(
        name: String,
        makeActive: Boolean = false,
        defaultName: String = "New queue"
    ): Long {
        val trimmed = name.trim().ifEmpty { defaultName }
        val id = queueDao.insertQueue(QueueEntity(name = trimmed, isActive = false))
        if (makeActive) {
            queueDao.setActiveQueue(id)
        }
        return id
    }

    suspend fun switchActiveQueue(queueId: Long) {
        queueDao.setActiveQueue(queueId)
    }

    suspend fun renameQueue(queueId: Long, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isNotEmpty()) {
            queueDao.renameQueue(queueId, trimmed)
        }
    }

    suspend fun deleteQueue(queueId: Long) {
        val all = queueDao.getAllQueues()
        if (all.size <= 1) {
            queueDao.clearQueueItems(queueId)
            queueDao.updatePlaybackPosition(queueId, null, 0L)
            return
        }
        val wasActive = all.firstOrNull { it.id == queueId }?.isActive == true
        queueDao.deleteQueue(queueId)
        if (wasActive) {
            val next = queueDao.getAllQueues().firstOrNull()
            if (next != null) queueDao.setActiveQueue(next.id)
        }
    }

    suspend fun replaceQueueAndSelect(
        queueId: Long,
        tracks: List<Track>,
        startIndex: Int = 0,
        forceShuffle: Boolean? = null
    ): QueueItemModel? {
        queueDao.clearQueueItems(queueId)
        if (tracks.isEmpty()) {
            queueDao.updatePlaybackPosition(queueId, null, 0L)
            return null
        }
        val entities = tracks.mapIndexed { idx, track ->
            track.toQueueItemEntity(queueId = queueId, sortOrder = idx, shuffleOrder = idx)
        }
        val insertedIds = queueDao.insertItems(entities)
        if (forceShuffle != null) {
            queueDao.updateShuffleEnabled(queueId, forceShuffle)
        }

        val queue = queueDao.getQueue(queueId)
        val isShuffled = forceShuffle ?: (queue?.shuffleEnabled == true)
        val safeIndex = if (forceShuffle == true) {
            kotlin.random.Random.nextInt(insertedIds.size)
        } else {
            startIndex.coerceIn(0, insertedIds.lastIndex)
        }
        val selectedId = insertedIds[safeIndex]

        if (isShuffled) {
            val orderMap = ShufflePlanner.buildShuffleOrder(insertedIds, selectedId)
            val saved = queueDao.getQueueItems(queueId).map { item ->
                item.copy(shuffleOrder = orderMap[item.id] ?: item.sortOrder)
            }
            queueDao.updateItems(saved)
        }

        queueDao.updatePlaybackPosition(queueId, selectedId, 0L)
        return queueDao.getQueueItems(queueId).firstOrNull { it.id == selectedId }?.toModel()
    }

    suspend fun appendTracks(queueId: Long, tracks: List<Track>) {
        if (tracks.isEmpty()) return
        val maxSort = queueDao.getMaxSortOrder(queueId)
        val entities = tracks.mapIndexed { idx, track ->
            track.toQueueItemEntity(
                queueId = queueId,
                sortOrder = maxSort + 1 + idx,
                shuffleOrder = maxSort + 1 + idx
            )
        }
        val insertedIds = queueDao.insertItems(entities)
        val queue = queueDao.getQueue(queueId)
        if (queue != null && queue.currentItemId == null && insertedIds.isNotEmpty()) {
            queueDao.updatePlaybackPosition(queueId, insertedIds.first(), 0L)
        }
    }

    suspend fun insertNextTracks(queueId: Long, tracks: List<Track>) {
        if (tracks.isEmpty()) return
        val queue = queueDao.getQueue(queueId) ?: return
        val items = queueDao.getQueueItems(queueId)
        if (items.isEmpty()) {
            appendTracks(queueId, tracks)
            return
        }
        val ordered = if (queue.shuffleEnabled) {
            items.sortedBy { it.shuffleOrder }.toMutableList()
        } else {
            items.sortedBy { it.sortOrder }.toMutableList()
        }
        val currentIdx = ordered.indexOfFirst { it.id == queue.currentItemId }.takeIf { it >= 0 } ?: 0
        val newEntities = tracks.mapIndexed { idx, track ->
            track.toQueueItemEntity(
                queueId = queueId,
                sortOrder = currentIdx + 1 + idx,
                shuffleOrder = currentIdx + 1 + idx
            )
        }
        val newIds = queueDao.insertItems(newEntities)
        val withIds = newEntities.mapIndexed { idx, entity -> entity.copy(id = newIds[idx]) }
        ordered.addAll(currentIdx + 1, withIds)
        val reindexed = if (queue.shuffleEnabled) {
            ordered.mapIndexed { idx, item -> item.copy(shuffleOrder = idx) }
        } else {
            ordered.mapIndexed { idx, item -> item.copy(sortOrder = idx) }
        }
        queueDao.updateItems(reindexed)
    }

    suspend fun insertNext(queueId: Long, track: Track) = insertNextTracks(queueId, listOf(track))

    suspend fun removeItem(queueId: Long, itemId: Long) {
        val queue = queueDao.getQueue(queueId) ?: return
        val items = queueDao.getQueueItems(queueId).sortedBy { it.sortOrder }
        val nextCurrent = if (queue.currentItemId == itemId) {
            val ordered = if (queue.shuffleEnabled) items.sortedBy { it.shuffleOrder } else items
            val idx = ordered.indexOfFirst { it.id == itemId }
            ordered.getOrNull(idx + 1)?.id ?: ordered.getOrNull(idx - 1)?.id
        } else {
            queue.currentItemId
        }
        queueDao.deleteItem(itemId)
        val remaining = queueDao.getQueueItems(queueId).sortedBy { it.sortOrder }
            .mapIndexed { idx, item -> item.copy(sortOrder = idx) }
        if (remaining.isNotEmpty()) {
            queueDao.updateItems(remaining)
        }
        if (queue.currentItemId == itemId) {
            queueDao.updatePlaybackPosition(queueId, nextCurrent, 0L)
        }
    }

    suspend fun moveItem(queueId: Long, fromIndex: Int, toIndex: Int) {
        val queue = queueDao.getQueue(queueId) ?: return
        val items = if (queue.shuffleEnabled) {
            queueDao.getQueueItems(queueId).sortedBy { it.shuffleOrder }.toMutableList()
        } else {
            queueDao.getQueueItems(queueId).sortedBy { it.sortOrder }.toMutableList()
        }
        if (fromIndex !in items.indices || toIndex !in items.indices || fromIndex == toIndex) return
        val moved = items.removeAt(fromIndex)
        items.add(toIndex, moved)
        val reindexed = if (queue.shuffleEnabled) {
            items.mapIndexed { idx, item -> item.copy(shuffleOrder = idx) }
        } else {
            items.mapIndexed { idx, item -> item.copy(sortOrder = idx) }
        }
        queueDao.updateItems(reindexed)
    }

    suspend fun clearQueue(queueId: Long) {
        queueDao.clearQueueItems(queueId)
        queueDao.updatePlaybackPosition(queueId, null, 0L)
    }

    suspend fun toggleShuffle(queueId: Long): Boolean {
        val queue = queueDao.getQueue(queueId) ?: return false
        val newEnabled = !queue.shuffleEnabled
        val items = queueDao.getQueueItems(queueId)
        if (newEnabled && items.isNotEmpty()) {
            val orderMap = ShufflePlanner.buildShuffleOrder(
                itemIds = items.map { it.id },
                currentItemId = queue.currentItemId
            )
            queueDao.updateItems(items.map { it.copy(shuffleOrder = orderMap[it.id] ?: it.sortOrder) })
        }
        queueDao.updateShuffleEnabled(queueId, newEnabled)
        return newEnabled
    }

    suspend fun cycleRepeatMode(queueId: Long): RepeatMode {
        val queue = queueDao.getQueue(queueId) ?: return RepeatMode.OFF
        val current = RepeatMode.entries.firstOrNull { it.name == queue.repeatMode } ?: RepeatMode.OFF
        val next = when (current) {
            RepeatMode.OFF -> RepeatMode.QUEUE
            RepeatMode.QUEUE -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        queueDao.updateRepeatMode(queueId, next.name)
        return next
    }

    suspend fun selectItem(queueId: Long, itemId: Long, positionMs: Long = 0L): QueueItemModel? {
        val items = queueDao.getQueueItems(queueId)
        val target = items.firstOrNull { it.id == itemId } ?: return null
        queueDao.updatePlaybackPosition(queueId, target.id, positionMs)
        return target.toModel()
    }

    suspend fun updatePosition(queueId: Long, itemId: Long?, positionMs: Long) {
        queueDao.updatePlaybackPosition(queueId, itemId, positionMs.coerceAtLeast(0L))
    }

    suspend fun getNextItem(queueId: Long, ignoreRepeatOne: Boolean = false): QueueItemModel? {
        val queue = queueDao.getQueue(queueId) ?: return null
        val items = queueDao.getQueueItems(queueId)
        if (items.isEmpty()) return null
        val ordered = if (queue.shuffleEnabled) items.sortedBy { it.shuffleOrder } else items.sortedBy { it.sortOrder }
        val rawRepeat = RepeatMode.entries.firstOrNull { it.name == queue.repeatMode } ?: RepeatMode.OFF
        val effectiveRepeat = if (ignoreRepeatOne && rawRepeat == RepeatMode.ONE) RepeatMode.QUEUE else rawRepeat
        val nextId = ShufflePlanner.nextItemId(ordered.map { it.id }, queue.currentItemId, effectiveRepeat)
            ?: return null
        return ordered.firstOrNull { it.id == nextId }?.toModel()
    }

    suspend fun getPreviousItem(queueId: Long): QueueItemModel? {
        val queue = queueDao.getQueue(queueId) ?: return null
        val items = queueDao.getQueueItems(queueId)
        if (items.isEmpty()) return null
        val ordered = if (queue.shuffleEnabled) items.sortedBy { it.shuffleOrder } else items.sortedBy { it.sortOrder }
        val repeatMode = RepeatMode.entries.firstOrNull { it.name == queue.repeatMode } ?: RepeatMode.OFF
        val prevId = ShufflePlanner.previousItemId(ordered.map { it.id }, queue.currentItemId, repeatMode)
            ?: return null
        return ordered.firstOrNull { it.id == prevId }?.toModel()
    }

    suspend fun getCurrentItem(queueId: Long): QueueItemModel? {
        val queue = queueDao.getQueue(queueId) ?: return null
        val items = queueDao.getQueueItems(queueId)
        val match = items.firstOrNull { it.id == queue.currentItemId } ?: items.firstOrNull()
        return match?.toModel()
    }

    suspend fun getQueueSnapshot(queueId: Long): QueueEntity? = queueDao.getQueue(queueId)
}

private fun Track.toQueueItemEntity(
    queueId: Long,
    sortOrder: Int,
    shuffleOrder: Int
): QueueItemEntity = QueueItemEntity(
    queueId = queueId,
    mediaStoreId = id,
    uri = uri,
    title = title,
    artist = artist,
    album = album,
    albumId = albumId,
    durationMs = durationMs,
    folderPath = folderPath,
    folderName = folderName,
    sortOrder = sortOrder,
    shuffleOrder = shuffleOrder
)

private fun QueueItemEntity.toModel(): QueueItemModel = QueueItemModel(
    itemId = id,
    queueId = queueId,
    track = Track(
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
    ),
    sortOrder = sortOrder,
    shuffleOrder = shuffleOrder
)
