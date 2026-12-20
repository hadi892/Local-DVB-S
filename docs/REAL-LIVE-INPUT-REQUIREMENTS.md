# Real live input: acceptance requirements

This document defines the next integration gate for the 24 kbit/s audio/video relay. It does not claim that a live source or server is currently available.

## Accepted source types

The relay can be adapted to an authorized source that FFmpeg can read, for example:

- A direct MPEG-TS over HTTP(S) URL.
- An HLS `.m3u8` playlist whose media segments are MPEG-TS.
- An SRT caller/listener endpoint carrying MPEG-TS.

An HLS playlist is not the same thing as a raw MPEG-TS URL. The playlist references segments; a player or FFmpeg must follow the playlist. Some HLS streams use fragmented MP4 rather than MPEG-TS, so the segment format must be checked.

## Required proof before connecting

A candidate source is accepted only when all of these are confirmed:

1. It is an authorized, reachable source (no guessed URLs, credentials, or bypasses).
2. It is genuinely live if live reception is required, not a prerecorded demo or test clip.
3. It contains at least one video stream and one audio stream.
4. The codecs and container can be read by the selected FFmpeg build.
5. The stream remains available long enough for a session.
6. Its actual network bitrate is measured. The 24 kbit/s encoder target is not a guaranteed 24 kbit/s wire-rate ceiling.

## QO-100 note

The public OE6VAG QO-100 receiver page is a browser-facing HLS receiver interface. It is not, by itself, a verified raw MPEG-TS or stable HLS media URL for this relay. Do not copy the webpage URL into the relay as though it were a media endpoint. A specific authorized media playlist or transport endpoint must be independently identified first.

The physical QO-100 receive chain also remains external: satellite RF reception, LNB/front-end, tuner/demodulator, and a computer/server that exports MPEG-TS. The Android app and this repository do not replace those components.

## Source handoff contract

When a source becomes available, record only the following non-secret information in the repository:

- Protocol/type: HTTP TS, HLS-TS, or SRT-MPEG-TS.
- Whether it is live or on-demand.
- Whether audio and video streams are both present.
- Video/audio codec names.
- Measured source bitrate and observed availability.

Do not commit passwords, stream keys, private URLs, or access tokens. Supply secrets through the remote host's environment or secret manager.

## Current status

No verified live MPEG-TS endpoint or remote relay host has been supplied. Therefore the relay script is prepared but cannot yet be started or honestly reported as delivering live picture and sound.

References:
- FFmpeg documents HLS playlists and MPEG-TS segment handling: https://www.ffmpeg.org/ffmpeg-formats.html
- TSDuck documents live TS inputs over HTTP(S), HLS-TS, and SRT: https://tsduck.io/docs/tsduck.pdf
