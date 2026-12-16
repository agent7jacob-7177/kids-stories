#!/usr/bin/env python3
"""Render the narrator voice samples (A-D) and the aligned word timings.

Each engine lives in its own venv (see README.md); run this script with that
venv's python, wrapped in the CPU/memory guards:

  CUDA_VISIBLE_DEVICES= OMP_NUM_THREADS=6 env -u PYTHONPATH \
    systemd-run --user --scope -q -p MemoryMax=10G -p MemorySwapMax=2G \
    ~/.cache/kids-stories-voice/kokoro/.venv/bin/python tools/voice/render_samples.py kokoro

Engines: kokoro (A, B), chatterbox (C), qwen3tts (D), align (word timings
for one finished sample; run in the align venv).
"""
import argparse, json, subprocess, sys, tempfile, time, wave
from pathlib import Path

import numpy as np

ROOT = Path(__file__).resolve().parents[2]
STORY = ROOT / "stories/samples/edited/pips-big-paddle.json"
OUT = ROOT / "docs/design/voice/samples"
WORK = Path.home() / ".cache/kids-stories-voice/work"   # raw wavs + timing logs, not committed
PAUSE_S = 0.7

QWEN_INSTRUCT = ("A warm, gentle young woman reading a picture book aloud to a five-year-old child: "
                 "soft, smiling, unhurried, clear and kind, with a little sing-song wonder. "
                 "Not breathy, not a cartoon character.")


def lines():
    p = json.loads(STORY.read_text())["pages"][0]
    return [p["text"], p["help"]["prompt"], p["help"]["after"], "Let's do it together!"]


def write_wav(path, audio, sr):
    audio = np.clip(np.asarray(audio, dtype=np.float32), -1, 1)
    with wave.open(str(path), "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(sr)
        w.writeframes((audio * 32767).astype("<i2").tobytes())


def join(takes, sr, pause=PAUSE_S):
    """takes: list of float arrays, one per line -> (audio, line_start_times)."""
    gap = np.zeros(int(sr * pause), dtype=np.float32)
    parts, starts, t = [], [], 0.0
    for i, a in enumerate(takes):
        starts.append(t)
        parts.append(a); t += len(a) / sr
        if i < len(takes) - 1:
            parts.append(gap); t += pause
    return np.concatenate(parts), starts


def encode(wav, name):
    """Two-pass loudnorm to -16 LUFS, then AAC 96 kbps in .m4a."""
    OUT.mkdir(parents=True, exist_ok=True)
    dst = OUT / f"{name}.m4a"
    base = "loudnorm=I=-16:TP=-1.5:LRA=11"
    p1 = subprocess.run(["ffmpeg", "-hide_banner", "-i", str(wav), "-af", base + ":print_format=json",
                         "-f", "null", "-"], capture_output=True, text=True, check=True).stderr
    m = json.loads(p1[p1.rindex("{"):p1.rindex("}") + 1])
    af = (f"{base}:measured_I={m['input_i']}:measured_TP={m['input_tp']}:measured_LRA={m['input_lra']}"
          f":measured_thresh={m['input_thresh']}:offset={m['target_offset']}:linear=true")
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", str(wav), "-af", af, "-ar", "48000",
                    "-c:a", "aac", "-b:a", "96k", str(dst)], check=True)
    return dst


def finish(name, takes, sr, extra):
    WORK.mkdir(parents=True, exist_ok=True)
    audio, starts = join(takes, sr)
    wav = WORK / f"{name}.wav"
    write_wav(wav, audio, sr)
    dst = encode(wav, name)
    dur = len(audio) / sr
    return dur, starts, dst


def log(name, dur, compute, dst, extra=None):
    info = {"sample": name, "audio_s": round(dur, 2), "compute_s": round(compute, 1),
            "rtf_compute_per_audio": round(compute / dur, 2), "sr_model": extra.pop("sr", None),
            "file": str(dst.relative_to(ROOT)), **(extra or {})}
    WORK.mkdir(parents=True, exist_ok=True)
    (WORK / f"{name}.info.json").write_text(json.dumps(info, indent=1))
    print(json.dumps(info))


def run_reencode(args):
    """Redo loudnorm + AAC from the saved raw WAVs (no model needed, any python)."""
    for wav in sorted(WORK.glob("[A-D]-*.wav")):
        print(encode(wav, wav.stem))


# ---------------------------------------------------------------- engines
def run_kokoro(args):
    from kokoro import KPipeline
    voices = {"A-kokoro-af_heart": ("a", "af_heart"), "B-kokoro-af_bella": ("a", "af_bella")}
    pipe = KPipeline(lang_code="a", repo_id="hexgrad/Kokoro-82M")
    for name, (_, voice) in voices.items():
        takes, timings, t0, off = [], [], time.time(), 0.0
        gen = 0.0
        for text in lines():
            seg, t1 = [], time.time()
            for r in pipe(text, voice=voice, speed=0.9, split_pattern=None):
                seg.append(r.audio.numpy())
                for tok in (r.tokens or []):
                    if tok.start_ts is not None and tok.text.strip() and tok.text.strip(" ,.!?'") != "":
                        timings.append({"word": tok.text, "start": round(off + tok.start_ts + sum(len(s) for s in seg[:-1]) / 24000, 3),
                                        "end": round(off + tok.end_ts + sum(len(s) for s in seg[:-1]) / 24000, 3)})
            gen += time.time() - t1
            a = np.concatenate(seg); takes.append(a); off += len(a) / 24000 + PAUSE_S
        dur, starts, dst = finish(name, takes, 24000, {})
        (WORK / f"{name}.native-timings.json").write_text(json.dumps(timings, indent=1))
        log(name, dur, gen, dst, {"sr": 24000, "native_word_timings": len(timings)})


def run_chatterbox(args):
    import torch
    from chatterbox.tts import ChatterboxTTS
    torch.manual_seed(7)
    model = ChatterboxTTS.from_pretrained(device="cpu")
    takes, gen = [], 0.0
    for text in lines():
        t1 = time.time()
        # lower cfg_weight = slower, more deliberate pacing (default 0.5 read too fast)
        wav = model.generate(text, exaggeration=0.6, cfg_weight=0.3)
        gen += time.time() - t1
        takes.append(wav.squeeze().numpy())
    name = "C-chatterbox-default"
    dur, starts, dst = finish(name, takes, model.sr, {})
    log(name, dur, gen, dst, {"sr": model.sr})


def run_qwen3tts(args):
    import torch
    from qwen_tts import Qwen3TTSModel
    torch.manual_seed(7)
    model = Qwen3TTSModel.from_pretrained(args.model, device_map="cpu", dtype=torch.float32)
    takes, gen, sr = [], 0.0, 24000
    for text in lines():
        t1 = time.time()
        wavs, sr = model.generate_voice_design(text=text, language="English", instruct=QWEN_INSTRUCT)
        gen += time.time() - t1
        takes.append(np.asarray(wavs[0], dtype=np.float32))
    name = "D-qwen3tts-voicedesign"
    dur, starts, dst = finish(name, takes, sr, {})
    log(name, dur, gen, dst, {"sr": sr})


def run_align(args):
    """Forced alignment of a finished sample with torchaudio WAV2VEC2_ASR_BASE_960H.
    Lines are aligned separately (we know where each line starts: the takes are
    joined with a fixed pause), so one bad word cannot drift the rest."""
    import re, torch, torchaudio
    name = args.sample
    import soundfile as sf   # torchaudio.load needs torchcodec in recent releases
    data, sr = sf.read(str(WORK / f"{name}.wav"), dtype="float32")
    wav = torch.from_numpy(data).reshape(len(data), -1).T
    wav = torchaudio.functional.resample(wav.mean(0, keepdim=True), sr, 16000)
    bundle = torchaudio.pipelines.WAV2VEC2_ASR_BASE_960H
    model = bundle.get_model().eval()
    labels = bundle.get_labels(); d = {c: i for i, c in enumerate(labels)}
    with torch.inference_mode():
        emis = torch.log_softmax(model(wav)[0][0], -1)   # (frames, classes)
    ratio = wav.shape[1] / emis.shape[0] / 16000       # seconds per frame
    # find line boundaries from silence between the lines: the PAUSE_S gaps
    # are digital zeros in the raw wav, so they are exact.
    x = wav[0].numpy(); sil = np.abs(x) < 1e-4
    bounds, i, n, minrun = [], 0, len(x), int(0.5 * 16000)
    while i < n:
        if sil[i]:
            j = i
            while j < n and sil[j]: j += 1
            if j - i >= minrun: bounds.append((i, j))
            i = j
        else: i += 1
    texts = lines()
    edges = [0] + [b for pair in bounds for b in pair] + [n]
    segs = [(edges[2 * k], edges[2 * k + 1]) for k in range(len(edges) // 2)]
    segs = [(a, b) for a, b in segs if b - a > 1600]
    print("segments(s):", [(round(a/16000,2), round(b/16000,2)) for a, b in segs])
    assert len(segs) == len(texts), f"found {len(segs)} line segments, expected {len(texts)}"
    out = []
    for (a, b), text in zip(segs, texts):
        words = re.findall(r"[A-Za-z']+", text)
        fa, fb = int(a / 16000 / ratio), int(np.ceil(b / 16000 / ratio))
        e = emis[fa:fb]
        tr = "|".join(w.upper() for w in words)
        tgt = torch.tensor([[d[c] for c in tr]], dtype=torch.int32)
        al, sc = torchaudio.functional.forced_align(e[None], tgt, blank=0)
        spans = torchaudio.functional.merge_tokens(al[0], sc[0].exp())
        # spans are per character (word separators '|' included); group per word
        k, wi = 0, 0
        for w in words:
            ch = spans[k:k + len(w)]; k += len(w) + 1
            out.append({"word": w, "start": round((fa + ch[0].start) * ratio, 3),
                        "end": round((fa + ch[-1].end) * ratio, 3),
                        "score": round(float(np.mean([s.score for s in ch])), 3)})
    dst = OUT / f"{name}.words.json"
    dst.write_text(json.dumps([{k: v for k, v in w.items() if k != "score"} for w in out], indent=1))
    (WORK / f"{name}.words.scores.json").write_text(json.dumps(out, indent=1))
    low = [w for w in out if w["score"] < 0.5]
    print(f"{len(out)} words, mean score {np.mean([w['score'] for w in out]):.3f}, low(<0.5): {[w['word'] for w in low]}")


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("engine", choices=["kokoro", "chatterbox", "qwen3tts", "align", "reencode"])
    ap.add_argument("--sample", default="D-qwen3tts-voicedesign", help="align: sample name")
    ap.add_argument("--model", default="Qwen/Qwen3-TTS-12Hz-1.7B-VoiceDesign")
    a = ap.parse_args()
    {"kokoro": run_kokoro, "chatterbox": run_chatterbox, "qwen3tts": run_qwen3tts, "align": run_align, "reencode": run_reencode}[a.engine](a)
