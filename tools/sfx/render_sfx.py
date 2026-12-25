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

# player.js SFX.chime: the note for each count, rising (counts above 6 replay the last one).
CHIME_NOTES = (523.0, 587.0, 659.0, 784.0, 880.0, 1047.0)

RECIPES: dict[str, str] = {
    "boing": "SFX.boing(): two sine sweeps (200->520 Hz over 0.18s, then 520->260 Hz at t=0.18s over 0.2s)",
    "brush": "SFX.brush(): bandpass-filtered noise at 3000 Hz (Q=0.7, dur=0.12s, peak=0.05)",
    "chime": "SFX.chime(n=0): triangle tone at notes[0]=523 Hz (dur=0.35s, peak=0.18)",
    "chime_1": "SFX.chime(n) for the count 1: triangle tone at CHIME_NOTES[0]=523 Hz (dur=0.35s, peak=0.18)",
    "chime_2": "SFX.chime(n) for the count 2: triangle tone at CHIME_NOTES[1]=587 Hz",
    "chime_3": "SFX.chime(n) for the count 3: triangle tone at CHIME_NOTES[2]=659 Hz",
    "chime_4": "SFX.chime(n) for the count 4: triangle tone at CHIME_NOTES[3]=784 Hz",
    "chime_5": "SFX.chime(n) for the count 5: triangle tone at CHIME_NOTES[4]=880 Hz",
    "chime_6": "SFX.chime(n) for the count 6 and up: triangle tone at CHIME_NOTES[5]=1047 Hz",
    "crunch": "SFX.crunch(): 3 bandpass noise bursts at 1800 Hz (Q=1.5, t=0/0.07/0.14s, dur=0.05s, peak=0.2)",
    "jingle": "SFX.jingle(): 5 sine tones (2093 + (i%3)*310 Hz) + highpass noise (6000 Hz) at t=0/0.07/0.14/0.24/0.31s",
    "pop": "SFX.pop(): sine sweep 300->900 Hz (dur=0.09s, peak=0.25)",
    "purr": "SFX.purr(): 3 lowpass-filtered (300 Hz) sawtooth tones at 70 Hz (t=0/0.25/0.5s, dur=0.2s, peak=0.07)",
    "sparkle": "SFX.sparkle(): 4 sine tones at 1400 + i*300 Hz (t=0/0.06/0.12/0.18s, dur=0.12s, peak=0.07)",
    "splash": "SFX.splash(): lowpass noise sweeping 3000->400 Hz (dur=0.4s, peak=0.18)",
    "whoosh": "SFX.whoosh(): bandpass noise sweeping 400->2400 Hz (Q=0.8, dur=0.35s, peak=0.1)",
    "voice_pip": "SFX.voice.pip(): two sawtooth sweeps 520->360 Hz and 500->340 Hz (bandpass 1100 Hz, Q=3, t=0/0.18s)",
    "voice_fern": "SFX.voice.fern(): two square tones 170 and 145 Hz (lowpass 900 Hz, vibrato 60 Hz at 38 Hz, t=0/0.2s)",
    "voice_tully": "SFX.voice.tully(): three sine sweeps 260->640, 320->720, 380->800 Hz (t=0/0.1/0.2s, dur=0.07s)",
    "voice_olive": "SFX.voice.olive(): two sine tones 420->400 Hz and 370->350 Hz (vibrato 7 Hz at 5 Hz, t=0/0.42s)",
    "voice_bo": "SFX.voice.bo(): two sine thumps 110->55 Hz with lowpass noise (t=0/0.18s, peak=0.5)",
    "voice_hazel": "SFX.voice.hazel(): four bandpass noise bursts at 2200 Hz (Q=2, t=0/0.12/0.24/0.36s)",
    "voice_luna": "SFX.voice.luna(): two triangle sweeps 480->820 and 820->560 Hz (vibrato 10 Hz at 6 Hz, lowpass 2000 Hz)",
    "voice_dot": "SFX.voice.dot(): a soft ladybird buzz, two small ones",
    "voice_pebble": "SFX.voice.pebble(): two tiny mouse squeaks",
    "voice_otto": "SFX.voice.otto(): two rising otter chirps",
    "voice_ember": "SFX.voice.ember(): two small fox-kit yips",
    "voice_nell": "SFX.voice.nell(): a robin tweet and a short trill",
    "voice_clover": "SFX.voice.clover(): a gentle two-part lamb baa",
    "voice_bramble": "SFX.voice.bramble(): a warm humming bear-cub rumble that rises at the end, never a growl",
    "voice_skip": "SFX.voice.skip(): two little crab claw clicks, each with a ping",
    "voice_gus": "SFX.voice.gus(): two slow soft snail slooshes",
    "voice_finn": "SFX.voice.finn(): two round seal-pup arfs",
    "voice_maple": "SFX.voice.maple(): a quick squirrel chitter",
    "voice_willow": "SFX.voice.willow(): two soft fawn snorts",
    "voice_matt": "SFX.voice.matt(): SFX.jingle()",
    "voice_misha": "SFX.voice.misha(): SFX.jingle()",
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
    vib: float = 0.0,
    vibf: float = 6.0,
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
        if vib:
            freq += vib * math.sin(2.0 * math.pi * vibf * u)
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


def _voice_pip(buf: list[float], rng: random.Random, sr: int) -> None:
    _add_tone(buf, osc_type="sawtooth", f0=520.0, f1=360.0, dur=0.14, peak=0.22, filt=("bandpass", 1100.0), q=3.0, sr=sr)
    _add_tone(
        buf, osc_type="sawtooth", f0=500.0, f1=340.0, t=0.18, dur=0.16, peak=0.22, filt=("bandpass", 1100.0), q=3.0, sr=sr
    )


def _voice_fern(buf: list[float], rng: random.Random, sr: int) -> None:
    for i, t in enumerate((0.0, 0.2)):
        _add_tone(
            buf, osc_type="square", f0=170.0 - i * 25.0, dur=0.13, t=t, peak=0.16, filt=("lowpass", 900.0),
            vib=60.0, vibf=38.0, sr=sr,
        )


def _voice_tully(buf: list[float], rng: random.Random, sr: int) -> None:
    for i, t in enumerate((0.0, 0.1, 0.2)):
        _add_tone(buf, f0=260.0 + i * 60.0, f1=640.0 + i * 80.0, t=t, dur=0.07, peak=0.25, sr=sr)


def _voice_olive(buf: list[float], rng: random.Random, sr: int) -> None:
    _add_tone(buf, f0=420.0, f1=400.0, dur=0.3, peak=0.3, vib=7.0, vibf=5.0, sr=sr)
    _add_tone(buf, f0=370.0, f1=350.0, t=0.42, dur=0.38, peak=0.3, vib=7.0, vibf=5.0, sr=sr)


def _voice_bo(buf: list[float], rng: random.Random, sr: int) -> None:
    for t in (0.0, 0.18):
        _add_tone(buf, f0=110.0, f1=55.0, t=t, dur=0.12, peak=0.5, sr=sr)
        _add_noise(buf, rng, t=t, dur=0.06, peak=0.12, filt=("lowpass", 500.0), sr=sr)


def _voice_hazel(buf: list[float], rng: random.Random, sr: int) -> None:
    for t in (0.0, 0.12, 0.24, 0.36):
        _add_noise(buf, rng, t=t, dur=0.06, peak=0.18, filt=("bandpass", 2200.0), q=2.0, sr=sr)


def _voice_luna(buf: list[float], rng: random.Random, sr: int) -> None:
    _add_tone(
        buf, osc_type="triangle", f0=480.0, f1=820.0, dur=0.45, peak=0.25, vib=10.0, vibf=6.0,
        filt=("lowpass", 2000.0), sr=sr,
    )
    _add_tone(
        buf, osc_type="triangle", f0=820.0, f1=560.0, t=0.45, dur=0.5, peak=0.22, vib=10.0, vibf=6.0,
        filt=("lowpass", 2000.0), sr=sr,
    )


def _voice_dot(buf: list[float], rng: random.Random, sr: int) -> None:
    _add_tone(buf, osc_type="triangle", f0=240.0, f1=260.0, dur=0.2, peak=0.12, filt=("lowpass", 900.0), vib=30.0, vibf=34.0, sr=sr)
    _add_tone(buf, osc_type="triangle", f0=240.0, f1=260.0, t=0.26, dur=0.2, peak=0.12, filt=("lowpass", 900.0), vib=30.0, vibf=34.0, sr=sr)


def _voice_pebble(buf: list[float], rng: random.Random, sr: int) -> None:
    _add_tone(buf, f0=1150.0, f1=1600.0, dur=0.08, peak=0.11, sr=sr)
    _add_tone(buf, f0=1150.0, f1=1600.0, t=0.15, dur=0.08, peak=0.11, sr=sr)


def _voice_otto(buf: list[float], rng: random.Random, sr: int) -> None:
    _add_tone(buf, f0=560.0, f1=1050.0, dur=0.11, peak=0.16, sr=sr)
    _add_tone(buf, f0=700.0, f1=1280.0, t=0.15, dur=0.12, peak=0.16, sr=sr)


def _voice_ember(buf: list[float], rng: random.Random, sr: int) -> None:
    _add_tone(buf, osc_type="triangle", f0=620.0, f1=900.0, dur=0.09, peak=0.18, filt=("lowpass", 2400.0), sr=sr)
    _add_tone(buf, osc_type="triangle", f0=620.0, f1=900.0, t=0.18, dur=0.09, peak=0.18, filt=("lowpass", 2400.0), sr=sr)


def _voice_nell(buf: list[float], rng: random.Random, sr: int) -> None:
    _add_tone(buf, f0=1800.0, f1=2300.0, dur=0.1, peak=0.09, sr=sr)
    _add_tone(buf, f0=2100.0, t=0.16, dur=0.06, peak=0.09, sr=sr)
    _add_tone(buf, f0=1900.0, t=0.24, dur=0.06, peak=0.09, sr=sr)
    _add_tone(buf, f0=2200.0, t=0.32, dur=0.06, peak=0.09, sr=sr)


def _voice_clover(buf: list[float], rng: random.Random, sr: int) -> None:
    _add_tone(buf, osc_type="sawtooth", f0=340.0, f1=319.6, dur=0.18, peak=0.14, filt=("lowpass", 1100.0), vib=18.0, vibf=9.0, sr=sr)
    _add_tone(buf, osc_type="sawtooth", f0=320.0, f1=300.8, t=0.26, dur=0.36, peak=0.14, filt=("lowpass", 1100.0), vib=18.0, vibf=9.0, sr=sr)


def _voice_bramble(buf: list[float], rng: random.Random, sr: int) -> None:
    _add_tone(buf, osc_type="triangle", f0=150.0, f1=140.0, dur=0.22, peak=0.2, filt=("lowpass", 600.0), vib=7.0, vibf=8.0, sr=sr)
    _add_tone(buf, osc_type="triangle", f0=150.0, f1=215.0, t=0.26, dur=0.34, peak=0.2, filt=("lowpass", 600.0), vib=7.0, vibf=8.0, sr=sr)


def _voice_skip(buf: list[float], rng: random.Random, sr: int) -> None:
    _add_noise(buf, rng, dur=0.03, peak=0.16, filt=("bandpass", 2600.0), q=4.0, sr=sr)
    _add_tone(buf, f0=1300.0, dur=0.05, peak=0.08, sr=sr)
    _add_noise(buf, rng, t=0.17, dur=0.03, peak=0.16, filt=("bandpass", 1900.0), q=4.0, sr=sr)
    _add_tone(buf, f0=950.0, t=0.17, dur=0.05, peak=0.08, sr=sr)


def _voice_gus(buf: list[float], rng: random.Random, sr: int) -> None:
    _add_noise(buf, rng, dur=0.26, peak=0.4, filt=("lowpass", 500.0), f1=1500.0, sr=sr)
    _add_noise(buf, rng, t=0.34, dur=0.26, peak=0.4, filt=("lowpass", 500.0), f1=1500.0, sr=sr)


def _voice_finn(buf: list[float], rng: random.Random, sr: int) -> None:
    _add_tone(buf, osc_type="triangle", f0=430.0, f1=300.0, dur=0.12, peak=0.2, filt=("lowpass", 1500.0), sr=sr)
    _add_tone(buf, osc_type="triangle", f0=430.0, f1=300.0, t=0.24, dur=0.12, peak=0.2, filt=("lowpass", 1500.0), sr=sr)


def _voice_maple(buf: list[float], rng: random.Random, sr: int) -> None:
    _add_tone(buf, osc_type="triangle", f0=1050.0, dur=0.04, peak=0.11, sr=sr)
    _add_tone(buf, osc_type="triangle", f0=1250.0, t=0.085, dur=0.04, peak=0.11, sr=sr)
    _add_tone(buf, osc_type="triangle", f0=1050.0, t=0.17, dur=0.04, peak=0.11, sr=sr)
    _add_tone(buf, osc_type="triangle", f0=1250.0, t=0.255, dur=0.04, peak=0.11, sr=sr)
    _add_tone(buf, osc_type="triangle", f0=1050.0, t=0.34, dur=0.04, peak=0.11, sr=sr)
    _add_tone(buf, osc_type="triangle", f0=1250.0, t=0.425, dur=0.04, peak=0.11, sr=sr)


def _voice_willow(buf: list[float], rng: random.Random, sr: int) -> None:
    _add_noise(buf, rng, dur=0.09, peak=0.12, filt=("lowpass", 900.0), sr=sr)
    _add_tone(buf, f0=230.0, f1=170.0, dur=0.09, peak=0.12, sr=sr)
    _add_noise(buf, rng, t=0.22, dur=0.09, peak=0.12, filt=("lowpass", 900.0), sr=sr)
    _add_tone(buf, f0=230.0, f1=170.0, t=0.22, dur=0.09, peak=0.12, sr=sr)


def _voice_jingle(buf: list[float], rng: random.Random, sr: int) -> None:
    for i, t in enumerate((0.0, 0.07, 0.14, 0.24, 0.31)):
        _add_tone(buf, f0=2093.0 + (i % 3) * 310.0, dur=0.18, t=t, peak=0.08, sr=sr)
        _add_noise(buf, rng, t=t, dur=0.08, peak=0.05, filt=("highpass", 6000.0), sr=sr)


VOICES = {
    "voice_pip": _voice_pip,
    "voice_fern": _voice_fern,
    "voice_tully": _voice_tully,
    "voice_olive": _voice_olive,
    "voice_bo": _voice_bo,
    "voice_hazel": _voice_hazel,
    "voice_luna": _voice_luna,
    "voice_dot": _voice_dot,
    "voice_pebble": _voice_pebble,
    "voice_otto": _voice_otto,
    "voice_ember": _voice_ember,
    "voice_nell": _voice_nell,
    "voice_clover": _voice_clover,
    "voice_bramble": _voice_bramble,
    "voice_skip": _voice_skip,
    "voice_gus": _voice_gus,
    "voice_finn": _voice_finn,
    "voice_maple": _voice_maple,
    "voice_willow": _voice_willow,
    "voice_matt": _voice_jingle,
    "voice_misha": _voice_jingle,
}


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
    elif name.startswith("chime_"):
        _add_tone(buf, osc_type="triangle", f0=CHIME_NOTES[int(name[6:]) - 1], dur=0.35, peak=0.18, sr=sr)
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
    elif name in VOICES:
        VOICES[name](buf, rng, sr)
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
        description="Render the Giggle Hollow SFX clips from prototype/src/player.js SFX to mono 22050 Hz 16-bit WAV.",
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
