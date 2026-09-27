package com.hamdars.app.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** A vocabulary deck: user-entered words reviewed daily (SM-2). */
@Entity(tableName = "vocab_decks")
data class VocabDeck(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Optional course link (no FK — Task pattern; decks survive course deletes). */
    val courseId: Long? = null,
    /** Optional simple-habit link for session-end check-in (no FK). */
    val habitId: Long? = null,
    val dailyNewLimit: Int = 10,
    val dailyReviewLimit: Int = 200,
    /** Epoch millis, AppClock-derived. */
    val createdAt: Long = 0,
)

/** One flashcard. dueEpochDay NULL = new card. */
@Entity(
    tableName = "vocab_cards",
    foreignKeys = [
        ForeignKey(
            entity = VocabDeck::class, parentColumns = ["id"], childColumns = ["deckId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("deckId"), Index("dueEpochDay"), Index("suspended")],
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
    /** Epoch day (toEpochDay); NULL = new, never reviewed. */
    val dueEpochDay: Long? = null,
    /** Epoch millis of the last grading. */
    val lastReviewedAt: Long? = null,
    val suspended: Boolean = false,
    /** Epoch millis, AppClock-derived. */
    val createdAt: Long = 0,
)

/** One grading event. Every answer — including Again re-answers — is a row. */
@Entity(
    tableName = "vocab_review_logs",
    foreignKeys = [
        ForeignKey(
            entity = VocabCard::class, parentColumns = ["id"], childColumns = ["cardId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("cardId"), Index("reviewedAt")],
)
data class VocabReviewLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cardId: Long,
    /** Rating.q (2..5). */
    val rating: Int,
    /** Epoch millis, AppClock-derived. */
    val reviewedAt: Long,
    val prevIntervalDays: Int,
    val newIntervalDays: Int,
)

/**
 * V4.5: the four columns a session queue actually needs. Selecting these
 * instead of whole [VocabCard] rows avoids hydrating 10,000 `front`/`back`/
 * `example` strings just to build a queue capped at ~200 entries.
 */
data class VocabQueueRow(
    val id: Long,
    val dueEpochDay: Long?,
    val createdAt: Long,
    val suspended: Boolean,
)
