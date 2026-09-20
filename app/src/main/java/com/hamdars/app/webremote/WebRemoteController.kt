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
 * Owns the web-remote lifecycle: per-start access token, embedded server,
 * idle auto-stop watchdog, auth-failure counters, and the foreground service
 * that keeps it alive. Tokens and sessions live only in memory and die with
 * [stop] (or a restart); nothing is persisted, logged, or backed up.
 */
@Singleton
class WebRemoteController @Inject constructor(
    @ApplicationContext private val appCtx: Context,
    private val api: WebApi,
    private val store: WebRemoteStore,
) {
    data class Status(
        val running: Boolean = false,
        /** Shown once per start; the browser keeps it in localStorage. */
        val token: String? = null,
        val port: Int = WebServer.DEFAULT_PORT,
        val lanIp: String? = null,
        val autoStopEnabled: Boolean = true,
        /** ms until auto-stop; null when auto-stop is off or the server is off. */
        val remainingMs: Long? = null,
        /** Cumulative 401s since the current start (Part B adds 429s beside it). */
        val failed401: Int = 0,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _status = MutableStateFlow(Status())
    val status: StateFlow<Status> = _status.asStateFlow()

    @Volatile private var server: WebServer? = null
    @Volatile private var token: String? = null
    private val counters = AuthCounters()
    private val inactivity = InactivityTracker({ SystemClock.elapsedRealtime() })
    private var watchJob: Job? = null
    private var lastShownMinute: Long = -1L

    fun currentToken(): String? = token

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

    /** Start the server + foreground service. Idempotent. Rotates the token. */
    fun start() {
        if (server?.isRunning() == true) return
        scope.launch {
            val t = newToken()
            token = t
            counters.unauthorized.set(0)
            inactivity.markActive()
            lastShownMinute = -1L
            val router = Router(
                auth = TokenValidator { token },
                // Successful auth ONLY resets the idle clock (Part A decision:
                // 401s, unauthenticated hits and bare TCP connects never do).
                onAuthSuccess = {
                    inactivity.markActive()
                    refreshRemaining()
                },
                onAuthDenied = {
                    counters.unauthorized.incrementAndGet()
                    publish()
                },
                handler = api,
                static = object : StaticFiles {
                    override fun indexHtml(): ByteArray? = assetBytes("index.html")
                    override fun font(name: String): ByteArray? = assetBytes("fonts/$name")
                },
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

    /** Stop everything and burn the token. Idempotent and immediate. */
    fun stop() {
        watchJob?.cancel()
        watchJob = null
        token = null
        runCatching { server?.stop() }
        server = null
        _status.value = Status(
            running = false,
            autoStopEnabled = store.autoStopEnabled,
            failed401 = counters.failed401(),
        )
        runCatching {
            appCtx.stopService(Intent(appCtx, WebRemoteService::class.java))
        }
    }

    private suspend fun watchdog() {
        while (server?.isRunning() == true) {
            delay(WATCH_TICK_MS)
            if (server?.isRunning() != true) break
            val enabled = store.autoStopEnabled
            if (inactivity.expired(InactivityTracker.AUTO_STOP_MS, enabled)) {
                autoStopNow()
                break
            }
            // Remaining-time display refreshes at most once per minute.
            val minute = (inactivity.remainingMs(InactivityTracker.AUTO_STOP_MS, enabled)
                ?: -1L) / 60_000L
            if (minute != lastShownMinute) {
                lastShownMinute = minute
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
        _status.value = cur.copy(
            running = server?.isRunning() == true,
            token = token,
            lanIp = lanIp ?: cur.lanIp,
            autoStopEnabled = enabled,
            remainingMs = if (server?.isRunning() == true) {
                inactivity.remainingMs(InactivityTracker.AUTO_STOP_MS, enabled)
            } else {
                null
            },
            failed401 = counters.failed401(),
        )
        if (full) lastShownMinute = (inactivity.remainingMs(
            InactivityTracker.AUTO_STOP_MS,
            enabled,
        ) ?: -1L) / 60_000L
    }

    private fun newToken(): String {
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
