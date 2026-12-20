# Local-DVB-S

An offline-first software project for DVB-S signal-chain research and Android playback.

## Scope

This repository separates three distinct stages:

1. DVB-S baseband generation and decoding — software implementation of DVB-S framing, coding, modulation, and receiver processing.
2. I/Q transport — an adapter interface for complex-sample streaming from a compatible source, including a RadioServer client.
3. Android playback — a separate Android-facing layer for MPEG-TS audio/video playback.

## Important physical limitation

Software can generate and process I/Q samples, but it cannot receive live Ku-band satellite RF by itself. Live reception requires a physical RF antenna/front-end, frequency conversion, and digitization. A software test source is not a real satellite signal.

## Development status

This repository is being initialized. DVB-S and DVB-S2 support will be documented separately and only claimed when implemented and validated. DVB-S2 requires its own LDPC/BCH and physical-layer framing implementation; DVB-S support must not be presented as DVB-S2.

## Planned architecture

- internal/dvbs/ — DVB-S baseband primitives and tests.
- internal/iq/ — I/Q source interfaces and adapters.
- android/ — Android playback integration (planned).

## Build and validation

Build instructions and conformance tests will be added with the first verified implementation. No synthetic I/Q or prerecorded samples will be described as live RF reception.

## Live amateur-TV receiver integration

The Android player includes an in-app entry point to the public OE6VAG QO-100 DATV receiver:
https://oe6vag.net/qo100/receiver.html

This is a real remote RF reception chain (QO-100 → LNB → MiniTiouner Pro TS2 → Longmynd → MPEG-TS → H.264/AAC HLS → HTTPS → Android WebView). The user starts a receiver session and selects an active DATV carrier in the receiver page. It is not a conventional satellite-TV service and it is not a raw MPEG-TS endpoint exposed to this app.

The public receiver is on-demand, one visitor at a time, requires human verification, warms up for about 90 seconds, and has a 60-minute maximum session. Live content depends on amateur stations being active.

The separate LibVLC SRT player remains available for a future authorized SRT/MPEG-TS endpoint. No stream URL, credentials, or continuous availability are assumed.

## Selected ultra-low-bandwidth mode: 24 kbit/s audio + video

The selected design target is 24 kbit/s total traffic with both picture and sound. See [the 24 kbit/s audio/video relay design](docs/LOW_BANDWIDTH_AV_24K.md), [the relay script](scripts/relay-24k-av.sh), and [the profile](config/stream-profile-24k-av.yaml).

The initial encoding target is H.264 video at 10 kbit/s (160x90, 2 fps) plus AAC mono audio at 10 kbit/s. This is a very poor-quality preview, not normal TV. The 24 kbit/s total is a target, not a measured or enforced wire-rate cap. It requires a real MPEG-TS input containing both audio and video on a remote host; the public OE6VAG HLS page has not been verified as such an input.

The earlier 16 kbit/s audio-only design remains documented for reference.\n\nA researched but not yet tested public QO-100 SRT candidate is documented in [QO-100 public SRT candidate](docs/QO100-PUBLIC-SRT-CANDIDATE.md). The free-host deployment blueprint is in [FREE-RELAY-HOST-DEPLOYMENT.md](docs/FREE-RELAY-HOST-DEPLOYMENT.md). It is a shared receiver with short control slots; its source bitrate is not 24 kbit/s, and a remote relay is still required.\n\nBefore connecting any source, follow [the real live-input acceptance requirements](docs/REAL-LIVE-INPUT-REQUIREMENTS.md). No live MPEG-TS endpoint or remote relay host is currently verified.
