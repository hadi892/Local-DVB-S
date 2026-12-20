package org.localdvbs.player

import android.os.Handler
import android.os.Looper
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.ServerSocket
import java.net.URL
import java.util.Base64
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Loopback HLS proxy for simple MPEG-TS media playlists.
 * Counts upstream manifest/segment bytes and never forwards more than the budget.
 * Complex playlists (encryption, fMP4 maps, byte ranges, master playlists) are rejected.
 */
class HlsByteBudgetProxy(
    private val byteLimit: Long,
    private val onLimitReached: () -> Unit,
    private val onError: (String) -> Unit
) {
    private val running = AtomicBoolean(false)
    private val received = AtomicLong(0L)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var server: ServerSocket? = null
    private var acceptThread: Thread? = null

    fun start(): String {
        if (!running.compareAndSet(false, true)) throw IllegalStateException("Proxy already running")
        try {
            server = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
            acceptThread = Thread {
                while (running.get()) {
                    try {
                        val socket = server?.accept() ?: break
                        Thread { handle(socket) }.start()
                    } catch (_: Exception) {
                        if (running.get()) mainHandler.post { onError("Local HLS proxy stopped unexpectedly") }
                    }
                }
            }.apply { name = "HLS-budget-accept"; start() }
            return "http://127.0.0.1:${server!!.localPort}/playlist?u=${encodeUrlBase64Placeholder()}"
        } catch (e: Exception) {
            stop()
            throw e
        }
    }

    private var sourceUrl: String? = null

    fun start(source: String, ignored: Unit = Unit): String {
        sourceUrl = source
        return start()
    }

    private fun encodeUrlBase64Placeholder(): String {
        val source = sourceUrl ?: throw IllegalStateException("Missing HLS source URL")
        return Base64.getUrlEncoder().withoutPadding().encodeToString(source.toByteArray(Charsets.UTF_8))
    }

    private fun handle(socket: java.net.Socket) {
        socket.use { client ->
            try {
                client.soTimeout = 10000
                val reader = BufferedReader(InputStreamReader(client.getInputStream(), Charsets.US_ASCII))
                val request = reader.readLine() ?: return
                while (reader.readLine()?.isNotEmpty() == true) { }
                val path = request.split(" ").getOrNull(1) ?: return
                val token = path.substringAfter("?u=", "")
                if (token.isBlank()) {
                    respond(client, 400, "Bad Request", "Missing URL")
                    return
                }
                val upstream = String(Base64.getUrlDecoder().decode(token), Charsets.UTF_8)
                if (!upstream.startsWith("http://") && !upstream.startsWith("https://")) {
                    respond(client, 400, "Bad Request", "Only HTTP(S) sources are supported")
                    return
                }
                fetchAndForward(client, upstream)
            } catch (e: Exception) {
                if (running.get()) mainHandler.post { onError(e.message ?: "HLS proxy error") }
            }
        }
    }

    @Synchronized
    private fun fetchAndForward(client: java.net.Socket, source: String) {
        if (received.get() >= byteLimit) {
            triggerLimit()
            respond(client, 429, "Budget Reached", "Session data budget reached")
            return
        }
        val connection = (URL(source).openConnection() as HttpURLConnection).apply {
            connectTimeout = 7000
            readTimeout = 10000
            instanceFollowRedirects = true
            setRequestProperty("Accept-Encoding", "identity")
            setRequestProperty("User-Agent", "Local-DVB-S/0.1")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                respond(client, code, "Upstream Error", "HTTP $code")
                return
            }
            val isPlaylist = source.substringBefore("?").substringAfterLast("/").endsWith(".m3u8", true) ||
                connection.contentType?.contains("mpegurl", true) == true
            if (isPlaylist) {
                val remainingBudget = byteLimit - received.get()
                if (remainingBudget <= 0L) {
                    triggerLimit()
                    respond(client, 429, "Budget Reached", "Session data budget reached")
                    return
                }
                val manifestReadLimit = minOf(65536L, remainingBudget).toInt()
                val bytes = readBounded(connection.inputStream, manifestReadLimit)
                if (!account(bytes.size.toLong())) return
                if (manifestReadLimit < 65536 && bytes.size >= manifestReadLimit) {
                    triggerLimit()
                    return
                }
                val text = bytes.toString(Charsets.UTF_8)
                if (text.contains("#EXT-X-STREAM-INF:")) {
                    val lines = text.lines()
                    val variants = mutableListOf<Pair<Long, String>>()
                    for (index in lines.indices) {
                        val line = lines[index].trim()
                        if (!line.startsWith("#EXT-X-STREAM-INF:")) continue
                        val bandwidth = Regex("""(?:^|,)BANDWIDTH=(\\d+)""").find(line)?.groupValues?.get(1)?.toLongOrNull() ?: continue
                        val variantLine = lines.drop(index + 1).firstOrNull { it.isNotBlank() && !it.trim().startsWith("#") }?.trim() ?: continue
                        variants.add(bandwidth to URL(URL(source), variantLine).toString())
                    }
                    val selected = variants.filter { it.first <= 16_000L }.minByOrNull { it.first }
                    if (selected == null) {
                        respond(client, 415, "No Low-Bitrate Variant", "No HLS variant declares BANDWIDTH at or below 16000 bps. Playback was not started.")
                        return
                    }
                    fetchAndForward(client, selected.second)
                    return
                }
                val rewritten = rewriteMediaPlaylist(text, source)
                val body = rewritten.toByteArray(Charsets.UTF_8)
                val out = client.getOutputStream()
                out.write(("HTTP/1.0 200 OK\r\nContent-Type: application/vnd.apple.mpegurl\r\nConnection: close\r\n\r\n").toByteArray(Charsets.US_ASCII))
                out.write(body)
                out.flush()
            } else {
                val out = client.getOutputStream()
                out.write(("HTTP/1.0 200 OK\r\nContent-Type: ${connection.contentType ?: "video/mp2t"}\r\nConnection: close\r\n\r\n").toByteArray(Charsets.US_ASCII))
                val input = connection.inputStream
                val buffer = ByteArray(4096)
                while (running.get()) {
                    val remaining = byteLimit - received.get()
                    if (remaining <= 0L) {
                        triggerLimit()
                        break
                    }
                    val count = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                    if (count < 0) break
                    if (count == 0) continue
                    received.addAndGet(count.toLong())
                    out.write(buffer, 0, count)
                    out.flush()
                    if (received.get() >= byteLimit) {
                        triggerLimit()
                        break
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun rewriteMediaPlaylist(text: String, base: String): String {
        if (!text.trimStart().startsWith("#EXTM3U")) throw IllegalStateException("Upstream response is not HLS")
        val unsupported = listOf("#EXT-X-STREAM-INF", "#EXT-X-MEDIA:", "#EXT-X-KEY:", "#EXT-X-MAP:", "#EXT-X-BYTERANGE", "#EXT-X-I-FRAME-STREAM-INF")
        if (unsupported.any { text.contains(it) }) {
            throw IllegalStateException("This strict byte-limited mode supports simple TS media playlists only; encrypted, master, fMP4 and byte-range HLS are blocked.")
        }
        return text.lineSequence().joinToString("\n") { line ->
            val item = line.trim()
            if (item.isEmpty() || item.startsWith("#")) line
            else {
                val absolute = URL(URL(base), item).toString()
                val encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(absolute.toByteArray(Charsets.UTF_8))
                "http://127.0.0.1:${server!!.localPort}/segment?u=$encoded"
            }
        }
    }

    private fun readBounded(input: java.io.InputStream, max: Int): ByteArray {
        input.use {
            val out = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(2048)
            var total = 0
            while (total < max) {
                val count = it.read(buffer, 0, minOf(buffer.size, max - total))
                if (count <= 0) break
                out.write(buffer, 0, count)
                total += count
            }
            return out.toByteArray()
        }
    }

    private fun account(count: Long): Boolean {
        val total = received.addAndGet(count)
        if (total > byteLimit) {
            received.addAndGet(-count)
            triggerLimit()
            return false
        }
        if (total >= byteLimit) triggerLimit()
        return true
    }

    private fun triggerLimit() {
        if (running.compareAndSet(true, false)) {
            mainHandler.post { onLimitReached() }
            try { server?.close() } catch (_: Exception) { }
        }
    }

    private fun respond(client: java.net.Socket, code: Int, reason: String, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val out = client.getOutputStream()
        out.write(("HTTP/1.0 $code $reason\r\nContent-Type: text/plain; charset=utf-8\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n").toByteArray(Charsets.US_ASCII))
        out.write(bytes)
        out.flush()
    }

    fun bytesReceived(): Long = received.get()

    fun stop() {
        running.set(false)
        try { server?.close() } catch (_: Exception) { }
        server = null
    }
}
