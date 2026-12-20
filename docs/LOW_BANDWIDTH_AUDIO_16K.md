# 16 kbit/s audio-only relay

## Selected mode

The selected design target is **16 kbit/s total network traffic**, with audio only. Video is disabled because a continuous live picture at this total rate would be too poor to be a useful TV service.

At a truly constant 16 kbit/s, theoretical data use is approximately:

- 7.2 MB per hour (decimal units)
- 72 MB per 10 hours
- 5.18 GB per 30 days of continuous streaming

These figures exclude additional network overhead and are not a prediction of the actual relay.

## Proposed allocation

- AAC-LC mono audio elementary stream: 8 kbit/s.
- Remaining nominal budget: 8 kbit/s for MPEG-TS, SRT, IP and link overhead.

8 kbit/s AAC is very low quality. The actual wire rate may exceed 16 kbit/s because mux and network overhead are variable. The profile and script do **not** impose a hard total-bandwidth limit. Measure the actual traffic at the relay/network boundary before treating 16 kbit/s as achieved.

## Data path

A remote site needs a real, authorized DVB-S/S2 receiver and decoder that outputs MPEG-TS with an audio stream:

Real satellite RF receiver → MPEG-TS input → FFmpeg audio-only transcode → SRT → Android player.

The tablet does not receive raw I/Q and does not perform Ku-band tuning or DVB-S/S2 demodulation.

## Important OE6VAG limitation

The public QO-100 page embedded in the Android app is an operator-controlled HLS web interface. This project has not verified an authorized raw MPEG-TS or audio-only input URL from that service. Therefore this relay script cannot currently be connected directly to OE6VAG. It requires a separate real MPEG-TS input on a remote host.

## Start and stop

On a remote host that already has FFmpeg and a real MPEG-TS input:

```bash
./scripts/relay-16k-audio.sh INPUT_MPEGTS 'srt://TABLET_IP:9000?mode=caller'
```

Stopping the process stops media transmission. The destination must be reachable from the relay host; a tablet behind carrier-grade NAT or a firewall may not be reachable directly.

## Status

This commit adds a configuration and relay script only. It does not provision a server, create a satellite receiver, expose an OE6VAG stream, verify a 16 kbit/s wire rate, or provide a built APK.
