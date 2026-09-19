package com.hamdars.app.ai.safety

import com.hamdars.app.ai.settings.AiSettingsRepository
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Input/payload guardrails (AI execution doc §8/§11-5). Runs BEFORE every AI
 * call: caps input length, strips control chars, and keeps the outgoing
 * payload to allowlisted fields only (sentence + course names + today).
 */
@Singleton
class AiSafetyPolicy @Inject constructor(
    private val settings: AiSettingsRepository,
) {
    companion object {
        const val MAX_INPUT_CHARS = 500
        private val CONTROL = Regex("[\\p{Cntrl}&&[^\n\r\t]]")
    }

    /** Returns sanitized input, or null when blocked (empty after trim). Long
     *  input is truncated to [maxChars] (default = quick-add limit). */
    fun sanitizeInput(raw: String, maxChars: Int = MAX_INPUT_CHARS): String? {
        val s = CONTROL.replace(raw, " ").trim()
        if (s.isEmpty()) return null
        return if (s.length > maxChars) s.take(maxChars) else s
    }

    /** Course names are only sent when the user's privacy toggle allows it. */
    fun allowlistedCourseNames(courseNames: List<String>, sendCourseNames: Boolean): List<String> =
        if (sendCourseNames) courseNames.take(30) else emptyList()
}
