package com.hamdars.app.service

import androidx.room.Transaction
import com.hamdars.app.core.model.ChellehMetric
import com.hamdars.app.core.model.FixedKind
import com.hamdars.app.core.model.StudySource
import com.hamdars.app.core.srs.BulkParser
import com.hamdars.app.core.srs.Rating
import com.hamdars.app.core.srs.Sm2Scheduler
import com.hamdars.app.core.srs.SrsQueue
import com.hamdars.app.core.srs.SrsState
import com.hamdars.app.core.srs.VocabCsv
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.data.db.ChellehDao
import com.hamdars.app.data.db.FixedBlock
import com.hamdars.app.data.db.FixedBlockDao
import com.hamdars.app.data.db.GrowthHabit
import com.hamdars.app.data.db.HabitCheck
import com.hamdars.app.data.db.HabitDao
import com.hamdars.app.data.db.StudyLog
import com.hamdars.app.data.db.StudyLogDao
import com.hamdars.app.data.db.VocabCard
import com.hamdars.app.data.db.VocabDao
import com.hamdars.app.data.db.VocabDeck
import com.hamdars.app.data.db.VocabReviewLog
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single writer for the vocabulary module (same contract as
 * `TaskService.createTask`): all card creation — single, bulk, CSV import —
 * funnels through [addCard]/[addCards]. All functions are suspend-only
 * (Room suspend DAOs do the I/O); callers use `viewModelScope` / IO receivers.
 */
@Singleton
class VocabService @Inject constructor(
    private val dao: VocabDao,
    private val habitDao: HabitDao,
    private val chellehDao: ChellehDao,
    private val studyLogDao: StudyLogDao,
    private val fixedBlockDao: FixedBlockDao,
    private val settingsRepo: com.hamdars.app.data.repo.SettingsRepository,
    private val clock: AppClock,
) {
    companion object {
        const val REVIEW_BLOCK_NAME = "مرور لغت"
        const val REVIEW_BLOCK_START = 21 * 60
        const val REVIEW_BLOCK_MINUTES = 15
        const val REVIEW_BLOCK_END = REVIEW_BLOCK_START + REVIEW_BLOCK_MINUTES
        const val REVIEW_BLOCK_MASK = 0b1111111

        // ---- deck stats (V4) ----
        const val RETENTION_WINDOW_DAYS = 30L
        const val FORECAST_DAYS = 7

        /**
         * Consecutive days ending today that have at least one answer.
         *
         * Today not yet answered does NOT break the streak — the user may simply
         * not have reviewed yet — so the walk starts at today when today has
         * answers, else at yesterday, and reports the run that includes today or
         * ends yesterday. A gap two days back therefore scores 0, not 1.
         *
         * Pure and AppClock-free, so it is unit-testable without a DB.
         */
        fun streakFrom(dayCounts: Set<Long>, todayEpochDay: Long): Int {
            if (dayCounts.isEmpty()) return 0
            var cursor =
                if (dayCounts.contains(todayEpochDay)) todayEpochDay else todayEpochDay - 1
            if (!dayCounts.contains(cursor)) return 0 // neither today nor yesterday
            var streak = 0
            while (dayCounts.contains(cursor)) {
                streak++
                cursor--
            }
            return streak
        }
    }

    // ------------------------------------------------------------ time (AppClock) --

    /** Epoch millis derived from AppClock (fake-clock safe, scheduler millisAt pattern). */
    private fun nowMillis(): Long =
        clock.now().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun todayEpochDay(): Long = clock.today().toEpochDay()

    private fun dayStartMillis(): Long =
        clock.today().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    // ---------------------------------------------------------------- decks --

    suspend fun createDeck(
        name: String,
        courseId: Long? = null,
        habitId: Long? = null,
        dailyNewLimit: Int = 10,
        dailyReviewLimit: Int = 200,
    ): Long {
        require(name.isNotBlank()) { "نام دسته نمی‌تونه خالی باشه" }
        require(dailyNewLimit > 0) { "سقف کارت جدید باید بیشتر از صفر باشه" }
        require(dailyReviewLimit > 0) { "سقف مرور باید بیشتر از صفر باشه" }
        return dao.insertDeck(
            VocabDeck(
                name = name.trim(), courseId = courseId, habitId = habitId,
                dailyNewLimit = dailyNewLimit, dailyReviewLimit = dailyReviewLimit,
                createdAt = nowMillis(),
            ),
        )
    }

    suspend fun updateDeck(deck: VocabDeck) {
        require(deck.name.isNotBlank()) { "نام دسته نمی‌تونه خالی باشه" }
        dao.updateDeck(deck)
    }

    /** Deleting a deck cascades to its cards + review logs (FK). */
    suspend fun deleteDeck(id: Long) = dao.deleteDeck(id)

    /** Read-only deck lookup (for the review screen header). */
    suspend fun deckById(id: Long) = dao.deckById(id)

    /** All decks incl. empty queues (for list states). */
    suspend fun allDecks() = dao.allDecks()

    // ------------------------------------------------------- deck page (G1) --

    /**
     * The three counters on the deck page. Read-only: [dueToday] and
     * [newRemaining] are COUNT queries so the page stays cheap on a 10k deck;
     * [reviewedToday] counts answers since local midnight, Again re-answers
     * included (every answer is a log row).
     */
    data class DeckCounters(
        val dueToday: Int,
        val newRemaining: Int,
        val reviewedToday: Int,
    )

    suspend fun deckCounters(deckId: Long): DeckCounters = DeckCounters(
        dueToday = dao.dueCount(deckId, todayEpochDay()),
        newRemaining = dao.newCount(deckId),
        reviewedToday = dao.logsSince(deckId, dayStartMillis()).size,
    )

    /**
     * Every card in the deck, for the management list. Order is by id (the
     * DAO's), i.e. creation order — the user edits what they typed, not a
     * schedule. Suspension and SRS state are carried on each card.
     */
    suspend fun cardsInDeck(deckId: Long) = dao.cardsInDeck(deckId)

    /** Total cards in the deck incl. suspended (footer copy). */
    suspend fun cardCount(deckId: Long) = dao.cardCount(deckId)

    // ---------------------------------------------------------------- cards --

    /** THE card-creation hook: every card in the app is born here. */
    suspend fun addCard(deckId: Long, front: String, back: String, example: String?): Long {
        require(front.isNotBlank()) { "روی کارت نمی‌تونه خالی باشه" }
        require(back.isNotBlank()) { "پشت کارت نمی‌تونه خالی باشه" }
        require(dao.deckById(deckId) != null) { "دسته پیدا نشد" }
        return dao.insertCard(
            VocabCard(
                deckId = deckId, front = front.trim(), back = back.trim(),
                example = example?.trim()?.takeIf { it.isNotBlank() },
                createdAt = nowMillis(),
            ),
        )
    }

    /** Bulk insert in one statement; returns ids in input order. */
    suspend fun addCards(deckId: Long, lines: List<BulkParser.ParsedLine>): List<Long> {
        require(dao.deckById(deckId) != null) { "دسته پیدا نشد" }
        if (lines.isEmpty()) return emptyList()
        val now = nowMillis()
        lines.forEach {
            require(it.front.isNotBlank()) { "روی کارت نمی‌تونه خالی باشه" }
            require(it.back.isNotBlank()) { "پشت کارت نمی‌تونه خالی باشه" }
        }
        return dao.insertCards(
            lines.map {
                VocabCard(
                    deckId = deckId, front = it.front.trim(), back = it.back.trim(),
                    createdAt = now,
                )
            },
        )
    }

    /** Edit texts only — SRS state (ease/interval/reps/lapses/due) is preserved. */
    suspend fun updateCardTexts(cardId: Long, front: String, back: String, example: String?) {
        val card = dao.cardById(cardId) ?: throw IllegalArgumentException("کارت پیدا نشد")
        require(front.isNotBlank()) { "روی کارت نمی‌تونه خالی باشه" }
        require(back.isNotBlank()) { "پشت کارت نمی‌تونه خالی باشه" }
        dao.updateCard(
            card.copy(
                front = front.trim(), back = back.trim(),
                example = example?.trim()?.takeIf { it.isNotBlank() },
            ),
        )
    }

    /** Suspend excludes from the queue; unsuspend re-queues for today. */
    suspend fun setSuspended(cardId: Long, suspended: Boolean) {
        val card = dao.cardById(cardId) ?: throw IllegalArgumentException("کارت پیدا نشد")
        dao.updateCard(
            if (suspended) card.copy(suspended = true)
            else card.copy(suspended = false, dueEpochDay = todayEpochDay()),
        )
    }

    suspend fun deleteCard(id: Long) = dao.deleteCard(id)

    // ---------------------------------------------------------------- queue --

    /** One deck's session queue, caps applied (pure SrsQueue under the hood). */
    suspend fun queueFor(deckId: Long): List<VocabCard> {
        val deck = dao.deckById(deckId) ?: return emptyList()
        val today = todayEpochDay()
        val dayStart = dayStartMillis()
        val newAnsweredToday = dao.newAnsweredToday(deckId, dayStart)
        // A COUNT, not a fetch: `logsSince(...).size` loaded every log row just
        // to take its length, which grows without bound with review history.
        // (Overlapping these two with `async` was tried and measured *worse* —
        // 93ms -> 109ms — because Room serialises on its transaction executor
        // and the dispatch hop costs more than the overlap saves here.)
        val reviewAnsweredToday = dao.logCountSince(deckId, dayStart)
        val spec = SrsQueue.QueueSpec(
            dailyNewLimit = deck.dailyNewLimit,
            dailyReviewLimit = deck.dailyReviewLimit,
            newAnsweredToday = newAnsweredToday,
            reviewAnsweredToday = reviewAnsweredToday,
        )
        // V4.5, in order of what actually cost the time:
        //  1. the spec first, because it caps what the queue can ever consume —
        //     `build` takes a *prefix* of each list (`take(remainingReview)` and
        //     `take(remainingNew)`), so fetching more rows than the caps allow
        //     is wasted work. On a 10k deck that was 6,666 due rows fetched to
        //     keep 200.
        //  2. a projection of the four queue columns, not whole cards: hydrating
        //     10,000 front/back/example strings measured 140ms on the A54
        //     against a 50ms budget. Same rows, same order.
        val remainingReview = (spec.dailyReviewLimit - reviewAnsweredToday).coerceAtLeast(0)
        val remainingNew = (spec.dailyNewLimit - newAnsweredToday).coerceAtLeast(0)
        if (remainingReview <= 0) return emptyList()
        val due = dao.dueCardQueue(deckId, today, remainingReview)
        val fresh = dao.newCardQueue(deckId, remainingNew)
        // DAO lists arrive pre-sorted (dueEpochDay,id / createdAt,id) —
        // SrsQueue.build does no sorting (perf path, <50ms @10k on device).
        val queue = SrsQueue.build(
            dueSorted = due.map { SrsQueue.QueueCard(it.id, it.dueEpochDay, it.createdAt, it.suspended) },
            freshSorted = fresh.map { SrsQueue.QueueCard(it.id, it.dueEpochDay, it.createdAt, it.suspended) },
            spec = spec,
            todayEpochDay = today,
        )
        if (queue.isEmpty()) return emptyList()
        // Full rows for the capped queue only.
        val byId = dao.cardsByIds(queue.map { it.id }).associateBy { it.id }
        return queue.mapNotNull { byId[it.id] }
    }

    /** Decks with a non-empty queue, for the Today card + picker. */
    suspend fun decksWithQueue(): List<DeckQueue> {
        return dao.allDecks().mapNotNull { deck ->
            val q = queueFor(deck.id)
            if (q.isEmpty()) null
            else DeckQueue(
                deck = deck,
                dueCount = q.count { it.dueEpochDay != null },
                newCount = q.count { it.dueEpochDay == null },
            )
        }
    }

    data class DeckQueue(val deck: VocabDeck, val dueCount: Int, val newCount: Int)

    /**
     * Every deck with its counters, for the deck LIST.
     *
     * Deliberately not [decksWithQueue]: a deck whose cards are all scheduled for
     * later has an empty queue, and hiding it would make an existing deck
     * unreachable — the user could not add words to it and would create a
     * duplicate instead. Idle decks are listed with zero counters.
     */
    data class DeckSummary(
        val deck: VocabDeck,
        val dueCount: Int,
        val newCount: Int,
        val totalCards: Int,
        /** Answers logged for this deck since local midnight. */
        val reviewedToday: Int,
    ) {
        /** Cards the review session would offer right now. */
        val readyCount: Int get() = dueCount + newCount
    }

    suspend fun deckSummaries(): List<DeckSummary> {
        val today = todayEpochDay()
        val dayStart = dayStartMillis()
        return dao.allDecks().map { deck ->
            DeckSummary(
                deck = deck,
                dueCount = dao.dueCount(deck.id, today),
                newCount = dao.newCount(deck.id),
                totalCards = dao.cardCount(deck.id),
                reviewedToday = dao.logsSince(deck.id, dayStart).size,
            )
        }
    }

    // --------------------------------------------------------------- grading --

    sealed interface GradeOutcome {
        data class Graded(val card: VocabCard, val leech: Boolean) : GradeOutcome
        /** Daily review cap reached — end the session, nothing graded. */
        data object Capped : GradeOutcome
    }

    /** Grade one card: scheduler state + review log in a single transaction. */
    suspend fun grade(cardId: Long, rating: Rating): GradeOutcome {
        val card = dao.cardById(cardId) ?: throw IllegalArgumentException("کارت پیدا نشد")
        val deck = dao.deckById(card.deckId) ?: throw IllegalArgumentException("دسته پیدا نشد")
        val dayStart = dayStartMillis()
        if (dao.logsSince(deck.id, dayStart).size >= deck.dailyReviewLimit) {
            return GradeOutcome.Capped
        }
        val today = todayEpochDay()
        val now = nowMillis()
        val prev = card.intervalDays
        val next = Sm2Scheduler.grade(
            SrsState(ease = card.ease, intervalDays = card.intervalDays, reps = card.reps, lapses = card.lapses),
            rating, today,
        )
        val updated = card.copy(
            ease = next.ease, intervalDays = next.intervalDays,
            reps = next.reps, lapses = next.lapses,
            dueEpochDay = today + next.intervalDays, lastReviewedAt = now,
        )
        dao.grade(
            updated,
            VocabReviewLog(
                cardId = card.id, rating = rating.q, reviewedAt = now,
                prevIntervalDays = prev, newIntervalDays = next.intervalDays,
            ),
        )
        return GradeOutcome.Graded(updated, Sm2Scheduler.isLeech(next))
    }

    // ---------------------------------------------------------- session end --

    /** Payload for the session-end screen: StudyLog is written here, chips are one-tap (never auto). */
    data class SessionEnd(
        val minutes: Int,
        val habitChip: HabitChip?,
        val cardsChips: List<CardsChip>,
    )

    data class HabitChip(val habitId: Long, val habitName: String, val alreadyChecked: Boolean)

    data class CardsChip(val growthHabit: GrowthHabit, val reviewedCount: Int)

    suspend fun finishSession(deckId: Long, elapsedMin: Long, reviewedCount: Int): SessionEnd {
        val deck = dao.deckById(deckId) ?: throw IllegalArgumentException("دسته پیدا نشد")
        val today = clock.today()
        val minutes = elapsedMin.coerceAtLeast(1).toInt()
        studyLogDao.insert(
            StudyLog(
                date = today.toString(), courseId = deck.courseId, taskId = null,
                minutes = minutes, source = com.hamdars.app.core.model.StudySource.VOCAB.name,
            ),
        )
        val habitChip = deck.habitId?.let { hid ->
            val habit = habitDao.all().firstOrNull { it.id == hid }
            habit?.let {
                HabitChip(hid, it.name, habitDao.check(hid, today.toString()) != null)
            }
        }
        val cardsChips = chellehDao.activeHabits()
            .filter { it.metric == ChellehMetric.QUANTITY.name && it.unit == "cards" }
            .map { CardsChip(it, reviewedCount) }
        return SessionEnd(minutes, habitChip, cardsChips)
    }

    /** One-tap habit check-in for today; idempotent. Returns a Persian error or null. */
    suspend fun logHabitToday(habitId: Long): String? {
        val today = clock.today().toString()
        if (habitDao.all().none { it.id == habitId }) return "عادت پیدا نشد"
        if (habitDao.check(habitId, today) == null) {
            habitDao.insertCheck(HabitCheck(habitId = habitId, date = today))
        }
        return null
    }

    // ------------------------------------------------------ review FixedBlock --

    /**
     * One-tap 15-min daily review block (manual, editable afterwards). Idempotent
     * by name. The block is placed at the user's own reminder time so the
     * nightly nudge lands on the block they planned, not half an hour away from
     * it; [REVIEW_BLOCK_START] stays the default when nothing is configured.
     * Fixed blocks are `busy` input to AutoPlanner, so planning flows around it.
     */
    suspend fun ensureReviewBlock(): Long {
        fixedBlockDao.all().firstOrNull { it.name == REVIEW_BLOCK_NAME }?.let { return it.id }
        val start = settingsRepo.get().vocabReminderTime
        return fixedBlockDao.insert(
            FixedBlock(
                name = REVIEW_BLOCK_NAME, dayMask = REVIEW_BLOCK_MASK,
                startMinute = start, endMinute = start + REVIEW_BLOCK_MINUTES,
                kind = FixedKind.OTHER.name,
            ),
        )
    }

    /** True when the daily review block is already on the plan. */
    suspend fun hasReviewBlock(): Boolean =
        fixedBlockDao.all().any { it.name == REVIEW_BLOCK_NAME }

    // ------------------------------------------------------- deck CSV (V4.3) --

    /**
     * One deck as a CSV word list (front/back/example, UTF-8 with BOM).
     *
     * Deliberately NOT a state dump: SRS fields are left out, so importing the
     * file anywhere — or back into another deck — yields fresh cards. Full state
     * is preserved by the JSON backup, which is the only round-trip-exact path.
     */
    suspend fun exportDeckCsv(deckId: Long): ByteArray {
        val rows = dao.cardsInDeck(deckId).map {
            VocabCsv.Row(front = it.front, back = it.back, example = it.example)
        }
        return VocabCsv.encodeBytes(rows)
    }

    data class CsvImport(val inserted: Int, val invalidLines: List<Int>)

    /**
     * Import a CSV word list into a deck. Every valid row is inserted in ONE
     * statement (same single-transaction path as bulk paste); unparseable rows
     * are reported by their line number and never inserted. A file with no valid
     * row changes nothing.
     */
    suspend fun importDeckCsv(deckId: Long, bytes: ByteArray): CsvImport {
        val parsed = VocabCsv.decodeBytes(bytes)
        if (parsed.rows.isEmpty()) return CsvImport(0, parsed.invalidLines.keys.sorted())
        val ids = addCards(
            deckId,
            parsed.rows.map { BulkParser.ParsedLine(it.front, it.back) },
        )
        // addCards takes a front/back pair only, so the example is applied after
        // the single insert rather than being dropped.
        parsed.rows.zip(ids).forEach { (row, id) ->
            if (!row.example.isNullOrBlank()) {
                dao.cardById(id)?.let { dao.updateCard(it.copy(example = row.example)) }
            }
        }
        return CsvImport(ids.size, parsed.invalidLines.keys.sorted())
    }

    // --------------------------------------------------------- deck stats (V4) --

    /** «ماندگاری ۳۰ روزه» — share of the deck actually reviewed in the window. */
    data class DeckStats(
        /** Cards reviewed at least once in the window, and the deck size it is a share of. */
        val activeCards: Int,
        val deckSize: Int,
        /** Consecutive days with at least one answer, counting back from today. */
        val streakDays: Int,
        /** Cards due per day for the next [FORECAST_DAYS] days, from today. */
        val forecast: List<ForecastDay>,
    ) {
        /** 0..100, or null when the deck is empty (an empty deck is not 0% retained). */
        val retentionPercent: Int?
            get() = if (deckSize <= 0) null else (activeCards * 100) / deckSize
    }

    data class ForecastDay(val epochDay: Long, val cards: Int)

    suspend fun deckStats(deckId: Long): DeckStats {
        val today = clock.today()
        val zone = ZoneId.systemDefault()
        val windowStart = today.minusDays(RETENTION_WINDOW_DAYS)
            .atStartOfDay(zone).toInstant().toEpochMilli()
        // Window ends at tomorrow's local midnight, so today's answers are in and
        // tomorrow's are not.
        val windowEnd = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val dayBuckets = dao.dailyAnswerCounts(deckId, windowStart, windowEnd)
            .mapNotNull { row ->
                runCatching { LocalDate.parse(row.day).toEpochDay() }.getOrNull()
            }
            .toSet()
        val todayEpoch = today.toEpochDay()
        val byDay = dao.dueCountsByDay(deckId, todayEpoch, todayEpoch + FORECAST_DAYS - 1)
            .associate { it.day to it.cards }
        return DeckStats(
            activeCards = dao.distinctCardsAnswered(deckId, windowStart, windowEnd),
            deckSize = dao.cardCount(deckId),
            streakDays = streakFrom(dayBuckets, todayEpoch),
            forecast = (0 until FORECAST_DAYS).map { offset ->
                ForecastDay(todayEpoch + offset, byDay[todayEpoch + offset] ?: 0)
            },
        )
    }


    /** LocalDate for callers that need calendar math (Jalali display, forecasts). */
    fun today(): LocalDate = clock.today()
}
