package com.hamdars.app.core.srs

import com.hamdars.app.core.srs.SrsQueue.QueueCard
import com.hamdars.app.core.srs.SrsQueue.QueueSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SrsQueueTest {

    private val t = 20_000L
    private fun spec(new: Int = 10, review: Int = 200, newDone: Int = 0, revDone: Int = 0) =
        QueueSpec(dailyNewLimit = new, dailyReviewLimit = review, newAnsweredToday = newDone, reviewAnsweredToday = revDone)

    private fun due(id: Long, due: Long) = QueueCard(id, dueEpochDay = due, createdAt = id * 10)
    private fun fresh(id: Long) = QueueCard(id, dueEpochDay = null, createdAt = id * 10)

    @Test fun `due first oldest-first, then new by createdAt`() {
        val cards = listOf(fresh(30), due(10, t - 2), fresh(11), due(20, t))
        val q = SrsQueue.buildUnsorted(cards, spec(), t)
        assertEquals(listOf(10L, 20L, 11L, 30L), q.map { it.id })
        assertEquals(listOf<Long?>(t - 2, t, null, null), q.map { it.dueEpochDay })
    }

    @Test fun `new cards capped at remaining dailyNewLimit`() {
        val cards = (1L..5L).map { fresh(it) }
        val q = SrsQueue.buildUnsorted(cards, spec(new = 3, newDone = 1), t)
        assertEquals(listOf(1L, 2L), q.map { it.id })
    }

    @Test fun `total capped at remaining dailyReviewLimit`() {
        val cards = listOf(due(1, t - 1), due(2, t), fresh(3), fresh(4))
        val q = SrsQueue.buildUnsorted(cards, spec(review = 3, revDone = 1), t)
        assertEquals(2, q.size)
        assertEquals(listOf(1L, 2L), q.map { it.id })
    }

    @Test fun `review cap reached means empty queue`() {
        val q = SrsQueue.buildUnsorted(listOf(due(1, t)), spec(review = 200, revDone = 200), t)
        assertTrue(q.isEmpty())
    }

    @Test fun `suspended excluded even if due`() {
        val cards = listOf(
            QueueCard(1, dueEpochDay = t - 5, createdAt = 10, suspended = true),
            due(2, t),
        )
        val q = SrsQueue.buildUnsorted(cards, spec(), t)
        assertEquals(listOf(2L), q.map { it.id })
    }

    @Test fun `again-graded card stays due today and order is deterministic`() {
        // Interval-0 card due today sorts with due cards by (due, id).
        val cards = listOf(due(9, t), due(3, t), fresh(5))
        val q = SrsQueue.buildUnsorted(cards, spec(), t)
        assertEquals(listOf(3L, 9L, 5L), q.map { it.id })
        // Rebuild reproduces the same order (UI appends re-graded Agains at the end).
        assertEquals(q.map { it.id }, SrsQueue.buildUnsorted(cards, spec(), t).map { it.id })
    }

    @Test fun `future-due cards are not queued`() {
        val q = SrsQueue.buildUnsorted(listOf(due(1, t + 1), fresh(2)), spec(), t)
        assertEquals(listOf(2L), q.map { it.id })
    }

    @Test fun `ten thousand cards build fast on JVM (device asserts 50ms)`() {
        val cards = (1L..10_000L).map { i ->
            if (i % 3 == 0L) due(i, t - (i % 30)) else fresh(i)
        }
        val start = System.nanoTime()
        val q = SrsQueue.buildUnsorted(cards, spec(), t)
        val ms = (System.nanoTime() - start) / 1_000_000.0
        println("SrsQueue 10k build: ${"%.1f".format(ms)} ms, queue=${q.size}")
        assertTrue("queue build took ${ms}ms", ms < 2_000.0)
    }
}
