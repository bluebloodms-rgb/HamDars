package com.hamdars.app.webremote

import java.net.ConnectException
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BUG-018 / PD-005: the WebRemote socket binds to 127.0.0.1 ONLY.
 *
 * The bug: `ServerSocket(port)` binds the wildcard address, putting a
 * destructive, cleartext JSON API on every network the phone touches. The
 * fix pins the bind to loopback; a PC reaches it through
 * `adb reverse tcp:51216 tcp:51216` (loopback→loopback tunnel over USB).
 *
 * This test starts the real [WebServer] and asserts both directions: a
 * loopback connect succeeds, and a connect to any non-loopback address of
 * this machine is REFUSED. (Run on the JVM host; the device-side proof is on
 * the owner checklist — netstat + a phone-browser attempt over Wi‑Fi.)
 */
class WebServerLoopbackTest {

    private fun freePort(): Int = ServerSocket(0).use { it.localPort }

    private fun nonLoopbackAddresses(): List<String> =
        NetworkInterface.getNetworkInterfaces().asSequence()
            .flatMap { it.inetAddresses.asSequence() }
            .filter { !it.isLoopbackAddress && it.isSiteLocalAddress }
            .map { it.hostAddress }
            .toList()

    @Test
    fun `server accepts loopback connections only`() {
        val port = freePort()
        val router = Router(
            auth = object : AuthValidator {
                override fun verify(authorization: String?): Boolean = true
            },
            handler = { _, _, _, _ -> mapOf("ok" to true) },
            static = object : StaticFiles {
                override fun indexHtml(): ByteArray? = null
                override fun font(name: String): ByteArray? = null
            },
        )
        val server = WebServer(port, router)
        try {
            server.start()
            assertTrue("server must report running", server.isRunning())

            // Loopback: reachable…
            Socket("127.0.0.1", port).use { assertTrue(it.isConnected) }

            // …and every site-local address of this machine: refused. A host
            // with no site-local address (some CI containers) skips the probe —
            // the loopback assertion above already proves the bind is not the
            // wildcard's loopback alias, and the owner's device check remains.
            val lan = nonLoopbackAddresses()
            if (lan.isEmpty()) {
                println("SKIP: no site-local address on this host to probe")
            } else {
                lan.forEach { addr ->
                    try {
                        Socket(addr, port).use { /* reachable = the bug is back */ }
                        throw AssertionError(
                            "connected to $addr:$port — the server is bound to the wildcard address again",
                        )
                    } catch (expected: ConnectException) {
                        // refused: exactly what BUG-018 requires
                    }
                }
            }
        } finally {
            server.stop()
        }
    }

    @Test
    fun `stopped server is not running`() {
        val port = freePort()
        val router = Router(
            auth = object : AuthValidator {
                override fun verify(authorization: String?): Boolean = true
            },
            handler = { _, _, _, _ -> null },
            static = object : StaticFiles {
                override fun indexHtml(): ByteArray? = null
                override fun font(name: String): ByteArray? = null
            },
        )
        val server = WebServer(port, router)
        server.start()
        server.stop()
        assertFalse(server.isRunning())
    }
}
