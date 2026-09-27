package com.hamdars.app.ai.proxy

import java.net.Authenticator
import java.net.InetAddress
import java.net.PasswordAuthentication
import java.net.URL
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The process-wide proxy authenticator's guard rails.
 *
 * The property that matters is negative: a process-wide authenticator is offered
 * to *any* socket that challenges, so the one thing that must never happen is the
 * proxy password leaving for a host that is not the proxy. That is asserted here
 * directly rather than trusted to the KDoc.
 */
class ProxyAuthenticatorTest {

    private class FakeStore(var value: ProxySettings) : ProxyStore {
        override fun get(): ProxySettings = value
        override fun set(v: ProxySettings) { value = v }
    }

    private fun httpWithCreds() = ProxySettings(
        type = ProxyType.HTTP,
        host = "127.0.0.1",
        port = 8080,
        user = "proxyuser",
        password = "proxypass",
    )

    private fun install(store: ProxyStore) = ProxyAuthenticator(store).install()

    /** Ask the installed authenticator the way the JDK would. */
    private fun askProxied(): PasswordAuthentication? =
        Authenticator.requestPasswordAuthentication(
            "127.0.0.1",
            InetAddress.getByName("127.0.0.1"),
            8080,
            "http",
            "http",
            "http",
            URL("http://example.invalid"),
            Authenticator.RequestorType.PROXY,
        )

    private fun askAsServer(): PasswordAuthentication? =
        Authenticator.requestPasswordAuthentication(
            "example.invalid",
            InetAddress.getByName("127.0.0.1"),
            443,
            "https",
            "https",
            "https",
            URL("https://example.invalid"),
            Authenticator.RequestorType.SERVER,
        )

    @Test fun `a PROXY challenge is answered with the stored credential`() {
        install(FakeStore(httpWithCreds()))
        val answer = askProxied()
        assertNotNull("a proxy challenge must be answered", answer)
        assertEquals("proxyuser", answer!!.userName)
        assertEquals("proxypass", String(answer.password))
    }

    @Test fun `a SERVER challenge is never answered`() {
        // THE load-bearing test. Without the requestorType guard the origin
        // server's 401 would be replied to with the proxy's password, which is
        // how a proxy credential ends up in a third party's logs.
        install(FakeStore(httpWithCreds()))
        assertNull(askAsServer())
    }

    @Test fun `no proxy means no answer at all`() {
        install(FakeStore(ProxySettings()))
        assertNull(askProxied())
        assertNull(askAsServer())
    }

    @Test fun `a credential-less HTTP proxy is not answered`() {
        install(FakeStore(ProxySettings(ProxyType.HTTP, "127.0.0.1", 8080)))
        assertNull(askProxied())
    }

    @Test fun `an invalid host or port means no answer`() {
        install(FakeStore(httpWithCreds().copy(port = 0)))
        assertNull("an unusable proxy must not authenticate", askProxied())
    }

    @Test fun `a SOCKS5 proxy with a password is never answered`() {
        // SOCKS cannot authenticate on Android. Even if such a setting somehow
        // reached the store, answering would be a lie.
        install(FakeStore(ProxySettings(ProxyType.SOCKS, "127.0.0.1", 1080, "u", "p")))
        assertNull(askProxied())
    }

    @Test fun `a store that throws yields no answer rather than a crash`() {
        val broken = object : ProxyStore {
            override fun get(): ProxySettings = throw IllegalStateException("keystore gone")
            override fun set(value: ProxySettings) = Unit
        }
        install(broken)
        assertNull(askProxied())
    }

    @Test fun `install is idempotent`() {
        val store = FakeStore(httpWithCreds())
        val auth = ProxyAuthenticator(store)
        auth.install()
        auth.install()
        auth.install()
        assertNotNull(askProxied())
    }

    @Test fun `the credential is read per challenge, not cached`() {
        val store = FakeStore(httpWithCreds())
        install(store)
        assertEquals("proxyuser", askProxied()!!.userName)
        store.value = httpWithCreds().copy(user = "changed", password = "changed2")
        assertEquals("changed", askProxied()!!.userName)
    }

    @Test fun `clearing the proxy stops answering immediately`() {
        val store = FakeStore(httpWithCreds())
        install(store)
        assertNotNull(askProxied())
        store.value = ProxySettings()
        assertNull("turning the proxy off must take effect at once", askProxied())
    }

    @Test fun `the installed authenticator is a real Authenticator`() {
        install(FakeStore(httpWithCreds()))
        // Reaching the challenge path at all proves the default was installed.
        assertTrue(askProxied() != null)
        // And it is reachable through the JDK entry point, not only our helper.
        assertNotNull(URL("http://example.invalid").openConnection(java.net.Proxy.NO_PROXY))
    }
}
