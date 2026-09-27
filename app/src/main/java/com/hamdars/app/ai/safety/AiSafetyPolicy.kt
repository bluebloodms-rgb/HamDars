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
        const val MAX_COURSE_NAMES = 30
        private val CONTROL = Regex("[\\p{Cntrl}&&[^\n\r\t]]")

        /**
         * Course names are only sent when the user's privacy toggle allows it.
         * Pure, so the rule is testable without storage.
         */
        fun allowlistedCourseNames(courseNames: List<String>, sendCourseNames: Boolean): List<String> =
            if (sendCourseNames) courseNames.take(MAX_COURSE_NAMES) else emptyList()
    }

    /** Returns sanitized input, or null when blocked (empty after trim). Long
     *  input is truncated to [maxChars] (default = quick-add limit). */
    fun sanitizeInput(raw: String, maxChars: Int = MAX_INPUT_CHARS): String? {
        val s = CONTROL.replace(raw, " ").trim()
        if (s.isEmpty()) return null
        return if (s.length > maxChars) s.take(maxChars) else s
    }

    /**
     * The same toggle, read from storage instead of from a parameter.
     *
     * This is the entry point every outgoing payload must go through. The
     * parameterized [allowlistedCourseNames] is the pure core, so a caller
     * cannot accidentally pass `true` and defeat the user's choice — the
     * consent dialog (REBUILD §5.3) promises course names are sent "if
     * allowed", and until this method existed the toggle had NO callers and
     * names went out unconditionally.
     */
    suspend fun outgoingCourseNames(courseNames: List<String>): List<String> =
        allowlistedCourseNames(courseNames, courseNamesAllowed())

    /**
     * Whether course-identifying data may leave the device at all. Callers
     * that build a whole payload (rather than passing a name list) gate on
     * this instead of [outgoingCourseNames].
     */
    suspend fun courseNamesAllowed(): Boolean =
        settings.remoteConfig().sendCourseNames != 0
}
