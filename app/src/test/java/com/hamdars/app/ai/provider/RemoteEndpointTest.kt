package com.hamdars.app.ai.provider

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** AI execution doc §5.1/§5.4 — endpoint normalization, validation, http warning. */
class RemoteEndpointTest {

    @Test
    fun `normalize appends chat completions`() {
        assertEquals(
            "https://api.openai.com/v1/chat/completions",
            RemoteAiProvider.normalizeUrl("https://api.openai.com/v1"),
        )
    }

    @Test
    fun `normalize keeps full path and trims slashes and spaces`() {
        assertEquals(
            "https://api.openai.com/v1/chat/completions",
            RemoteAiProvider.normalizeUrl("  https://api.openai.com/v1/chat/completions/  "),
        )
        assertEquals(
            "http://127.0.0.1:8080/v1/chat/completions",
            RemoteAiProvider.normalizeUrl("http://127.0.0.1:8080/v1/"),
        )
    }

    @Test
    fun `validate accepts https and http hosts`() {
        assertNull(RemoteAiProvider.validateEndpoint("https://api.openai.com/v1"))
        assertNull(RemoteAiProvider.validateEndpoint("http://127.0.0.1:8080/v1"))
        assertNull(RemoteAiProvider.validateEndpoint("  https://host/x  "))
    }

    @Test
    fun `validate rejects empty`() {
        assertEquals(EndpointProblem.EMPTY, RemoteAiProvider.validateEndpoint("   "))
    }

    @Test
    fun `validate rejects non-http schemes`() {
        assertEquals(EndpointProblem.BAD_SCHEME, RemoteAiProvider.validateEndpoint("ftp://host/v1"))
        assertEquals(EndpointProblem.BAD_SCHEME, RemoteAiProvider.validateEndpoint("api.openai.com/v1"))
        // URI lowercases schemes, so uppercase HTTPS is accepted.
        assertNull(RemoteAiProvider.validateEndpoint("HTTPS://host/v1"))
    }

    @Test
    fun `validate rejects missing host`() {
        assertEquals(EndpointProblem.BAD_HOST, RemoteAiProvider.validateEndpoint("https://"))
        assertEquals(EndpointProblem.BAD_HOST, RemoteAiProvider.validateEndpoint("https:///v1"))
    }

    @Test
    fun `validate rejects userinfo query fragment`() {
        assertEquals(
            EndpointProblem.EXTRA_PARTS,
            RemoteAiProvider.validateEndpoint("https://user:pass@host/v1"),
        )
        assertEquals(
            EndpointProblem.EXTRA_PARTS,
            RemoteAiProvider.validateEndpoint("https://host/v1?key=1"),
        )
        assertEquals(
            EndpointProblem.EXTRA_PARTS,
            RemoteAiProvider.validateEndpoint("https://host/v1#frag"),
        )
    }

    @Test
    fun `insecure http detection`() {
        assertTrue(RemoteAiProvider.isInsecureHttp("http://192.168.1.5:11434"))
        assertTrue(RemoteAiProvider.isInsecureHttp("  http://host/v1 "))
        assertFalse(RemoteAiProvider.isInsecureHttp("https://api.openai.com/v1"))
        assertFalse(RemoteAiProvider.isInsecureHttp(""))
    }
}

/**
 * The 2026-09-29 incident, part two. The owner typed a valid endpoint, left the
 * model blank, tapped «ذخیره اتصال», and was told «نشانی پایه خالی است» — that the
 * *address* was empty, when the address was the one thing they had filled in
 * correctly. Nothing was saved and the message pointed at the wrong box.
 */
class EndpointModelBlankTest {

    @Test fun `a missing MODEL is not reported as an empty ADDRESS`() {
        val decision = resolveEndpointSubmit(
            baseUrl = "https://opencode.ai/zen/v1",
            model = "",
            mode = AiMode.REMOTE,
        )
        assertEquals(EndpointSubmit.Rejected(EndpointProblem.MODEL_BLANK), decision)
    }

    @Test fun `a missing ADDRESS is still reported as an empty address`() {
        val decision = resolveEndpointSubmit(
            baseUrl = "",
            model = "gpt-5.5",
            mode = AiMode.REMOTE,
        )
        assertEquals(EndpointSubmit.Rejected(EndpointProblem.EMPTY), decision)
    }

    @Test fun `both fields filled saves the trimmed pair`() {
        val decision = resolveEndpointSubmit(
            baseUrl = "  https://opencode.ai/zen/v1  ",
            model = "  gpt-5.5  ",
            mode = AiMode.REMOTE,
        )
        assertEquals(EndpointSubmit.Save("https://opencode.ai/zen/v1", "gpt-5.5"), decision)
    }

    @Test fun `the two problems get different Persian sentences`() {
        val a = com.hamdars.app.ui.screens.ai.endpointFa(EndpointProblem.EMPTY)
        val b = com.hamdars.app.ui.screens.ai.endpointFa(EndpointProblem.MODEL_BLANK)
        assertNotEquals("a missing model must not reuse the empty-address wording", a, b)
        assertTrue("the model message must name the model box: $b", b.contains("مدل"))
    }
}
