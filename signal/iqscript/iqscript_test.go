package iqscript

import (
	"encoding/binary"
	"os"
	"path/filepath"
	"testing"
)

func TestLoadCS16LE(t *testing.T) {
	p := filepath.Join(t.TempDir(), "x.iq")
	b := make([]byte, 8)
	binary.LittleEndian.PutUint16(b[0:], uint16(int16(16384)))
	binary.LittleEndian.PutUint16(b[2:], uint16(int16(-16384)))
	binary.LittleEndian.PutUint16(b[4:], uint16(int16(0)))
	binary.LittleEndian.PutUint16(b[6:], uint16(int16(32767)))
	if err := os.WriteFile(p, b, 0600); err != nil { t.Fatal(err) }
	x, err := Load(p, FormatCS16LE)
	if err != nil { t.Fatal(err) }
	if len(x) != 2 || real(x[0]) < 0.49 || imag(x[0]) > -0.49 {
		t.Fatalf("unexpected decoded samples: %#v", x)
	}
}

func TestRejectTruncatedComplexSample(t *testing.T) {
	p := filepath.Join(t.TempDir(), "bad.iq")
	if err := os.WriteFile(p, []byte{1,2,3}, 0600); err != nil { t.Fatal(err) }
	if _, err := Load(p, FormatCS16LE); err == nil { t.Fatal("expected truncation error") }
}
