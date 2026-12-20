package org.localdvbs.player

import android.app.Activity
import android.net.Uri
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.net.TrafficStats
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
    private lateinit var videoLayout: VLCVideoLayout
    private lateinit var urlInput: EditText
    private lateinit var status: TextView
    private lateinit var dataUsage: TextView
    private val meterHandler = Handler(Looper.getMainLooper())
    private var rxStartBytes: Long = -1L
    private var rxStartTimeMs: Long = 0L
    private val maxSessionRxBytes = 10L * 1024L * 1024L
    private val meterTask = object : Runnable {
        override fun run() {
            updateDataUsage()
            meterHandler.postDelayed(this, 2000L)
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

        status = TextView(this).apply { text = "Stopped" }
        root.addView(status)

        dataUsage = TextView(this).apply {
            text = "Tablet-wide data received since playback started: not started"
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

        setContentView(root)

        playButton.setOnClickListener { startPlayback(urlInput.text.toString().trim()) }
        stopButton.setOnClickListener { stopPlayback() }
    }

    private fun startPlayback(url: String) {
        if (url.isBlank()) {
            status.text = "Enter an SRT URL"
            return
        }
        stopPlayback()
        try {
            val options = arrayListOf("--network-caching=250", "--live-caching=250")
            libVlc = LibVLC(this, options)
            mediaPlayer = MediaPlayer(libVlc).also { player ->
                player.attachViews(videoLayout, null, false, false)
                val media = Media(libVlc, Uri.parse(url))
                media.addOption(":network-caching=250")
                player.media = media
                media.release()
                player.play()
            }
            status.text = "Connecting to SRT stream…"
            startDataUsageMeter()
        } catch (e: Exception) {
            status.text = "Unable to start: ${e.message ?: "player error"}"
            stopPlayback()
        }
    }

    private fun startDataUsageMeter() {
        meterHandler.removeCallbacks(meterTask)
        rxStartBytes = TrafficStats.getTotalRxBytes()
        rxStartTimeMs = SystemClock.elapsedRealtime()
        if (rxStartBytes >= 0L) {
            dataUsage.text = "Tablet data received since playback started: 0.00 MB"
            meterHandler.postDelayed(meterTask, 2000L)
        } else {
            dataUsage.text = "Tablet traffic counter unavailable on this device"
        }
    }

    private fun updateDataUsage() {
        if (rxStartBytes < 0L) return
        val currentBytes = TrafficStats.getTotalRxBytes()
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
            "Tablet-wide received: %.2f MB (average %.1f kbps; stop threshold 10 MiB)",
            megabytes,
            averageKbps
        )
        if (receivedBytes >= maxSessionRxBytes) {
            rxStartBytes = -1L
            stopPlayback()
            status.text = "Stopped: 10 MB session data limit reached"
            dataUsage.text = String.format(
                java.util.Locale.US,
                "Session limit reached: %.2f MB received",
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
        super.onDestroy()
    }
}
