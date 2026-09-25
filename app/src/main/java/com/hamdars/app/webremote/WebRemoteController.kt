package com.hamdars.app.webremote

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import com.hamdars.app.HamdarsApp
import com.hamdars.app.R
import dagger.hilt.android.qualifiers.ApplicationContext
import java.net.NetworkInterface
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Owns the web-remote lifecycle: passphrase-issued browser sessions, embedded
 * server, idle auto-stop watchdog, login rate limiter and auth-failure
 * counters, plus the foreground service that keeps it alive.
 *
 * ONE mechanism (Part B decision): sessions live ONLY in memory — never
 * persisted, never logged, never backed up. A (re)start therefore inherently
 * invalidates every previously issued token: on start no valid token exists
 * until the first successful login issues one. Changing the passphrase or
 * stopping likewise clears all sessions and resets the rate limiter.
 */
@Singleton
class WebRemoteController @Inject constructor(
    @ApplicationContext private val appCtx: Context,
    private val api: WebApi,
    private val store: WebRemoteStore,
) {
    data class Status(
        val running: Boolean = false,
        val port: Int = WebServer.DEFAULT_PORT,
        val lanIp: String? = null,
        val hasPassphrase: Boolean = false,
        val autoStopEnabled: Boolean = true,
        /** ms until auto-stop; null when auto-stop is off or the server is off. */
        val remainingMs: Long? = null,
        /** Cumulative 401s / 429s since the current start (displayed separately). */
        val failed401: Int = 0,
        val failed429: Int = 0,
        /** Live lockout countdown for the settings screen. */
        val lockoutRemainingSec: Long = 0L,
        /**
         * P0: non-null when the passphrase store could not be read. The screen
         * shows this instead of the "set a passphrase" hint, and the server
         * refuses to start (fail-closed) — never "no passphrase required".
         */
        val storeError: String? = null,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _status = MutableStateFlow(Status())
    val status: StateFlow<Status> = _status.asStateFlow()

    @Volatile private var server: WebServer? = null
    private val sessions = SessionManager(::newSessionToken)
    private val limiter = LoginRateLimiter({ SystemClock.elapsedRealtime() })
    private val loginService = LoginService(store::checkPassphrase, sessions, limiter)
    private val counters = AuthCounters()
    private val inactivity = InactivityTracker({ SystemClock.elapsedRealtime() })
    private var watchJob: Job? = null
    private var lastShownMinute: Long = -1L
    private var lastShownLockout: Long = -1L

    fun assetBytes(path: String): ByteArray? = try {
        appCtx.assets.open("webremote/$path").use { it.readBytes() }
    } catch (e: Exception) {
        null
    }

    fun setAutoStop(enabled: Boolean) {
        store.autoStopEnabled = enabled
        lastShownMinute = -1L
        publish()
    }

    /**
     * Re-read the store and republish. The screen calls this on entry: without
     * it the StateFlow keeps its `hasPassphrase = false` default from process
     * construction, which made a stored passphrase look lost (P0 symptom).
     */
    fun refresh() {
        publish(full = false, lanIp = findLanIp())
    }

    /**
     * Store a new passphrase (raw, unnormalized — normalization is shared).
     * Generates a fresh salt, invalidates all sessions, resets the rate
     * limiter. @return null on success, else a Persian inline error.
     */
    fun setPassphrase(raw: String): String? {
        val normalized = PassphraseRules.normalize(raw)
        PassphraseRules.validate(normalized)?.let { return it }
        try {
            store.setPassphrase(normalized)
        } catch (e: Exception) {
            // A write that did not persist must not look like a success.
            return "ذخیره گذرواژه انجام نشد؛ دوباره تلاش کن"
        }
        sessions.invalidateAll()
        limiter.reset()
        publish()
        return null
    }

    /** Start the server + foreground service. Idempotent. No token exists until login. */
    fun start() {
        if (server?.isRunning() == true) return
        // P0 fail-closed: only a READABLE passphrase allows the server to run.
        when (val decision = WebRemoteStart.decide(store.passphraseState())) {
            is WebRemoteStart.Start -> Unit
            is WebRemoteStart.RefuseNoPassphrase -> {
                publish()
                return
            }
            is WebRemoteStart.RefuseUnreadable -> {
                _status.value = Status(
                    running = false,
                    hasPassphrase = false,
                    autoStopEnabled = store.autoStopEnabled,
                    storeError = decision.error,
                )
                return
            }
        }
        scope.launch {
            sessions.invalidateAll()
            limiter.reset()
            counters.reset()
            inactivity.markActive()
            lastShownMinute = -1L
            lastShownLockout = -1L
            val router = Router(
                auth = SessionValidator(sessions),
                // Successful auth ONLY resets the idle clock (Part A decision:
                // failures, unauthenticated hits and bare TCP connects never do).
                onAuthSuccess = {
                    inactivity.markActive()
                    refreshRemaining()
                },
                onAuthDenied = { status ->
                    // 503 = our own store is unreadable, not a user auth failure:
                    // it must not inflate the "wrong key" counter.
                    when (status) {
                        429 -> counters.rateLimited.incrementAndGet()
                        401 -> counters.unauthorized.incrementAndGet()
                        else -> Unit
                    }
                    publish()
                },
                handler = api,
                static = object : StaticFiles {
                    override fun indexHtml(): ByteArray? = assetBytes("index.html")
                    override fun font(name: String): ByteArray? = assetBytes("fonts/$name")
                },
                login = LoginHandler { body -> handleLogin(body) },
            )
            val srv = WebServer(WebServer.DEFAULT_PORT, router)
            try {
                srv.start()
            } catch (e: Exception) {
                _status.value = Status(running = false)
                return@launch
            }
            server = srv
            publish(full = true, lanIp = findLanIp())
            val intent = Intent(appCtx, WebRemoteService::class.java)
                .setAction(WebRemoteService.ACTION_START)
            if (Build.VERSION.SDK_INT >= 26) appCtx.startForegroundService(intent)
            else appCtx.startService(intent)
            watchJob?.cancel()
            watchJob = scope.launch { watchdog() }
        }
    }

    /** Stop everything and burn all sessions. Idempotent and immediate. */
    fun stop() {
        watchJob?.cancel()
        watchJob = null
        sessions.invalidateAll()
        limiter.reset()
        runCatching { server?.stop() }
        server = null
        val state = store.passphraseState()
        _status.value = Status(
            running = false,
            hasPassphrase = state is PassphraseState.Available,
            autoStopEnabled = store.autoStopEnabled,
            failed401 = counters.failed401(),
            failed429 = counters.failed429(),
            storeError = (state as? PassphraseState.Unreadable)?.error,
        )
        runCatching {
            appCtx.stopService(Intent(appCtx, WebRemoteService::class.java))
        }
    }

    private fun handleLogin(body: Map<String, Any?>): LoginResult =
        loginService.handle(body)

    private suspend fun watchdog() {
        while (server?.isRunning() == true) {
            delay(WATCH_TICK_MS)
            if (server?.isRunning() != true) break
            val enabled = store.autoStopEnabled
            if (inactivity.expired(InactivityTracker.AUTO_STOP_MS, enabled)) {
                autoStopNow()
                break
            }
            // Display refreshes: remaining at most once per minute; the 60s
            // lockout countdown on every tick change.
            val minute = (inactivity.remainingMs(InactivityTracker.AUTO_STOP_MS, enabled)
                ?: -1L) / 60_000L
            val lockSec = limiter.lockedRemainingSec()
            if (minute != lastShownMinute || lockSec != lastShownLockout) {
                lastShownMinute = minute
                lastShownLockout = lockSec
                publish()
            }
        }
    }

    private fun autoStopNow() {
        stop()
        val nm = appCtx.getSystemService(NotificationManager::class.java) ?: return
        runCatching {
            nm.notify(
                AUTO_STOP_NOTIF_ID,
                NotificationCompat.Builder(appCtx, HamdarsApp.CHANNEL_WEBREMOTE)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle("کار با مرورگر خاموش شد")
                    .setContentText("پس از ۳۰ دقیقه بدون فعالیت، درگاه بسته شد.")
                    .setAutoCancel(true)
                    .build(),
            )
        }
    }

    private fun refreshRemaining() {
        val minute = (inactivity.remainingMs(
            InactivityTracker.AUTO_STOP_MS,
            store.autoStopEnabled,
        ) ?: -1L) / 60_000L
        if (minute != lastShownMinute) {
            lastShownMinute = minute
            publish()
        }
    }

    private fun publish(full: Boolean = false, lanIp: String? = null) {
        val enabled = store.autoStopEnabled
        val cur = _status.value
        val state = store.passphraseState()
        _status.value = cur.copy(
            running = server?.isRunning() == true,
            lanIp = lanIp ?: cur.lanIp,
            hasPassphrase = state is PassphraseState.Available,
            autoStopEnabled = enabled,
            remainingMs = if (server?.isRunning() == true) {
                inactivity.remainingMs(InactivityTracker.AUTO_STOP_MS, enabled)
            } else {
                null
            },
            failed401 = counters.failed401(),
            failed429 = counters.failed429(),
            lockoutRemainingSec = limiter.lockedRemainingSec(),
            storeError = (state as? PassphraseState.Unreadable)?.error,
        )
        if (full) {
            lastShownMinute = (inactivity.remainingMs(
                InactivityTracker.AUTO_STOP_MS,
                enabled,
            ) ?: -1L) / 60_000L
            lastShownLockout = limiter.lockedRemainingSec()
        }
    }

    private fun newSessionToken(): String {
        val bytes = ByteArray(24)
        SecureRandom().nextBytes(bytes)
        return buildString(bytes.size * 2) {
            for (b in bytes) append(String.format("%02x", b))
        }
    }

    /** First site-local IPv4 (no permission needed via NetworkInterface). */
    private fun findLanIp(): String? = try {
        NetworkInterface.getNetworkInterfaces()?.toList()
            ?.flatMap { it.inetAddresses?.toList().orEmpty() }
            ?.firstOrNull { !it.isLoopbackAddress && it.isSiteLocalAddress && it.hostAddress?.contains(':') == false }
            ?.hostAddress
    } catch (e: Exception) {
        null
    }

    companion object {
        private const val WATCH_TICK_MS = 30_000L
        private const val AUTO_STOP_NOTIF_ID = 3003
    }
}
