# Android SRT / MPEG-TS player

This module is the tablet-side playback layer for the low-bitrate relay.

## Playback engine

The player uses LibVLC Android because the incoming URL is SRT carrying MPEG-TS. Android Media3/ExoPlayer does not provide built-in SRT transport support.

## Integration status

The Kotlin activity below is a minimal integration example. It is not yet a complete Gradle Android application and has not been built or tested on the Galaxy Tab A9+.

## Dependency

Add the LibVLC Android artifact to the Android app module, using a version verified against the project's Android Gradle Plugin and target SDK. Check the current official VideoLAN Android documentation before pinning a release:
https://code.videolan.org/videolan/libvlc-android

## Network

- Use a reachable SRT listener URL, for example `srt://192.168.1.20:9000?mode=listener&latency=120`.
- For a remote sender, use a private VPN or trusted network rather than exposing an unauthenticated listener publicly.
- SRT playback consumes data while playing. At a sustained 128 kbit/s, expect about 57.6 MB/hour plus overhead.
- Pause in the player may buffer or pause decoding without stopping the sender. To stop network usage, stop/release the media player or implement a remote pause control.

## Limitation

This player decodes a compressed MPEG-TS stream. It does not receive satellite RF, generate I/Q, or perform DVB-S/S2 demodulation.
