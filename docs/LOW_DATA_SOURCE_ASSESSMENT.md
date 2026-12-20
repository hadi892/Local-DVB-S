# Low-data live source assessment

Checked 2026-12-20.

## QO-100 public sources found

### GU6EFB / G8KOE shared receiver

The operator page publishes an SRT receiver endpoint:

`srt://g8koe.ddns.net:8890?streamid=read:qo100`

It also documents a browser tuning/control page and a shared single-tuner slot system. The published page describes selecting an active DATV carrier and receiving it in an SRT-capable player.

Source: https://lebs.org.uk/qo-100-live-datv-video/

**Not established by the public page:** a 16 kbit/s output profile, a low-bitrate rendition, an SRT bitrate cap, or permission/availability for an independent transcoding relay. The endpoint must be treated as an unverified, potentially high-bitrate input until measured.

### OE6VAG public receiver

The documented path is QO-100 RF → dish/LNB → MiniTiouner Pro TS2 → Longmynd → MPEG-TS → FFmpeg/VAAPI → HLS/HTTPS browser playback.

Source: https://oe6vag.net/qo-100-ground-station/

This is a browser-oriented receiver interface; it does not document a 16 kbit/s rendition or a public raw MPEG-TS feed for this project.

## Consequence for tablet data use

The tablet must not open either high-bitrate source directly if the data budget is the priority. A low-rate profile only saves tablet data if encoding happens upstream, before the media reaches the tablet.

The Android app's `127.0.0.1:5000` Node.js service is local to the tablet. It can provide controls/status but cannot act as an upstream relay for a public satellite source. Downloading the original stream to the tablet and transcoding locally does not reduce the incoming data volume.

## Selected delivery policy

- Keep the 16 kbit/s A/V profile as the target.
- No autoplay and no background playback.
- Connect only after the user presses Play.
- Stop the media connection immediately on Stop or app exit.
- No prefetching, thumbnails, periodic stream polling, or automatic reconnect.
- Measure actual received bytes during a timed session before estimating data use.

## Current status / blocker

No verified upstream host, low-bitrate public rendition, or authorized 16 kbit/s live MPEG-TS endpoint has been identified. Do not mark the 16 kbit/s live QO-100 path as operational until an upstream encoder and end-to-end measurement exist.
