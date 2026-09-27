package com.hamdars.app.ai.agent

import com.google.gson.JsonObject

/**
 * Things the agent cannot do itself and the UI must perform.
 *
 * Modelled as a sealed class rather than an [AiTool] because both of these need
 * a `Context`, a `CoroutineScope` or a navigation callback — none of which a
 * headless executor can be handed, and faking one would mean an agent that
 * starts a pomodoro nobody can see or stops.
 */
sealed class AiNavigationEffect {
    /** Open the flashcard review for a deck. `VocabService` has no startSession. */
    data class OpenVocabReview(val deckId: Long?) : AiNavigationEffect()

    /** Open the pomodoro, optionally pre-linked to a task. */
    data class OpenPomodoro(val taskId: Long?) : AiNavigationEffect()

    /** Open a task's detail/edit form, optionally prefilled. */
    data class OpenTaskForm(val taskId: Long?, val prefill: JsonObject?) : AiNavigationEffect()
}
