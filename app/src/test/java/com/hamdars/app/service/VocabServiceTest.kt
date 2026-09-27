package com.hamdars.app.service

import com.hamdars.app.core.srs.BulkParser
import com.hamdars.app.core.srs.Rating
import com.hamdars.app.core.srs.Sm2Scheduler
import com.hamdars.app.core.srs.SrsState
import com.hamdars.app.core.srs.VocabCsv
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.core.time.JalaliDate
import com.hamdars.app.data.db.Chelleh
import com.hamdars.app.data.db.ChellehDao
import com.hamdars.app.data.db.DailyBite
import com.hamdars.app.data.db.FixedBlock
import com.hamdars.app.data.db.FixedBlockDao
import com.hamdars.app.data.db.GrowthHabit
import com.hamdars.app.data.db.Habit
import com.hamdars.app.data.db.HabitCheck
import com.hamdars.app.data.db.HabitDao
import com.hamdars.app.data.db.StudyLog
import com.hamdars.app.data.db.Settings
import com.hamdars.app.data.db.SettingsDao
import com.hamdars.app.data.db.StudyLogDao
import com.hamdars.app.data.db.VocabCard
import com.hamdars.app.data.db.VocabDao
import com.hamdars.app.data.db.VocabDeck
import com.hamdars.app.data.db.VocabReviewLog
import com.hamdars.app.data.repo.SettingsRepository
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * SPEC A `VocabService` over a fake DAO + fixed clock (incl. Jalali leap rollover).
 *
 * Ported from the superseded lineage's `vocab/VocabServiceTest` (10 cases), whose
 * service-level invariants local's unit tests did not reach — see
 * `INTEGRATION_REPORT.md` §5. Adapted to local's API, which is a superset:
 * the service lives in `service/`, takes four extra collaborators, and returns
 * a sealed [VocabService.GradeOutcome]. No assertion was weakened; two were
 * tightened (blank `back`, capped-grade outcome) and the leech predicate moved
 * to the scheduler seam local exposes.
 */
class VocabServiceTest {

    /**
     * In-memory [VocabDao]. Mirrors the real SQL semantics (filtering, ordering,
     * FK cascade) and records multi-row/transactional calls in [txns] so
     * atomicity can be asserted.
     */
    private class FakeVocabDao : VocabDao {
        val decks = mutableMapOf<Long, VocabDeck>()
        val cards = mutableMapOf<Long, VocabCard>()
        val logs = mutableListOf<VocabReviewLog>()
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
            logs.removeAll { it.cardId in gone } // FK cascade emulation
        }

        override suspend fun deckById(id: Long): VocabDeck? = decks[id]
        override fun observeDecks(): Flow<List<VocabDeck>> = MutableStateFlow(decks.values.toList())
        override suspend fun allDecks(): List<VocabDeck> = decks.values.toList()
        override suspend fun allDecksForBackup(): List<VocabDeck> = allDecks()

        override fun observeCards(deckId: Long): Flow<List<VocabCard>> =
            MutableStateFlow(cards.values.filter { it.deckId == deckId })

        override suspend fun cardsInDeck(deckId: Long): List<VocabCard> =
            cards.values.filter { it.deckId == deckId }.sortedBy { it.id }

        override suspend fun cardById(id: Long): VocabCard? = cards[id]

        // V4.5 projection path — the one `queueFor` now uses, honouring LIMIT.
        override suspend fun dueCardQueue(deckId: Long, today: Long, limit: Int) =
            cards.values.filter { card ->
                val due = card.dueEpochDay
                card.deckId == deckId && !card.suspended && due != null && due <= today
            }.sortedWith(compareBy({ it.dueEpochDay ?: Long.MAX_VALUE }, { it.id }))
                .take(limit)
                .map { com.hamdars.app.data.db.VocabQueueRow(it.id, it.dueEpochDay, it.createdAt, it.suspended) }

        override suspend fun newCardQueue(deckId: Long, limit: Int) =
            cards.values.filter { it.deckId == deckId && !it.suspended && it.dueEpochDay == null }
                .sortedWith(compareBy({ it.createdAt }, { it.id }))
                .take(limit)
                .map { com.hamdars.app.data.db.VocabQueueRow(it.id, it.dueEpochDay, it.createdAt, it.suspended) }

        override suspend fun cardsByIds(ids: List<Long>): List<VocabCard> =
            ids.mapNotNull { cards[it] }

        override suspend fun logCountSince(deckId: Long, since: Long): Int =
            logs.count { it.reviewedAt >= since }

        override suspend fun dueCards(deckId: Long, today: Long): List<VocabCard> =
            cards.values.filter { card ->
                val due = card.dueEpochDay
                card.deckId == deckId && !card.suspended && due != null && due <= today
            }.sortedWith(compareBy({ it.dueEpochDay ?: Long.MAX_VALUE }, { it.id }))

        override suspend fun newCards(deckId: Long): List<VocabCard> =
            cards.values.filter { it.deckId == deckId && !it.suspended && it.dueEpochDay == null }
                .sortedWith(compareBy({ it.createdAt }, { it.id }))

        override suspend fun dueCount(deckId: Long, today: Long): Int =
            cards.values.count { card ->
                val d = card.dueEpochDay
                card.deckId == deckId && !card.suspended && d != null && d <= today
            }

        override suspend fun newCount(deckId: Long): Int =
            cards.values.count { it.deckId == deckId && !it.suspended && it.dueEpochDay == null }

        override suspend fun cardCount(deckId: Long): Int =
            cards.values.count { it.deckId == deckId }

        override suspend fun insertCard(card: VocabCard): Long {
            val id = nextId++; cards[id] = card.copy(id = id); return id
        }

        /** Single multi-row insert, as Room issues it — the bulk atomicity probe. */
        override suspend fun insertCards(cards: List<VocabCard>): List<Long> {
            txns.add("bulk:${cards.size}")
            return cards.map { insertCard(it) }
        }

        override suspend fun updateCard(card: VocabCard) { cards[card.id] = card }

        /** @Transaction in the real DAO: card state + review log land together. */
        override suspend fun grade(card: VocabCard, log: VocabReviewLog) {
            txns.add("review:${card.id}")
            updateCard(card)
            insertLog(log)
        }

        override suspend fun deleteCard(id: Long) { cards.remove(id) }

        override suspend fun insertLog(log: VocabReviewLog): Long {
            logs.add(log.copy(id = logs.size + 1L)); return logs.size.toLong()
        }

        override suspend fun logsSince(deckId: Long, dayStartMillis: Long): List<VocabReviewLog> =
            logs.filter { it.reviewedAt >= dayStartMillis && cards[it.cardId]?.deckId == deckId }
                .sortedBy { it.id }

        override suspend fun newAnsweredToday(deckId: Long, dayStartMillis: Long): Int =
            logs.filter {
                it.reviewedAt >= dayStartMillis &&
                    cards[it.cardId]?.deckId == deckId &&
                    it.prevIntervalDays == 0 &&
                    logs.none { l2 -> l2.cardId == it.cardId && l2.reviewedAt < dayStartMillis }
            }.map { it.cardId }.distinct().size

        override suspend fun allLogs(): List<VocabReviewLog> = logs.toList()

        override suspend fun anyDueCount(today: Long): Int =
            cards.values.count { card ->
                val d = card.dueEpochDay
                !card.suspended && d != null && d <= today
            }

        override suspend fun logsCountSince(dayStartMillis: Long): Int =
            logs.count { it.reviewedAt >= dayStartMillis }

        override suspend fun dailyAnswerCounts(
            deckId: Long, fromMillis: Long, toMillis: Long,
        ): List<VocabDao.DayAnswers> =
            logs.filter { it.reviewedAt >= fromMillis && it.reviewedAt < toMillis && cards[it.cardId]?.deckId == deckId }
                .groupBy { localIsoDay(it.reviewedAt) }
                .map { (day, rows) -> VocabDao.DayAnswers(day, rows.size) }
                .sortedBy { it.day }

        /** Local calendar date of an instant, matching SQLite's 'localtime'. */
        private fun localIsoDay(millis: Long): String =
            java.time.Instant.ofEpochMilli(millis)
                .atZone(java.time.ZoneId.systemDefault())
                .toLocalDate()
                .toString()

        override suspend fun distinctCardsAnswered(deckId: Long, fromMillis: Long, toMillis: Long): Int =
            logs.filter { it.reviewedAt >= fromMillis && it.reviewedAt < toMillis && cards[it.cardId]?.deckId == deckId }
                .map { it.cardId }.distinct().size

        /** Overdue cards clamp into [fromEpochDay], matching MAX() in SQL. */
        override suspend fun dueCountsByDay(deckId: Long, fromEpochDay: Long, toEpochDay: Long): List<VocabDao.DueOnDay> =
            cards.values.filter { card ->
                val d = card.dueEpochDay
                card.deckId == deckId && !card.suspended && d != null && d <= toEpochDay
            }.groupBy { maxOf(it.dueEpochDay ?: fromEpochDay, fromEpochDay) }
                .map { (day, rows) -> VocabDao.DueOnDay(day, rows.size) }
                .sortedBy { it.day }

        override suspend fun allCards(): List<VocabCard> = cards.values.toList()
        override suspend fun clearLogs() { logs.clear() }
        override suspend fun clearCards() { cards.clear() }
        override suspend fun clearDecks() { decks.clear() }
    }

    /**
     * The vocab-only tests never reach the session-end collaborators, so these
     * are inert stubs — present only because `VocabService` injects them.
     */
    private class FakeHabitDao : HabitDao {
        private val habits = mutableListOf<Habit>()
        private val checks = mutableListOf<HabitCheck>()
        override fun observeAll(): Flow<List<Habit>> = MutableStateFlow(habits.toList())
        override suspend fun all(): List<Habit> = habits.toList()
        override suspend fun allChecks(): List<HabitCheck> = checks.toList()
        override suspend fun insert(habit: Habit): Long = 1L
        override suspend fun update(habit: Habit) = Unit
        override suspend fun delete(id: Long) = Unit
        override suspend fun checksForDate(date: String): List<HabitCheck> = checks.filter { it.date == date }
        override fun observeChecksForDate(date: String): Flow<List<HabitCheck>> =
            MutableStateFlow(checks.filter { it.date == date })

        override suspend fun checksBetween(fromIso: String, toIso: String): List<HabitCheck> =
            checks.filter { it.date >= fromIso && it.date <= toIso }

        override fun observeChecksBetween(fromIso: String, toIso: String): Flow<List<HabitCheck>> =
            MutableStateFlow(checks.filter { it.date >= fromIso && it.date <= toIso })

        override suspend fun check(habitId: Long, date: String): HabitCheck? =
            checks.firstOrNull { it.habitId == habitId && it.date == date }

        override suspend fun insertCheck(check: HabitCheck): Long {
            checks.add(check); return checks.size.toLong()
        }

        override suspend fun deleteCheck(habitId: Long, date: String) {
            checks.removeAll { it.habitId == habitId && it.date == date }
        }

        override suspend fun clearHabits() { habits.clear() }
        override suspend fun clearChecks() { checks.clear() }
    }

    private class FakeChellehDao : ChellehDao {
        override fun observeHabits(): Flow<List<GrowthHabit>> = MutableStateFlow(emptyList())
        override suspend fun allHabits(): List<GrowthHabit> = emptyList()
        override suspend fun habitById(id: Long): GrowthHabit? = null
        override suspend fun activeHabits(): List<GrowthHabit> = emptyList()
        override suspend fun insertHabit(habit: GrowthHabit): Long = 1L
        override suspend fun updateHabit(habit: GrowthHabit) = Unit
        override suspend fun setHabitStatus(habitId: Long, status: String) = Unit
        override suspend fun deleteHabit(id: Long) = Unit
        override suspend fun activeChelleh(habitId: Long): Chelleh? = null
        override suspend fun chellehsFor(habitId: Long): List<Chelleh> = emptyList()
        override suspend fun allChellehs(): List<Chelleh> = emptyList()
        override suspend fun insertChelleh(chelleh: Chelleh): Long = 1L
        override suspend fun updateChelleh(chelleh: Chelleh) = Unit
        override suspend fun biteForDate(habitId: Long, date: String): DailyBite? = null
        override fun observeBiteForDate(habitId: Long, date: String): Flow<DailyBite?> =
            MutableStateFlow(null)

        override suspend fun bitesForChelleh(chellehId: Long): List<DailyBite> = emptyList()
        override suspend fun bitesForHabit(habitId: Long): List<DailyBite> = emptyList()
        override suspend fun bitesBetween(fromIso: String, toIso: String): List<DailyBite> = emptyList()
        override suspend fun allBites(): List<DailyBite> = emptyList()
        override suspend fun insertBite(bite: DailyBite): Long = 1L
        override suspend fun updateBite(bite: DailyBite) = Unit
        override suspend fun deleteBite(habitId: Long, date: String) = Unit
        override suspend fun clearBites() = Unit
        override suspend fun clearChellehs() = Unit
        override suspend fun clearGrowthHabits() = Unit
        override fun observeGrowthWithProgress(): Flow<List<ChellehDao.GrowthWithProgress>> =
            MutableStateFlow(emptyList())
    }

    private class FakeStudyLogDao : StudyLogDao {
        val logs = mutableListOf<StudyLog>()
        override suspend fun between(fromIso: String, toIso: String): List<StudyLog> =
            logs.filter { it.date >= fromIso && it.date <= toIso }

        override fun observeBetween(fromIso: String, toIso: String): Flow<List<StudyLog>> =
            MutableStateFlow(logs.filter { it.date >= fromIso && it.date <= toIso })

        override suspend fun insert(log: StudyLog): Long {
            logs.add(log); return logs.size.toLong()
        }

        override suspend fun all(): List<StudyLog> = logs.toList()
        override suspend fun clearAll() { logs.clear() }
    }

    private class FakeSettingsDao : SettingsDao {
        var row: Settings? = null
        override fun observe(): Flow<Settings?> = MutableStateFlow(row)
        override suspend fun get(): Settings? = row
        override suspend fun insert(settings: Settings) { row = settings }
        override suspend fun update(settings: Settings) { row = settings }
        override suspend fun clear() { row = null }
    }

    private class FakeFixedBlockDao : FixedBlockDao {
        val blocks = mutableListOf<FixedBlock>()
        private var nextId = 1L
        override fun observeAll(): Flow<List<FixedBlock>> = MutableStateFlow(blocks.toList())
        override suspend fun all(): List<FixedBlock> = blocks.toList()
        override suspend fun insert(block: FixedBlock): Long {
            val id = nextId++
            blocks.add(block.copy(id = id))
            return id
        }

        override suspend fun update(block: FixedBlock) = Unit
        override suspend fun delete(id: Long) = Unit
        override suspend fun clearAll() { blocks.clear() }
    }

    private fun service(
        dao: FakeVocabDao,
        date: LocalDate,
        settings: Settings = Settings(),
        fixedBlocks: FakeFixedBlockDao = FakeFixedBlockDao(),
    ): VocabService = VocabService(
        dao = dao,
        habitDao = FakeHabitDao(),
        chellehDao = FakeChellehDao(),
        studyLogDao = FakeStudyLogDao(),
        fixedBlockDao = fixedBlocks,
        settingsRepo = SettingsRepository(FakeSettingsDao().apply { row = settings }),
        clock = clockAt(date),
    )

    private fun clockAt(date: LocalDate) = object : AppClock {
        override fun now(): LocalDateTime = date.atTime(10, 0)
        override fun today(): LocalDate = date
    }

    private val day = LocalDate.of(2026, 9, 25)
    private val todayEpoch = day.toEpochDay()

    @Test fun `addCard validates and defaults`() = runTest {
        val dao = FakeVocabDao()
        val svc = service(dao, day)
        val deck = svc.createDeck("انگلیسی")
        val id = svc.addCard(deck, "apple", "سیب", null)
        val card = dao.cardById(id)!!
        assertNull(card.dueEpochDay)
        assertEquals(2.5, card.ease, 1e-9)
        assertFalse(card.suspended)
        try {
            svc.addCard(deck, "  ", "x", null); fail("blank front must throw")
        } catch (e: IllegalArgumentException) { }
        try {
            svc.addCard(deck, "x", "  ", null); fail("blank back must throw")
        } catch (e: IllegalArgumentException) { }
        try {
            svc.addCard(999L, "a", "b", null); fail("missing deck must throw")
        } catch (e: IllegalArgumentException) { }
    }

    @Test fun `queue caps new cards and orders due oldest first`() = runTest {
        val dao = FakeVocabDao()
        val svc = service(dao, day)
        val deck = svc.createDeck("انگلیسی", dailyNewLimit = 2, dailyReviewLimit = 200)
        // due cards out of order + one future + one suspended + three new
        val d1 = svc.addCard(deck, "old", "قدیمی", null)
        val d2 = svc.addCard(deck, "older", "قدیمی‌تر", null)
        val future = svc.addCard(deck, "future", "آینده", null)
        val susp = svc.addCard(deck, "susp", "معلق", null)
        val n1 = svc.addCard(deck, "n1", "۱", null)
        val n2 = svc.addCard(deck, "n2", "۲", null)
        val n3 = svc.addCard(deck, "n3", "۳", null)
        dao.updateCard(dao.cardById(d1)!!.copy(dueEpochDay = todayEpoch))
        dao.updateCard(dao.cardById(d2)!!.copy(dueEpochDay = todayEpoch - 5))
        dao.updateCard(dao.cardById(future)!!.copy(dueEpochDay = todayEpoch + 1))
        dao.updateCard(dao.cardById(susp)!!.copy(dueEpochDay = todayEpoch, suspended = true))
        val q = svc.queueFor(deck)
        assertEquals(listOf(d2, d1, n1, n2), q.map { it.id }) // oldest due first, new capped at 2
    }

    @Test fun `review cap empties queue`() = runTest {
        val dao = FakeVocabDao()
        val svc = service(dao, day)
        val deck = svc.createDeck("انگلیسی", dailyNewLimit = 10, dailyReviewLimit = 1)
        val id = svc.addCard(deck, "a", "الف", null)
        dao.updateCard(dao.cardById(id)!!.copy(dueEpochDay = todayEpoch))
        assertEquals(1, svc.queueFor(deck).size)
        assertTrue(svc.grade(id, Rating.GOOD) is VocabService.GradeOutcome.Graded)
        assertTrue(svc.queueFor(deck).isEmpty())
    }

    @Test fun `grade writes card and log atomically`() = runTest {
        val dao = FakeVocabDao()
        val svc = service(dao, day)
        val deck = svc.createDeck("انگلیسی")
        val id = svc.addCard(deck, "apple", "سیب", null)
        val res = svc.grade(id, Rating.GOOD) as VocabService.GradeOutcome.Graded
        assertEquals(todayEpoch + 1, res.card.dueEpochDay)
        assertEquals(1, res.card.reps)
        assertFalse(res.leech)
        assertEquals(listOf("review:$id"), dao.txns)
        val log = dao.logs.single()
        assertEquals(Rating.GOOD.q, log.rating)
        assertEquals(0, log.prevIntervalDays)
        assertEquals(1, log.newIntervalDays)
    }

    @Test fun `again requeues today and leech flags on 8th lapse`() = runTest {
        val dao = FakeVocabDao()
        val svc = service(dao, day)
        val deck = svc.createDeck("انگلیسی")
        val id = svc.addCard(deck, "hard", "سخت", null)
        repeat(7) { svc.grade(id, Rating.AGAIN) }
        val res = svc.grade(id, Rating.AGAIN) as VocabService.GradeOutcome.Graded // 8th lapse
        assertEquals(8, res.card.lapses)
        assertEquals(todayEpoch, res.card.dueEpochDay) // re-queued today
        assertTrue(res.leech)
        assertTrue(
            Sm2Scheduler.isLeech(
                SrsState(
                    ease = res.card.ease, intervalDays = res.card.intervalDays,
                    reps = res.card.reps, lapses = res.card.lapses,
                ),
            ),
        )
        // still in queue (due today)
        assertEquals(listOf(id), svc.queueFor(deck).map { it.id })
    }

    @Test fun `suspend excludes, unsuspend requeues today`() = runTest {
        val dao = FakeVocabDao()
        val svc = service(dao, day)
        val deck = svc.createDeck("انگلیسی")
        val id = svc.addCard(deck, "a", "الف", null)
        dao.updateCard(dao.cardById(id)!!.copy(dueEpochDay = todayEpoch))
        svc.setSuspended(id, true)
        assertTrue(svc.queueFor(deck).isEmpty())
        svc.setSuspended(id, false)
        assertEquals(listOf(id), svc.queueFor(deck).map { it.id })
    }

    @Test fun `bulk add inserts valid and reports lines`() = runTest {
        val dao = FakeVocabDao()
        val svc = service(dao, day)
        val deck = svc.createDeck("انگلیسی")
        val text = "a\tالف\nbad line\nb = ب"
        val parsed = BulkParser.parse(text)
        val insertedIds = svc.addCards(deck, parsed.valid)
        assertEquals(2, insertedIds.size)
        assertEquals(listOf(2), parsed.invalid.keys.toList())
        assertEquals(listOf("bulk:2"), dao.txns)
    }

    @Test fun `fake-clock rollover across Jalali leap Esfand 30`() = runTest {
        // 1403 is a Jalali leap year: Esfand has 30 days.
        // Nowruz 1404 = 2025-03-21, so Esfand 29 = 03-19, Esfand 30 = 03-20.
        val esfand29 = LocalDate.of(2025, 3, 19)
        val esfand30 = LocalDate.of(2025, 3, 20)
        assertEquals(JalaliDate.Jalali(1403, 12, 29), JalaliDate.fromGregorian(esfand29))
        assertEquals(JalaliDate.Jalali(1403, 12, 30), JalaliDate.fromGregorian(esfand30))
        val dao = FakeVocabDao()
        val svc = service(dao, esfand29)
        val deck = svc.createDeck("انگلیسی")
        val id = svc.addCard(deck, "a", "الف", null)
        dao.updateCard(dao.cardById(id)!!.copy(dueEpochDay = esfand29.toEpochDay()))
        assertEquals(1, svc.queueFor(deck).size)
        svc.grade(id, Rating.GOOD) // rep1 -> interval 1 -> due Esfand 30
        val svcNext = service(dao, esfand30)
        assertEquals(esfand30.toEpochDay(), dao.cardById(id)!!.dueEpochDay)
        assertEquals(listOf(id), svcNext.queueFor(deck).map { it.id })
    }

    @Test fun `deck delete cascades cards and logs`() = runTest {
        val dao = FakeVocabDao()
        val svc = service(dao, day)
        val deck = svc.createDeck("انگلیسی")
        val id = svc.addCard(deck, "a", "الف", null)
        svc.grade(id, Rating.GOOD)
        svc.deleteDeck(deck)
        assertNull(dao.deckById(deck))
        assertNull(dao.cardById(id))
        assertTrue(dao.logs.isEmpty())
    }

    @Test fun `deck counters split due, new and reviewed today`() = runTest {
        val dao = FakeVocabDao()
        val svc = service(dao, day)
        val deck = svc.createDeck("انگلیسی")
        val other = svc.createDeck("آلمانی")
        val due = svc.addCard(deck, "a", "الف", null)
        val late = svc.addCard(deck, "b", "ب", null)
        val fresh = svc.addCard(deck, "c", "پ", null)
        val susp = svc.addCard(deck, "d", "ت", null)
        val elsewhere = svc.addCard(other, "e", "ث", null)
        dao.updateCard(dao.cardById(due)!!.copy(dueEpochDay = todayEpoch - 1))
        dao.updateCard(dao.cardById(late)!!.copy(dueEpochDay = todayEpoch + 3))
        dao.updateCard(dao.cardById(susp)!!.copy(dueEpochDay = todayEpoch, suspended = true))
        // one answer today, inside this deck
        svc.grade(due, Rating.GOOD)
        val c = svc.deckCounters(deck)
        assertEquals("due today counts overdue only, not future", 0, c.dueToday)
        assertEquals("future + suspended + new are not 'due today'", 1, c.newRemaining)
        assertEquals(1, c.reviewedToday)
        // two days on, the graded card (interval 1) is due again; the card
        // scheduled for today+3 is not due yet
        val soon = service(dao, day.plusDays(2))
        assertEquals(1, soon.deckCounters(deck).dueToday)
        assertEquals(4, svc.cardCount(deck))
        assertEquals("other deck's card is not listed here", 1, svc.cardCount(other))
        assertEquals(
            listOf(due, late, fresh, susp, elsewhere).sorted().subList(0, 4),
            svc.cardsInDeck(deck).map { it.id },
        )
    }

    /**
     * The nightly reminder's decision, exercised at the DAO contract level:
     * ReminderReceiver fires only when due > 0 AND nothing was reviewed today.
     * The receiver itself needs AlarmManager/NotificationManager, so on-device
     * dumpsys evidence closes that loop; this pins the two queries it reads.
     */
    @Test fun `nightly gate needs due cards and no log today`() = runTest {
        val dao = FakeVocabDao()
        val svc = service(dao, day)
        val deck = svc.createDeck("انگلیسی")
        val caughtUp = svc.addCard(deck, "a", "الف", null)
        val due = svc.addCard(deck, "b", "ب", null)
        val future = svc.addCard(deck, "c", "پ", null)
        val suspended = svc.addCard(deck, "d", "ت", null)
        dao.updateCard(dao.cardById(caughtUp)!!.copy(dueEpochDay = todayEpoch - 9))
        dao.updateCard(dao.cardById(due)!!.copy(dueEpochDay = todayEpoch - 1))
        dao.updateCard(dao.cardById(future)!!.copy(dueEpochDay = todayEpoch + 2))
        dao.updateCard(dao.cardById(suspended)!!.copy(dueEpochDay = todayEpoch, suspended = true))

        val dayStart = day.atStartOfDay(java.time.ZoneId.systemDefault())
            .toInstant().toEpochMilli()

        // overdue + due today count; a future card and a suspended one do not
        assertEquals(2, dao.anyDueCount(todayEpoch))
        // nothing answered yet -> the nudge is allowed
        assertEquals(0, dao.logsCountSince(dayStart))
        assertTrue("due>0 and nothing reviewed -> nudge fires",
            dao.anyDueCount(todayEpoch) > 0 && dao.logsCountSince(dayStart) == 0)

        // one answer today silences it, even though cards remain due
        svc.grade(due, Rating.GOOD)
        assertEquals(1, dao.logsCountSince(dayStart))
        assertTrue("still due", dao.anyDueCount(todayEpoch) > 0)
        assertTrue("but already reviewed -> silent", dao.logsCountSince(dayStart) > 0)

        // Nothing is ever "caught up" on its own: a due card stays due until it
        // is graded. Simulate a full day's reviewing by pushing every card out
        // to a future date, then the nudge is silent for want of due work.
        listOf(caughtUp, due, future).forEach { id ->
            dao.updateCard(dao.cardById(id)!!.copy(dueEpochDay = todayEpoch + 30))
        }
        assertEquals(0, dao.anyDueCount(todayEpoch))
    }

    @Test fun `review block is idempotent and sits on the reminder time`() = runTest {
        val dao = FakeVocabDao()
        val blocks = FakeFixedBlockDao()

        // default reminder (21:30) -> the block must cover 21:30..21:45
        val svc = service(dao, day, settings = Settings(), fixedBlocks = blocks)
        assertFalse(svc.hasReviewBlock())
        val first = svc.ensureReviewBlock()
        assertTrue(svc.hasReviewBlock())
        val b = blocks.blocks.single()
        assertEquals(VocabService.REVIEW_BLOCK_NAME, b.name)
        assertEquals(21 * 60 + 30, b.startMinute)
        assertEquals(21 * 60 + 30 + VocabService.REVIEW_BLOCK_MINUTES, b.endMinute)
        assertEquals("every day of the week", VocabService.REVIEW_BLOCK_MASK, b.dayMask)

        // idempotent by name: a second tap must not add a second block
        assertEquals(first, svc.ensureReviewBlock())
        assertEquals(1, blocks.blocks.size)

        // a custom reminder time moves the block with it
        val custom = 20 * 60 + 15
        val blocks2 = FakeFixedBlockDao()
        val svc2 = service(dao, day, settings = Settings(vocabReminderTime = custom), fixedBlocks = blocks2)
        svc2.ensureReviewBlock()
        assertEquals(custom, blocks2.blocks.single().startMinute)
        assertEquals(custom + VocabService.REVIEW_BLOCK_MINUTES, blocks2.blocks.single().endMinute)
    }

    @Test fun `streak counts consecutive days and tolerates an unreviewed today`() {
        val t = todayEpoch
        // consecutive run ending today
        assertEquals(3, VocabService.streakFrom(setOf(t, t - 1, t - 2), t))
        // today not answered yet must not break yesterday's run
        assertEquals(2, VocabService.streakFrom(setOf(t - 1, t - 2), t))
        // a real gap does end it
        assertEquals(0, VocabService.streakFrom(setOf(t - 2, t - 3), t))
        // only a stale run, nothing near today
        assertEquals(0, VocabService.streakFrom(setOf(t - 10), t))
        assertEquals(0, VocabService.streakFrom(emptySet(), t))
        // single day today
        assertEquals(1, VocabService.streakFrom(setOf(t), t))
    }

    @Test fun `deck stats report retention, streak and a 7-day forecast`() = runTest {
        val dao = FakeVocabDao()
        val svc = service(dao, day)
        val deck = svc.createDeck("انگلیسی")
        val other = svc.createDeck("آلمانی")
        // 4 cards here, 1 elsewhere
        val c1 = svc.addCard(deck, "a", "الف", null)
        val c2 = svc.addCard(deck, "b", "ب", null)
        svc.addCard(deck, "c", "پ", null)
        val hidden = svc.addCard(deck, "d", "ت", null)
        val elsewhere = svc.addCard(other, "e", "ث", null)
        // two cards due today, one due in three days, one far out, one suspended
        dao.updateCard(dao.cardById(c1)!!.copy(dueEpochDay = todayEpoch))
        dao.updateCard(dao.cardById(c2)!!.copy(dueEpochDay = todayEpoch - 2))
        dao.updateCard(dao.cardById(hidden)!!.copy(dueEpochDay = todayEpoch + 1))
        val far = svc.addCard(deck, "f", "ث", null)
        dao.updateCard(dao.cardById(far)!!.copy(dueEpochDay = todayEpoch + 20))
        val susp = svc.addCard(deck, "g", "ج", null)
        dao.updateCard(dao.cardById(susp)!!.copy(dueEpochDay = todayEpoch, suspended = true))
        assertEquals(6, svc.cardCount(deck))

        // --- before any answering: the forecast, straight off the due dates ---
        val before = svc.deckStats(deck)
        assertEquals(0, before.activeCards)
        assertEquals(0, before.streakDays)
        assertEquals(VocabService.FORECAST_DAYS, before.forecast.size)
        assertEquals("overdue and due-today both count today", 2, before.forecast[0].cards)
        assertEquals(1, before.forecast[1].cards) // the +1 card
        assertEquals(0, before.forecast[2].cards)
        assertEquals(0, before.forecast[6].cards)
        // the +20 card is outside the window and the suspended card is excluded
        assertEquals(3, before.forecast.sumOf { it.cards })

        // --- answer two cards today ---
        svc.grade(c1, Rating.GOOD)
        svc.grade(c2, Rating.GOOD)
        val stats = svc.deckStats(deck)
        assertEquals(2, stats.activeCards)
        assertEquals(6, stats.deckSize)
        assertEquals(33, stats.retentionPercent) // 2/6 = 33%
        assertEquals(1, stats.streakDays)
        // grading moved both out of today and into tomorrow
        assertEquals(0, stats.forecast[0].cards)
        assertEquals(3, stats.forecast[1].cards) // the 2 graded + the original +1

        // the other deck's answers must not leak in
        svc.grade(elsewhere, Rating.GOOD)
        assertEquals(2, svc.deckStats(deck).activeCards)
    }

    @Test fun `retention is null for an empty deck not zero percent`() = runTest {
        val dao = FakeVocabDao()
        val svc = service(dao, day)
        val deck = svc.createDeck("خالی")
        val stats = svc.deckStats(deck)
        assertEquals(0, stats.deckSize)
        assertNull("an empty deck is not 0% retained", stats.retentionPercent)
        assertEquals(0, stats.streakDays)
        assertEquals(VocabService.FORECAST_DAYS, stats.forecast.size)
        assertTrue(stats.forecast.all { it.cards == 0 })
    }

    @Test fun `deck CSV round trips through export and import`() = runTest {
        val dao = FakeVocabDao()
        val svc = service(dao, day)
        val source = svc.createDeck("منبع")
        val target = svc.createDeck("مقصد")
        svc.addCard(source, "apple", "سیب", "I ate an apple")
        svc.addCard(source, "a,b", "x,y", null)
        svc.addCard(source, "he said \"hi\"", "با \"کوتیشن\"", null)
        svc.addCard(source, "comma, inside", "پریرامتر", null)

        val bytes = svc.exportDeckCsv(source)
        assertEquals("BOM first, or Excel mojibakes the Persian", 0xEF.toByte(), bytes[0])

        val res = svc.importDeckCsv(target, bytes)
        assertEquals(4, res.inserted)
        assertTrue(res.invalidLines.isEmpty())

        val back = svc.cardsInDeck(target)
        assertEquals(
            listOf("apple", "a,b", "he said \"hi\"", "comma, inside"),
            back.map { it.front },
        )
        assertEquals(listOf("سیب", "x,y", "با \"کوتیشن\"", "پریرامتر"), back.map { it.back })
        assertEquals("example survives the import", "I ate an apple", back[0].example)
        assertNull(back[1].example)

        // importing is a word list: fresh cards, no inherited SRS state
        assertTrue(back.all { it.dueEpochDay == null && it.reps == 0 && it.lapses == 0 })
        assertEquals(0, svc.deckCounters(target).dueToday)
        assertEquals(4, svc.deckCounters(target).newRemaining)
    }

    @Test fun `deck CSV import reports bad lines and inserts the rest`() = runTest {
        val dao = FakeVocabDao()
        val svc = service(dao, day)
        val deck = svc.createDeck("انگلیسی")
        val csv = VocabCsv.HEADER.joinToString(",") + "\r\n" +
            "apple,سیب\r\n" +
            "orphan,\r\n" +
            "book,کتاب,یک کتاب\r\n"
        val res = svc.importDeckCsv(deck, csv.toByteArray(Charsets.UTF_8))
        assertEquals(2, res.inserted)
        assertEquals(listOf(3), res.invalidLines)
        assertEquals(listOf("apple", "book"), svc.cardsInDeck(deck).map { it.front })
    }

    @Test fun `a CSV with no valid row changes nothing`() = runTest {
        val dao = FakeVocabDao()
        val svc = service(dao, day)
        val deck = svc.createDeck("انگلیسی")
        val res = svc.importDeckCsv(deck, "orphan,\r\nalso-orphan,\r\n".toByteArray())
        assertEquals(0, res.inserted)
        assertEquals("no header, so the bad rows are lines 1 and 2", listOf(1, 2), res.invalidLines)
        assertEquals(0, svc.cardCount(deck))
    }

    /**
     * Regression: the deck list used to be built from decksWithQueue(), so a deck
     * whose cards were all scheduled for later produced an empty list and became
     * UNREACHABLE — the user could not add words to an existing deck and would
     * create a duplicate instead. Idle decks must still be listed.
     */
    @Test fun `deck summaries list idle decks too`() = runTest {
        val dao = FakeVocabDao()
        val svc = service(dao, day)
        val idle = svc.createDeck("انگلیسی")
        val ready = svc.createDeck("آلمانی")
        val empty = svc.createDeck("خالی")
        val a = svc.addCard(idle, "a", "الف", null)
        val b = svc.addCard(ready, "b", "ب", null)
        val fresh = svc.addCard(ready, "c", "پ", null)
        // push the first deck entirely into the future
        dao.updateCard(dao.cardById(a)!!.copy(dueEpochDay = todayEpoch + 5))
        dao.updateCard(dao.cardById(b)!!.copy(dueEpochDay = todayEpoch - 1))

        val summaries = svc.deckSummaries()
        assertEquals("all three decks are listed", 3, summaries.size)
        val byId = summaries.associateBy { it.deck.id }

        val idleRow = byId.getValue(idle)
        assertEquals(0, idleRow.dueCount)
        assertEquals(0, idleRow.newCount)
        assertEquals(1, idleRow.totalCards)
        assertEquals(0, idleRow.readyCount)

        val readyRow = byId.getValue(ready)
        assertEquals(1, readyRow.dueCount)
        assertEquals(1, readyRow.newCount)
        assertEquals(2, readyRow.readyCount)

        assertEquals(0, byId.getValue(empty).totalCards)

        // and the reviewed counter the deck list shows
        svc.grade(b, Rating.GOOD)
        assertEquals(1, svc.deckSummaries().first { it.deck.id == ready }.reviewedToday)
        assertEquals(0, svc.deckSummaries().first { it.deck.id == idle }.reviewedToday)
        assertTrue("the fresh card is not an answer yet", fresh > 0)
    }

    @Test fun `perf 10k cards queue builds fast`() = runTest {        val dao = FakeVocabDao()
        val svc = service(dao, day)
        // dailyReviewLimit is raised above the 5100 expected cards because local's
        // SrsQueue truncates the queue to the remaining review cap (see its KDoc
        // and SrsQueueTest); the original 1000 would clip it to 1000. The
        // assertion below is the superseded lineage's, unchanged.
        val deck = svc.createDeck("big", dailyNewLimit = 100, dailyReviewLimit = 10_000)
        val now = day.atTime(10, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val batch = (1..10000).map {
            VocabCard(
                deckId = deck, front = "f$it", back = "b$it",
                dueEpochDay = if (it % 2 == 0) todayEpoch - (it % 30) else null, createdAt = now,
            )
        }
        dao.insertCards(batch)
        val t0 = System.nanoTime()
        val q = svc.queueFor(deck)
        val ms = (System.nanoTime() - t0) / 1_000_000
        assertEquals(5000 + 100, q.size) // all due + capped new
        assertTrue("queue build took ${ms}ms", ms < 5000)
    }
}
