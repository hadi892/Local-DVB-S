# 16 kbit/s audio + video mode

This profile aims for extremely low data use on the Android tablet while
retaining both a tiny picture and mono audio.

## Encoding budget

- H.264: 96x54 pixels, 1 frame/s, target 4 kbit/s.
- AAC-LC: mono, 12 kHz, target 8 kbit/s.
- Mux/network allowance: 4 kbit/s.
- Total design target: 16 kbit/s.

At a perfectly constant 16 kbit/s, the payload arithmetic is about 7.2 MB
per hour, 72 MB per 10 hours, and 5.184 GB for 30 days of continuous use.
Actual usage will be higher if transport overhead, retransmissions, reconnects,
or bitrate variation exceed the allowance.

## Critical placement

The encoder must run upstream of the tablet, before the tablet downloads the
media. If the tablet first downloads a high-bitrate QO-100 feed and then
transcodes it locally, tablet internet consumption remains high. The Android
Node.js service at 127.0.0.1:5000 is only a local control/status API; it does
not receive satellite RF and does not reduce incoming source traffic.

## Files

- Profile: `config/stream-profile-16k-av.yaml`
- FFmpeg relay template: `scripts/relay-16k-av.sh`

The relay script requires a permitted, real MPEG-TS source with both audio and
video, FFmpeg on an upstream host, and a reachable/authorized SRT destination.
No such host or end-to-end live input has yet been verified. This is a
configuration template, not a running service or tested stream.

## Quality warning

96x54 at 1 fps is barely recognizable and motion will look jerky. AAC at
8 kbit/s is speech-grade at best. The 16 kbit/s target is not a guaranteed
maximum network rate; measure the complete wire traffic before treating it
as a data-plan estimate.
