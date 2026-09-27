package com.hamdars.app.ai.proxy

import java.net.Proxy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Proxy translation and validation — pure, so every rule is pinned here rather
 * than discovered through a failed request.
 *
 * The load-bearing decision is [ProxyConfig.credentialsSupported]: SOCKS5 cannot
 * authenticate on Android, and `java.net.Authenticator` is a JVM-wide singleton,
 * so accepting SOCKS credentials would leak them to every other socket in the
 * process. Refusing them up front is the only safe behaviour, and it has to be
 * a deliberate, tested refusal rather than an accident.
 */
class ProxyConfigTest {

    private fun http(
        host: String = "127.0.0.1",
        port: Int = 8080,
        user: String = "",
        pass: String = "",
    ) = ProxySettings(ProxyType.HTTP, host, port, user, pass)

    private fun socks(
        host: String = "127.0.0.1",
        port: Int = 1080,
        user: String = "",
        pass: String = "",
    ) = ProxySettings(ProxyType.SOCKS, host, port, user, pass)

    // ---- no proxy is the default -------------------------------------------

    @Test fun `NONE means connect directly, not a DIRECT proxy object`() {
        val none = ProxySettings()
        assertFalse(none.enabled)
        assertNull("an unset proxy must not create a Proxy at all", ProxyConfig.toProxy(none))
        assertNull("an unset proxy has nothing to validate", ProxyConfig.validate(none))
    }

    @Test fun `NONE parses from an unknown string rather than throwing`() {
        assertEquals(ProxyType.NONE, ProxyType.parse("socks-and-hope"))
        assertEquals(ProxyType.NONE, ProxyType.parse(null))
        assertEquals(ProxyType.HTTP, ProxyType.parse("HTTP"))
    }

    // ---- the two supported kinds -------------------------------------------

    @Test fun `HTTP becomes an HTTP proxy`() {
        val p = ProxyConfig.toProxy(http())!!
        assertEquals(Proxy.Type.HTTP, p.type())
        assertEquals(8080, (p.address() as java.net.InetSocketAddress).port)
    }

    @Test fun `SOCKS becomes a SOCKS proxy`() {
        val p = ProxyConfig.toProxy(socks())!!
        assertEquals(Proxy.Type.SOCKS, p.type())
        assertEquals(1080, (p.address() as java.net.InetSocketAddress).port)
    }

    @Test fun `a host is trimmed before use`() {
        assertTrue(ProxyConfig.validate(http(host = "  127.0.0.1  ")) == null)
    }

    @Test fun `a bracketed IPv6 host is accepted`() {
        assertTrue(ProxyConfig.validate(http(host = "[::1]")) == null)
        assertEquals(ProxyProblem.BAD_HOST, ProxyConfig.validate(http(host = "[::1")))
    }

    // ---- validation --------------------------------------------------------

    @Test fun `a blank host is refused when a proxy is wanted`() {
        assertEquals(ProxyProblem.EMPTY_HOST, ProxyConfig.validate(http(host = "  ")))
    }

    @Test fun `a host with a scheme or a space is refused`() {
        for (bad in listOf("http://127.0.0.1", "127.0.0 .1", "user@host", "host/path")) {
            assertEquals("«$bad» should be refused", ProxyProblem.BAD_HOST, ProxyConfig.validate(http(host = bad)))
        }
    }

    @Test fun `a port outside the valid range is refused`() {
        for (bad in listOf(0, -1, 65536, 99999)) {
            assertEquals("port $bad", ProxyProblem.BAD_PORT, ProxyConfig.validate(http(port = bad)))
        }
        for (good in listOf(1, 8080, 65535)) {
            assertNull("port $good", ProxyConfig.validate(http(port = good)))
        }
    }

    @Test fun `an invalid setting never produces a proxy`() {
        for (bad in listOf(
            http(host = ""),
            http(port = 0),
            http(host = "http://x"),
            socks(user = "u", pass = "p"),
        )) {
            assertNull("«${bad.type} ${bad.host}:${bad.port}» must not become a proxy", ProxyConfig.toProxy(bad))
        }
    }

    // ---- the SOCKS5 credential refusal -------------------------------------

    @Test fun `SOCKS5 credentials are refused, not silently dropped`() {
        assertEquals(
            ProxyProblem.CREDENTIALS_UNSUPPORTED,
            ProxyConfig.validate(socks(user = "u", pass = "p")),
        )
        // A user with no password is the same problem: half-configured is worse
        // than not configured, because the request would fail with a 407 and no
        // explanation.
        assertEquals(ProxyProblem.CREDENTIALS_UNSUPPORTED, ProxyConfig.validate(socks(user = "u")))
        assertEquals(ProxyProblem.CREDENTIALS_UNSUPPORTED, ProxyConfig.validate(socks(pass = "p")))
    }

    @Test fun `a credential-less SOCKS5 proxy is fine`() {
        assertNull(ProxyConfig.validate(socks()))
        assertNotNull(ProxyConfig.toProxy(socks()))
    }

    @Test fun `HTTP may carry credentials`() {
        assertNull(ProxyConfig.validate(http(user = "u", pass = "p")))
    }

    @Test fun `credentialsSupported is true for HTTP and false for SOCKS`() {
        assertTrue(ProxyConfig.credentialsSupported(ProxyType.HTTP))
        assertFalse(ProxyConfig.credentialsSupported(ProxyType.SOCKS))
        assertFalse(ProxyConfig.credentialsSupported(ProxyType.NONE))
    }

    // ---- messages ----------------------------------------------------------

    @Test fun `every problem has a non-empty Persian message`() {
        for (p in ProxyProblem.entries) {
            val fa = ProxyConfig.problemFa(p)
            assertTrue("$p", fa.isNotBlank())
            // Persian script, and no Arabic-only letters (the audit bans them and
            // this string reaches a user).
            assertTrue("$p -> $fa", fa.any { it.code in 0x0600..0x06FF })
            assertTrue("$p -> $fa", fa.none { it in setOf('ي', 'ك', 'ة', 'أ', 'إ', 'ؤ') })
        }
    }

    @Test fun `the SOCKS message tells the user what to do instead`() {
        val fa = ProxyConfig.problemFa(ProxyProblem.CREDENTIALS_UNSUPPORTED)
        assertTrue(fa, fa.contains("HTTP"))
    }

    // ---- persistence shape -------------------------------------------------

    @Test fun `enabled only depends on the type`() {
        assertTrue(ProxySettings(type = ProxyType.HTTP).enabled)
        assertTrue(ProxySettings(type = ProxyType.SOCKS).enabled)
        assertFalse(ProxySettings(type = ProxyType.NONE, host = "x", port = 1).enabled)
    }

    @Test fun `round-tripping through the enum name is lossless`() {
        for (t in ProxyType.entries) {
            assertEquals(t, ProxyType.parse(t.name))
        }
    }
}
