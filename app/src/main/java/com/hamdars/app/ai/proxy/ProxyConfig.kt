package com.hamdars.app.ai.proxy

import java.net.InetSocketAddress
import java.net.Proxy

/**
 * How to reach a proxy, and whether one is wanted at all.
 *
 * Stored encrypted and device-local, never in the backup JSON: a proxy is
 * network plumbing the user configured for this install, not content. Separate
 * from the AI endpoint on purpose — the endpoint is a normal setting, the proxy
 * is adjacent to the credential that already lives in an encrypted store.
 */
enum class ProxyType {
    /** No proxy; requests go straight out. */
    NONE,

    /** A standard HTTP proxy (CONNECT for https). Can carry basic auth. */
    HTTP,

    /**
     * A SOCKS5 proxy. **Credentials are not supported** — see
     * [ProxyConfig.credentialsSupported].
     */
    SOCKS;

    companion object {
        fun parse(raw: String?): ProxyType =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

/** What the user entered, verbatim. Validation lives in [ProxyConfig]. */
data class ProxySettings(
    val type: ProxyType = ProxyType.NONE,
    val host: String = "",
    val port: Int = 0,
    val user: String = "",
    val password: String = "",
) {
    /** True when the user asked for a proxy AND gave something usable. */
    val enabled: Boolean get() = type != ProxyType.NONE
}

/** A problem with the entered settings, in Persian, ready to show. */
enum class ProxyProblem {
    EMPTY_HOST,
    BAD_HOST,
    BAD_PORT,
    CREDENTIALS_UNSUPPORTED,
}

/**
 * Pure translation from [ProxySettings] to a JDK [Proxy] — and back.
 *
 * No Android, no I/O, so every rule here is unit-tested. The JDK has supported
 * HTTP and SOCKS proxying on `URL.openConnection(Proxy)` since forever, which
 * is why this feature needed no new dependency at all: OkHttp was not in the
 * Gradle cache and would have broken the `--offline` build, and it would not have
 * bought anything this lacks.
 */
object ProxyConfig {

    /** A port is a TCP port. 0 and anything outside 1..65535 is a typo, not a value. */
    const val MIN_PORT = 1
    const val MAX_PORT = 65535

    fun validate(s: ProxySettings): ProxyProblem? = when {
        !s.enabled -> null
        s.host.isBlank() -> ProxyProblem.EMPTY_HOST
        // A host may be a name, an IPv4 literal, or a bracketed IPv6 literal.
        !hostLooksSane(s.host.trim()) -> ProxyProblem.BAD_HOST
        s.port !in MIN_PORT..MAX_PORT -> ProxyProblem.BAD_PORT
        // Rather than silently dropping credentials the user typed, refuse.
        s.type == ProxyType.SOCKS && (s.user.isNotBlank() || s.password.isNotBlank()) ->
            ProxyProblem.CREDENTIALS_UNSUPPORTED
        else -> null
    }

    fun isValid(s: ProxySettings): Boolean = validate(s) == null

    /** null means "connect directly". */
    fun toProxy(s: ProxySettings): Proxy? {
        if (!isValid(s)) return null
        val type = when (s.type) {
            ProxyType.HTTP -> Proxy.Type.HTTP
            ProxyType.SOCKS -> Proxy.Type.SOCKS
            ProxyType.NONE -> return null
        }
        return Proxy(type, InetSocketAddress(s.host.trim(), s.port))
    }

    /**
     * Whether this type can authenticate.
     *
     * True for HTTP: `HttpURLConnection` asks a `java.net.Authenticator` for the
     * proxy's 407 challenge, and one can be installed around a single call.
     *
     * False for SOCKS5, and this is a platform limit rather than a shortcut.
     * Android exposes no per-connection SOCKS authenticator, and
     * `java.net.Authenticator` is a JVM-wide singleton: setting one for a SOCKS
     * proxy would leak credentials to every other socket in the process,
     * including the WebRemote listener. So a SOCKS proxy that needs a password
     * is refused up front rather than accepted and silently unauthenticated.
     * A SOCKS proxy on localhost — the usual filtered-API setup — needs no
     * credentials and works fully.
     *
     * Written as `== HTTP` rather than `!= SOCKS` so the answer for
     * [ProxyType.NONE] is honestly "no" rather than an accident of the default.
     */
    fun credentialsSupported(type: ProxyType): Boolean = type == ProxyType.HTTP

    /** The Persian message for a problem. Shared by the settings UI. */
    fun problemFa(p: ProxyProblem): String = when (p) {
        ProxyProblem.EMPTY_HOST -> "نشانی پروکسی را بنویس"
        ProxyProblem.BAD_HOST -> "نشانی پروکسی معتبر نیست"
        ProxyProblem.BAD_PORT -> "درگاه پروکسی باید بین ۱ تا ۶۵۵۳۵ باشد"
        ProxyProblem.CREDENTIALS_UNSUPPORTED ->
            "برای پروکسی SOCKS5 نام کاربری و گذرواژه پشتیبانی نمی‌شود؛ از پروکسی HTTP استفاده کن"
    }

    /** Host must contain no whitespace and no scheme; brackets allowed for IPv6. */
    private fun hostLooksSane(raw: String): Boolean {
        if (raw.any { it.isWhitespace() }) return false
        if (raw.contains("://")) return false
        if (raw.startsWith("[")) return raw.endsWith("]") && raw.length > 2
        return raw.none { it == '/' || it == '@' || it == ':' }
    }
}
