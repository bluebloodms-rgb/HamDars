package com.hamdars.app.ui.screens.ai

import com.hamdars.app.ai.parse.TaskDraftResult

/**
 * The quick-add multi-clause card: which drafts the sentence produced, which the
 * user has left ticked, and what happens when the list is longer than the cap.
 *
 * Deliberately **pure and separate from the composable**. The behaviour the owner
 * specified — all checked by default, unchecking greys a row, one confirm applies
 * all the checked ones, never more than [MAX_STACKED] — is a set of rules, and rules
 * that live inside a `Column { … }` cannot be unit-tested without a device.
 *
 * The cap is the interesting part. It is NOT the parser's limit: the parser will
 * happily return six intents from «… و … و … و … و …». Showing five of them and
 * silently dropping the sixth would be the exact failure this card exists to fix, so
 * the cap produces [StackedDrafts.overflowNote] instead, and the drafts past the cap
 * are **not** applied.
 */
data class StackedDrafts(
    val drafts: List<TaskDraftResult.Parsed> = emptyList(),
    /** Ids of the drafts the user left ticked, in render order. */
    val checked: Set<Int> = emptySet(),
) {
    val isEmpty: Boolean get() = drafts.isEmpty()

    /** The rows the card shows: the first [MAX_STACKED], in order. */
    val visible: List<TaskDraftResult.Parsed> get() = drafts.take(MAX_STACKED)

    /** How many the parser found beyond the cap; 0 when everything fits. */
    val overflow: Int get() = (drafts.size - MAX_STACKED).coerceAtLeast(0)

    /** True when a row is both shown and ticked. */
    fun isChecked(index: Int): Boolean = index in checked

    /** Ticking or unticking one row. Out-of-range indices are ignored, not thrown. */
    fun toggle(index: Int): StackedDrafts = when {
        index !in visible.indices -> this
        index in checked -> copy(checked = checked - index)
        else -> copy(checked = checked + index)
    }

    /** The drafts a confirm would actually apply, in render order. */
    val selected: List<TaskDraftResult.Parsed>
        get() = visible.filterIndexed { i, _ -> i in checked }

    /** True when at least one visible row is ticked — drives the confirm button. */
    val hasSelection: Boolean get() = selected.isNotEmpty()

    /**
     * All-checked is the *default*, so a fresh card has everything ticked. A user
     * who unticks two rows and then wants them back has no "select all" control
     * (the owner asked for one confirm button, not a toolbar), so the only way back
     * is to re-tick by hand. Kept as a named predicate so that decision is visible
     * rather than implied by the absence of a button.
     */
    val isAllChecked: Boolean get() = visible.indices.all { it in checked }

    companion object {
        /**
         * The cap the owner set: four rows, with a Persian note beyond that. Four
         * is also the widest stack that stays readable in the bottom sheet without
         * the confirm button leaving the screen.
         */
        const val MAX_STACKED = 4

        /** Every visible row ticked — the state a freshly parsed card is in. */
        fun of(drafts: List<TaskDraftResult.Parsed>): StackedDrafts {
            val shown = drafts.take(MAX_STACKED)
            return StackedDrafts(drafts, shown.indices.toSet())
        }

        /**
         * The note shown when the parser found more than [MAX_STACKED] clauses.
         * Null when everything fits, so the caller does not have to compare counts
         * against the cap itself.
         */
        fun overflowNote(drafts: List<TaskDraftResult.Parsed>): String? =
            if (drafts.size > MAX_STACKED) OVERFLOW_NOTE else null

        const val OVERFLOW_NOTE = "بیشتر از ۴ مورد؛ بقیه را جداگانه بگو"
    }
}

/**
 * Why a batch of drafts could not be applied, in the wording the UI shows.
 *
 * A sealed type rather than a string so the ViewModel cannot accidentally show a
 * success message for a failure, and so "the batch rolled back" is distinguishable
 * from "nothing was ticked" — two very different things that a single null would
 * collapse.
 */
sealed class BatchFailure {
    /** The service refused the batch; nothing was written. */
    data class Rejected(val message: String) : BatchFailure()

    /** The user unticked every row. */
    data object NoneChecked : BatchFailure()

    /** An unexpected error; the batch was rolled back. */
    data class Unexpected(val message: String) : BatchFailure()
}
