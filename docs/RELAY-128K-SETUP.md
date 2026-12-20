# Running the 128 kb/s relay

## What this component does

`scripts/relay-128k.sh` accepts an already-decoded MPEG-TS source and re-encodes its first video and audio streams for a low-bandwidth SRT link.

It does **not** receive satellite RF, tune Ku-band, demodulate DVB-S/S2, or generate genuine I/Q.

## Remote host requirements

- Linux/macOS shell with Bash.
- FFmpeg built with `libx264`, AAC encoding, MPEG-TS muxing, and SRT protocol support.
- A real, authorized MPEG-TS input from a DVB-S/S2 receiver/decoder.
- Network reachability from the remote host to the tablet's SRT listener.

## Start

On the tablet/player side, configure an SRT listener on port 9000 and make its reachable address available to the remote host. Then, on the remote host:

```bash
chmod +x scripts/relay-128k.sh
./scripts/relay-128k.sh /path/to/authorized-input.ts 'srt://TABLET_IP:9000?mode=caller&latency=120'
```

Replace `TABLET_IP` with the tablet's reachable LAN/VPN address. Do not expose the listener directly to the public internet without appropriate network security.

## Bitrate accounting

The script targets 80 kb/s H.264 video and 24 kb/s AAC audio. This leaves nominal headroom below 128 kb/s for MPEG-TS and network overhead, but does not mathematically guarantee a 128 kb/s wire-rate ceiling. Measure actual traffic at the network interface. If it exceeds the limit, reduce video/audio rates or use a transport-level rate limiter.

At a continuous 128 kb/s, the theoretical data volume is about 57.6 MB per hour (decimal), excluding additional overhead.

## Pause and stop

Stopping the FFmpeg process stops media transmission. A player pause command alone does not necessarily stop a remote FFmpeg process; a control channel or process supervisor is needed for remote pause/resume.

## Current status

This is a relay script and setup guide only. It has not been run against a live satellite receiver or tested against a reachable tablet. A real MPEG-TS input and a reachable SRT listener are still required.
