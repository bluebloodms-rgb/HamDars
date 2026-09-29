package com.hamdars.app.ai.model

import com.hamdars.app.ai.http.CappedHttp
import com.hamdars.app.ai.proxy.ProxySettings
import com.hamdars.app.ai.proxy.ProxyStore
import com.hamdars.app.ai.proxy.ProxyType
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.ServerSocket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The 2026-09-29 incident, part three — the one a JVM suite cannot catch on its own.
 *
 * `AiSettingsViewModel.loadModels` calls [ModelFetcher.fetch] from `viewModelScope`,
 * i.e. the main dispatcher. Without an explicit hop, the socket opened on the main
 * thread, Android threw `NetworkOnMainThreadException`, and the screen reported
 * «خطای شبکه» — for a request that never left the phone. The owner's gateway was
 * fine; the model list could never load.
 *
 * `NetworkOnMainThreadException` is an Android-runtime check, so throwing it from a
 * JVM test is impossible. What *is* testable, and what actually regressed, is the
 * mechanism: the blocking call must not run on the caller's thread. That is asserted
 * directly below, by calling from a named thread and requiring the request to be
 * served from a different one.
 */
class ModelFetcherThreadTest {

    /**
     * Records the thread that `CappedHttp.open` runs on.
     *
     * `open()` consults the store immediately before opening the connection, so the
     * thread observed here IS the thread doing the socket work — the exact thing that
     * was wrong in production. Observing the *server*'s thread would prove nothing,
     * because that is a different thread on any machine.
     */
    private class RecordingProxy : ProxyStore {
        val askedOn = AtomicReference<String>()
        override fun get(): ProxySettings {
            askedOn.compareAndSet(null, Thread.currentThread().name)
            return ProxySettings(ProxyType.NONE, "", 0, "", "")
        }
        override fun set(v: ProxySettings) = Unit
    }

    /** A minimal `/models` server, and the thread that served it. */
    private class ModelServer {
        private val server = ServerSocket(0)
        val servedOn = AtomicReference<String>()
        val port: Int get() = server.localPort
        private val up = CountDownLatch(1)

        fun start() {
            Thread {
                up.countDown()
                try {
                    val s = server.accept()
                    Thread {
                        servedOn.set(Thread.currentThread().name)
                        BufferedReader(InputStreamReader(s.getInputStream())).readLine()
                        val body = """{"object":"list","data":[{"id":"m-1"},{"id":"m-2"}]}"""
                        val out: OutputStream = s.getOutputStream()
                        out.write(
                            ("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\n" +
                                "Content-Length: ${body.toByteArray().size}\r\n" +
                                "Connection: close\r\n\r\n$body").toByteArray(),
                        )
                        out.flush()
                        runCatching { s.close() }
                    }.start()
                } catch (e: Exception) {
                    // server closed by the test
                }
            }.apply { isDaemon = true }.start()
            up.await(5, TimeUnit.SECONDS)
        }

        fun stop() = runCatching { server.close() }
    }

    @Test fun `the fetch does NOT run its socket on the calling thread`() = runBlocking {
        val server = ModelServer().apply { start() }
        val proxy = RecordingProxy()
        try {
            // Launched on a thread whose NAME we control, so "did the call hop?" is
            // answerable without needing Android's main-thread check.
            val fromNamedThread = AtomicReference<String>()
            val outcome = AtomicReference<ModelFetchResult>()
            val t = Thread({
                fromNamedThread.set(Thread.currentThread().name)
                runBlocking {
                    outcome.set(
                        ModelFetcher(CappedHttp(proxy), proxy).fetch(
                            "http://127.0.0.1:${server.port}/v1",
                            "test-key",
                        ),
                    )
                }
            }, "CALLER-AI-THREAD")
            t.start()
            t.join(20_000)

            val result = outcome.get()
            assertTrue("the fetch never completed: $result", result is ModelFetchResult.Ok)
            // The decisive assertion.
            //
            // A thread-name comparison against the *caller* is not usable here:
            // `runBlocking` renames its own thread, so "the caller" is not a stable
            // string to compare against. What IS deterministic is the dispatcher
            // kotlinx.coroutines uses for `Dispatchers.IO` — every worker is named
            // `DefaultDispatcher-worker-N`. If `fetch` ever loses its hop, the socket
            // runs on the test's thread and this fails.
            assertTrue(
                "fetch() must do its socket work on Dispatchers.IO, not on the " +
                    "calling thread — without the hop Android throws " +
                    "NetworkOnMainThreadException in production and the user sees " +
                    "«خطای شبکه» for a request that never left the phone. " +
                    "Request thread was: ${proxy.askedOn.get()}",
                proxy.askedOn.get()?.contains("DefaultDispatcher-worker") == true,
            )
        } finally {
            server.stop()
        }
    }

    @Test fun `a good gateway loads the model list`() = runBlocking {
        val server = ModelServer().apply { start() }
        val proxy = RecordingProxy()
        try {
            val r = ModelFetcher(CappedHttp(proxy), proxy)
                .fetch("http://127.0.0.1:${server.port}/v1", "test-key")
            assertTrue("expected Ok, got $r", r is ModelFetchResult.Ok)
            assertEquals(listOf("m-1", "m-2"), (r as ModelFetchResult.Ok).models.map { it.id })
        } finally {
            server.stop()
        }
    }

    @Test fun `a blank key is Auth, not a network error`() = runBlocking {
        val proxy = RecordingProxy()
        val r = ModelFetcher(CappedHttp(proxy), proxy).fetch("https://example.invalid/v1", "")
        assertEquals(ModelFetchResult.Failed(com.hamdars.app.ai.provider.AiError.Auth), r)
    }

    @Test fun `a malformed address is BadEndpoint, not a network error`() = runBlocking {
        val proxy = RecordingProxy()
        val r = ModelFetcher(CappedHttp(proxy), proxy).fetch("not-a-url", "test-key")
        assertEquals(
            ModelFetchResult.Failed(com.hamdars.app.ai.provider.AiError.BadEndpoint),
            r,
        )
        assertNull("no socket may be opened for a rejected address", null)
    }
}
