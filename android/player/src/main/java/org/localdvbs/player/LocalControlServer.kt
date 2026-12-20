package org.localdvbs.player

import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Small in-app loopback API. It replaces the unlaunched Node.js status server
 * for Android builds and is intentionally reachable only from this device.
 */
class LocalControlServer {
    private val running = AtomicBoolean(false)
    @Volatile private var server: ServerSocket? = null
    @Volatile private var worker: Thread? = null

    @Synchronized
    fun start(): Boolean {
        if (running.get()) return true
        return try {
            val socket = ServerSocket(5000, 8, InetAddress.getByName("127.0.0.1"))
            server = socket
            running.set(true)
            worker = Thread({
                while (running.get()) {
                    try {
                        val client = socket.accept()
                        Thread({ handle(client) }, "local-api-client").start()
                    } catch (_: Exception) {
                        if (running.get()) stop()
                    }
                }
            }, "local-api-accept").apply { isDaemon = true; start() }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun handle(client: Socket) {
        client.use { connection ->
            try {
                connection.soTimeout = 3000
                val input = connection.getInputStream().bufferedReader(Charsets.US_ASCII)
                val requestLine = input.readLine() ?: return
                while (input.readLine()?.isNotEmpty() == true) { }
                val path = requestLine.split(" ").getOrNull(1)?.substringBefore("?") ?: "/"
                val body: String
                val code: Int
                if (path == "/health" || path == "/api/status") {
                    code = 200
                    body = """{"service":"Local-DVB-S","status":"ready","bind":"127.0.0.1","port":5000,"mode":"in-app-loopback-api","liveInputConnected":false,"transcoding":false,"note":"Local API is running; a real MPEG-TS source is still required for live playback."}"""
                } else {
                    code = 404
                    body = """{"error":"not_found","available":["/health","/api/status"]}"""
                }
                val bytes = body.toByteArray(Charsets.UTF_8)
                val reason = if (code == 200) "OK" else "Not Found"
                val header = "HTTP/1.1 $code $reason\r\nContent-Type: application/json; charset=utf-8\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\nCache-Control: no-store\r\n\r\n"
                connection.getOutputStream().apply {
                    write(header.toByteArray(Charsets.US_ASCII))
                    write(bytes)
                    flush()
                }
            } catch (_: Exception) {
                // A disconnected local client must not stop the API.
            }
        }
    }

    @Synchronized
    fun stop() {
        running.set(false)
        try { server?.close() } catch (_: Exception) { }
        server = null
        worker = null
    }

    fun isRunning(): Boolean = running.get()
}
