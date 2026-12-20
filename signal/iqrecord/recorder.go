// Package iqrecord writes a live stream of complex I/Q samples to a raw file.
// Samples must come from an actual capture source. This package does not
// synthesize RF or invent samples; it records exactly what its caller supplies.
package iqrecord

import (
	"encoding/binary"
	"errors"
	"math"
	"os"
	"sync"
	"time"
)

type Metadata struct {
	SampleRateHz float64
	CenterHz     float64
	Format       string // "cs16le"
	Source       string // e.g. receiver/device identifier
	StartedUTC   time.Time
}

type Recorder struct {
	mu     sync.Mutex
	file   *os.File
	meta   Metadata
	count  uint64
	closed bool
}

func Create(path string, meta Metadata) (*Recorder, error) {
	if meta.SampleRateHz <= 0 {
		return nil, errors.New("sample rate must be positive")
	}
	if meta.Format != "cs16le" {
		return nil, errors.New("only cs16le is supported")
	}
	if meta.Source == "" {
		return nil, errors.New("source must identify the actual sample provider")
	}
	f, err := os.OpenFile(path, os.O_CREATE|os.O_EXCL|os.O_WRONLY, 0600)
	if err != nil {
		return nil, err
	}
	if meta.StartedUTC.IsZero() {
		meta.StartedUTC = time.Now().UTC()
	}
	return &Recorder{file: f, meta: meta}, nil
}

// Write appends actual complex samples. Each I/Q component is signed 16-bit
// little-endian, interleaved I,Q. Values are scaled from [-1,1) to int16.
func (r *Recorder) Write(samples []complex64) error {
	r.mu.Lock()
	defer r.mu.Unlock()
	if r.closed {
		return errors.New("recorder is closed")
	}
	buf := make([]byte, len(samples)*4)
	for n, z := range samples {
		i, q := float64(real(z)), float64(imag(z))
		if math.IsNaN(i) || math.IsNaN(q) || math.IsInf(i, 0) || math.IsInf(q, 0) {
			return errors.New("non-finite I/Q sample rejected")
		}
		if i > 1 { i = 1 }; if i < -1 { i = -1 }
		if q > 1 { q = 1 }; if q < -1 { q = -1 }
		iv := int16(math.Round(i * 32767))
		qv := int16(math.Round(q * 32767))
		binary.LittleEndian.PutUint16(buf[n*4:], uint16(iv))
		binary.LittleEndian.PutUint16(buf[n*4+2:], uint16(qv))
	}
	if _, err := r.file.Write(buf); err != nil {
		return err
	}
	r.count += uint64(len(samples))
	return nil
}

func (r *Recorder) SampleCount() uint64 {
	r.mu.Lock()
	defer r.mu.Unlock()
	return r.count
}

func (r *Recorder) Metadata() Metadata { return r.meta }

func (r *Recorder) Close() error {
	r.mu.Lock()
	defer r.mu.Unlock()
	if r.closed { return nil }
	r.closed = true
	return r.file.Close()
}
