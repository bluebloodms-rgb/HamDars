package com.hamdars.app.webremote

import java.io.ByteArrayOutputStream
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/**
 * Minimal embedded HTTP/1.1 server (port 51216) for the web remote.
 * Zero dependencies: plain [ServerSocket] + a hand-rolled request reader.
 * BUG-018: the socket binds to 127.0.0.1 only — a PC connects through
 * `adb reverse tcp:<port> tcp:<port>`, never over Wi‑Fi.
 * One connection per task, `Connection: close`, capped headers/body.
 */
class WebServer(
    val port: Int,
    private val router: Router,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val pool = Executors.newCachedThreadPool()
    private val running = AtomicBoolean(false)

    @Volatile private var socket: ServerSocket? = null

    companion object {
        const val DEFAULT_PORT = 51216
        private const val MAX_HEADER_BYTES = 64 * 1024
        private const val MAX_BODY_BYTES = 2 * 1024 * 1024
    }

    fun start() {
        if (!running.compareAndSet(false, true)) return
        // BUG-018 / PD-005: bind to loopback ONLY — never the wildcard address.
        // The destructive /api surface must be unreachable from the LAN; the
        // PC workflow is `adb reverse tcp:51216 tcp:51216`, which tunnels the
        // phone's loopback to the host's loopback without any network exposure.
        val srv = ServerSocket().also { s ->
            s.bind(java.net.InetSocketAddress(java.net.InetAddress.getByName("127.0.0.1"), port))
            socket = s
        }
        scope.launch {
            while (running.get()) {
                try {
                    val conn = srv.accept()
                    pool.execute { serve(conn) }
                } catch (e: Exception) {
                    if (!running.get()) break
                }
            }
        }
    }

    fun stop() {
        if (!running.compareAndSet(true, false)) return
        runCatching { socket?.close() }
        pool.shutdownNow()
        scope.cancel()
    }

    fun isRunning(): Boolean = running.get()

    private fun serve(conn: Socket) {
        try {
            conn.soTimeout = 10_000
            val input = conn.getInputStream()
            val head = readHead(input) ?: run { conn.close(); return }
            val (method, path, headers) = head
            val contentLength = headers["content-length"]?.toIntOrNull()?.coerceIn(0, MAX_BODY_BYTES) ?: 0
            val body = if (contentLength > 0) readExact(input, contentLength) else ByteArray(0)
            val resp = runBlocking {
                router.route(method, path, headers, body.toString(Charsets.UTF_8))
            }
            writeResponse(conn, resp)
        } catch (e: Exception) {
            runCatching { writeResponse(conn, plain(400, "bad request")) }
        } finally {
            runCatching { conn.close() }
        }
    }

    private data class Head(val method: String, val path: String, val headers: Map<String, String>)

    private fun readHead(input: java.io.InputStream): Head? {
        val buf = ByteArrayOutputStream()
        val tail = byteArrayOf('\r'.code.toByte(), '\n'.code.toByte(), '\r'.code.toByte(), '\n'.code.toByte())
        while (buf.size() < MAX_HEADER_BYTES) {
            val b = input.read()
            if (b < 0) return null
            buf.write(b)
            val n = buf.size()
            if (n >= 4) {
                val bytes = buf.toByteArray()
                if (bytes[n - 4] == tail[0] && bytes[n - 3] == tail[1] &&
                    bytes[n - 2] == tail[2] && bytes[n - 1] == tail[3]
                ) {
                    break
                }
            }
        }
        val text = buf.toString("UTF-8")
        val lines = text.split("\r\n")
        if (lines.isEmpty()) return null
        val requestLine = lines[0].split(" ")
        if (requestLine.size < 2) return null
        val headers = mutableMapOf<String, String>()
        for (line in lines.drop(1)) {
            if (line.isEmpty()) break
            val i = line.indexOf(':')
            if (i > 0) headers[line.substring(0, i).trim().lowercase()] = line.substring(i + 1).trim()
        }
        return Head(requestLine[0], requestLine[1], headers)
    }

    private fun readExact(input: java.io.InputStream, n: Int): ByteArray {
        val out = ByteArrayOutputStream(n.coerceAtMost(65536))
        val tmp = ByteArray(8192)
        var left = n
        while (left > 0) {
            val r = input.read(tmp, 0, minOf(tmp.size, left))
            if (r < 0) break
            out.write(tmp, 0, r)
            left -= r
        }
        return out.toByteArray()
    }

    private fun plain(status: Int, text: String): HttpResponse =
        HttpResponse(status, "text/plain; charset=utf-8", text.toByteArray())

    private fun writeResponse(conn: Socket, resp: HttpResponse) {
        val out = conn.getOutputStream()
        val head = StringBuilder()
        head.append("HTTP/1.1 ${resp.status} ${reason(resp.status)}\r\n")
        head.append("Content-Type: ${resp.contentType}\r\n")
        head.append("Content-Length: ${resp.bytes.size}\r\n")
        if (resp.fileName != null) {
            head.append("Content-Disposition: attachment; filename=\"${resp.fileName}\"\r\n")
        }
        head.append("Connection: close\r\n")
        head.append("Cache-Control: no-store\r\n")
        head.append("\r\n")
        out.write(head.toString().toByteArray())
        out.write(resp.bytes)
        out.flush()
    }

    private fun reason(status: Int): String = when (status) {
        200 -> "OK"
        400 -> "Bad Request"
        401 -> "Unauthorized"
        404 -> "Not Found"
        405 -> "Method Not Allowed"
        429 -> "Too Many Requests"
        500 -> "Internal Server Error"
        else -> "OK"
    }
}
