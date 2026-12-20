# IQ-Genius: Blind Recovery & Live Fusion

## Purpose

Recover the maximum defensible amount of information from damaged or incomplete complex I/Q recordings, optionally aided by a contemporaneous live digital I/Q feed or trustworthy receiver metadata.

This is a software recovery pipeline. It does not receive RF by itself, create missing measurements from nothing, or turn ordinary video/HTTP streams into raw satellite I/Q.

## Evidence classes

Every output sample or region MUST carry one of these labels:

- `MEASURED`: original, checksum-valid input samples.
- `REPAIRED`: samples reconstructed from redundant information with a verifiable constraint (for example, FEC or repeated/pilot structure).
- `ESTIMATED`: statistically inferred samples; useful for analysis, not proof of the original waveform.
- `UNKNOWN`: insufficient evidence to reconstruct.

Never silently replace missing samples and call them measured.

## Inputs

1. Raw I/Q file plus format description: signed/unsigned integer or float, endianness, I/Q ordering, sample rate, center frequency, scale, and any timestamps.
2. Optional SigMF metadata and integrity data (file size, hashes, capture annotations).
3. Optional live digital I/Q feed from an actual receiver, with its own sample rate, center frequency, clock/timestamp information, and source identity.
4. Optional DVB-S/S2 parameters or decoded frame/pilot observations.

A live MPEG-TS, HLS, RTMP, or ordinary video stream is not raw I/Q and cannot supply the missing RF samples. It may provide content-level corroboration only.

## Pipeline

1. **Container and integrity inspection**
   - Detect truncation, incomplete final complex sample, invalid float values, clipping, endian/order mismatch, discontinuities, and duplicated blocks.
   - Preserve the original file read-only; record hashes and byte offsets.
2. **Signal characterization**
   - Estimate DC offset, gain, noise floor, occupied bandwidth, coarse carrier offset, sample-rate offset, and candidate modulation.
   - Record confidence and competing hypotheses; do not assume DVB-S2 from a filename.
3. **Matched filtering**
   - Apply a root-raised-cosine (RRC) matched filter only when the pulse-shaping roll-off and symbol-rate assumptions are supported.
   - Use polyphase interpolation / timing recovery when the sample clock is offset.
   - Matched filtering improves SNR for known pulse shapes; it does not recreate arbitrary erased samples.
4. **Synchronization**
   - Estimate and correct coarse/fine carrier frequency and phase.
   - Recover symbol timing; use DVB-S2 PL headers/pilots when present and valid.
5. **Erasure-aware reconstruction**
   - Mark damaged intervals as erasures rather than injecting arbitrary values.
   - Prefer exact recovery from retransmitted/repeated captures, known pilots, frame structure, or FEC parity.
   - Use soft decisions and LDPC/BCH decoding for DVB-S2 only after valid frame synchronization and parameter recovery.
   - For short gaps, optionally interpolate for visualization/diagnostics, but label the result ESTIMATED and exclude it from claims of recovered payload unless independently validated.
6. **Live-feed fusion**
   - Fuse a live I/Q source with a damaged recording only if the two are demonstrably the same transmission and can be aligned in time, frequency, sample rate, and phase.
   - A different live capture of the same broadcast may help recover decoded frames or repeated content, but generally cannot reproduce the exact missing complex samples because its receiver clock, oscillator phase, channel, and noise differ.
   - If alignment or source identity cannot be proven, keep streams separate.
7. **Validation and output**
   - Report measured/repaired/estimated/unknown percentages, gap map, confidence, carrier/timing estimates, FEC correction statistics, CRC/continuity checks, and provenance.
   - Export repaired I/Q plus a sidecar manifest; never overwrite the source.
   - Validate decoded MPEG-TS with sync-byte continuity, transport error indicators, continuity counters, and audio/video decoder checks.

## Matched-filter principle

For received complex samples (r[n]) and a known pulse shape (p[n]), the matched filter is proportional to the time-reversed complex conjugate of the pulse:

`h[n] = conj(p[-n])`

`y[n] = sum_k r[k] h[n-k]`

For RRC-shaped QPSK, a receiver commonly uses an RRC filter matched to the transmitter pulse. The filter improves detection in noise under the assumed pulse model; it cannot determine arbitrary unknown data in a fully erased interval.

## Critical limitation: no-antenna operation

- **Offline repair:** no antenna or RF hardware is needed if an I/Q file already exists locally.
- **Live fusion:** no antenna is needed only if a real digital I/Q feed is already supplied over a network or local interface by an independent receiver.
- **Live satellite RF capture:** requires an RF front end/receiver and antenna system. A tablet app alone cannot obtain raw Ku-band I/Q from the air.
- An ordinary HLS/RTMP/SRT television stream is decoded media, not raw I/Q.

## Recommended implementation order

1. Add read-only I/Q file inspection and corruption map.
2. Add SigMF metadata parsing and format autodetection with explicit user confirmation.
3. Add matched filtering and timing/carrier estimation for supported modulation profiles.
4. Add erasure-aware FEC recovery and validation.
5. Add live-I/Q fusion only after a real source and timestamp/frequency metadata are available.

## Acceptance criteria

- Original input remains unchanged and is hash-identical after processing.
- Every output interval has a provenance label.
- No estimated sample is represented as a measured sample.
- Recovery claims are supported by FEC/CRC/frame checks or an independently aligned duplicate capture.
- If evidence is insufficient, the engine reports UNKNOWN instead of fabricating a complete recording.
