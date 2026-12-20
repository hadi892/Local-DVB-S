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


## Additional HLS candidate discovered

A second Guernsey amateur-radio page, linked from the QO-100 DATV page, publishes this HLS playlist URL:

`http://78.111.199.61/stream.m3u8`

Source page: https://lebs.org.uk/qo-100-live-datv-video/ (the playlist URL is printed directly on the page).

This is a more convenient candidate for Android than SRT because HLS can be opened by a compatible media player. However, the page does not publish the playlist bitrate, resolution, audio presence, current availability, or whether the playlist remains live. The endpoint itself could not be independently inspected during this assessment. It is therefore a **candidate only**, not a verified low-data stream. Do not assume it is 16 kbit/s.

Other public QO-100 options:

- OE6VAG provides a browser HLS receiver, but it is on-demand and uses a remote DVB-S/S2 receiver plus FFmpeg/HLS processing. No 16 kbit/s rendition is documented.
- BATC's public wideband monitor is a spectrum/chat monitor, not a confirmed 16 kbit/s video feed.
- The SRT endpoint above remains another candidate, but it is not a low-rate feed by specification.

## Android tablet-wide session guard

The Android player now uses `TrafficStats.getTotalRxBytes()` as a best-effort estimate of all received bytes across the tablet interfaces from the start of playback. It stops playback when the session delta reaches 10 MiB. This is broader than an app-UID counter, but it is not a strict mobile-plan quota: other apps' traffic is included, counters may be unavailable/reset, and the change is not yet build/device tested. The 10 MiB guard only stops this app's playback; it cannot stop other apps' background data.

## Next validation step — manifest-only probe

The published candidate `http://78.111.199.61/stream.m3u8` could not be independently retrieved by the research browser during the 2026-12-20 follow-up. Its current availability, advertised bandwidth, resolution, and audio declaration therefore remain unverified. Do not start playback solely on the assumption that it meets the 16 kbps target.

The safe next app-side check is an HTTP(S) manifest-only request with short connect/read timeouts and a strict response-byte ceiling. Parse only HLS playlist metadata (such as `BANDWIDTH`, `RESOLUTION`, audio rendition declarations, and segment references); do not fetch media segments during inspection. A manifest's advertised bandwidth is not proof of actual sustained bitrate. The app's current 10 MiB guard is based on device-wide received traffic, not app-only traffic, so unrelated background downloads can affect the reading and trigger the stop.
