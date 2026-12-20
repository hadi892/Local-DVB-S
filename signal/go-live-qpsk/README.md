# Go live MPEG-TS → QPSK complex baseband

This is a live **software baseband converter**, not an RF transmitter and not a complete DVB-S/S2 modulator.

## What makes its output live and real?

The program reads bytes from an actual incoming MPEG-TS stream on stdin. Each source bit pair is mapped to a QPSK symbol and pulse-shaped by an RRC FIR. It writes interleaved little-endian float32 I,Q samples continuously to stdout. It does not insert a test pattern, fabricate a TV programme, or synthesize an input stream when stdin is empty.

## Run

```sh
cat capture.ts | go run ./signal/go-live-qpsk > live.iqf32
```

For a live source, connect a real MPEG-TS producer to stdin. Keep diagnostics (stderr) separate from the binary I/Q output (stdout).

Each QPSK symbol carries two input bits. The output uses four samples per symbol, so the raw output rate is 128 bytes per input byte (four QPSK symbols per byte × four complex samples per symbol × 8 bytes per complex sample). This is an intermediate baseband format, not a network-efficient transport.

## Important limits

- No incoming MPEG-TS means no programme content and no live signal.
- The output is digital complex baseband data in software; it does not radiate electromagnetic energy and cannot receive Ku-band satellite signals.
- This prototype is not DVB-S/S2 compliant. It does not implement DVB-S2 BBFRAME/PLFRAME construction, BCH/LDPC FEC, physical-layer scrambling, pilot insertion, or RF upconversion.
- The RRC filter uses roll-off 0.35. Symbol timing and carrier recovery are not included in this transmitter-side converter.
- Do not feed stdout into a text terminal; it is binary float32 I/Q data.
