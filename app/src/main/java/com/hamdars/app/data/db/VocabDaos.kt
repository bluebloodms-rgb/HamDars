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
