// go-live-qpsk converts a REAL incoming MPEG-TS byte stream into a continuous
// QPSK complex-baseband sample stream. It does not create RF and is not a
// DVB-S2 modulator: DVB-S2 framing, BCH/LDPC, pilots, scrambling and RF hardware
// are deliberately not claimed here.
//
// Usage:
//   live-source | go run ./signal/go-live-qpsk
// Output: interleaved little-endian float32 I,Q samples on stdout.
// Diagnostics go to stderr. Input must be a live MPEG-TS byte stream.
package main

import (
	"bufio"
	"encoding/binary"
	"errors"
	"fmt"
	"io"
	"math"
	"os"
)

const (
	sps       = 4
	rolloff   = 0.35
	span      = 8
	chunkSize = 188 * 32
)

type complexSample struct{ I, Q float32 }

func rrc(t, beta float64) float64 {
	if math.Abs(t) < 1e-10 {
		return 1 + beta*(4/math.Pi-1)
	}
	if beta > 0 && math.Abs(math.Abs(4*beta*t)-1) < 1e-8 {
		a := math.Pi / (4 * beta)
		return beta / math.Sqrt2 * ((1+2/math.Pi)*math.Sin(a) + (1-2/math.Pi)*math.Cos(a))
	}
	n := math.Sin(math.Pi*t*(1-beta)) + 4*beta*t*math.Cos(math.Pi*t*(1+beta))
	d := math.Pi*t*(1-16*beta*beta*t*t)
	return n / d
}

func taps() []float64 {
	out := make([]float64, span*sps+1)
	sum := 0.0
	for i := range out {
		t := (float64(i)-float64(len(out)-1)/2)/sps
		out[i] = rrc(t, rolloff)
		sum += out[i] * out[i]
	}
	norm := math.Sqrt(sum)
	for i := range out { out[i] /= norm }
	return out
}

func writeSample(w *bufio.Writer, s complexSample) error {
	var b [8]byte
	binary.LittleEndian.PutUint32(b[0:4], math.Float32bits(s.I))
	binary.LittleEndian.PutUint32(b[4:8], math.Float32bits(s.Q))
	_, err := w.Write(b[:])
	return err
}

func run(in io.Reader, out io.Writer) error {
	reader := bufio.NewReaderSize(in, chunkSize)
	writer := bufio.NewWriterSize(out, 64*1024)
	filter := taps()
	history := make([]complexSample, len(filter))
	pos := 0
	var bytesIn uint64
	var symbols uint64
	buf := make([]byte, chunkSize)

	for {
		n, err := io.ReadFull(reader, buf)
		if err != nil && !errors.Is(err, io.EOF) && !errors.Is(err, io.ErrUnexpectedEOF) {
			return err
		}
		for _, octet := range buf[:n] {
			// Preserve every source bit. Gray-coded QPSK, normalized to unit power.
			for shift := 7; shift >= 1; shift -= 2 {
				b0 := (octet >> uint(shift)) & 1
				b1 := (octet >> uint(shift-1)) & 1
				i := float32(1/math.Sqrt2)
				q := float32(1/math.Sqrt2)
				if b0 != 0 { i = -i }
				if b1 != 0 { q = -q }
				history[pos] = complexSample{I:i, Q:q}
				for phase := 0; phase < sps; phase++ {
					var oi, oq float64
					for k, tap := range filter {
						idx := (pos-k+len(history)) % len(history)
						oi += float64(history[idx].I) * tap
						oq += float64(history[idx].Q) * tap
					}
					if e := writeSample(writer, complexSample{I:float32(oi), Q:float32(oq)}); e != nil { return e }
					// Emit one interpolated sample per phase; pulse shaping history is
					// advanced once per symbol, so samples are held between phases.
					if phase == 0 { /* next phase uses the same symbol/filter state */ }
				}
				pos = (pos+1)%len(history)
				symbols++
			}
			bytesIn++
		}
		if e := writer.Flush(); e != nil { return e }
		if n > 0 && bytesIn%(188*100) == 0 {
			fmt.Fprintf(os.Stderr, "input_bytes=%d qpsk_symbols=%d iq_samples=%d\n", bytesIn, symbols, symbols*sps)
		}
		if errors.Is(err, io.EOF) || errors.Is(err, io.ErrUnexpectedEOF) { break }
	}
	if bytesIn == 0 { return fmt.Errorf("no MPEG-TS input received; no live baseband signal was produced") }
	return writer.Flush()
}

func main() {
	if err := run(os.Stdin, os.Stdout); err != nil {
		fmt.Fprintln(os.Stderr, "go-live-qpsk:", err)
		os.Exit(1)
	}
}
