// Package iqscript provides a small domain-specific script runner for I/Q
// file inspection and confidence-aware matched-filter analysis.
package iqscript

import (
	"bufio"
	"encoding/binary"
	"errors"
	"fmt"
	"math"
	"os"
	"strconv"
	"strings"

	"local-dvb-s/signal/gamf"
)

type SampleFormat string

const (
	FormatCS16LE SampleFormat = "cs16le" // interleaved signed int16 I,Q
	FormatCF32LE SampleFormat = "cf32le" // interleaved float32 I,Q
)

type Sample struct {
	I, Q float32
}

type Report struct {
	Path          string
	Format        SampleFormat
	SampleCount   int
	InvalidCount  int
	PeakMagnitude float64
	RMSMagnitude  float64
	Detection     *gamf.Detection
	Notes         []string
}

// Load reads complex samples from a raw I/Q file. Format must be explicitly
// specified; this tool does not silently guess byte order or sample encoding.
func Load(path string, format SampleFormat) ([]complex64, error) {
	data, err := os.ReadFile(path)
	if err != nil {
		return nil, err
	}
	var width int
	switch format {
	case FormatCS16LE:
		width = 4
	case FormatCF32LE:
		width = 8
	default:
		return nil, fmt.Errorf("unsupported format %q", format)
	}
	if len(data)%width != 0 {
		return nil, fmt.Errorf("file length %d is not divisible by sample width %d; possible truncation", len(data), width)
	}
	out := make([]complex64, 0, len(data)/width)
	for off := 0; off < len(data); off += width {
		var i, q float32
		if format == FormatCS16LE {
			i = float32(int16(binary.LittleEndian.Uint16(data[off:]))) / 32768
			q = float32(int16(binary.LittleEndian.Uint16(data[off+2:]))) / 32768
		} else {
			i = math.Float32frombits(binary.LittleEndian.Uint32(data[off:]))
			q = math.Float32frombits(binary.LittleEndian.Uint32(data[off+4:]))
		}
		out = append(out, complex(i, q))
	}
	return out, nil
}

func Inspect(path string, format SampleFormat) (Report, []complex64, error) {
	samples, err := Load(path, format)
	if err != nil {
		return Report{}, nil, err
	}
	r := Report{Path: path, Format: format, SampleCount: len(samples)}
	var sum float64
	for _, z := range samples {
		i, q := float64(real(z)), float64(imag(z))
		if math.IsNaN(i) || math.IsNaN(q) || math.IsInf(i, 0) || math.IsInf(q, 0) {
			r.InvalidCount++
			continue
		}
		m := math.Hypot(i, q)
		sum += m * m
		if m > r.PeakMagnitude {
			r.PeakMagnitude = m
		}
	}
	valid := r.SampleCount - r.InvalidCount
	if valid > 0 {
		r.RMSMagnitude = math.Sqrt(sum / float64(valid))
	}
	if r.InvalidCount > 0 {
		r.Notes = append(r.Notes, "non-finite samples detected; treated as erasures by analysis")
	}
	r.Notes = append(r.Notes, "inspection does not prove that the recording is a live satellite capture")
	return r, samples, nil
}

// Run executes a deliberately small, line-oriented IQScript language.
// Supported statements:
//   IQ.OPEN "capture.cs16" FORMAT cs16le
//   IQ.INSPECT
//   IQ.MATCH "pilot.txt" MIN_VALID 32 MIN_SCORE 0.75
// Pilot text contains one complex sample per line as: I Q
// This first version is read-only and never overwrites source data.
func Run(script string) (Report, error) {
	var report Report
	var samples []complex64
	var opened bool
	sc := bufio.NewScanner(strings.NewReader(script))
	lineNo := 0
	for sc.Scan() {
		lineNo++
		line := strings.TrimSpace(sc.Text())
		if line == "" || strings.HasPrefix(line, "#") {
			continue
		}
		fields, err := splitLine(line)
		if err != nil {
			return report, fmt.Errorf("line %d: %w", lineNo, err)
		}
		switch strings.ToUpper(fields[0]) {
		case "IQ.OPEN":
			if len(fields) != 4 || strings.ToUpper(fields[2]) != "FORMAT" {
				return report, fmt.Errorf("line %d: expected IQ.OPEN \"path\" FORMAT cs16le|cf32le", lineNo)
			}
			format := SampleFormat(strings.ToLower(fields[3]))
			samples, err = Load(fields[1], format)
			if err != nil {
				return report, fmt.Errorf("line %d: %w", lineNo, err)
			}
			report = Report{Path: fields[1], Format: format, SampleCount: len(samples)}
			opened = true
		case "IQ.INSPECT":
			if !opened || len(fields) != 1 {
				return report, errors.New("IQ.INSPECT requires an opened file")
			}
			report, _, err = Inspect(report.Path, report.Format)
			if err != nil {
				return report, err
			}
		case "IQ.MATCH":
			if !opened || len(fields) != 6 || strings.ToUpper(fields[2]) != "MIN_VALID" || strings.ToUpper(fields[4]) != "MIN_SCORE" {
				return report, fmt.Errorf("line %d: expected IQ.MATCH \"pilot.txt\" MIN_VALID n MIN_SCORE score", lineNo)
			}
			pilot, e := loadPilot(fields[1])
			if e != nil {
				return report, fmt.Errorf("line %d: %w", lineNo, e)
			}
			minValid, e := strconv.Atoi(fields[3])
			if e != nil || minValid < 1 {
				return report, fmt.Errorf("line %d: invalid MIN_VALID", lineNo)
			}
			minScore, e := strconv.ParseFloat(fields[5], 64)
			if e != nil || minScore < 0 || minScore > 1 {
				return report, fmt.Errorf("line %d: MIN_SCORE must be between 0 and 1", lineNo)
			}
			d, ok := gamf.Detect(samples, gamf.Config{Templates: [][]complex64{pilot}, MinValid: minValid, MinScore: minScore})
			if ok {
				report.Detection = &d
			} else {
				report.Notes = append(report.Notes, "no usable matched-filter window found")
			}
		default:
			return report, fmt.Errorf("line %d: unknown command %q", lineNo, fields[0])
		}
	}
	if err := sc.Err(); err != nil {
		return report, err
	}
	if !opened {
		return report, errors.New("script did not open an I/Q file")
	}
	return report, nil
}

func splitLine(line string) ([]string, error) {
	var out []string
	for len(line) > 0 {
		line = strings.TrimSpace(line)
		if line == "" {
			break
		}
		if line[0] == '"' {
			end := strings.Index(line[1:], "\"")
			if end < 0 {
				return nil, errors.New("unterminated quoted string")
			}
			out = append(out, line[1:1+end])
			line = line[2+end:]
			continue
		}
		i := strings.IndexAny(line, " \t")
		if i < 0 {
			out = append(out, line)
			break
		}
		out = append(out, line[:i])
		line = line[i+1:]
	}
	return out, nil
}

func loadPilot(path string) ([]complex64, error) {
	f, err := os.Open(path)
	if err != nil {
		return nil, err
	}
	defer f.Close()
	var out []complex64
	sc := bufio.NewScanner(f)
	for sc.Scan() {
		fields := strings.Fields(sc.Text())
		if len(fields) == 0 || strings.HasPrefix(fields[0], "#") {
			continue
		}
		if len(fields) != 2 {
			return nil, fmt.Errorf("pilot line must contain I and Q")
		}
		i, e1 := strconv.ParseFloat(fields[0], 32)
		q, e2 := strconv.ParseFloat(fields[1], 32)
		if e1 != nil || e2 != nil {
			return nil, fmt.Errorf("invalid pilot sample")
		}
		out = append(out, complex(float32(i), float32(q)))
	}
	return out, sc.Err()
}
