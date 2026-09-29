package com.hamdars.app.ai.model

import com.hamdars.app.ai.http.CappedHttp
import com.hamdars.app.ai.proxy.ProxySettings
import com.hamdars.app.ai.proxy.ProxyStore
import com.hamdars.app.ai.proxy.ProxyType
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The 2026-09-29 incident, part four — the models the picker silently hid.
 *
 * The owner's live gateway advertised 83 models. `ModelFetcher` applied
 * `MAX_MODELS = 60` to an **alphabetically sorted** list, so everything from `j`
 * onward vanished: every `-free` model (so the cheapest choices were exactly the
 * unreachable ones), `qwen3.8-flash`, `kimi-k3`, `space-bunny-free` — and
 * `gpt-5.5`, the model the owner actually wanted, which is why they typed it by
 * hand instead of picking it.
 *
 * The fixture is a real capture of that gateway's response, so silently
 * reintroducing the cap fails here rather than in front of the user.
 */
class ModelVisibilityTest {

    private class NoProxy : ProxyStore {
        override fun get(): ProxySettings = ProxySettings(ProxyType.NONE, "", 0, "", "")
        override fun set(v: ProxySettings) = Unit
    }

    private fun advertised(): Set<String> {
        val json = File(FIXTURE).readText()
        return Regex("\"id\"\\s*:\\s*\"([^\"]+)\"")
            .findAll(json).map { it.groupValues[1] }.toSet()
    }

    private fun parsed(): List<ModelInfo> {
        val r = ModelFetcher(CappedHttp(NoProxy()), NoProxy())
            .parse(File(FIXTURE).readText())
        assertTrue("the real payload must parse: $r", r is ModelFetchResult.Ok)
        return (r as ModelFetchResult.Ok).models
    }

    @Test fun `every advertised model reaches the picker`() {
        val missing = advertised() - parsed().map { it.id }.toSet()
        assertEquals(
            "the picker hid models the gateway advertises: $missing",
            emptySet<String>(),
            missing,
        )
    }

    @Test fun `the model the owner asked for is offered`() {
        assertTrue(
            "gpt-5.5 is advertised by the gateway and must be selectable",
            parsed().any { it.id == "gpt-5.5" },
        )
    }

    @Test fun `the free models are reachable, not hidden by alphabetical order`() {
        val ids = parsed().map { it.id }
        val free = advertised().filter { it.endsWith("-free") }
        assertTrue("the fixture should contain free models", free.isNotEmpty())
        assertEquals(
            "every -free model must be selectable — these are the free ones",
            emptySet<String>(),
            free.toSet() - ids.toSet(),
        )
    }

    @Test fun `the render cap is a RENDER cap, never a fetch cap`() {
        // The cap still exists so 400 rows cannot stall the sheet's first frame,
        // but it must not be applied where it deletes models from the data.
        assertTrue(
            "the fetcher must not truncate: the fixture is larger than the cap",
            parsed().size > ModelFetcher.MAX_MODELS,
        )
    }

    private companion object {
        const val FIXTURE = "src/test/resources/opencode_zen_models.json"
    }
}
