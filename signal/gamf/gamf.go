// Package gamf implements a confidence-aware adaptive matched filter for
// complex baseband I/Q recordings. It is intended for known pilots, preambles,
// or other locally available reference sequences. It does not invent missing
// measurements or recover arbitrary unknown symbols.
package gamf

import (
	"math"
	"math/cmplx"
)

// Config controls a small bank of candidate reference templates.
type Config struct {
	// Templates are known complex reference sequences (pilot/preamble).
	Templates [][]complex64
	// Minimum number of valid input samples required for a useful correlation.
	MinValid int
	// Minimum normalized correlation magnitude accepted as a detection.
	MinScore float64
}

// Detection describes the strongest template match in a window.
type Detection struct {
	TemplateIndex int
	Start         int
	Score         float64
	PhaseRad      float64
	ValidSamples  int
	TotalSamples  int
	Accepted      bool
}

// Detect searches every configured template at every possible start position.
// NaN/Inf components are treated as erasures. Windows with too few valid
// samples are rejected. The score is normalized by observed input and template
// energy, making it less sensitive to gain changes.
func Detect(samples []complex64, cfg Config) (Detection, bool) {
	best := Detection{Score: -1}
	found := false
	if cfg.MinValid <= 0 {
		cfg.MinValid = 1
	}
	if cfg.MinScore < 0 {
		cfg.MinScore = 0
	}

	for ti, tmpl := range cfg.Templates {
		if len(tmpl) == 0 || len(samples) < len(tmpl) {
			continue
		}
		for start := 0; start+len(tmpl) <= len(samples); start++ {
			var corr complex128
			var sampleEnergy, templateEnergy float64
			valid := 0
			for k, ref := range tmpl {
				x := samples[start+k]
				if !finite(real(x)) || !finite(imag(x)) ||
					!finite(real(ref)) || !finite(imag(ref)) {
					continue
				}
				xc, rc := complex128(x), complex128(ref)
				corr += xc * cmplx.Conj(rc)
				sampleEnergy += cmplx.Abs(xc) * cmplx.Abs(xc)
				templateEnergy += cmplx.Abs(rc) * cmplx.Abs(rc)
				valid++
			}
			if valid < cfg.MinValid || sampleEnergy == 0 || templateEnergy == 0 {
				continue
			}
			// Normalize for the number of observed samples. The valid fraction
			// is retained separately so a tiny fragment cannot look fully sound.
			score := cmplx.Abs(corr) / math.Sqrt(sampleEnergy*templateEnergy)
			if score > 1 { // tolerate floating point roundoff only
				score = 1
			}
			if !found || score > best.Score {
				best = Detection{
					TemplateIndex: ti,
					Start:         start,
					Score:         score,
					PhaseRad:      cmplx.Phase(corr),
					ValidSamples:  valid,
					TotalSamples:  len(tmpl),
					Accepted:      score >= cfg.MinScore && valid == len(tmpl),
				}
				found = true
			}
		}
	}
	return best, found
}

func finite(v float32) bool {
	return !float32IsNaN(v) && !float32IsInf(v)
}

func float32IsNaN(v float32) bool { return v != v }
func float32IsInf(v float32) bool { return math.IsInf(float64(v), 0) }
