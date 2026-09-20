package com.hamdars.app.core.srs

/**
 * Pure session-queue builder (vocab module). Operates on immutable snapshots
 * so the ordering/cap rules are unit-testable without Room — the service maps
 * entities to [QueueCard] and persists grading results.
 *
 * Queue = due cards (dueEpochDay <= today, oldest due first) + new cards
 * (dueEpochDay NULL, createdAt ascending) up to the remaining dailyNewLimit;
 * the whole list is truncated to the remaining dailyReviewLimit.
 * Suspended cards never enter (callers filter them out beforehand).
 */
object SrsQueue {

    /** Minimal card snapshot for queue decisions. */
    data class QueueCard(
        val id: Long,
        val dueEpochDay: Long?,
        val createdAt: Long,
        val suspended: Boolean = false,
    )

    data class QueueSpec(
        val dailyNewLimit: Int,
        val dailyReviewLimit: Int,
        val newAnsweredToday: Int,
        val reviewAnsweredToday: Int,
    )

    /**
     * Build the session queue for one deck. [cards] must already exclude
     * suspended cards. Again-graded cards (interval 0, still due today) sort
     * with the other due cards; the UI appends a re-graded Again card to the
     * session end, and any rebuild reproduces this same deterministic order.
     */
    fun build(
        cards: List<QueueCard>,
        spec: QueueSpec,
        todayEpochDay: Long,
    ): List<QueueCard> {
        val remainingNew = (spec.dailyNewLimit - spec.newAnsweredToday).coerceAtLeast(0)
        val remainingReview = (spec.dailyReviewLimit - spec.reviewAnsweredToday).coerceAtLeast(0)
        if (remainingReview <= 0) return emptyList()

        val active = cards.filter { !it.suspended }
        val due = active
            .filter { it.dueEpochDay != null && it.dueEpochDay <= todayEpochDay }
            .sortedWith(compareBy({ it.dueEpochDay }, { it.id }))
        val fresh = active
            .filter { it.dueEpochDay == null }
            .sortedWith(compareBy({ it.createdAt }, { it.id }))
            .take(remainingNew)
        return (due + fresh).take(remainingReview)
    }
}
