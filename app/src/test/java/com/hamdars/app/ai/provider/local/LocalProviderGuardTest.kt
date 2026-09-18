package com.hamdars.app.ai.provider.local

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** AI doc §4 — the local usability gate degrades gracefully without a model. */
class LocalProviderGuardTest {

    @Test fun `ready row plus file is usable`() {
        assertTrue(LocalAiProvider.isUsable("READY", true))
    }

    @Test fun `missing row status is never usable`() {
        assertFalse(LocalAiProvider.isUsable(null, true))
        assertFalse(LocalAiProvider.isUsable(null, false))
    }

    @Test fun `non-ready statuses are never usable`() {
        listOf("NOT_INSTALLED", "DOWNLOADING", "IMPORTING", "VERIFYING", "FAILED", "").forEach {
            assertFalse("status=$it", LocalAiProvider.isUsable(it, true))
        }
    }

    @Test fun `missing file is never usable`() {
        assertFalse(LocalAiProvider.isUsable("READY", false))
    }
}
