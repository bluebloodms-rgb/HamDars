package com.hamdars.app.ai.provider

import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** AI execution doc §13 — Router delegation / timeout / NotConfigured. */
class AiRouterTest {

    private class FakeProvider(override val mode: AiMode) : AiProvider {
        var ready = true
        var respond: (AiRequest) -> AiOutcome = { AiOutcome.Success("ok", 0) }
        override suspend fun isReady(): Boolean = ready
        override suspend fun complete(request: AiRequest): AiOutcome {
            delay(request.timeoutMs) // honors virtual time in runTest
            return respond(request)
        }
    }

    private val local = FakeProvider(AiMode.LOCAL)
    private val remote = FakeProvider(AiMode.REMOTE)

    private fun router(mode: AiMode) = AiRouter(modeProvider = { mode }, local = local, remote = remote)

    private val req = AiRequest(AiCapability.NL_TASK_PARSE, "sys", "user", timeoutMs = 5_000)

    @Test
    fun `NONE returns NotConfigured`() = runTest {
        val out = router(AiMode.NONE).complete(req)
        assertTrue(out is AiOutcome.Failure)
        assertEquals(AiError.NotConfigured, (out as AiOutcome.Failure).error)
    }

    @Test
    fun `LOCAL delegates to local provider`() = runTest {
        local.respond = { AiOutcome.Success("local-reply", 1) }
        val out = router(AiMode.LOCAL).complete(req)
        assertEquals("local-reply", (out as AiOutcome.Success).text)
    }

    @Test
    fun `REMOTE delegates to remote provider`() = runTest {
        remote.respond = { AiOutcome.Success("remote-reply", 1) }
        val out = router(AiMode.REMOTE).complete(req)
        assertEquals("remote-reply", (out as AiOutcome.Success).text)
    }

    @Test
    fun `timeout maps to AiError Timeout`() = runTest {
        // FakeProvider delays for the FULL timeoutMs → the router's withTimeout fires first.
        val out = router(AiMode.REMOTE).complete(req.copy(timeoutMs = 100))
        assertTrue(out is AiOutcome.Failure)
        assertEquals(AiError.Timeout, (out as AiOutcome.Failure).error)
    }

    @Test
    fun `isReady follows mode`() = runTest {
        local.ready = false
        assertTrue(router(AiMode.LOCAL).isReady() == false)
        assertTrue(router(AiMode.REMOTE).isReady() == true)
        assertTrue(router(AiMode.NONE).isReady() == false)
    }
}
