// Package rrc provides normalized Root Raised-Cosine pulse shaping and
// matched filtering for complex baseband I/Q sample streams.
package rrc

import (
	"errors"
	"math"
)

type Config struct {
	Rolloff float64 // alpha in [0,1]
	SamplesPerSymbol int
	SpanSymbols int
}

type Filter struct {
	cfg Config
	taps []float64
}

// New designs an energy-normalized, symmetric RRC FIR. SpanSymbols is made
// even so the resulting tap count is odd and the group delay is integral.
func New(cfg Config) (*Filter, error) {
	if cfg.Rolloff < 0 || cfg.Rolloff > 1 || math.IsNaN(cfg.Rolloff) {
		return nil, errors.New("rolloff must be within [0,1]")
	}
	if cfg.SamplesPerSymbol < 2 || cfg.SamplesPerSymbol > 256 {
		return nil, errors.New("samples per symbol must be within [2,256]")
	}
	if cfg.SpanSymbols < 2 || cfg.SpanSymbols > 64 {
		return nil, errors.New("span symbols must be within [2,64]")
	}
	if cfg.SpanSymbols%2 != 0 { cfg.SpanSymbols++ }
	half := cfg.SpanSymbols * cfg.SamplesPerSymbol / 2
	taps := make([]float64, 2*half+1)
	var energy float64
	for n := -half; n <= half; n++ {
		t := float64(n) / float64(cfg.SamplesPerSymbol)
		v := rrcPulse(t, cfg.Rolloff)
		taps[n+half] = v
		energy += v*v
	}
	if energy == 0 || math.IsNaN(energy) || math.IsInf(energy, 0) {
		return nil, errors.New("RRC design produced invalid energy")
	}
	scale := 1 / math.Sqrt(energy)
	for i := range taps { taps[i] *= scale }
	return &Filter{cfg:cfg, taps:taps}, nil
}

func rrcPulse(t, a float64) float64 {
	if math.Abs(t) < 1e-12 {
		if a == 0 { return 1 }
		return 1 + a*(4/math.Pi-1)
	}
	if a > 0 && math.Abs(math.Abs(4*a*t)-1) < 1e-10 {
		x := math.Pi/(4*a)
		return a/math.Sqrt2*((1+2/math.Pi)*math.Sin(x)+(1-2/math.Pi)*math.Cos(x))
	}
	if a == 0 { return math.Sin(math.Pi*t)/(math.Pi*t) }
	num := math.Sin(math.Pi*t*(1-a)) + 4*a*t*math.Cos(math.Pi*t*(1+a))
	den := math.Pi*t*(1-16*a*a*t*t)
	return num/den
}

func (f *Filter) Taps() []float64 {
	out := make([]float64, len(f.taps))
	copy(out, f.taps)
	return out
}
func (f *Filter) GroupDelaySamples() int { return (len(f.taps)-1)/2 }
func (f *Filter) Config() Config { return f.cfg }

// Apply performs complex FIR filtering. The returned slice is full convolution;
// callers can account for the filter group delay explicitly.
func (f *Filter) Apply(input []complex64) []complex64 {
	if len(input)==0 { return nil }
	out := make([]complex64, len(input)+len(f.taps)-1)
	for n := range out {
		var acc complex128
		lo := n-(len(f.taps)-1)
		if lo<0 { lo=0 }
		hi := n
		if hi>=len(input) { hi=len(input)-1 }
		for k:=lo;k<=hi;k++ {
			h := f.taps[n-k]
			acc += complex128(input[k])*complex(h,0)
		}
		out[n]=complex64(acc)
	}
	return out
}

// Shape inserts SamplesPerSymbol-1 zero-valued samples between symbols,
// then applies the RRC pulse-shaping FIR.
func (f *Filter) Shape(symbols []complex64) []complex64 {
	if len(symbols)==0 { return nil }
	sps:=f.cfg.SamplesPerSymbol
	up:=make([]complex64,len(symbols)*sps)
	for i,v:=range symbols { up[i*sps]=v }
	return f.Apply(up)
}

// MatchedFilter applies the same symmetric RRC taps at the receiver.
// A transmit/receive RRC pair yields a Raised-Cosine overall response.
func (f *Filter) MatchedFilter(samples []complex64) []complex64 {
	return f.Apply(samples)
}

// Stream is a stateful FIR for chunked input. Process returns one output per
// input sample and preserves history across calls; Reset clears that history.
type Stream struct {
	filter *Filter
	history []complex64
}
func (f *Filter) NewStream() *Stream {
	return &Stream{filter:f,history:make([]complex64,len(f.taps)-1)}
}
func (s *Stream) Reset() {
	clear(s.history)
}
func (s *Stream) Process(input []complex64) []complex64 {
	out:=make([]complex64,len(input))
	for n,x:=range input {
		window:=append(s.history,x)
		var acc complex128
		for k,h:=range s.filter.taps {
			acc+=complex128(window[len(window)-1-k])*complex(h,0)
		}
		out[n]=complex64(acc)
		copy(s.history,window[1:])
	}
	return out
}
