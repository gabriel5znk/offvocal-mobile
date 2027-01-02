package com.znk.offvocal

import com.znk.offvocal.domain.model.RepeatMode
import com.znk.offvocal.domain.queue.ShufflePlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.random.Random

class ShufflePlannerTest {
    @Test
    fun buildShuffleOrder_keepsCurrentFirstAndIncludesAllItems() {
        val ids = listOf(10L, 20L, 30L, 40L, 50L)
        val order = ShufflePlanner.buildShuffleOrder(ids, currentItemId = 30L, random = Random(42))
        assertEquals(ids.size, order.size)
        assertEquals(0, order[30L])
        assertEquals((0 until ids.size).toSet(), order.values.toSet())
    }

    @Test
    fun nextItemId_respectsRepeatModes() {
        val ids = listOf(1L, 2L, 3L)
        assertEquals(2L, ShufflePlanner.nextItemId(ids, 1L, RepeatMode.OFF))
        assertNull(ShufflePlanner.nextItemId(ids, 3L, RepeatMode.OFF))
        assertEquals(1L, ShufflePlanner.nextItemId(ids, 3L, RepeatMode.QUEUE))
        assertEquals(2L, ShufflePlanner.nextItemId(ids, 2L, RepeatMode.ONE))
    }

    @Test
    fun previousItemId_respectsQueueWrap() {
        val ids = listOf(1L, 2L, 3L)
        assertEquals(1L, ShufflePlanner.previousItemId(ids, 2L, RepeatMode.OFF))
        assertEquals(1L, ShufflePlanner.previousItemId(ids, 1L, RepeatMode.OFF))
        assertEquals(3L, ShufflePlanner.previousItemId(ids, 1L, RepeatMode.QUEUE))
    }

    @Test
    fun computeMoveAfterCurrent_movesLaterAndEarlierTracksDirectlyAfterCurrent() {
        val ids = listOf(10L, 20L, 30L, 40L, 50L)
        // Moving track 50 right after current 20 -> [10, 20, 50, 30, 40]
        assertEquals(
            listOf(10L, 20L, 50L, 30L, 40L),
            ShufflePlanner.computeMoveAfterCurrent(ids, currentItemId = 20L, targetItemId = 50L)
        )
        // Moving track 10 (before current 30) right after current 30 -> [20, 30, 10, 40, 50]
        assertEquals(
            listOf(20L, 30L, 10L, 40L, 50L),
            ShufflePlanner.computeMoveAfterCurrent(ids, currentItemId = 30L, targetItemId = 10L)
        )
        // Already next -> null (no-op)
        assertNull(ShufflePlanner.computeMoveAfterCurrent(ids, currentItemId = 20L, targetItemId = 30L))
        // Target is current -> null (no-op)
        assertNull(ShufflePlanner.computeMoveAfterCurrent(ids, currentItemId = 20L, targetItemId = 20L))
    }
}
