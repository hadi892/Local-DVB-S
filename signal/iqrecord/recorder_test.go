package iqrecord

import (
	"os"
	"path/filepath"
	"testing"
)

func TestWriteLiveSamples(t *testing.T) {
	path := filepath.Join(t.TempDir(), "capture.cs16")
	r, err := Create(path, Metadata{SampleRateHz: 240000, Format: "cs16le", Source: "test-capture-source"})
	if err != nil { t.Fatal(err) }
	if err := r.Write([]complex64{complex(0.5, -0.5), complex(-1, 1)}); err != nil { t.Fatal(err) }
	if r.SampleCount() != 2 { t.Fatalf("got %d samples", r.SampleCount()) }
	if err := r.Close(); err != nil { t.Fatal(err) }
	b, err := os.ReadFile(path)
	if err != nil { t.Fatal(err) }
	if len(b) != 8 { t.Fatalf("got %d bytes, want 8", len(b)) }
}
