# 24 kbit/s audio + video relay

## Selected mode

The selected design target is **24 kbit/s total network traffic**, with both picture and sound enabled.

At a truly constant 24 kbit/s, theoretical data use is:

- 10.8 MB per hour (decimal units)
- 108 MB per 10 hours
- 259.2 MB per 24 hours
- 7.776 GB per 30 days of continuous streaming

These are arithmetic estimates before additional overhead, not measured usage.

## Initial encoder allocation

- H.264 video: 10 kbit/s, 160x90, 2 frames/s.
- AAC-LC mono audio: 10 kbit/s, 16 kHz.
- Nominal remaining budget: 4 kbit/s for MPEG-TS, SRT and IP overhead.

This is an extremely constrained preview. The image will be tiny, low-motion and heavily compressed; it is not normal television quality. Audio will also be low quality.

The 4 kbit/s overhead allowance may be insufficient. The FFmpeg command sets elementary-stream encoder targets, not a hard cap on total network traffic. FFmpeg's documented bitrate controls set encoder rates; MPEG-TS muxing and network transport add further traffic. The actual wire rate must be measured at the network boundary before claiming that the 24 kbit/s target is met. See the [FFmpeg codec and format documentation](https://ffmpeg.org/ffmpeg-all.html).

## Data path

Real satellite RF receiver → authorized MPEG-TS with video and audio → FFmpeg H.264/AAC transcode → MPEG-TS over SRT → Android LibVLC player.

The tablet does not receive raw I/Q and does not perform Ku-band tuning or DVB-S/S2 demodulation.

## Important OE6VAG limitation

The public QO-100 page embedded in the Android app is an operator-controlled HLS web interface. This project has not verified an authorized raw MPEG-TS input URL from that service. Therefore this relay script cannot currently be connected directly to OE6VAG. It requires a separate real MPEG-TS input on a remote host.

## Start and stop

On a remote host with FFmpeg and a real MPEG-TS input containing both video and audio:

```bash
./scripts/relay-24k-av.sh INPUT_MPEGTS 'srt://TABLET_IP:9000?mode=caller'
```

Stopping the process stops media transmission. The destination must be reachable from the relay host; a tablet behind carrier-grade NAT or a firewall may not be reachable directly.

## Status

This commit adds a configuration and relay script only. It does not provision a remote server, create a satellite receiver, expose an OE6VAG stream, verify a 24 kbit/s wire rate, or provide a built APK.
