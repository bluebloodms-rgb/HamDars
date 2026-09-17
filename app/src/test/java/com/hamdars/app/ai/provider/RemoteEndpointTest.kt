package com.hamdars.app.ai.provider

import org.junit.Assert.assertEquals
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
