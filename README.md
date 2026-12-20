# Local-DVB-S

An offline-first software project for DVB-S signal-chain research and Android playback.

## Scope

This repository separates DVB-S baseband processing, I/Q adapters, and Android audio/video playback.

## Important physical limitation

Software alone cannot receive live Ku-band satellite RF. Live reception requires an RF antenna/front-end, frequency conversion, and digitization. A local Node.js server cannot replace that hardware.

## Android local Node.js service

The Android companion service scaffold is in [android/node-server](android/node-server/README.md). Its intended loopback endpoints are `http://127.0.0.1:5000/health` and `/api/status`. The current native Kotlin app does not yet embed a Node.js runtime, so the server file is not yet launched by the APK.

## Ultra-low-bandwidth audio + video

The most aggressive profile currently documented is [16 kbit/s audio + video](docs/LOW_BANDWIDTH_AV_16K.md), with [profile](config/stream-profile-16k-av.yaml) and [FFmpeg relay template](scripts/relay-16k-av.sh). It targets H.264 at 96x54 and 1 fps (4 kbit/s) plus mono AAC at 8 kbit/s, reserving 4 kbit/s for overhead.

This is an extremely poor-quality preview, not normal television. At a perfectly constant 16 kbit/s, usage is about 7.2 MB/hour or 5.184 GB for 30 days of continuous playback. Real traffic can be higher.

**Critical:** the stream must be transcoded before it reaches the tablet. Downloading a high-bitrate source to the tablet and transcoding locally does not reduce tablet internet use. The relay template needs a permitted real MPEG-TS source, an upstream host running FFmpeg, and a reachable authorized SRT destination. None of those end-to-end components is currently verified or running.

The earlier [24 kbit/s A/V profile](docs/LOW_BANDWIDTH_AV_24K.md) and [16 kbit/s audio-only profile](docs/LOW_BANDWIDTH_AUDIO_16K.md) remain available for comparison.

A public QO-100 SRT candidate and its limitations are documented in [QO-100 public SRT candidate](docs/QO100-PUBLIC-SRT-CANDIDATE.md). The [real live-input acceptance requirements](docs/REAL-LIVE-INPUT-REQUIREMENTS.md) must be satisfied before claiming live reception.

## Tablet data-usage meter

The Android player now displays an approximate per-session received-data counter using Android `TrafficStats` for the app UID, with an average receive rate. It is app-wide traffic, not a per-stream packet counter, and may be unavailable on some devices. This is intended to measure actual tablet-side usage during a session; it does not cap traffic or guarantee a 16 kbit/s stream. The meter change has been committed but the APK has not yet been built or device-tested.

## Public low-data source investigation

The source assessment now records an additional public QO-100 HLS playlist candidate (`http://78.111.199.61/stream.m3u8`) found on the GU6EFB page. Its bitrate, audio/video contents and current availability remain unverified; it is not claimed to be a 16 kbit/s feed. See [the low-data source assessment](docs/LOW_DATA_SOURCE_ASSESSMENT.md).

The Android player also has a best-effort tablet-wide received-byte session guard that stops playback at 10 MiB. It includes other tablet traffic during the session and does not block background traffic from other apps. This change is committed but not yet build/device tested.
