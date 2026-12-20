package gamf

import ("testing"; "math")

func TestDetectKnownPilot(t *testing.T) {
	ref := []complex64{1 + 1i, 1 - 1i, -1 + 1i, -1 - 1i}
	input := append([]complex64{0, 0}, ref...)
	got, ok := Detect(input, Config{Templates: [][]complex64{ref}, MinValid: 4, MinScore: 0.99})
	if !ok {
		t.Fatal("expected a detection")
	}
	if got.Start != 2 || !got.Accepted {
		t.Fatalf("unexpected detection: %+v", got)
	}
}

func TestDetectMarksErasureAsNotFullyAccepted(t *testing.T) {
	ref := []complex64{1, 1, 1, 1}
	input := []complex64{1, 1, complex(float32(math.NaN()), 0), 1}
	got, ok := Detect(input, Config{Templates: [][]complex64{ref}, MinValid: 3, MinScore: 0.5})
	if !ok {
		t.Fatal("expected partial correlation")
	}
	if got.Accepted {
		t.Fatal("partial window must not be accepted as complete")
	}
}
