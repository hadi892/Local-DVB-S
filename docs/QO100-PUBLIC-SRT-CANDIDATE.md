# Candidate live QO-100 SRT input

This is a researched candidate endpoint, not a claim that the relay has been connected or that the endpoint is continuously available.

## Public receiver candidate

A Guernsey amateur-radio station (GU6EFB / G8KOE receiver page) publishes this SRT read endpoint for its QO-100 wideband DATV receiver:

```text
srt://g8koe.ddns.net:8890?streamid=read:qo100
```

Receiver information page:
https://lebs.org.uk/qo-100-live-datv-video/

The page describes a live QO-100 DATV receiver, a browser tuning/control page, and an SRT output. It says the receiver is a shared single-tuner resource: the first user gets a short two-minute control slot; other users queue. The selected transmission must be active and correctly tuned. Availability and stream compatibility can change.

## Integration status

- Protocol advertised: SRT.
- Stream ID advertised: `read:qo100`.
- Intended content: received QO-100 DATV; audio/video presence must be checked for the selected transmission.
- Raw MPEG-TS compatibility with `scripts/relay-24k-av.sh`: not yet independently verified.
- Continuous availability: not guaranteed; shared tuner and short control slot.
- Remote relay host: not configured.
- End-to-end 24 kbit/s output: not tested or measured.

Do not treat the browser tuning page as a media URL. The SRT endpoint is the candidate media input; the browser page is used to inspect/select an active DATV transmission where required.

## Important bandwidth warning

The source is a high-rate SRT video feed. The 24 kbit/s profile only reduces traffic after a remote FFmpeg relay has received and re-encoded the source. It does not make the source-to-relay leg 24 kbit/s. If the tablet connects directly to this SRT endpoint, it will receive the original source bitrate and may consume substantial data.

## Next technical acceptance checks

Before wiring this into the relay:

1. Confirm the SRT endpoint is reachable and currently accepting connections.
2. Confirm the returned payload is MPEG-TS.
3. Inspect the selected programme and confirm both audio and video streams exist.
4. Measure source bitrate and session duration.
5. Confirm that use of the receiver and redistribution/re-encoding are permitted by its operator.
6. Only then configure the remote FFmpeg relay to re-encode to the 24 kbit/s target and measure actual SRT/IP wire rate.

No credentials or private stream keys are stored in this repository.
