package com.hamdars.app.ai.proxy

import javax.inject.Inject
import javax.inject.Singleton

/**
 * The process-wide [java.net.Authenticator] used for HTTP-proxy basic auth.
 *
 * ## Why one long-lived authenticator, installed once
 *
 * The obvious approach is to install an `Authenticator` around each AI call and
 * restore the previous one afterwards. **That does not work on Android**:
 * `java.net.Authenticator` has `setDefault` but no `getDefault` (verified
 * against `android-34/android.jar`), so there is nothing to restore to and the
 * last-installed authenticator would be the only one that ever ran.
 *
 * So it is installed once, at process start, and reads the current settings from
 * the store on every challenge. That is strictly better than the set/restore
 * version even on the JVM: there is no window in which two AI calls race on
 * global state, and no lock held across a blocking socket call.
 *
 * ## What it can leak, and why it cannot leak much
 *
 * A process-wide authenticator is asked by *any* socket that gets a 401/407. Two
 * guards keep that from mattering:
 *
 *  1. **PROXY challenges only.** A 401 from the origin server is answered with
 *     `null`, so the proxy password can never be handed to a third-party host.
 *  2. **A single purpose.** It answers with the proxy credential and nothing
 *     else, so even a challenge from an unrelated host yields the proxy password
 *     only if that host *is* the configured proxy — and it is only ever installed
 *     once the user has configured one.
 *
 * SOCKS5 never reaches here: it cannot authenticate at all on Android
 * ([ProxyConfig.credentialsSupported]), so a SOCKS proxy with a password is
 * refused in the settings UI rather than silently left unauthenticated.
 */
@Singleton
class ProxyAuthenticator @Inject constructor(
    private val store: ProxyStore,
) {

    private val authenticator = object : java.net.Authenticator() {
        override fun getPasswordAuthentication(): java.net.PasswordAuthentication? {
            if (requestorType != RequestorType.PROXY) return null
            val s = runCatching { store.get() }.getOrNull() ?: return null
            if (!ProxyConfig.isValid(s) || !ProxyConfig.credentialsSupported(s.type)) return null
            if (s.user.isBlank() || s.password.isBlank()) return null
            return java.net.PasswordAuthentication(s.user, s.password.toCharArray())
        }
    }

    /** Idempotent. Called once from `HamdarsApp.onCreate`. */
    fun install() {
        runCatching { java.net.Authenticator.setDefault(authenticator) }
    }
}
