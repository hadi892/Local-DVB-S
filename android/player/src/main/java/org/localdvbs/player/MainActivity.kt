package org.localdvbs.player

import android.app.Activity
import android.net.Uri
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.net.TrafficStats
import java.net.HttpURLConnection
import java.net.URL
import android.os.SystemClock
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

/**
 * Minimal SRT/MPEG-TS playback activity.
 *
 * The remote FFmpeg relay should connect as SRT caller to this tablet's
 * reachable listener endpoint, e.g. srt://TABLET_LAN_IP:9000?mode=listener.
 *
 * This app only plays an already-decoded MPEG-TS stream. It is not a
 * satellite tuner or DVB-S/S2 demodulator.
 */
class MainActivity : Activity() {
    private var libVlc: LibVLC? = null
    private var mediaPlayer: MediaPlayer? = null
    private var hlsProxy: HlsByteBudgetProxy? = null
    private val localApiServer = LocalControlServer()
    private lateinit var videoLayout: VLCVideoLayout
    private lateinit var urlInput: EditText
    private lateinit var status: TextView
    private lateinit var dataUsage: TextView
    private val meterHandler = Handler(Looper.getMainLooper())
    private var rxStartBytes: Long = -1L
    private var rxStartTimeMs: Long = 0L
    private var inspectedHlsUrl: String? = null
    private var inspectedHlsPeakBps: Long? = null
    private var inspectedHlsSimpleMedia: Boolean = false
    private val maxDeclaredHlsBitrateBps = 16_000L
    private val maxSessionRxBytes = 10L * 1024L * 1024L
    private val meterPollIntervalMs = 500L
    private val meterTask = object : Runnable {
        override fun run() {
            updateDataUsage()
            meterHandler.postDelayed(this, meterPollIntervalMs)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12, 12, 12, 12)
        }

        urlInput = EditText(this).apply {
            hint = "srt://:9000?mode=listener&latency=120"
            setSingleLine(true)
            setText("srt://:9000?mode=listener&latency=120")
        }
        root.addView(urlInput, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val playButton = Button(this).apply { text = "Listen / Play" }
        val stopButton = Button(this).apply { text = "Stop" }
        controls.addView(playButton, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        controls.addView(stopButton, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(controls)

        val hlsCandidateButton = Button(this).apply {
            text = "Load public QO-100 HLS candidate"
            setOnClickListener {
                urlInput.setText("http://78.111.199.61/stream.m3u8")
                status.text = "Candidate loaded; bitrate and availability are unverified. Press Play only if you accept possible data use."
            }
        }
        root.addView(hlsCandidateButton, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        val dwEnglishButton = Button(this).apply {
            text = "Load DW English live HLS (inspect only)"
            setOnClickListener {
                urlInput.setText("https://dwamdstream102.akamaized.net/hls/live/2015525/dwstream102/master.m3u8")
                inspectedHlsUrl = null
                inspectedHlsPeakBps = null
                inspectedHlsSimpleMedia = false
                status.text = "DW English HLS URL loaded. Inspect playlist first; playback remains blocked unless the 16 kbps limit is verified."
            }
        }
        root.addView(dwEnglishButton, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        val inspectButton = Button(this).apply {
            text = "Inspect HLS playlist (manifest only)"
            setOnClickListener { inspectHlsManifest(urlInput.text.toString().trim()) }
        }
        root.addView(inspectButton, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        status = TextView(this).apply { text = "Stopped" }
        root.addView(status)

        dataUsage = TextView(this).apply {
            text = "App data received since playback started: not started"
        }
        root.addView(dataUsage)

        val liveReceiverButton = Button(this).apply {
            text = "Open live QO-100 amateur TV receiver"
            setOnClickListener {
                startActivity(Intent(this@MainActivity, QO100ReceiverActivity::class.java))
            }
        }
        root.addView(liveReceiverButton, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        videoLayout = VLCVideoLayout(this)
        root.addView(videoLayout, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        val localApiButton = Button(this).apply {
            text = "Check local API (127.0.0.1:5000)"
            setOnClickListener { checkLocalApi() }
        }
        root.addView(localApiButton, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        setContentView(root)
        val apiStarted = localApiServer.start()
        status.text = if (apiStarted) {
            "Local API ready: http://127.0.0.1:5000/health"
        } else {
            "Local API failed: port 5000 may already be in use."
        }

        playButton.setOnClickListener { startPlayback(urlInput.text.toString().trim()) }
        stopButton.setOnClickListener { stopPlayback() }
    }

    private fun checkLocalApi() {
        status.text = "Checking local API…"
        Thread {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL("http://127.0.0.1:5000/health").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 1500
                    readTimeout = 1500
                    requestMethod = "GET"
                }
                val code = connection.responseCode
                val response = connection.inputStream.bufferedReader().use { it.readText() }
                runOnUiThread {
                    status.text = if (code == 200 && response.contains("\"status\":\"ready\"")) {
                        "Local API connected: HTTP 200. Live TV input is not connected yet."
                    } else {
                        "Local API responded with HTTP $code."
                    }
                }
            } catch (e: Exception) {
                runOnUiThread { status.text = "Local API connection failed: ${e.message ?: "connection error"}" }
            } finally {
                connection?.disconnect()
            }
        }.start()
    }

    /** Fetches only the playlist, never media segments. */
    private fun inspectHlsManifest(url: String) {
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            status.text = "Manifest check requires an HTTP(S) .m3u8 URL"
            return
        }
        status.text = "Checking playlist only (maximum 64 KiB)…"
        Thread {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 4000
                    readTimeout = 4000
                    instanceFollowRedirects = true
                    setRequestProperty("Range", "bytes=0-65535")
                }
                val code = connection.responseCode
                if (code !in 200..299) throw IllegalStateException("HTTP $code")
                val bytes = connection.inputStream.use { input ->
                    val out = java.io.ByteArrayOutputStream()
                    val buffer = ByteArray(4096)
                    var total = 0
                    while (total < 65536) {
                        val count = input.read(buffer, 0, minOf(buffer.size, 65536 - total))
                        if (count <= 0) break
                        out.write(buffer, 0, count)
                        total += count
                    }
                    out.toByteArray()
                }
                val manifest = bytes.toString(Charsets.UTF_8)
                if (!manifest.trimStart().startsWith("#EXTM3U")) throw IllegalStateException("Response is not an HLS playlist")
                val lines = manifest.lines()
                val bandwidths = lines.filter { it.contains("BANDWIDTH=") }.mapNotNull { line ->
                    val start = line.indexOf("BANDWIDTH=") + 10
                    line.substring(start).takeWhile { it.isDigit() }.toLongOrNull()
                }
                val hasVariants = manifest.contains("#EXT-X-STREAM-INF:")
                val eligibleVariantBps = bandwidths.filter { it <= maxDeclaredHlsBitrateBps }.minOrNull()
                val selectedPeakBps = if (hasVariants) eligibleVariantBps else bandwidths.maxOrNull()
                val resolutions = lines.filter { it.contains("RESOLUTION=") }.mapNotNull { line ->
                    val start = line.indexOf("RESOLUTION=") + 11
                    line.substring(start).takeWhile { it.isDigit() || it == 'x' }.takeIf { it.contains("x") }
                }.distinct()
                val audioDeclared = lines.any { it.startsWith("#EXT-X-MEDIA:") && it.contains("TYPE=AUDIO") }
                val hasSegments = manifest.contains("#EXTINF:")
                val summary = buildString {
                    append("Playlist OK; read " + bytes.size + " bytes. ")
                    if (hasVariants && selectedPeakBps != null) append("Lowest variant within 16 kbps: " + selectedPeakBps + " bps. ")
                    else if (hasVariants && bandwidths.isNotEmpty()) append("Lowest declared variant: " + (bandwidths.minOrNull()!!) + " bps; none meet 16 kbps. ")
                    else if (bandwidths.isNotEmpty()) append("Declared bandwidth: " + bandwidths.maxOrNull() + " bps. ")
                    else append("No BANDWIDTH value published. ")
                    if (resolutions.isNotEmpty()) append("Resolution: " + resolutions.joinToString() + ". ")
                    if (audioDeclared) append("Separate audio rendition declared. ")
                    else append("Separate audio rendition not declared (audio may be muxed in TS). ")
                    append(if (hasVariants) "Master playlist." else if (hasSegments) "Media playlist; actual bitrate not established." else "Playlist type unclear.")
                    append(" Media segments were NOT downloaded.")
                }
                runOnUiThread {
                    inspectedHlsUrl = url
                    inspectedHlsPeakBps = selectedPeakBps
                    inspectedHlsSimpleMedia = hasSegments && !hasVariants
                    status.text = summary + if (inspectedHlsPeakBps != null && inspectedHlsPeakBps!! <= maxDeclaredHlsBitrateBps) {
                        " 16 kbps gate: PASS."
                    } else if (inspectedHlsPeakBps == null && inspectedHlsSimpleMedia) {
                        " Declared bitrate unknown; strict 10 MiB byte budget will apply, but 16 kbps rate is not verified."
                    } else {
                        " 16 kbps gate: BLOCKED; missing or above-limit declared bitrate, or unsupported playlist type."
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    inspectedHlsUrl = null
                    inspectedHlsPeakBps = null
                    inspectedHlsSimpleMedia = false
                    status.text = "Playlist check failed: " + (e.message ?: "network error") + ". No media segments were downloaded."
                }
            } finally {
                connection?.disconnect()
            }
        }.start()
    }

    private fun startPlayback(url: String) {
        if (url.isBlank()) {
            status.text = "Enter an SRT URL"
            return
        }
        val isHttpStream = url.startsWith("http://") || url.startsWith("https://")
        if (isHttpStream) {
            val checkedBps = inspectedHlsPeakBps
            if (inspectedHlsUrl != url || (checkedBps != null && checkedBps > maxDeclaredHlsBitrateBps) || (checkedBps == null && !inspectedHlsSimpleMedia)) {
                status.text = "Playback blocked: inspect this exact HLS URL first; it must declare a peak bitrate at or below 16 kbps. No stream was started."
                return
            }
        }
        stopPlayback()
        try {
            val playUrl = if (isHttpStream) {
                hlsProxy = HlsByteBudgetProxy(
                    maxSessionRxBytes,
                    onLimitReached = {
                        stopPlayback()
                        status.text = "Stopped: exact HLS upstream byte budget reached (10 MiB)"
                        dataUsage.text = "HLS proxy received exactly 10 MiB upstream; segment transfer was cut off."
                    },
                    onError = { message ->
                        stopPlayback()
                        status.text = "HLS proxy stopped: $message"
                    }
                )
                hlsProxy!!.start(url).also { meterHandler.removeCallbacks(meterTask); meterHandler.post(meterTask) }
            } else url
            val options = arrayListOf("--network-caching=250", "--live-caching=250")
            libVlc = LibVLC(this, options)
            mediaPlayer = MediaPlayer(libVlc).also { player ->
                player.attachViews(videoLayout, null, false, false)
                val media = Media(libVlc, Uri.parse(playUrl))
                media.addOption(":network-caching=250")
                player.media = media
                media.release()
                // Begin accounting before LibVLC opens the stream.
                if (isHttpStream) {
                    dataUsage.text = "HLS upstream bytes: 0.00 MB / 10 MiB hard body limit"
                } else {
                    startDataUsageMeter()
                }
                player.play()
            }
            status.text = "Connecting to stream…"
        } catch (e: Exception) {
            status.text = "Unable to start: ${e.message ?: "player error"}"
            stopPlayback()
        }
    }

    private fun startDataUsageMeter() {
        meterHandler.removeCallbacks(meterTask)
        rxStartBytes = TrafficStats.getUidRxBytes(android.os.Process.myUid())
        rxStartTimeMs = SystemClock.elapsedRealtime()
        if (rxStartBytes >= 0L) {
            dataUsage.text = "App data received since playback started: 0.00 MB"
            meterHandler.postDelayed(meterTask, meterPollIntervalMs)
        } else {
            dataUsage.text = "App traffic counter unavailable on this device"
        }
    }

    private fun updateDataUsage() {
        if (rxStartBytes < 0L) {
            val proxy = hlsProxy ?: return
            val bytes = proxy.bytesReceived()
            dataUsage.text = String.format(
                java.util.Locale.US,
                "HLS upstream body: %.2f MB / 10 MiB",
                bytes / 1_000_000.0
            )
            return
        }
        val currentBytes = TrafficStats.getUidRxBytes(android.os.Process.myUid())
        if (currentBytes < 0L) {
            dataUsage.text = "Tablet traffic counter unavailable on this device"
            return
        }
        val receivedBytes = (currentBytes - rxStartBytes).coerceAtLeast(0L)
        val elapsedSeconds = ((SystemClock.elapsedRealtime() - rxStartTimeMs).coerceAtLeast(1L)) / 1000.0
        val megabytes = receivedBytes / 1_000_000.0
        val averageKbps = receivedBytes * 8.0 / elapsedSeconds / 1000.0
        dataUsage.text = String.format(
            java.util.Locale.US,
            "This app received: %.2f MB (average %.1f kbps; stop threshold 10 MiB)",
            megabytes,
            averageKbps
        )
        if (receivedBytes >= maxSessionRxBytes) {
            rxStartBytes = -1L
            stopPlayback()
            status.text = "Stopped: 10 MiB app-data limit reached"
            dataUsage.text = String.format(
                java.util.Locale.US,
                "Session limit reached: %.2f MB received by this app",
                megabytes
            )
        }
    }

    private fun stopDataUsageMeter() {
        meterHandler.removeCallbacks(meterTask)
        updateDataUsage()
        rxStartBytes = -1L
    }

    private fun stopPlayback() {
        hlsProxy?.stop()
        hlsProxy = null
        stopDataUsageMeter()
        mediaPlayer?.let { player ->
            try {
                player.stop()
                player.detachViews()
                player.release()
            } catch (_: Exception) {
                // Release is best-effort during shutdown.
            }
        }
        mediaPlayer = null
        libVlc?.release()
        libVlc = null
        if (::status.isInitialized) status.text = "Stopped"
    }

    override fun onStop() {
        stopPlayback()
        super.onStop()
    }

    override fun onDestroy() {
        stopPlayback()
        localApiServer.stop()
        super.onDestroy()
    }
}
