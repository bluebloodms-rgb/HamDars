package com.hamdars.app.ai.settings

import com.hamdars.app.ai.data.AiSettings
import com.hamdars.app.ai.data.toUi
import com.hamdars.app.ai.provider.AiMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Consent gate: REMOTE without current consent must resolve to NONE everywhere. */
class AiConsentGateTest {

    private val v = AiSettingsRepository.CONSENT_VERSION

    @Test
    fun `remote with current consent is kept`() {
        val s = AiSettings(mode = "REMOTE", consentVersion = v, consentAt = 123L)
        assertEquals(AiMode_REMOTE, AiSettingsRepository.effectiveMode(s))
        assertTrue(s.toUi().consentOk)
    }

    @Test
    fun `remote without consent falls back to NONE`() {
        val s = AiSettings(mode = "REMOTE", consentVersion = 0, consentAt = null)
        assertEquals(AiMode_NONE, AiSettingsRepository.effectiveMode(s))
        assertFalse(s.toUi().consentOk)
    }

    @Test
    fun `remote with stale consent version falls back to NONE`() {
        val s = AiSettings(mode = "REMOTE", consentVersion = v - 1, consentAt = 123L)
        assertEquals(AiMode_NONE, AiSettingsRepository.effectiveMode(s))
        assertFalse(s.toUi().consentOk)
    }

    @Test
    fun `null settings maps to NONE`() {
        assertEquals(AiMode_NONE, AiSettingsRepository.effectiveMode(null))
    }

    @Test
    fun `unknown mode string maps to NONE`() {
        val s = AiSettings(mode = "SOMETHING", consentVersion = v, consentAt = 1L)
        assertEquals(AiMode_NONE, AiSettingsRepository.effectiveMode(s))
    }

    @Test
    fun `local and none unaffected by consent`() {
        assertEquals(AiMode_LOCAL, AiSettingsRepository.effectiveMode(AiSettings(mode = "LOCAL")))
        assertEquals(AiMode_NONE, AiSettingsRepository.effectiveMode(AiSettings(mode = "NONE")))
    }
}

private val AiMode_NONE = com.hamdars.app.ai.provider.AiMode.NONE
private val AiMode_LOCAL = com.hamdars.app.ai.provider.AiMode.LOCAL
private val AiMode_REMOTE = com.hamdars.app.ai.provider.AiMode.REMOTE
