package com.znk.offvocal

import com.znk.offvocal.domain.model.RepeatMode
import com.znk.offvocal.domain.queue.ShufflePlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
}
