package com.hamdars.app.vocab

import com.hamdars.app.core.time.AppClock
import com.hamdars.app.core.time.JalaliDate
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** SPEC A VocabService over a fake DAO + fixed clock (incl. leap rollover). */
class VocabServiceTest {

    private class FakeDao : VocabDao {
        var decks = mutableMapOf<Long, VocabDeck>()
        var cards = mutableMapOf<Long, VocabCard>()
        var logs = mutableListOf<VocabReviewLog>()
        var nextId = 1L
        val txns = mutableListOf<String>()

        override suspend fun insertDeck(deck: VocabDeck): Long {
            val id = nextId++; decks[id] = deck.copy(id = id); return id
        }
        override suspend fun updateDeck(deck: VocabDeck) { decks[deck.id] = deck }
        override suspend fun deleteDeck(id: Long) {
            decks.remove(id)
            val gone = cards.values.filter { it.deckId == id }.map { it.id }
            gone.forEach { cards.remove(it) }
            logs.removeIf { it.cardId in gone } // FK cascade emulation
        }
        override suspend fun deckById(id: Long): VocabDeck? = decks[id]
        override fun observeDecks(): Flow<List<VocabDeck>> = MutableStateFlow(decks.values.toList())
        override suspend fun allDecks(): List<VocabDeck> = decks.values.toList()
        override suspend fun insertCard(card: VocabCard): Long {
            val id = nextId++; cards[id] = card.copy(id = id); return id
        }
        override suspend fun insertAllCards(cards: List<VocabCard>): List<Long> = cards.map { insertCard(it) }
        override suspend fun updateCard(card: VocabCard) { cards[card.id] = card }
        override suspend fun deleteCard(id: Long) { cards.remove(id) }
        override suspend fun cardById(id: Long): VocabCard? = cards[id]
        override fun observeCards(deckId: Long): Flow<List<VocabCard>> =
            MutableStateFlow(cards.values.filter { it.deckId == deckId })
        override suspend fun dueCards(deckId: Long, today: Long): List<VocabCard> =
            cards.values.filter { it.deckId == deckId && !it.suspended && (it.dueEpochDay ?: Long.MAX_VALUE) <= today }
                .sortedWith(compareBy({ it.dueEpochDay }, { it.id }))
        override suspend fun newCards(deckId: Long, limit: Int): List<VocabCard> =
            cards.values.filter { it.deckId == deckId && !it.suspended && it.dueEpochDay == null }
                .sortedWith(compareBy({ it.createdAt }, { it.id })).take(limit)
        override fun searchCards(deckId: Long, q: String): Flow<List<VocabCard>> =
            MutableStateFlow(cards.values.filter { it.deckId == deckId && (it.front.contains(q) || it.back.contains(q)) })
        override suspend fun dueCount(today: Long): Int =
            cards.values.count { !it.suspended && (it.dueEpochDay ?: Long.MAX_VALUE) <= today }
        override suspend fun reviewedCount(deckId: Long, fromMs: Long, toMs: Long): Int =
            logs.count { it.reviewedAt >= fromMs && it.reviewedAt < toMs && cards[it.cardId]?.deckId == deckId }
        override suspend fun newIntroducedCount(deckId: Long, fromMs: Long, toMs: Long): Int =
            logs.count {
                it.reviewedAt >= fromMs && it.reviewedAt < toMs &&
                    cards[it.cardId]?.deckId == deckId && it.prevIntervalDays == 0 && it.newIntervalDays > 0
            }
        override suspend fun insertLog(log: VocabReviewLog): Long {
            logs.add(log.copy(id = logs.size + 1L)); return logs.size.toLong()
        }
        override suspend fun allLogs(): List<VocabReviewLog> = logs.toList()
        override suspend fun allCards(): List<VocabCard> = cards.values.toList()
        override suspend fun recordReview(card: VocabCard, log: VocabReviewLog) {
            txns.add("review:${card.id}")
            updateCard(card); insertLog(log)
        }
        override suspend fun insertBulk(cards: List<VocabCard>): List<Long> {
            txns.add("bulk:${cards.size}"); return insertAllCards(cards)
        }
        override suspend fun clearLogs() { logs.clear() }
        override suspend fun clearCards() { cards.clear() }
        override suspend fun clearDecks() { decks.clear() }
    }

    private fun clockAt(date: LocalDate) = object : AppClock {
        override fun now(): LocalDateTime = date.atTime(10, 0)
        override fun today(): LocalDate = date
    }

    private val day = LocalDate.of(2026, 9, 25)
    private val todayEpoch = day.toEpochDay()

    @Test fun `addCard validates and defaults`() = runTest {
        val dao = FakeDao()
        val svc = VocabService(dao, clockAt(day))
        val deck = svc.createDeck("انگلیسی")
        val id = svc.addCard(deck, "apple", "سیب")
        val card = dao.cardById(id)!!
        assertEquals(null, card.dueEpochDay)
        assertEquals(2.5, card.ease, 1e-9)
        assertFalse(card.suspended)
        try {
            svc.addCard(deck, "  ", "x"); fail("blank front must throw")
        } catch (e: IllegalArgumentException) { }
        try {
            svc.addCard(999L, "a", "b"); fail("missing deck must throw")
        } catch (e: IllegalArgumentException) { }
    }

    @Test fun `queue caps new cards and orders due oldest first`() = runTest {
        val dao = FakeDao()
        val svc = VocabService(dao, clockAt(day))
        val deck = svc.createDeck("انگلیسی", dailyNewLimit = 2, dailyReviewLimit = 200)
        // due cards out of order + one future + one suspended + three new
        val d1 = svc.addCard(deck, "old", "قدیمی")
        val d2 = svc.addCard(deck, "older", "قدیمی‌تر")
        val future = svc.addCard(deck, "future", "آینده")
        val susp = svc.addCard(deck, "susp", "معلق")
        val n1 = svc.addCard(deck, "n1", "۱")
        val n2 = svc.addCard(deck, "n2", "۲")
        val n3 = svc.addCard(deck, "n3", "۳")
        dao.updateCard(dao.cardById(d1)!!.copy(dueEpochDay = todayEpoch))
        dao.updateCard(dao.cardById(d2)!!.copy(dueEpochDay = todayEpoch - 5))
        dao.updateCard(dao.cardById(future)!!.copy(dueEpochDay = todayEpoch + 1))
        dao.updateCard(dao.cardById(susp)!!.copy(dueEpochDay = todayEpoch, suspended = true))
        val q = svc.sessionQueue(deck)
        assertEquals(listOf(d2, d1, n1, n2), q.map { it.id }) // oldest due first, new capped at 2
    }

    @Test fun `review cap empties queue`() = runTest {
        val dao = FakeDao()
        val svc = VocabService(dao, clockAt(day))
        val deck = svc.createDeck("انگلیسی", dailyNewLimit = 10, dailyReviewLimit = 1)
        val id = svc.addCard(deck, "a", "الف")
        dao.updateCard(dao.cardById(id)!!.copy(dueEpochDay = todayEpoch))
        assertEquals(1, svc.sessionQueue(deck).size)
        svc.grade(id, Rating.GOOD)
        assertTrue(svc.sessionQueue(deck).isEmpty())
    }

    @Test fun `grade writes card and log atomically`() = runTest {
        val dao = FakeDao()
        val svc = VocabService(dao, clockAt(day))
        val deck = svc.createDeck("انگلیسی")
        val id = svc.addCard(deck, "apple", "سیب")
        val res = svc.grade(id, Rating.GOOD)
        assertEquals(todayEpoch + 1, res.card.dueEpochDay)
        assertEquals(1, res.card.reps)
        assertFalse(res.needsRewrite)
        assertEquals(listOf("review:$id"), dao.txns)
        val log = dao.logs.single()
        assertEquals(Rating.GOOD.q, log.rating)
        assertEquals(0, log.prevIntervalDays)
        assertEquals(1, log.newIntervalDays)
    }

    @Test fun `again requeues today and leech flags on 8th lapse`() = runTest {
        val dao = FakeDao()
        val svc = VocabService(dao, clockAt(day))
        val deck = svc.createDeck("انگلیسی")
        val id = svc.addCard(deck, "hard", "سخت")
        repeat(7) { svc.grade(id, Rating.AGAIN) }
        val res = svc.grade(id, Rating.AGAIN) // 8th lapse
        assertEquals(8, res.card.lapses)
        assertEquals(todayEpoch, res.card.dueEpochDay) // re-queued today
        assertTrue(res.needsRewrite)
        assertTrue(svc.needsRewrite(res.card))
        // still in queue (due today)
        assertEquals(listOf(id), svc.sessionQueue(deck).map { it.id })
    }

    @Test fun `suspend excludes, unsuspend requeues today`() = runTest {
        val dao = FakeDao()
        val svc = VocabService(dao, clockAt(day))
        val deck = svc.createDeck("انگلیسی")
        val id = svc.addCard(deck, "a", "الف")
        dao.updateCard(dao.cardById(id)!!.copy(dueEpochDay = todayEpoch))
        svc.setSuspended(id, true)
        assertTrue(svc.sessionQueue(deck).isEmpty())
        svc.setSuspended(id, false)
        assertEquals(listOf(id), svc.sessionQueue(deck).map { it.id })
    }

    @Test fun `bulk add inserts valid and reports lines`() = runTest {
        val dao = FakeDao()
        val svc = VocabService(dao, clockAt(day))
        val deck = svc.createDeck("انگلیسی")
        val res = svc.bulkAdd(deck, "a\tالف\nbad line\nb = ب")
        assertEquals(2, res.insertedIds.size)
        assertEquals(listOf(2), res.invalidLines)
        assertEquals(listOf("bulk:2"), dao.txns)
    }

    @Test fun `fake-clock rollover across Jalali leap Esfand 30`() = runTest {
        // 1403 is a Jalali leap year: Esfand has 30 days.
        // Nowruz 1404 = 2025-03-21, so Esfand 29 = 03-19, Esfand 30 = 03-20.
        val esfand29 = LocalDate.of(2025, 3, 19)
        val esfand30 = LocalDate.of(2025, 3, 20)
        assertEquals(JalaliDate.Jalali(1403, 12, 29), JalaliDate.fromGregorian(esfand29))
        assertEquals(JalaliDate.Jalali(1403, 12, 30), JalaliDate.fromGregorian(esfand30))
        val dao = FakeDao()
        val svc = VocabService(dao, clockAt(esfand29))
        val deck = svc.createDeck("انگلیسی")
        val id = svc.addCard(deck, "a", "الف")
        dao.updateCard(dao.cardById(id)!!.copy(dueEpochDay = esfand29.toEpochDay()))
        assertEquals(1, svc.sessionQueue(deck).size)
        svc.grade(id, Rating.GOOD) // rep1 -> interval 1 -> due Esfand 30
        val svcNext = VocabService(dao, clockAt(esfand30))
        assertEquals(esfand30.toEpochDay(), dao.cardById(id)!!.dueEpochDay)
        assertEquals(listOf(id), svcNext.sessionQueue(deck).map { it.id })
    }

    @Test fun `deck delete cascades cards and logs`() = runTest {
        val dao = FakeDao()
        val svc = VocabService(dao, clockAt(day))
        val deck = svc.createDeck("انگلیسی")
        val id = svc.addCard(deck, "a", "الف")
        svc.grade(id, Rating.GOOD)
        svc.deleteDeck(deck)
        assertEquals(null, dao.deckById(deck))
        assertEquals(null, dao.cardById(id))
        assertTrue(dao.logs.isEmpty())
    }

    @Test fun `perf 10k cards queue builds fast`() = runTest {
        val dao = FakeDao()
        val svc = VocabService(dao, clockAt(day))
        val deck = svc.createDeck("big", dailyNewLimit = 100, dailyReviewLimit = 1000)
        val now = day.atTime(10, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val batch = (1..10000).map {
            VocabCard(deckId = deck, front = "f$it", back = "b$it",
                dueEpochDay = if (it % 2 == 0) todayEpoch - (it % 30) else null, createdAt = now)
        }
        dao.insertBulk(batch)
        val t0 = System.nanoTime()
        val q = svc.sessionQueue(deck)
        val ms = (System.nanoTime() - t0) / 1_000_000
        assertEquals(5000 + 100, q.size) // all due + capped new
        assertTrue("queue build took ${ms}ms", ms < 5000)
    }
}
