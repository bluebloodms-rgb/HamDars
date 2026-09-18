package com.hamdars.app.webremote

import android.content.Context
import android.content.Intent
import android.os.Build
import com.hamdars.app.service.PomodoroService
import dagger.hilt.android.qualifiers.ApplicationContext
import java.net.NetworkInterface
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Owns the web-remote lifecycle: per-start access token, embedded server,
 * and the foreground service that keeps it alive. The token lives only in
 * memory and dies with [stop]; nothing is persisted, logged, or backed up.
 */
@Singleton
class WebRemoteController @Inject constructor(
    @ApplicationContext private val appCtx: Context,
    private val api: WebApi,
) {
    data class Status(
        val running: Boolean = false,
        /** Shown once per start; the browser keeps it in localStorage. */
        val token: String? = null,
        val port: Int = WebServer.DEFAULT_PORT,
        val lanIp: String? = null,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _status = MutableStateFlow(Status())
    val status: StateFlow<Status> = _status.asStateFlow()

    @Volatile private var server: WebServer? = null
    @Volatile private var token: String? = null

    fun currentToken(): String? = token

    fun assetBytes(path: String): ByteArray? = try {
        appCtx.assets.open("webremote/$path").use { it.readBytes() }
    } catch (e: Exception) {
        null
    }

    /** Start the server + foreground service. Idempotent. */
    fun start() {
        if (server?.isRunning() == true) return
        scope.launch {
            val t = newToken()
            token = t
            val router = Router(
                tokenOf = { token },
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
            _status.value = Status(running = true, token = t, lanIp = findLanIp())
            val intent = Intent(appCtx, WebRemoteService::class.java)
                .setAction(WebRemoteService.ACTION_START)
            if (Build.VERSION.SDK_INT >= 26) appCtx.startForegroundService(intent)
            else appCtx.startService(intent)
        }
    }

    /** Stop everything and burn the token. Idempotent. */
    fun stop() {
        token = null
        runCatching { server?.stop() }
        server = null
        _status.value = Status(running = false)
        runCatching {
            appCtx.stopService(Intent(appCtx, WebRemoteService::class.java))
        }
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
}
