package com.hamdars.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update

@Dao
interface VocabDao {
    // ---- Decks ----
    @Query("SELECT * FROM vocab_decks ORDER BY id")
    fun observeDecks(): kotlinx.coroutines.flow.Flow<List<VocabDeck>>

    @Query("SELECT * FROM vocab_decks ORDER BY id")
    suspend fun allDecks(): List<VocabDeck>

    @Query("SELECT * FROM vocab_decks WHERE id = :id")
    suspend fun deckById(id: Long): VocabDeck?

    @Insert
    suspend fun insertDeck(deck: VocabDeck): Long

    @Update
    suspend fun updateDeck(deck: VocabDeck)

    @Query("DELETE FROM vocab_decks WHERE id = :id")
    suspend fun deleteDeck(id: Long)

    // ---- Cards ----
    @Query("SELECT * FROM vocab_cards WHERE deckId = :deckId ORDER BY id")
    fun observeCards(deckId: Long): kotlinx.coroutines.flow.Flow<List<VocabCard>>

    @Query("SELECT * FROM vocab_cards WHERE deckId = :deckId ORDER BY id")
    suspend fun cardsInDeck(deckId: Long): List<VocabCard>

    @Query("SELECT * FROM vocab_cards WHERE id = :id")
    suspend fun cardById(id: Long): VocabCard?

    @Query(
        "SELECT * FROM vocab_cards WHERE deckId = :deckId AND suspended = 0 " +
            "AND dueEpochDay IS NOT NULL AND dueEpochDay <= :today ORDER BY dueEpochDay ASC, id ASC"
    )
    suspend fun dueCards(deckId: Long, today: Long): List<VocabCard>

    @Query(
        "SELECT * FROM vocab_cards WHERE deckId = :deckId AND suspended = 0 " +
            "AND dueEpochDay IS NULL ORDER BY createdAt ASC, id ASC"
    )
    suspend fun newCards(deckId: Long): List<VocabCard>

    // ---- V4.5: projection queries for the session queue ----
    // Same rows, same order, but only the four columns the queue needs. The
    // full cards are fetched afterwards for the capped queue only.

    @Query(
        "SELECT id, dueEpochDay, createdAt, suspended FROM vocab_cards " +
            "WHERE deckId = :deckId AND suspended = 0 " +
            "AND dueEpochDay IS NOT NULL AND dueEpochDay <= :today " +
            "ORDER BY dueEpochDay ASC, id ASC LIMIT :limit"
    )
    suspend fun dueCardQueue(deckId: Long, today: Long, limit: Int): List<com.hamdars.app.data.db.VocabQueueRow>

    @Query(
        "SELECT id, dueEpochDay, createdAt, suspended FROM vocab_cards " +
            "WHERE deckId = :deckId AND suspended = 0 AND dueEpochDay IS NULL " +
            "ORDER BY createdAt ASC, id ASC LIMIT :limit"
    )
    suspend fun newCardQueue(deckId: Long, limit: Int): List<com.hamdars.app.data.db.VocabQueueRow>

    /** The full cards for an already-capped queue (<= dailyReviewLimit rows). */
    @Query("SELECT * FROM vocab_cards WHERE id IN (:ids)")
    suspend fun cardsByIds(ids: List<Long>): List<com.hamdars.app.data.db.VocabCard>

    /** V4.5: a COUNT, not a fetch — `logsSince(...).size` loaded every row. */
    @Query(
        "SELECT COUNT(*) FROM vocab_review_logs WHERE reviewedAt >= :since AND cardId IN " +
            "(SELECT id FROM vocab_cards WHERE deckId = :deckId)"
    )
    suspend fun logCountSince(deckId: Long, since: Long): Int

    // ---- Deck-page counters (G1) ----

    /** «در انتظار امروز» — due today or earlier, suspended excluded. */
    @Query(
        "SELECT COUNT(*) FROM vocab_cards WHERE deckId = :deckId AND suspended = 0 " +
            "AND dueEpochDay IS NOT NULL AND dueEpochDay <= :today"
    )
    suspend fun dueCount(deckId: Long, today: Long): Int

    /** «جدید باقی‌مانده» — never introduced, suspended excluded. */
    @Query(
        "SELECT COUNT(*) FROM vocab_cards WHERE deckId = :deckId AND suspended = 0 " +
            "AND dueEpochDay IS NULL"
    )
    suspend fun newCount(deckId: Long): Int

    /** Every card in the deck regardless of suspension (list footer copy). */
    @Query("SELECT COUNT(*) FROM vocab_cards WHERE deckId = :deckId")
    suspend fun cardCount(deckId: Long): Int

    @Insert
    suspend fun insertCard(card: VocabCard): Long

    @Insert
    suspend fun insertCards(cards: List<VocabCard>): List<Long>

    @Update
    suspend fun updateCard(card: VocabCard)

    /** Grading is atomic: card state + review log land together. */
    @Transaction
    suspend fun grade(card: VocabCard, log: VocabReviewLog) {
        updateCard(card)
        insertLog(log)
    }

    @Query("DELETE FROM vocab_cards WHERE id = :id")
    suspend fun deleteCard(id: Long)

    // ---- Review logs ----
    @Insert
    suspend fun insertLog(log: VocabReviewLog): Long

    /** All log rows for one deck since [dayStartMillis] (answers, incl. Again re-answers). */
    @Query(
        "SELECT l.* FROM vocab_review_logs l INNER JOIN vocab_cards c ON c.id = l.cardId " +
            "WHERE c.deckId = :deckId AND l.reviewedAt >= :dayStartMillis ORDER BY l.id"
    )
    suspend fun logsSince(deckId: Long, dayStartMillis: Long): List<VocabReviewLog>

    /**
     * New cards introduced today: distinct cards logged since [dayStartMillis]
     * whose first-ever log is today and whose previous interval was 0.
     * Lapsed review cards always have older logs, so they never count here.
     */
    @Query(
        "SELECT COUNT(DISTINCT l.cardId) FROM vocab_review_logs l " +
            "INNER JOIN vocab_cards c ON c.id = l.cardId " +
            "WHERE c.deckId = :deckId AND l.reviewedAt >= :dayStartMillis " +
            "AND l.prevIntervalDays = 0 AND NOT EXISTS (" +
            "SELECT 1 FROM vocab_review_logs l2 WHERE l2.cardId = l.cardId AND l2.reviewedAt < :dayStartMillis)"
    )
    suspend fun newAnsweredToday(deckId: Long, dayStartMillis: Long): Int

    @Query("SELECT * FROM vocab_review_logs ORDER BY id")
    suspend fun allLogs(): List<VocabReviewLog>

    /**
     * Any-deck nightly-reminder gate: how many cards are due today or earlier
     * across EVERY deck (suspended excluded). 0 means nothing to review.
     */
    @Query(
        "SELECT COUNT(*) FROM vocab_cards WHERE suspended = 0 " +
            "AND dueEpochDay IS NOT NULL AND dueEpochDay <= :today"
    )
    suspend fun anyDueCount(today: Long): Int

    /**
     * Any-deck answers since [dayStartMillis] across every deck. The nightly
     * reminder stays silent when this is > 0 (already reviewed today) — every
     * answer is a row, Again re-answers included.
     */
    @Query("SELECT COUNT(*) FROM vocab_review_logs WHERE reviewedAt >= :dayStartMillis")
    suspend fun logsCountSince(dayStartMillis: Long): Int

    // ---- Deck stats (V4) ----

    /**
     * Per-day answer counts for one deck over [fromMillis]..[toMillis), for the
     * streak walk. Bucketed in SQL so a 30-day window is one query no matter how
     * many logs the deck holds.
     *
     * [DayAnswers.day] is a LOCAL calendar date ("yyyy-MM-dd"), not a UTC day:
     * bucketing on `reviewedAt / 86400000` would floor to a UTC day and shift
     * every evening answer to the previous day in any timezone east of UTC
     * (Iran is +3:30), silently breaking the streak.
     */
    @Query(
        "SELECT date(l.reviewedAt / 1000, 'unixepoch', 'localtime') AS day, COUNT(*) AS answers " +
            "FROM vocab_review_logs l INNER JOIN vocab_cards c ON c.id = l.cardId " +
            "WHERE c.deckId = :deckId AND l.reviewedAt >= :fromMillis AND l.reviewedAt < :toMillis " +
            "GROUP BY day ORDER BY day ASC"
    )
    suspend fun dailyAnswerCounts(deckId: Long, fromMillis: Long, toMillis: Long): List<DayAnswers>

    /** Distinct cards answered at least once in the window (30-day retention). */
    @Query(
        "SELECT COUNT(DISTINCT l.cardId) FROM vocab_review_logs l " +
            "INNER JOIN vocab_cards c ON c.id = l.cardId " +
            "WHERE c.deckId = :deckId AND l.reviewedAt >= :fromMillis AND l.reviewedAt < :toMillis"
    )
    suspend fun distinctCardsAnswered(deckId: Long, fromMillis: Long, toMillis: Long): Int

    /**
     * Cards due on each day of the next week, for the forecast.
     * [DueOnDay.day] is an epoch day.
     *
     * Overdue cards (due before today) are CLAMPED into [fromEpochDay] rather
     * than dropped: they are due now, so they belong in today's column. Filtering
     * on `dueEpochDay >= :fromEpochDay` instead would make them vanish from the
     * forecast until they were answered.
     */
    @Query(
        "SELECT MAX(dueEpochDay, :fromEpochDay) AS day, COUNT(*) AS cards FROM vocab_cards " +
            "WHERE deckId = :deckId AND suspended = 0 AND dueEpochDay IS NOT NULL " +
            "AND dueEpochDay <= :toEpochDay " +
            "GROUP BY day ORDER BY day ASC"
    )
    suspend fun dueCountsByDay(deckId: Long, fromEpochDay: Long, toEpochDay: Long): List<DueOnDay>

    /** One row per day with answers. [day] is a LOCAL calendar date, yyyy-MM-dd. */
    data class DayAnswers(val day: String, val answers: Int)

    /** One row per due day. [day] is an epoch day. */
    data class DueOnDay(val day: Long, val cards: Int)

    // ---- Backup helpers ----
    @Query("SELECT * FROM vocab_decks ORDER BY id")
    suspend fun allDecksForBackup(): List<VocabDeck>

    @Query("SELECT * FROM vocab_cards ORDER BY id")
    suspend fun allCards(): List<VocabCard>

    @Query("DELETE FROM vocab_review_logs")
    suspend fun clearLogs()

    @Query("DELETE FROM vocab_cards")
    suspend fun clearCards()

    @Query("DELETE FROM vocab_decks")
    suspend fun clearDecks()
}
