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

    /**
     * Pure helper for moving a queue item directly after the currently playing item.
     * Returns the new ordered list of IDs, or null if no move is needed.
     */
    fun computeMoveAfterCurrent(
        orderedIds: List<Long>,
        currentItemId: Long?,
        targetItemId: Long
    ): List<Long>? {
        val fromIdx = orderedIds.indexOf(targetItemId)
        if (fromIdx < 0) return null
        if (targetItemId == currentItemId) return null
        val currentIdx = if (currentItemId != null) orderedIds.indexOf(currentItemId) else -1
        val mutable = orderedIds.toMutableList()
        val moved = mutable.removeAt(fromIdx)
        val insertIdx = if (currentIdx < 0) {
            0
        } else {
            val newCurrentIdx = mutable.indexOf(currentItemId)
            (newCurrentIdx + 1).coerceIn(0, mutable.size)
        }
        mutable.add(insertIdx, moved)
        return if (mutable == orderedIds) null else mutable
    }
}

class QueueManager(private val queueDao: QueueDao) {

    companion object {
        const val MAX_QUEUES = 20
    }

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
                    isActive = q.isActive,
                    sourceKey = q.sourceKey,
                    currentTrackTitle = q.currentTrackTitle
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
        defaultName: String = "New queue",
        sourceKey: String? = null
    ): Long {
        enforceQueueCap()
        val trimmed = name.trim().ifEmpty { defaultName }
        val id = queueDao.insertQueue(
            QueueEntity(name = trimmed, isActive = false, sourceKey = sourceKey)
        )
        if (makeActive) {
            queueDao.setActiveQueue(id)
        }
        return id
    }

    private suspend fun enforceQueueCap() {
        val all = queueDao.getAllQueues()
        if (all.size < MAX_QUEUES) return
        val oldestInactive = all
            .filter { !it.isActive }
            .minByOrNull { it.updatedAt }
        if (oldestInactive != null) {
            queueDao.deleteQueue(oldestInactive.id)
        }
    }

    /**
     * Musicolet-style automatic multi-queue opening:
     * - When autoCreateQueues is enabled and a sourceKey is provided (folder, album, artist, playlist, search, all songs):
     *   - If a queue for that source already exists, switches to it (preserving its order/shuffle if tracks match).
     *   - Else if the active queue is empty, reuses and names it after the source.
     *   - Else creates a new independent queue for that source, leaving previous queues intact with their exact positions.
     */
    suspend fun openOrCreateQueueForSource(
        sourceKey: String?,
        queueName: String,
        tracks: List<Track>,
        startIndex: Int = 0,
        forceShuffle: Boolean? = null,
        autoCreateQueues: Boolean = true,
        defaultQueueName: String = "Main queue"
    ): Pair<QueueEntity, QueueItemModel>? {
        if (tracks.isEmpty()) return null
        val safeName = queueName.trim().ifEmpty { defaultQueueName }

        if (!autoCreateQueues || sourceKey.isNullOrBlank()) {
            val queue = ensureDefaultQueue(defaultQueueName)
            val selected = replaceQueueAndSelect(queue.id, tracks, startIndex, forceShuffle) ?: return null
            val refreshed = queueDao.getQueue(queue.id) ?: queue
            return refreshed to selected
        }

        val existingForSource = queueDao.getQueueBySourceKey(sourceKey)
        if (existingForSource != null) {
            queueDao.setActiveQueue(existingForSource.id)
            val existingItems = queueDao.getQueueItems(existingForSource.id)
            val sameTrackIds = existingItems.size == tracks.size &&
                existingItems.map { it.mediaStoreId } == tracks.map { it.id }

            val selected = if (sameTrackIds && forceShuffle == null) {
                val targetTrackId = tracks[startIndex.coerceIn(0, tracks.lastIndex)].id
                val targetItem = existingItems.firstOrNull { it.mediaStoreId == targetTrackId }
                if (targetItem != null) {
                    queueDao.updatePlaybackPosition(existingForSource.id, targetItem.id, 0L)
                    targetItem.toModel()
                } else {
                    replaceQueueAndSelect(existingForSource.id, tracks, startIndex, null)
                }
            } else {
                replaceQueueAndSelect(existingForSource.id, tracks, startIndex, forceShuffle)
            } ?: return null

            val refreshed = queueDao.getQueue(existingForSource.id) ?: existingForSource
            return refreshed to selected
        }

        val active = queueDao.getActiveQueue()
        val targetQueueId = if (active != null && queueDao.getQueueItems(active.id).isEmpty()) {
            queueDao.updateQueueIdentity(active.id, safeName, sourceKey)
            active.id
        } else {
            createQueue(
                name = safeName,
                makeActive = true,
                defaultName = defaultQueueName,
                sourceKey = sourceKey
            )
        }

        val selected = replaceQueueAndSelect(targetQueueId, tracks, startIndex, forceShuffle) ?: return null
        val refreshed = queueDao.getQueue(targetQueueId) ?: return null
        return refreshed to selected
    }

    suspend fun playInNewQueue(
        name: String,
        tracks: List<Track>,
        startIndex: Int = 0,
        forceShuffle: Boolean? = null,
        defaultName: String = "New queue"
    ): Pair<QueueEntity, QueueItemModel>? {
        if (tracks.isEmpty()) return null
        val id = createQueue(name = name, makeActive = true, defaultName = defaultName, sourceKey = null)
        val selected = replaceQueueAndSelect(id, tracks, startIndex, forceShuffle) ?: return null
        val queue = queueDao.getQueue(id) ?: return null
        return queue to selected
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
            Random.nextInt(insertedIds.size)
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

    /**
     * Moves an existing item inside this queue directly after the currently playing item.
     */
    suspend fun moveItemAfterCurrent(queueId: Long, itemId: Long) {
        val queue = queueDao.getQueue(queueId) ?: return
        val items = queueDao.getQueueItems(queueId)
        if (items.size <= 1) return
        val ordered = if (queue.shuffleEnabled) {
            items.sortedBy { it.shuffleOrder }
        } else {
            items.sortedBy { it.sortOrder }
        }
        val newOrderIds = ShufflePlanner.computeMoveAfterCurrent(
            orderedIds = ordered.map { it.id },
            currentItemId = queue.currentItemId,
            targetItemId = itemId
        ) ?: return
        val byId = ordered.associateBy { it.id }
        val reindexed = newOrderIds.mapIndexedNotNull { idx, id ->
            val entity = byId[id] ?: return@mapIndexedNotNull null
            if (queue.shuffleEnabled) entity.copy(shuffleOrder = idx) else entity.copy(sortOrder = idx)
        }
        queueDao.updateItems(reindexed)
    }

    suspend fun removeDuplicates(queueId: Long): Int {
        val queue = queueDao.getQueue(queueId) ?: return 0
        val items = queueDao.getQueueItems(queueId)
        if (items.size <= 1) return 0
        val ordered = if (queue.shuffleEnabled) items.sortedBy { it.shuffleOrder } else items.sortedBy { it.sortOrder }
        val currentTrackMediaId = ordered.firstOrNull { it.id == queue.currentItemId }?.mediaStoreId
        val seen = HashSet<Long>()
        if (currentTrackMediaId != null) seen.add(currentTrackMediaId)
        val duplicateIds = mutableListOf<Long>()
        for (item in ordered) {
            if (item.id == queue.currentItemId) continue
            if (!seen.add(item.mediaStoreId)) {
                duplicateIds.add(item.id)
            }
        }
        if (duplicateIds.isEmpty()) return 0
        duplicateIds.chunked(500).forEach { chunk -> queueDao.deleteItems(chunk) }
        val remaining = queueDao.getQueueItems(queueId)
        val bySort = remaining.sortedBy { it.sortOrder }.mapIndexed { idx, item -> item.copy(sortOrder = idx) }
        val shuffleIdxMap = remaining.sortedBy { it.shuffleOrder }.mapIndexed { idx, item -> item.id to idx }.toMap()
        queueDao.updateItems(bySort.map { it.copy(shuffleOrder = shuffleIdxMap[it.id] ?: it.sortOrder) })
        return duplicateIds.size
    }

    suspend fun removeItem(queueId: Long, itemId: Long) = removeItems(queueId, listOf(itemId))

    suspend fun removeItems(queueId: Long, itemIds: Collection<Long>) {
        if (itemIds.isEmpty()) return
        val queue = queueDao.getQueue(queueId) ?: return
        val idSet = itemIds.toSet()
        val items = queueDao.getQueueItems(queueId).sortedBy { it.sortOrder }
        val currentRemoved = queue.currentItemId != null && queue.currentItemId in idSet
        val nextCurrent = if (currentRemoved) {
            val ordered = if (queue.shuffleEnabled) items.sortedBy { it.shuffleOrder } else items
            val curIdx = ordered.indexOfFirst { it.id == queue.currentItemId }
            ordered.drop((curIdx + 1).coerceAtLeast(0)).firstOrNull { it.id !in idSet }?.id
                ?: ordered.take(curIdx.coerceAtLeast(0)).lastOrNull { it.id !in idSet }?.id
        } else {
            queue.currentItemId
        }
        idSet.toList().chunked(500).forEach { chunk -> queueDao.deleteItems(chunk) }
        val remaining = queueDao.getQueueItems(queueId)
        val bySort = remaining.sortedBy { it.sortOrder }.mapIndexed { idx, item -> item.copy(sortOrder = idx) }
        val shuffleIdx = remaining.sortedBy { it.shuffleOrder }.mapIndexed { idx, item -> item.id to idx }.toMap()
        if (bySort.isNotEmpty()) {
            queueDao.updateItems(bySort.map { it.copy(shuffleOrder = shuffleIdx[it.id] ?: it.sortOrder) })
        }
        if (currentRemoved) {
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
