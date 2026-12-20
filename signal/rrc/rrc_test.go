package rrc

import (
	"math"
	"testing"
)

func TestDesignSymmetricAndUnitEnergy(t *testing.T) {
	f,err:=New(Config{Rolloff:0.25,SamplesPerSymbol:4,SpanSymbols:10})
	if err!=nil { t.Fatal(err) }
	h:=f.Taps()
	if len(h)%2!=1 { t.Fatalf("tap count must be odd: %d",len(h)) }
	var e float64
	for i,v:=range h {
		e+=v*v
		if math.Abs(v-h[len(h)-1-i])>1e-12 { t.Fatal("taps are not symmetric") }
	}
	if math.Abs(e-1)>1e-10 { t.Fatalf("energy=%g, want 1",e) }
}

func TestShapeAndMatchedFilterLengths(t *testing.T) {
	f,err:=New(Config{Rolloff:0.35,SamplesPerSymbol:4,SpanSymbols:8})
	if err!=nil { t.Fatal(err) }
	symbols:=[]complex64{1+0i,0+1i,-1+0i}
	shaped:=f.Shape(symbols)
	if len(shaped)!=len(symbols)*4+len(f.taps)-1 { t.Fatalf("unexpected shaped length %d",len(shaped)) }
	matched:=f.MatchedFilter(shaped)
	if len(matched)!=len(shaped)+len(f.taps)-1 { t.Fatal("unexpected matched output length") }
}

func TestStreamMatchesCausalPartOfApply(t *testing.T) {
	f,err:=New(Config{Rolloff:0.2,SamplesPerSymbol:3,SpanSymbols:6})
	if err!=nil { t.Fatal(err) }
	x:=[]complex64{1,2+1i,-1i,0.5}
	full:=f.Apply(x)
	stream:=f.NewStream()
	a:=stream.Process(x[:2])
	b:=stream.Process(x[2:])
	got:=append(a,b...)
	for i:=range got {
		if cmplxAbs(complex128(got[i])-complex128(full[i]))>1e-5 { t.Fatalf("stream mismatch at %d",i) }
	}
}
func cmplxAbs(v complex128) float64 { return math.Hypot(real(v),imag(v)) }

func TestRejectInvalidConfig(t *testing.T) {
	if _,err:=New(Config{Rolloff:1.2,SamplesPerSymbol:4,SpanSymbols:8}); err==nil { t.Fatal("expected invalid rolloff error") }
}
