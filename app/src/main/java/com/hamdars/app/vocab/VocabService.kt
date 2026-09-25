package com.hamdars.app.vocab

import com.hamdars.app.core.time.AppClock
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single card-creation path is [addCard] (same contract as
 * TaskService.createTask). All DB access is suspend (off the UI thread).
 * Day math uses AppClock exclusively; epoch days come from LocalDate so
 * Jalali leap years are respected without any date logic here.
 */
@Singleton
class VocabService @Inject constructor(
    private val dao: VocabDao,
    private val clock: AppClock,
    private val scheduler: SrsScheduler = Sm2Scheduler,
) {
    companion object {
        /** lapses >= 8 -> "needs rewrite" badge + end-of-session suggestion. */
        const val NEEDS_REWRITE_LAPSES = 8
    }

    // ---- decks ----
    suspend fun createDeck(
        name: String,
        courseId: Long? = null,
        habitId: Long? = null,
        dailyNewLimit: Int = 10,
        dailyReviewLimit: Int = 200,
    ): Long {
        require(name.isNotBlank()) { "نام دسته نمی‌تونه خالی باشه" }
        require(dailyNewLimit in 1..100) { "سقف کارت جدید باید بین ۱ تا ۱۰۰ باشه" }
        require(dailyReviewLimit in 1..1000) { "سقف مرور باید بین ۱ تا ۱۰۰۰ باشه" }
        return dao.insertDeck(
            VocabDeck(
                name = name.trim(),
                courseId = courseId,
                habitId = habitId,
                dailyNewLimit = dailyNewLimit,
                dailyReviewLimit = dailyReviewLimit,
                createdAt = nowMs(),
            ),
        )
    }

    suspend fun deleteDeck(id: Long) = dao.deleteDeck(id) // FK cascades cards + logs

    // ---- cards (single creation path) ----
    suspend fun addCard(deckId: Long, front: String, back: String, example: String? = null): Long {
        val deck = dao.deckById(deckId) ?: throw IllegalArgumentException("دسته پیدا نشد")
        require(front.isNotBlank()) { "روی کارت نمی‌تونه خالی باشه" }
        require(back.isNotBlank()) { "پشت کارت نمی‌تونه خالی باشه" }
        return dao.insertCard(
            VocabCard(
                deckId = deck.id,
                front = front.trim(),
                back = back.trim(),
                example = example?.trim()?.takeIf { it.isNotBlank() },
                ease = Sm2Scheduler.INITIAL_EASE,
                createdAt = nowMs(),
            ),
        )
    }

    /** Bulk insert from pasted text; single transaction, invalid lines reported. */
    suspend fun bulkAdd(deckId: Long, text: String): BulkResult {
        dao.deckById(deckId) ?: throw IllegalArgumentException("دسته پیدا نشد")
        val parsed = VocabPasteParser.parse(text)
        val now = nowMs()
        val ids = if (parsed.valid.isNotEmpty()) {
            dao.insertBulk(
                parsed.valid.map {
                    VocabCard(
                        deckId = deckId,
                        front = it.front,
                        back = it.back,
                        ease = Sm2Scheduler.INITIAL_EASE,
                        createdAt = now,
                    )
                },
            )
        } else emptyList()
        return BulkResult(insertedIds = ids, invalidLines = parsed.invalidLines)
    }

    data class BulkResult(val insertedIds: List<Long>, val invalidLines: List<Int>)

    /** Edit text freely; scheduling state is kept. */
    suspend fun updateCardText(cardId: Long, front: String, back: String, example: String? = null) {
        val card = dao.cardById(cardId) ?: throw IllegalArgumentException("کارت پیدا نشد")
        require(front.isNotBlank()) { "روی کارت نمی‌تونه خالی باشه" }
        require(back.isNotBlank()) { "پشت کارت نمی‌تونه خالی باشه" }
        dao.updateCard(
            card.copy(
                front = front.trim(),
                back = back.trim(),
                example = example?.trim()?.takeIf { it.isNotBlank() },
            ),
        )
    }

    suspend fun setSuspended(cardId: Long, suspended: Boolean) {
        val card = dao.cardById(cardId) ?: throw IllegalArgumentException("کارت پیدا نشد")
        // Unsuspend re-queues for today.
        dao.updateCard(if (suspended) card.copy(suspended = true) else card.copy(suspended = false, dueEpochDay = todayEpochDay()))
    }

    suspend fun deleteCard(cardId: Long) = dao.deleteCard(cardId)

    // ---- session queue ----
    /**
     * Due cards (oldest first) + new cards up to the REMAINING daily new limit
     * (limit minus new cards already introduced today, counted from review logs
     * with prev 0 -> new > 0). Empty when today's review cap is reached.
     */
    suspend fun sessionQueue(deckId: Long): List<VocabCard> {
        val deck = dao.deckById(deckId) ?: throw IllegalArgumentException("دسته پیدا نشد")
        val today = todayEpochDay()
        val (dayStart, dayEnd) = todayRangeMs()
        if (dao.reviewedCount(deckId, dayStart, dayEnd) >= deck.dailyReviewLimit) return emptyList()
        val remainingNew = (deck.dailyNewLimit - dao.newIntroducedCount(deckId, dayStart, dayEnd)).coerceAtLeast(0)
        return dao.dueCards(deckId, today) + dao.newCards(deckId, remainingNew)
    }

    // ---- grading (atomic card update + log) ----
    data class GradeResult(val card: VocabCard, val needsRewrite: Boolean)

    suspend fun grade(cardId: Long, rating: Rating): GradeResult {
        val card = dao.cardById(cardId) ?: throw IllegalArgumentException("کارت پیدا نشد")
        val today = todayEpochDay()
        val next = scheduler.grade(card.toSrs(), rating, today)
        // Again (interval 0) re-queues in-session: due stays today.
        val updated = card.copy(
            ease = next.ease,
            intervalDays = next.intervalDays,
            reps = next.reps,
            lapses = next.lapses,
            dueEpochDay = today + next.intervalDays,
            lastReviewedAt = nowMs(),
        )
        dao.recordReview(
            updated,
            VocabReviewLog(
                cardId = card.id,
                rating = rating.q,
                reviewedAt = nowMs(),
                prevIntervalDays = card.intervalDays,
                newIntervalDays = next.intervalDays,
            ),
        )
        return GradeResult(updated, next.lapses >= NEEDS_REWRITE_LAPSES)
    }

    fun needsRewrite(card: VocabCard): Boolean = card.lapses >= NEEDS_REWRITE_LAPSES

    // ---- time (AppClock only) ----
    private fun nowMs(): Long = clock.now().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun todayEpochDay(): Long = clock.today().toEpochDay()

    private fun todayRangeMs(): Pair<Long, Long> {
        val zone = ZoneId.systemDefault()
        val start = clock.today().atStartOfDay(zone).toInstant().toEpochMilli()
        return start to start + 24 * 60 * 60 * 1000L
    }

    private fun VocabCard.toSrs(): SrsState = SrsState(ease, intervalDays, reps, lapses)
}
