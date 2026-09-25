package com.hamdars.app.vocab

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/*
 * Vocabulary / SRS module (schema v6, SPEC A).
 * Column layout MUST match the shipped v6 phone DB exactly (ground truth dumped
 * from recovery/databases/hamdars.db 2026-09-25): plain columns, NO CHECK/DEFAULT
 * clauses in SQL (the old crash-loop lesson), no FK on deck links.
 * Time: createdAt/lastReviewedAt/reviewedAt are epoch ms from AppClock;
 * dueEpochDay is a LocalDate epoch day (day granularity, Jalali-safe).
 */

/** A named card set. courseId/habitId are plain links (no FK — matches v6). */
@Entity(tableName = "vocab_decks")
data class VocabDeck(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val courseId: Long? = null,              // weekly-report link (nullable)
    val habitId: Long? = null,               // one-tap check-in link (nullable)
    val dailyNewLimit: Int = 10,
    val dailyReviewLimit: Int = 200,
    val createdAt: Long,                     // epoch ms, from AppClock
)

/** One flashcard. New cards have dueEpochDay == null until first graded. */
@Entity(
    tableName = "vocab_cards",
    foreignKeys = [
        ForeignKey(
            entity = VocabDeck::class,
            parentColumns = ["id"],
            childColumns = ["deckId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("deckId"),
        Index("dueEpochDay"),
        Index("suspended"),
    ],
)
data class VocabCard(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val deckId: Long,
    val front: String,
    val back: String,
    val example: String? = null,
    val ease: Double = 2.5,
    val intervalDays: Int = 0,
    val reps: Int = 0,
    val lapses: Int = 0,
    val dueEpochDay: Long? = null,           // epoch day; null = unseen/new
    val lastReviewedAt: Long? = null,        // epoch ms
    val suspended: Boolean = false,
    val createdAt: Long,                     // epoch ms, from AppClock
)

/** One grading event (append-only; drives stats + "introduced today" counts). */
@Entity(
    tableName = "vocab_review_logs",
    foreignKeys = [
        ForeignKey(
            entity = VocabCard::class,
            parentColumns = ["id"],
            childColumns = ["cardId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("cardId"),
        Index("reviewedAt"),
    ],
)
data class VocabReviewLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cardId: Long,
    val rating: Int,                         // Rating.q (2..5)
    val reviewedAt: Long,                    // epoch ms
    val prevIntervalDays: Int,
    val newIntervalDays: Int,
)

@Dao
interface VocabDao {
    // ---- decks ----
    @Insert
    suspend fun insertDeck(deck: VocabDeck): Long

    @Update
    suspend fun updateDeck(deck: VocabDeck)

    @Query("DELETE FROM vocab_decks WHERE id = :id")
    suspend fun deleteDeck(id: Long)

    @Query("SELECT * FROM vocab_decks WHERE id = :id")
    suspend fun deckById(id: Long): VocabDeck?

    @Query("SELECT * FROM vocab_decks ORDER BY name")
    fun observeDecks(): Flow<List<VocabDeck>>

    @Query("SELECT * FROM vocab_decks ORDER BY id")
    suspend fun allDecks(): List<VocabDeck>

    // ---- cards ----
    @Insert
    suspend fun insertCard(card: VocabCard): Long

    @Insert
    suspend fun insertAllCards(cards: List<VocabCard>): List<Long>

    @Update
    suspend fun updateCard(card: VocabCard)

    @Query("DELETE FROM vocab_cards WHERE id = :id")
    suspend fun deleteCard(id: Long)

    @Query("SELECT * FROM vocab_cards WHERE id = :id")
    suspend fun cardById(id: Long): VocabCard?

    @Query("SELECT * FROM vocab_cards WHERE deckId = :deckId ORDER BY id")
    fun observeCards(deckId: Long): Flow<List<VocabCard>>

    @Query(
        "SELECT * FROM vocab_cards WHERE deckId = :deckId AND suspended = 0 " +
            "AND dueEpochDay IS NOT NULL AND dueEpochDay <= :today " +
            "ORDER BY dueEpochDay ASC, id ASC"
    )
    suspend fun dueCards(deckId: Long, today: Long): List<VocabCard>

    @Query(
        "SELECT * FROM vocab_cards WHERE deckId = :deckId AND suspended = 0 " +
            "AND dueEpochDay IS NULL ORDER BY createdAt ASC, id ASC LIMIT :limit"
    )
    suspend fun newCards(deckId: Long, limit: Int): List<VocabCard>

    @Query(
        "SELECT * FROM vocab_cards WHERE deckId = :deckId " +
            "AND (front LIKE '%' || :q || '%' OR back LIKE '%' || :q || '%') ORDER BY id"
    )
    fun searchCards(deckId: Long, q: String): Flow<List<VocabCard>>

    @Query("SELECT COUNT(*) FROM vocab_cards WHERE suspended = 0 AND dueEpochDay IS NOT NULL AND dueEpochDay <= :today")
    suspend fun dueCount(today: Long): Int

    @Query(
        "SELECT COUNT(*) FROM vocab_review_logs l JOIN vocab_cards c ON l.cardId = c.id " +
            "WHERE c.deckId = :deckId AND l.reviewedAt >= :fromMs AND l.reviewedAt < :toMs"
    )
    suspend fun reviewedCount(deckId: Long, fromMs: Long, toMs: Long): Int

    @Query(
        "SELECT COUNT(*) FROM vocab_review_logs l JOIN vocab_cards c ON l.cardId = c.id " +
            "WHERE c.deckId = :deckId AND l.reviewedAt >= :fromMs AND l.reviewedAt < :toMs " +
            "AND l.prevIntervalDays = 0 AND l.newIntervalDays > 0"
    )
    suspend fun newIntroducedCount(deckId: Long, fromMs: Long, toMs: Long): Int

    // ---- logs ----
    @Insert
    suspend fun insertLog(log: VocabReviewLog): Long

    @Query("SELECT * FROM vocab_review_logs ORDER BY id")
    suspend fun allLogs(): List<VocabReviewLog>

    @Query("SELECT * FROM vocab_cards ORDER BY id")
    suspend fun allCards(): List<VocabCard>

    /** Grading is atomic: card update + log insert land together or not at all. */
    @Transaction
    suspend fun recordReview(card: VocabCard, log: VocabReviewLog) {
        updateCard(card)
        insertLog(log)
    }

    @Transaction
    suspend fun insertBulk(cards: List<VocabCard>): List<Long> = insertAllCards(cards)

    // ---- backup helpers ----
    @Query("DELETE FROM vocab_review_logs")
    suspend fun clearLogs()

    @Query("DELETE FROM vocab_cards")
    suspend fun clearCards()

    @Query("DELETE FROM vocab_decks")
    suspend fun clearDecks()
}
