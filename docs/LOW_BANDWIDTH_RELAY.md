# 128 kbps low-bandwidth relay

## Decision

The selected target is **128 kbit/s maximum for the complete network stream**. It is not 128 kbit/s for each elementary stream, and it is not an I/Q sample rate.

## Data path

A remote site with a real satellite RF front-end receives and demodulates DVB-S/S2, produces MPEG-TS, transcodes the selected service to a very-low-bitrate H.264/AAC program, and sends that program to the Android tablet over SRT.

The tablet receives only the compressed transport stream. It does not receive raw I/Q.

## Proposed allocation

- H.264 video: 96 kbit/s, 160x90, 10 fps.
- AAC-LC mono audio: 24 kbit/s, 24 kHz.
- Remaining 8 kbit/s: transport/container and protocol overhead budget.

These are initial engineering targets, not a guarantee that every encoder and SRT configuration will remain below 128 kbit/s. The implementation must measure the actual wire rate and reduce elementary-stream rates if necessary.

## Estimated data use

At a continuous 128 kbit/s:
- 57.6 MB per hour (decimal units), before any additional network overhead.
- 1.3824 GB per 24 hours, before any additional network overhead.

Pause should stop the outgoing media stream. Keep-alive and reconnect traffic may still consume a small amount unless the connection is fully closed.

## Hard requirements and limitations

1. The remote site must have a physical Ku-band RF front-end, tuner/downconverter and ADC, or another genuine DVB-S/S2 receiver providing decoded transport streams.
2. RadioServer is an I/Q transport/server component; it is not a satellite RF receiver or DVB-S/S2 decoder.
3. 128 kbit/s is suitable only for extremely low-quality preview video. It cannot preserve normal broadcast TV quality.
4. This architecture consumes internet while streaming. It is not an offline/zero-data mode.
5. The profile does not create access to encrypted services; use authorized free-to-air or otherwise authorized content.

## Implementation status

This commit defines the profile and architecture only. It does not deploy a remote server, create a live receiver, or claim that a real stream is already available.
