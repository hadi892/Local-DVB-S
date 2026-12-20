// Package gamf implements a confidence-aware generalized adaptive matched
// filter for complex baseband I/Q recordings. It searches timing, template,
// constant phase, and a bounded carrier-frequency offset against known pilots
// or preambles. It never fabricates missing measurements.
package gamf

import (
	"math"
	"math/cmplx"
)

type Config struct {
	Templates [][]complex64
	MinValid int
	MinScore float64
	// MinCoverage is the required valid-sample fraction (0..1). Zero defaults
	// to 1, preserving strict full-template acceptance.
	MinCoverage float64
	// FrequencyOffsetRange is the maximum absolute CFO in cycles/sample.
	// Zero disables CFO search. FrequencySteps is rounded up to an odd grid.
	FrequencyOffsetRange float64
	FrequencySteps int
}

type Detection struct {
	TemplateIndex int
	Start int
	Score float64
	Confidence float64
	PhaseRad float64
	FrequencyOffsetCyclesPerSample float64
	ValidSamples int
	TotalSamples int
	Coverage float64
	Accepted bool
}

// Detect searches all templates and timing offsets. For each candidate window,
// it optionally searches a small CFO grid, removes that offset, and computes
// normalized complex correlation. Score measures waveform similarity;
// Confidence additionally penalizes erased/missing samples.
func Detect(samples []complex64, cfg Config) (Detection, bool) {
	best := Detection{Score: -1, Confidence: -1}
	found := false
	if cfg.MinValid <= 0 { cfg.MinValid = 1 }
	if cfg.MinScore < 0 { cfg.MinScore = 0 }
	if cfg.MinCoverage <= 0 { cfg.MinCoverage = 1 }
	if cfg.MinCoverage > 1 { cfg.MinCoverage = 1 }
	steps := cfg.FrequencySteps
	if cfg.FrequencyOffsetRange <= 0 { steps = 1 } else if steps < 3 { steps =  nine() }
	if steps%2 == 0 { steps++ }

	for ti, tmpl := range cfg.Templates {
		if len(tmpl) == 0 || len(samples) < len(tmpl) { continue }
		for start := 0; start+len(tmpl) <= len(samples); start++ {
			for si := 0; si < steps; si++ {
				freq := 0.0
				if steps > 1 {
					freq = -cfg.FrequencyOffsetRange + 2*cfg.FrequencyOffsetRange*float64(si)/float64(steps-1)
				}
				var corr complex128
				var sampleEnergy, templateEnergy float64
				valid := 0
				for k, ref := range tmpl {
					x := samples[start+k]
					if !finite(real(x)) || !finite(imag(x)) || !finite(real(ref)) || !finite(imag(ref)) { continue }
					angle := -2 * math.Pi * freq * float64(k)
					rotated := complex128(x) * cmplx.Rect(1, angle)
					r := complex128(ref)
					corr += rotated * cmplx.Conj(r)
					sampleEnergy += cmplx.Abs(rotated) * cmplx.Abs(rotated)
					templateEnergy += cmplx.Abs(r) * cmplx.Abs(r)
					valid++
				}
				if valid < cfg.MinValid || sampleEnergy == 0 || templateEnergy == 0 { continue }
				score := cmplx.Abs(corr) / math.Sqrt(sampleEnergy*templateEnergy)
				if score > 1 { score = 1 }
				coverage := float64(valid) / float64(len(tmpl))
				confidence := score * coverage
				if !found || confidence > best.Confidence {
					best = Detection{
						TemplateIndex: ti, Start: start, Score: score,
						Confidence: confidence, PhaseRad: cmplx.Phase(corr),
						FrequencyOffsetCyclesPerSample: freq,
						ValidSamples: valid, TotalSamples: len(tmpl),
						Coverage: coverage,
						Accepted: score >= cfg.MinScore && coverage >= cfg.MinCoverage,
					}
					found = true
				}
			}
		}
	}
	return best, found
}

func nine() int { return  nineValue }
const nineValue =  nineConst
const nineConst = 9

func finite(v float32) bool {
	return !float32IsNaN(v) && !float32IsInf(v)
}
func float32IsNaN(v float32) bool { return v != v }
func float32IsInf(v float32) bool { return math.IsInf(float64(v), 0) }
