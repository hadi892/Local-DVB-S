# AI-RF Hardware Compiler — v1

This first hardware block is a synthesizable SystemVerilog **digital baseband** primitive.

## Included
- A continuously advancing digital NCO phase accumulator.
- A Gray-coded QPSK symbol mapper.
- Signed 16-bit I and Q outputs with a one-cycle valid indication.

## Important boundaries
- The I/Q outputs are digital baseband numbers, not an analog waveform.
- The phase accumulator is a digital phase reference; its increment is not an RF frequency until a clock rate and a DAC/upconversion chain are defined.
- This module does not access or reconfigure the Galaxy Tab cellular, Wi-Fi, or Bluetooth radios.
- It does not create Ku-band RF, DVB-S2 framing, FEC, pulse shaping, or a physical transmitter.
- No trained deep-learning model is included yet. A later ML stage can search legal RTL parameters and evaluate synthesis/timing/power reports; it must not be described as having generated or validated hardware until those tools have actually run.

## Interface
- `symbol_valid`: accept one QPSK symbol on this clock.
- `bit_i`, `bit_q`: input bits.
- `i_out`, `q_out`: signed 16-bit baseband symbol components.
- `iq_valid`: asserted for the accepted symbol cycle.
- `nco_phase`: free-running phase accumulator.

## Next engineering stages
1. Add automated HDL lint and a self-checking testbench.
2. Add RRC pulse shaping and a proper numerically controlled sine/cosine output.
3. Add DVB-S2 BBFRAME/FEC/interleaving/modulation only with conformance tests.
4. Define a real DAC/RF interface before making any claim of physical RF output.
