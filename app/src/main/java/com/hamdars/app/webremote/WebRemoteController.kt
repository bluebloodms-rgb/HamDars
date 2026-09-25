package com.hamdars.app.webremote

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import com.hamdars.app.HamdarsApp
import com.hamdars.app.R
import com.hamdars.app.service.PomodoroService
import dagger.hilt.android.qualifiers.ApplicationContext
import java.net.NetworkInterface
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
 * SPEC B lifecycle: passphrase-gated start, per-start memory-only sessions
 * (full trust reset), 30-minute auto-stop on inactivity (setting, default ON),
 * in-memory 401/429 counters. Fail-closed: an unreadable store or a missing
 * passphrase refuses to start — the server NEVER runs as "no passphrase".
 */
@Singleton
class WebRemoteController @Inject constructor(
    @ApplicationContext private val appCtx: Context,
    private val api: WebApi,
    private val passphraseStore: PassphraseStore,
) {
    data class Status(
        val running: Boolean = false,
        val port: Int = WebServer.DEFAULT_PORT,
        val lanIp: String? = null,
        val failedLogins: Int = 0,
        val unauth401: Int = 0,
        val limited429: Int = 0,
        val locked: Boolean = false,
        /** ms until auto-stop; null when auto-stop is off or server stopped. */
        val autoStopRemainingMs: Long? = null,
        val autoStopOn: Boolean = true,
        val hasPassphrase: Boolean = false,
        val storeBroken: Boolean = false,
        val error: String? = null,
    )

    companion object {
        const val AUTO_STOP_MS = 30 * 60 * 1000L
        private const val WATCHDOG_MS = 30_000L
        private const val UI_PREFS = "hamdars_webremote_ui"
        private const val KEY_AUTO_STOP = "auto_stop"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _status = MutableStateFlow(Status())
    val status: StateFlow<Status> = _status.asStateFlow()

    @Volatile private var server: WebServer? = null
    @Volatile private var auth: WebAuthSession? = null
    @Volatile private var watchdog: Job? = null

    private val uiPrefs get() =
        appCtx.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE)

    var autoStopOn: Boolean
        get() = uiPrefs.getBoolean(KEY_AUTO_STOP, true)
        set(v) { uiPrefs.edit().putBoolean(KEY_AUTO_STOP, v).apply() }

    /** Refresh the static screen state (passphrase presence, store health). */
    fun refresh() {
        val cur = _status.value
        if (cur.running) return
        try {
            val stored = passphraseStore.load()
            _status.value = cur.copy(
                hasPassphrase = stored != null, storeBroken = false,
                autoStopOn = autoStopOn, error = null,
            )
        } catch (e: StoreUnreadable) {
            _status.value = cur.copy(hasPassphrase = false, storeBroken = true)
        } catch (e: Exception) {
            _status.value = cur.copy(hasPassphrase = false, storeBroken = true)
        }
    }

    /** Set (or change) the passphrase: new salt, sessions invalidated via stop. */
    fun setPassphrase(raw: String) {
        val normalized = PassphraseAuth.normalize(raw)
        PassphraseAuth.validateLength(normalized)
        val salt = PassphraseAuth.newSalt()
        val hash = PassphraseAuth.hash(salt, normalized)
        passphraseStore.save(PassphraseAuth.toHex(salt), PassphraseAuth.toHex(hash))
        stop()
        refresh()
    }

    fun clearPassphrase() {
        passphraseStore.clear()
        stop()
        refresh()
    }

    /** Start the server + foreground service. Idempotent. Refuses fail-closed. */
    fun start() {
        if (server?.isRunning() == true) return
        scope.launch {
            val stored = try {
                passphraseStore.load()
            } catch (e: Exception) {
                _status.value = _status.value.copy(
                    running = false, storeBroken = true,
                    error = "خطای امنیتی؛ خواندن گذرواژه ممکن نشد",
                )
                return@launch
            }
            if (stored == null) {
                _status.value = _status.value.copy(
                    running = false, hasPassphrase = false,
                    error = "اول گذرواژه را تنظیم کن",
                )
                return@launch
            }
            val session = WebAuthSession(stored.saltHex, stored.hashHex, SystemClock::elapsedRealtime)
            val router = Router(
                auth = session,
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
                _status.value = _status.value.copy(running = false, error = "راه‌اندازی ممکن نشد")
                return@launch
            }
            server = srv
            auth = session
            _status.value = Status(
                running = true, lanIp = findLanIp(), hasPassphrase = true,
                autoStopOn = autoStopOn,
                autoStopRemainingMs = if (autoStopOn) AUTO_STOP_MS else null,
            )
            val intent = Intent(appCtx, WebRemoteService::class.java)
                .setAction(WebRemoteService.ACTION_START)
            if (Build.VERSION.SDK_INT >= 26) appCtx.startForegroundService(intent)
            else appCtx.startService(intent)
            watchdog?.cancel()
            watchdog = scope.launch { watch() }
        }
    }

    /** Stop everything: sessions burned (memory dropped), counters reset next start. */
    fun stop() {
        watchdog?.cancel()
        watchdog = null
        auth = null
        runCatching { server?.stop() }
        server = null
        runCatching {
            appCtx.stopService(Intent(appCtx, WebRemoteService::class.java))
        }
        _status.value = Status(hasPassphrase = _status.value.hasPassphrase, autoStopOn = autoStopOn)
    }

    fun assetBytes(path: String): ByteArray? = try {
        appCtx.assets.open("webremote/$path").use { it.readBytes() }
    } catch (e: Exception) {
        null
    }

    private suspend fun watch() {
        while (server?.isRunning() == true) {
            delay(WATCHDOG_MS)
            val a = auth ?: break
            val on = autoStopOn
            val remaining = (a.lastActivityMs + AUTO_STOP_MS - SystemClock.elapsedRealtime())
                .coerceAtLeast(0)
            _status.value = _status.value.copy(
                failedLogins = a.fails,
                unauth401 = a.unauth401,
                limited429 = a.limited429,
                locked = a.isLocked(),
                autoStopRemainingMs = if (on) remaining else null,
            )
            if (on && remaining <= 0) {
                stop()
                notifyExpired()
                break
            }
        }
    }

    private fun notifyExpired() {
        runCatching {
            val nm = appCtx.getSystemService(NotificationManager::class.java) ?: return
            val note = NotificationCompat.Builder(appCtx, HamdarsApp.CHANNEL_WEBREMOTE)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("کار با مرورگر خاموش شد")
                .setContentText("پس از ۳۰ دقیقه بی‌کار بودن، برای امنیت خاموش شد.")
                .setAutoCancel(true)
                .build()
            nm.notify(WebRemoteService.NOTIF_ID + 1, note)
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
}
