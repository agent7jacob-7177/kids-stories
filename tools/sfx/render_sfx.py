#!/usr/bin/env python3
"""Render the prototype's synthesised sound effects (prototype/src/player.js SFX) to WAV clips."""

from __future__ import annotations

import argparse
import math
import pathlib
import random
import struct
import wave

SAMPLE_RATE = 22050
MAX_DURATION_SECONDS = 1.5
PEAK_LIMIT = 0.6
MAX_INT16 = 32767

RECIPES: dict[str, str] = {
    "boing": "SFX.boing(): two sine sweeps (200->520 Hz over 0.18s, then 520->260 Hz at t=0.18s over 0.2s)",
    "brush": "SFX.brush(): bandpass-filtered noise at 3000 Hz (Q=0.7, dur=0.12s, peak=0.05)",
    "chime": "SFX.chime(n=0): triangle tone at notes[0]=523 Hz (dur=0.35s, peak=0.18)",
    "crunch": "SFX.crunch(): 3 bandpass noise bursts at 1800 Hz (Q=1.5, t=0/0.07/0.14s, dur=0.05s, peak=0.2)",
    "jingle": "SFX.jingle(): 5 sine tones (2093 + (i%3)*310 Hz) + highpass noise (6000 Hz) at t=0/0.07/0.14/0.24/0.31s",
    "pop": "SFX.pop(): sine sweep 300->900 Hz (dur=0.09s, peak=0.25)",
    "purr": "SFX.purr(): 3 lowpass-filtered (300 Hz) sawtooth tones at 70 Hz (t=0/0.25/0.5s, dur=0.2s, peak=0.07)",
    "sparkle": "SFX.sparkle(): 4 sine tones at 1400 + i*300 Hz (t=0/0.06/0.12/0.18s, dur=0.12s, peak=0.07)",
    "splash": "SFX.splash(): lowpass noise sweeping 3000->400 Hz (dur=0.4s, peak=0.18)",
    "whoosh": "SFX.whoosh(): bandpass noise sweeping 400->2400 Hz (Q=0.8, dur=0.35s, peak=0.1)",
    "yay": "SFX.yay(): 4 triangle tones [523, 659, 784, 1047] Hz (t=i*0.09s, dur=0.25s, peak=0.14)",
}


def _env_gain(u: float, attack: float, decay: float, peak: float) -> float:
    """WebAudio exponential attack/decay envelope from player.js env()."""
    floor = 0.0001
    if u < 0.0 or u > attack + decay:
        return 0.0
    if u < attack:
        ratio = u / attack if attack > 0.0 else 1.0
        return floor * ((peak / floor) ** ratio)
    ratio = (u - attack) / decay if decay > 0.0 else 1.0
    return peak * ((floor / peak) ** ratio)


def _osc_sample(osc_type: str, phase: float) -> float:
    """Evaluate unit-amplitude oscillator at normalized phase in [0, 1)."""
    p = phase % 1.0
    if osc_type == "sine":
        return math.sin(2.0 * math.pi * p)
    if osc_type == "triangle":
        return 1.0 - 4.0 * abs(((p + 0.25) % 1.0) - 0.5)
    if osc_type == "sawtooth":
        return 2.0 * p - 1.0
    if osc_type == "square":
        return 1.0 if p < 0.5 else -1.0
    raise ValueError(f"Unsupported oscillator type: {osc_type}")


def _biquad_coeffs(kind: str, freq: float, q: float, sr: int) -> tuple[float, float, float, float, float]:
    """Audio EQ Cookbook normalized biquad coefficients (b0, b1, b2, a1, a2)."""
    fc = max(10.0, min(freq, 0.49 * sr))
    w0 = 2.0 * math.pi * fc / sr
    cos_w0 = math.cos(w0)
    sin_w0 = math.sin(w0)
    alpha = sin_w0 / (2.0 * max(q, 0.001))

    if kind == "lowpass":
        b0 = (1.0 - cos_w0) * 0.5
        b1 = 1.0 - cos_w0
        b2 = (1.0 - cos_w0) * 0.5
    elif kind == "highpass":
        b0 = (1.0 + cos_w0) * 0.5
        b1 = -(1.0 + cos_w0)
        b2 = (1.0 + cos_w0) * 0.5
    elif kind == "bandpass":
        b0 = alpha
        b1 = 0.0
        b2 = -alpha
    else:
        raise ValueError(f"Unsupported filter type: {kind}")

    a0 = 1.0 + alpha
    return b0 / a0, b1 / a0, b2 / a0, (-2.0 * cos_w0) / a0, (1.0 - alpha) / a0


class _Biquad:
    """Direct-form I biquad filter supporting time-varying center frequency."""

    def __init__(self, kind: str, f0: float, f1: float | None, q: float, dur: float, sr: int) -> None:
        self.kind = kind
        self.f0 = f0
        self.f1 = f1
        self.q = q
        self.dur = dur
        self.sr = sr
        self.x1 = 0.0
        self.x2 = 0.0
        self.y1 = 0.0
        self.y2 = 0.0
        self.static_coeffs = None if f1 is not None else _biquad_coeffs(kind, f0, q, sr)

    def process(self, x: float, u: float) -> float:
        if self.static_coeffs is not None:
            b0, b1, b2, a1, a2 = self.static_coeffs
        else:
            frac = max(0.0, min(1.0, u / self.dur)) if self.dur > 0.0 else 1.0
            freq = self.f0 * ((self.f1 / self.f0) ** frac)
            b0, b1, b2, a1, a2 = _biquad_coeffs(self.kind, freq, self.q, self.sr)
        y = b0 * x + b1 * self.x1 + b2 * self.x2 - a1 * self.y1 - a2 * self.y2
        self.x2 = self.x1
        self.x1 = x
        self.y2 = self.y1
        self.y1 = y
        return y


def _add_tone(
    buf: list[float],
    *,
    osc_type: str = "sine",
    f0: float = 440.0,
    f1: float | None = None,
    t: float = 0.0,
    dur: float = 0.2,
    peak: float = 0.3,
    filt: tuple[str, float] | None = None,
    q: float = 1.0,
    sr: int = SAMPLE_RATE,
) -> None:
    attack = min(0.03, dur / 4.0)
    total = attack + dur
    start = int(round(t * sr))
    count = int(math.ceil(total * sr))
    needed = start + count
    if len(buf) < needed:
        buf.extend([0.0] * (needed - len(buf)))

    biquad = _Biquad(filt[0], filt[1], None, q, dur, sr) if filt is not None else None
    phase = 0.0
    for i in range(count):
        u = i / sr
        if f1 is not None and dur > 0.0:
            frac = min(1.0, u / dur)
            freq = f0 * ((f1 / f0) ** frac)
        else:
            freq = f0
        sample = _osc_sample(osc_type, phase)
        phase = (phase + freq / sr) % 1.0
        if biquad is not None:
            sample = biquad.process(sample, u)
        gain = _env_gain(u, attack, dur, peak)
        buf[start + i] += sample * gain


def _add_noise(
    buf: list[float],
    rng: random.Random,
    *,
    t: float = 0.0,
    dur: float = 0.2,
    peak: float = 0.2,
    filt: tuple[str, float] = ("bandpass", 1500.0),
    q: float = 1.0,
    f1: float | None = None,
    sr: int = SAMPLE_RATE,
) -> None:
    attack = 0.01
    total = attack + dur
    start = int(round(t * sr))
    count = int(math.ceil(total * sr))
    needed = start + count
    if len(buf) < needed:
        buf.extend([0.0] * (needed - len(buf)))

    biquad = _Biquad(filt[0], filt[1], f1, q, dur, sr)
    for i in range(count):
        u = i / sr
        raw = rng.random() * 2.0 - 1.0
        filtered = biquad.process(raw, u)
        gain = _env_gain(u, attack, dur, peak)
        buf[start + i] += filtered * gain


def render_clip(name: str, sr: int = SAMPLE_RATE) -> list[float]:
    """Render one named SFX clip as mono float samples in [-PEAK_LIMIT, PEAK_LIMIT]."""
    buf: list[float] = []
    seed = int.from_bytes(name.encode("utf-8"), "little")
    rng = random.Random(seed)

    if name == "boing":
        _add_tone(buf, f0=200.0, f1=520.0, dur=0.18, peak=0.2, sr=sr)
        _add_tone(buf, f0=520.0, f1=260.0, t=0.18, dur=0.2, peak=0.16, sr=sr)
    elif name == "brush":
        _add_noise(buf, rng, dur=0.12, peak=0.05, filt=("bandpass", 3000.0), q=0.7, sr=sr)
    elif name == "chime":
        _add_tone(buf, osc_type="triangle", f0=523.0, dur=0.35, peak=0.18, sr=sr)
    elif name == "crunch":
        for t in (0.0, 0.07, 0.14):
            _add_noise(buf, rng, t=t, dur=0.05, peak=0.2, filt=("bandpass", 1800.0), q=1.5, sr=sr)
    elif name == "jingle":
        for i, t in enumerate((0.0, 0.07, 0.14, 0.24, 0.31)):
            _add_tone(buf, f0=2093.0 + (i % 3) * 310.0, dur=0.18, t=t, peak=0.08, sr=sr)
            _add_noise(buf, rng, t=t, dur=0.08, peak=0.05, filt=("highpass", 6000.0), sr=sr)
    elif name == "pop":
        _add_tone(buf, f0=300.0, f1=900.0, dur=0.09, peak=0.25, sr=sr)
    elif name == "purr":
        for t in (0.0, 0.25, 0.5):
            _add_tone(
                buf,
                osc_type="sawtooth",
                f0=70.0,
                dur=0.2,
                t=t,
                peak=0.07,
                filt=("lowpass", 300.0),
                sr=sr,
            )
    elif name == "sparkle":
        for i, t in enumerate((0.0, 0.06, 0.12, 0.18)):
            _add_tone(buf, f0=1400.0 + i * 300.0, dur=0.12, t=t, peak=0.07, sr=sr)
    elif name == "splash":
        _add_noise(buf, rng, dur=0.4, peak=0.18, filt=("lowpass", 3000.0), f1=400.0, sr=sr)
    elif name == "whoosh":
        _add_noise(buf, rng, dur=0.35, peak=0.1, filt=("bandpass", 400.0), q=0.8, f1=2400.0, sr=sr)
    elif name == "yay":
        for i, freq in enumerate((523.0, 659.0, 784.0, 1047.0)):
            _add_tone(buf, osc_type="triangle", f0=freq, dur=0.25, t=i * 0.09, peak=0.14, sr=sr)
    else:
        raise KeyError(f"Unknown SFX clip: {name}")

    max_samples = int(MAX_DURATION_SECONDS * sr)
    if len(buf) > max_samples:
        buf = buf[:max_samples]

    peak = max((abs(s) for s in buf), default=0.0)
    if peak > PEAK_LIMIT:
        scale = PEAK_LIMIT / peak
        buf = [s * scale for s in buf]

    return buf


def write_wav(path: pathlib.Path, samples: list[float], sr: int = SAMPLE_RATE) -> None:
    """Write mono 16-bit PCM WAV."""
    path.parent.mkdir(parents=True, exist_ok=True)
    pcm = bytearray()
    for s in samples:
        clamped = max(-PEAK_LIMIT, min(PEAK_LIMIT, s))
        val = int(round(clamped * MAX_INT16))
        val = max(-MAX_INT16, min(MAX_INT16, val))
        pcm.extend(struct.pack("<h", val))

    with wave.open(str(path), "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(sr)
        wf.writeframes(bytes(pcm))


def build_parser() -> argparse.ArgumentParser:
    recipe_lines = "\n".join(f"  {name:<8} <- {desc}" for name, desc in RECIPES.items())
    epilog = f"Clips and their prototype/src/player.js SFX recipes:\n{recipe_lines}"
    parser = argparse.ArgumentParser(
        description="Render the 11 Giggle Hollow SFX clips from prototype/src/player.js SFX to mono 22050 Hz 16-bit WAV.",
        epilog=epilog,
        formatter_class=argparse.RawDescriptionHelpFormatter,
    )
    default_out = (
        pathlib.Path(__file__).resolve().parents[2]
        / "shared"
        / "src"
        / "commonMain"
        / "composeResources"
        / "files"
        / "sfx"
    )
    parser.add_argument(
        "--out-dir",
        type=pathlib.Path,
        default=default_out,
        help=f"Output directory for WAV files (default: {default_out})",
    )
    return parser


def main() -> int:
    args = build_parser().parse_args()
    for name in RECIPES:
        samples = render_clip(name)
        out_path = args.out_dir / f"{name}.wav"
        write_wav(out_path, samples)
        peak = max((abs(s) for s in samples), default=0.0)
        dur = len(samples) / SAMPLE_RATE
        print(f"wrote {out_path} ({dur:.3f}s, peak={peak:.3f})")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
