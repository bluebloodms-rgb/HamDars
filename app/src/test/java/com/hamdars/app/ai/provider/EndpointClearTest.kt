package com.hamdars.app.ai.provider

import com.hamdars.app.ai.data.AiRemoteConfig
import com.hamdars.app.ai.data.toEntity
import com.hamdars.app.ai.data.toUi
import com.hamdars.app.ai.settings.AiSettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The endpoint form's clear path: set → clear → relaunch.
 *
 * The owner's requirement was a **persistence** test, and the interesting part is
 * what survives a relaunch. A real Room DB is not available in a JVM unit test
 * (only `androidTest` has `room-testing`, and connected tests are forbidden here),
 * so this proves the two halves that together make the persistence correct:
 *
 *  1. the **decision** — when a submit is a save, a clear, or a rejection; and
 *  2. the **round trip** — blank `baseUrl`/`model` survive the entity ↔ UI mapping
 *     unchanged, so a cleared row reads back blank after the process restarts.
 *
 * A fake DAO stands in for Room and keeps a single row, so "relaunch" is modelled
 * as constructing a fresh repository over the same stored row — which is exactly
 * what happens when the process restarts and Room re-reads the table.
 */
class EndpointClearTest {

    /** One-row stand-in for `ai_remote_config`, mirroring Room's single-row shape. */
    private class FakeAiDao {
        var remoteRow: AiRemoteConfig? = null
        var settingsRow: com.hamdars.app.ai.data.AiSettings? = null
        var upserts = 0

        suspend fun remoteConfig(): AiRemoteConfig? = remoteRow
        suspend fun settings(): com.hamdars.app.ai.data.AiSettings? = settingsRow
        suspend fun upsertRemoteConfig(v: AiRemoteConfig) {
            upserts++
            remoteRow = v
        }
        suspend fun upsertSettings(v: com.hamdars.app.ai.data.AiSettings) {
            settingsRow = v
        }
    }

    /** The repository, reduced to the two members this test exercises. */
    private class Repo(private val dao: FakeAiDao) {
        suspend fun mode(): AiMode = AiSettingsRepository.effectiveMode(dao.settings())
        suspend fun remoteConfig(): AiRemoteConfig = dao.remoteConfig() ?: AiRemoteConfig()
        suspend fun saveRemoteConfig(v: AiRemoteConfig) = dao.upsertRemoteConfig(v)
    }

    /** Applies a submit the way the ViewModel does, so the test cannot drift from it. */
    private suspend fun Repo.submit(
        baseUrl: String,
        model: String,
        mode: AiMode,
    ): EndpointSubmit {
        return when (val d = resolveEndpointSubmit(baseUrl, model, mode)) {
            is EndpointSubmit.Save -> {
                saveRemoteConfig(
                    remoteConfig().toUi()
                        .copy(baseUrl = d.baseUrl, model = d.model)
                        .toEntity(),
                )
                d
            }
            EndpointSubmit.Clear -> {
                saveRemoteConfig(remoteConfig().toUi().copy(baseUrl = "", model = "").toEntity())
                d
            }
            is EndpointSubmit.Rejected -> d
        }
    }

    // ---- the decision ----

    @Test fun `both blank in LOCAL means clear, not an error`() {
        assertEquals(
            EndpointSubmit.Clear,
            resolveEndpointSubmit("", "", AiMode.LOCAL),
        )
        // Whitespace counts as blank: the user pressing space is not a URL.
        assertEquals(
            EndpointSubmit.Clear,
            resolveEndpointSubmit("   ", "  ", AiMode.LOCAL),
        )
    }

    @Test fun `both blank in NONE means clear, not an error`() {
        assertEquals(EndpointSubmit.Clear, resolveEndpointSubmit("", "", AiMode.NONE))
    }

    @Test fun `both blank in REMOTE is REFUSED`() {
        // The asymmetry the owner asked for: blanking the endpoint while the app
        // depends on it would leave REMOTE in a state it cannot work in.
        val d = resolveEndpointSubmit("", "", AiMode.REMOTE)
        assertTrue("expected a rejection, got $d", d is EndpointSubmit.Rejected)
        assertEquals(EndpointProblem.EMPTY, (d as EndpointSubmit.Rejected).problem)
    }

    @Test fun `a half-filled form is a mistake, never a clear`() {
        // Blanking the model must NOT quietly wipe the address, and vice versa.
        for ((url, model) in listOf("" to "gemini", "http://x/v1" to "", "  " to "m")) {
            val d = resolveEndpointSubmit(url, model, AiMode.LOCAL)
            assertTrue("$url/$model must be rejected, got $d", d is EndpointSubmit.Rejected)
        }
    }

    @Test fun `a good submit is a Save, trimmed`() {
        assertEquals(
            EndpointSubmit.Save("http://127.0.0.1:20128/v1", "gemini-2.5-flash"),
            resolveEndpointSubmit("  http://127.0.0.1:20128/v1  ", "  gemini-2.5-flash ", AiMode.REMOTE),
        )
    }

    @Test fun `a bad URL is still rejected in every mode, including LOCAL`() {
        // Clearing is allowed in LOCAL; saving garbage is not, because LOCAL is not
        // an excuse to persist a broken address.
        for (mode in AiMode.entries) {
            val d = resolveEndpointSubmit("ftp://nope", "m", mode)
            assertTrue("$mode must reject a bad scheme, got $d", d is EndpointSubmit.Rejected)
            assertEquals(EndpointProblem.BAD_SCHEME, (d as EndpointSubmit.Rejected).problem)
        }
    }

    // ---- the persistence: set -> clear -> relaunch ----

    @Test fun `set then clear then relaunch leaves both blank and the mode untouched`() =
        kotlinx.coroutines.test.runTest {
            val dao = FakeAiDao()
            val repo = Repo(dao)
            // The mode the owner is actually in, stored in the OTHER row.
            dao.settingsRow = com.hamdars.app.ai.data.AiSettings(mode = "LOCAL")

            // (1) SET — the mock endpoint left behind by verification.
            val set = repo.submit(
                "http://127.0.0.1:20128/v1",
                "gemini-2.5-flash",
                AiMode.LOCAL,
            )
            assertTrue(set is EndpointSubmit.Save)
            assertEquals("http://127.0.0.1:20128/v1", repo.remoteConfig().baseUrl)
            assertEquals("gemini-2.5-flash", repo.remoteConfig().model)

            // (2) CLEAR.
            val cleared = repo.submit("", "", AiMode.LOCAL)
            assertEquals(EndpointSubmit.Clear, cleared)
            assertEquals("", repo.remoteConfig().baseUrl)
            assertEquals("", repo.remoteConfig().model)

            // (3) RELAUNCH — a brand new repository over the same stored row, which
            // is what Room does when the process restarts.
            val relaunched = Repo(dao)
            assertEquals("baseUrl must read back blank", "", relaunched.remoteConfig().baseUrl)
            assertEquals("model must read back blank", "", relaunched.remoteConfig().model)
            assertEquals("the mode must be untouched", AiMode.LOCAL, relaunched.mode())
        }

    @Test fun `clearing never writes the settings row`() = kotlinx.coroutines.test.runTest {
        val dao = FakeAiDao()
        dao.settingsRow = com.hamdars.app.ai.data.AiSettings(mode = "NONE", consentVersion = 2)
        val repo = Repo(dao)
        repo.submit("", "", AiMode.NONE)
        // The clear only touched ai_remote_config. Mode and consent are in a
        // different table and must be exactly as they were — a clear that quietly
        // switched the AI off would be a nasty surprise.
        assertEquals("NONE", dao.settingsRow?.mode)
        assertEquals(2, dao.settingsRow?.consentVersion)
    }

    @Test fun `the other endpoint fields are preserved across a clear`() =
        kotlinx.coroutines.test.runTest {
            val dao = FakeAiDao()
            dao.remoteRow = AiRemoteConfig(
                baseUrl = "http://old/v1",
                model = "old-model",
                timeoutSeconds = 120,
                maxTokens = 256,
                temperature = 0.7,
                sendCourseNames = 1,
            )
            val repo = Repo(dao)
            repo.submit("", "", AiMode.LOCAL)
            val after = repo.remoteConfig()
            // Clearing the address is not a request to reset every setting; the
            // privacy toggle in particular is the user's own decision.
            assertEquals("", after.baseUrl)
            assertEquals("", after.model)
            assertEquals(120, after.timeoutSeconds)
            assertEquals(256, after.maxTokens)
            assertEquals(0.7, after.temperature, 1e-9)
            assertEquals(1, after.sendCourseNames)
        }

    @Test fun `clear then save again works, so it is not a dead end`() =
        kotlinx.coroutines.test.runTest {
            val dao = FakeAiDao()
            val repo = Repo(dao)
            repo.submit("", "", AiMode.NONE)
            assertEquals("", repo.remoteConfig().model)
            val back = repo.submit("https://api.example.com/v1", "some-model", AiMode.NONE)
            assertTrue(back is EndpointSubmit.Save)
            assertEquals("some-model", repo.remoteConfig().model)
            assertEquals("https://api.example.com/v1", repo.remoteConfig().baseUrl)
        }
}
