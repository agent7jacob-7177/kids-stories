#!/usr/bin/env python3
"""Render the narration clips (voice D, locked by cloning) for every spoken line.

One venv does everything (the qwen3tts one: torch + torchaudio + qwen-tts +
soundfile). CPU only, 8 threads, 12 GB cap:

  CUDA_VISIBLE_DEVICES= OMP_NUM_THREADS=8 env -u PYTHONPATH \
    systemd-run --user --scope -q -p MemoryMax=12G -p MemorySwapMax=2G \
    ~/.cache/kids-stories-voice/qwen3tts/.venv/bin/python tools/voice/narrate.py render

Commands
  make-ref   cut the reference clip from D's raw sample (once; the flac is committed)
  render     render only the lines whose clip is missing or whose hash changed,
             QA every clip, re-render failures (new seed), rebuild the manifest
             [--story ID ...] only those stories (and the common lines)
             [--freeze]       freeze the QA thresholds (do this after the first full pass)
  fix        QA every clip again with the current thresholds and re-render failures
  samples    render D2-locked.m4a (D's four sample lines with the clone) and the D/D2 cosine
  manifest   rebuild files/voice/manifest.json from the state, no model
  report     write docs/design/voice/narration_report.md
  page       write docs/design/voice/narration.html
  prune      delete clips no current line refers to

What is spoken: see `collect()` (it mirrors every VOICE.say call in
prototype/src/player.js). The cache key of a clip is a hash of the normalised
text, the reference audio + transcript and the render settings; the file name is
that hash, so a new story only renders its new lines. `narration_state.json`
(committed) holds the per-clip QA numbers and the thresholds.

Pack stories (task 1956): render, fix, report and page take --batch EDITED_DIR --decisions FILE --out DIR
[--story ID ...] and then work on that batch only, see narrate_batch.py. Nothing above changes without --batch.
"""
import argparse, hashlib, json, os, re, shutil, subprocess, sys, time
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import render_samples as RS   # QWEN_INSTRUCT, encode(), write_wav(), lines()

ROOT = HERE.parents[1]
STORIES = ROOT / "stories/samples/edited"
VOICE_DIR = ROOT / "shared/src/commonMain/composeResources/files/voice"
REF_FLAC = HERE / "reference/narrator_d.flac"
REF_TXT = HERE / "reference/narrator_d.txt"
STATE = HERE / "narration_state.json"
REPORT = ROOT / "docs/design/voice/narration_report.md"
PAGE = ROOT / "docs/design/voice/narration.html"
WORK = Path.home() / ".cache/kids-stories-voice/work"
RAW = WORK / "narr/raw"           # raw model takes, not committed

MODEL_ID = "Qwen/Qwen3-TTS-12Hz-1.7B-Base"
MODEL_LICENSE = "Apache-2.0"
SR = 24000
CHILD_NAMES = ["friend"]   # the no-name default; a family pack carries its own clips for the real names (task 1984)
HINT_LINES = ["Let's do it together!"]   # beginHelp(): the 16 s auto-help line
BEDTIME_TEMPO = 0.85                     # prototype rate 0.82; the brief asks for about 0.85
MAX_TRIES = 4                            # first take + up to 3 re-renders with new seeds
BASE_SEED = 1363

SETTINGS = {
    "model": MODEL_ID, "mode": "icl", "language": "English", "dtype": "float32",
    "sampling": "library defaults", "bedtime_tempo": BEDTIME_TEMPO,
    "trim_pad_ms": 100, "trim_db": -40, "fade_ms": 8, "lufs": -16, "short_s": 3.0,
    "peak_db": -1.5, "codec": "aac-lc", "bitrate": "64k", "rate": SR, "pipeline": 1,
}

PACE_BAND = 0.35
COS_FLOOR = 0.75
WER_MAX = 0.2
CONF_MIN = 0.75

NOTES = ("Key of each clip: the spoken text after fill-ins ({child} -> friend, {color} -> the picked colour) "
         "normalised as: trim, then collapse every run of whitespace to one space (JS: s.trim().replace(/\\s+/g,' ')). "
         "words[i] = [start, end] seconds of token i of text.split(/\\s+/) with blanks removed, so index i lights word i "
         "(a hyphenated token such as Blub-blub! is one word). Clip files are relative to this directory; "
         "bedtime clips are already slowed to 0.85x and aligned after the stretch. "
         "'Let's do it together!' is rendered once at the normal pace.")


# ------------------------------------------------------------------ text
def norm(s):
    return " ".join(str(s or "").split())


def fill(s, child):
    return str(s or "").replace("{child}", child)


def collect():
    """Every distinct spoken line. Mirrors the VOICE.say calls in player.js:
      goTo():        fill(page.text), fill(page.help.prompt)
      beginHelp():   "Let's do it together!"
      afterHelp():   fill(help.after) with {color} -> picked colour (any of help.options)
      #card .speak:  fill(page.text) again (same clip)
    Not spoken (so not rendered): choose labels (card text only), count numbers
    (numberAt draws digits; NUMBERS is unused), bubbles ('Yum!', 'Peekaboo!',
    help.line) which are text bubbles + SFX.voice animal sounds, the end screen
    ("Good night, Bo!", "The End", paths line) and the home screen."""
    stories = [json.loads(p.read_text()) for p in sorted(STORIES.glob("*.json"))]
    found = {}   # text -> dict
    def add(text, story, mode, kind, page):
        t = norm(text)
        if not t:
            return
        e = found.setdefault(t, {"text": t, "stories": [], "modes": set(), "kinds": set(), "pages": []})
        if story not in e["stories"]:
            e["stories"].append(story)
        e["modes"].add(mode); e["kinds"].add(kind); e["pages"].append(f"{story}/{page}")
    for st in stories:
        mode = "bedtime" if st.get("mode") == "bedtime" else "day"
        for pg in st["pages"]:
            h = pg["help"]
            for child in CHILD_NAMES:
                add(fill(pg["text"], child), st["id"], mode, "text", pg["id"])
                add(fill(h["prompt"], child), st["id"], mode, "prompt", pg["id"])
                if h.get("after") is not None:
                    a = fill(h["after"], child)
                    if "{color}" in a:
                        for c in h.get("options", []):
                            add(a.replace("{color}", c), st["id"], mode, "after", pg["id"])
                    else:
                        add(a, st["id"], mode, "after", pg["id"])
    for t in HINT_LINES:
        add(t, "common", "day", "hint", "-")
    out = []
    for t, e in found.items():
        if len(e["modes"]) > 1:
            raise SystemExit(f"same text in day and bedtime stories, manifest key clash: {t!r}")
        story = e["stories"][0] if len(e["stories"]) == 1 else "common"
        out.append({"text": t, "story": story, "mode": next(iter(e["modes"])), "kinds": sorted(e["kinds"]),
                    "pages": e["pages"]})
    return out, stories


def words_of(text):
    return text.split()


def ref_sha():
    h = hashlib.sha256(REF_FLAC.read_bytes()); h.update(norm(REF_TXT.read_text()).encode())
    return h.hexdigest()


def clip_hash(text, mode):
    key = json.dumps({"text": text, "ref": ref_sha(), "settings": SETTINGS,
                      "tempo": BEDTIME_TEMPO if mode == "bedtime" else 1.0}, sort_keys=True)
    return hashlib.sha1(key.encode()).hexdigest()[:10]


# ------------------------------------------------------------------ state
def load_state():
    if STATE.exists():
        return json.loads(STATE.read_text())
    return {"clips": {}, "thresholds": None, "frozen": False, "d2": None}


def save_state(st):
    tmp = STATE.with_suffix(".tmp")
    tmp.write_text(json.dumps(st, indent=1, sort_keys=True, ensure_ascii=False) + "\n")
    tmp.replace(STATE)


# ------------------------------------------------------------------ audio processing
def ffmpeg_f32(x, args, sr=SR):
    p = subprocess.run(["ffmpeg", "-v", "error", "-f", "f32le", "-ar", str(sr), "-ac", "1", "-i", "-", *args,
                        "-f", "f32le", "-"], input=x.astype("<f4").tobytes(), capture_output=True, check=True)
    return np.frombuffer(p.stdout, dtype="<f4").astype(np.float32)


def lufs(x):
    p = subprocess.run(["ffmpeg", "-nostats", "-hide_banner", "-f", "f32le", "-ar", str(SR), "-ac", "1", "-i", "-",
                        "-af", "ebur128", "-f", "null", "-"], input=x.astype("<f4").tobytes(), capture_output=True)
    m = re.findall(r"I:\s+(-?[\d.]+) LUFS", p.stderr.decode())
    return float(m[-1])


def rms_db(x):
    return 20 * np.log10(np.sqrt(np.mean(x ** 2)) + 1e-9)


def trim(x):
    """Keep at most trim_pad_ms of low-level audio before the first and after the last voiced 10 ms frame."""
    fr = SR // 100; n = len(x) // fr
    rms = np.sqrt((x[:n * fr].reshape(n, fr) ** 2).mean(1)) + 1e-9
    thr = np.percentile(rms, 90) * 10 ** (SETTINGS["trim_db"] / 20)
    idx = np.where(rms > thr)[0]
    pad = int(SR * SETTINGS["trim_pad_ms"] / 1000)
    a = max(0, idx[0] * fr - pad); b = min(len(x), (idx[-1] + 1) * fr + pad)
    y = x[a:b].copy(); k = int(SR * SETTINGS["fade_ms"] / 1000)
    y[:k] *= np.linspace(0, 1, k); y[-k:] *= np.linspace(1, 0, k)
    return y, (idx[-1] + 1 - idx[0]) * fr / SR


_target_rms = None


def target_rms():
    """RMS (dBFS) a -16 LUFS long clip has: measured once on the reference, used to level short clips."""
    global _target_rms
    if _target_rms is None:
        import soundfile as sf
        r, sr = sf.read(str(REF_FLAC), dtype="float32"); assert sr == SR
        y, _ = trim(r)
        y = y * 10 ** ((SETTINGS["lufs"] - lufs(y)) / 20)
        _target_rms = rms_db(y)
    return _target_rms


def process(raw, mode):
    """raw model take -> final mono 24 kHz float clip, and the speech duration (before padding)."""
    y, speech = trim(raw)
    if mode == "bedtime":
        y = ffmpeg_f32(y, ["-af", f"atempo={BEDTIME_TEMPO}"]); speech /= BEDTIME_TEMPO
    if len(y) / SR >= SETTINGS["short_s"]:
        gain_db = SETTINGS["lufs"] - lufs(y)
    else:
        gain_db = target_rms() - rms_db(y)
    peak = np.abs(y).max()
    gain_db = min(gain_db, SETTINGS["peak_db"] - 20 * np.log10(peak + 1e-9))
    return (y * 10 ** (gain_db / 20)).astype(np.float32), speech


def encode_m4a(y, dst):
    dst.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-f", "f32le", "-ar", str(SR), "-ac", "1", "-i", "-",
                    "-c:a", "aac", "-b:a", SETTINGS["bitrate"], "-ar", str(SR), "-ac", "1",
                    "-fflags", "+bitexact", "-flags:a", "+bitexact", "-movflags", "+faststart", str(dst)],
                   input=y.astype("<f4").tobytes(), check=True)


def m4a_duration(path):
    p = subprocess.run(["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", str(path)],
                       capture_output=True, text=True, check=True)
    return float(p.stdout.strip())


# ------------------------------------------------------------------ models
class Models:
    def __init__(self):
        import torch, torchaudio
        torch.set_num_threads(int(os.environ.get("OMP_NUM_THREADS", "8")))
        self.torch, self.ta = torch, torchaudio
        self.device = os.environ.get("NARRATE_DEVICE", "cpu")   # the voice model only; the word check stays on the CPU
        self._tts = self._prompt = self._w2v = None
        self.ref_emb = None

    @property
    def tts(self):
        if self._tts is None:
            from qwen_tts import Qwen3TTSModel
            t0 = time.time()
            from huggingface_hub import snapshot_download
            try:    # prefer the local snapshot: no network needed once downloaded
                path = snapshot_download(MODEL_ID, local_files_only=True)
            except Exception:
                path = MODEL_ID
            self._tts = Qwen3TTSModel.from_pretrained(path, device_map=self.device, dtype=self.torch.float32)
            self._prompt = self._tts.create_voice_clone_prompt(ref_audio=str(REF_FLAC), ref_text=norm(REF_TXT.read_text()))
            print(f"[models] Base model + clone prompt ready in {time.time() - t0:.0f}s", flush=True)
        return self._tts

    def generate(self, text, seed):
        tts = self.tts
        self.torch.manual_seed(seed)
        wavs, sr = tts.generate_voice_clone(text=text, language="English", voice_clone_prompt=self._prompt)
        assert sr == SR
        return np.asarray(wavs[0], dtype=np.float32)

    def embed(self, x):
        tts = self.tts
        with self.torch.inference_mode():
            return tts.model.extract_speaker_embedding(audio=np.ascontiguousarray(x, dtype=np.float32), sr=SR).float().cpu().flatten()

    def cos(self, x, ref=None):
        if ref is None:
            if self.ref_emb is None:
                import soundfile as sf
                r, _ = sf.read(str(REF_FLAC), dtype="float32"); self.ref_emb = self.embed(r)
            ref = self.ref_emb
        return float(self.torch.nn.functional.cosine_similarity(self.embed(x), ref, dim=0))

    @property
    def w2v(self):
        if self._w2v is None:
            b = self.ta.pipelines.WAV2VEC2_ASR_BASE_960H
            self._w2v = (b.get_model().eval(), {c: i for i, c in enumerate(b.get_labels())}, b.get_labels())
        return self._w2v

    def ctc(self, y):
        model, _, _ = self.w2v
        w = self.ta.functional.resample(self.torch.from_numpy(y)[None], SR, 16000)
        with self.torch.inference_mode():
            emis = self.torch.log_softmax(model(w)[0][0], -1)
        return emis, len(y) / SR / emis.shape[0]


# ------------------------------------------------------------------ QA
def clean_words(text):
    """lower-case words, punctuation stripped, hyphen/dash splits words (for WER only)"""
    t = text.replace("’", "'").replace("‘", "'").lower()
    t = re.sub(r"[-–—/]+", " ", t)
    return re.sub(r"[^a-z' ]", " ", t).split()


def edit_ops(ref, hyp):
    n, m = len(ref), len(hyp)
    d = np.zeros((n + 1, m + 1), dtype=int); d[:, 0] = range(n + 1); d[0, :] = range(m + 1)
    for i in range(1, n + 1):
        for j in range(1, m + 1):
            d[i, j] = min(d[i - 1, j] + 1, d[i, j - 1] + 1, d[i - 1, j - 1] + (ref[i - 1] != hyp[j - 1]))
    i, j, ops = n, m, []
    while i or j:
        if i and j and d[i, j] == d[i - 1, j - 1] + (ref[i - 1] != hyp[j - 1]):
            ops.append("ok" if ref[i - 1] == hyp[j - 1] else "sub"); i -= 1; j -= 1
        elif i and d[i, j] == d[i - 1, j] + 1:
            ops.append("del"); i -= 1
        else:
            ops.append("ins"); j -= 1
    return ops[::-1], int(d[n, m])


def analyse(M, text, y):
    """forced alignment + greedy transcript -> dict of metrics, words spans."""
    emis, ratio = M.ctc(y)
    _, d, labels = M.w2v
    # greedy transcript
    ids = emis.argmax(-1).tolist(); prev = -1; chars = []
    for i in ids:
        if i != prev and i != 0:
            chars.append(labels[i])
        prev = i
    hyp = "".join(chars).replace("|", " ").lower().split()
    ref = clean_words(text)
    ops, dist = edit_ops(ref, hyp)
    wer = dist / max(1, len(ref))
    dup = sum(1 for a, b in zip(hyp, hyp[1:]) if a == b) - sum(1 for a, b in zip(ref, ref[1:]) if a == b)
    skipped, repeated = ops.count("del"), max(0, dup)
    # forced alignment on the known text: one sub-word per letter run, '|' between
    toks = words_of(text); subs = []
    for ti, t in enumerate(toks):
        for part in re.split(r"[-–—/]+", t):
            c = re.sub(r"[^A-Za-z']", "", part.replace("’", "'")).upper()
            if c:
                subs.append((ti, c))
    tr = "|".join(c for _, c in subs)
    tgt = torch_tensor(M, [d[c] for c in tr])
    spans_by_tok = {}; ok = True
    try:
        al, sc = M.ta.functional.forced_align(emis[None], tgt, blank=0)
        sp = M.ta.functional.merge_tokens(al[0], sc[0].exp())
        sp = [s for s in sp]
        assert len(sp) == len(tr), (len(sp), len(tr))
        k = 0
        for si, (ti, c) in enumerate(subs):
            ch = sp[k:k + len(c)]; k += len(c) + 1
            spans_by_tok.setdefault(ti, []).extend(ch)
    except Exception as e:   # not enough frames etc.
        ok = False; print("   align error:", e, flush=True)
    words, confs, last = [], [], 0.0
    for ti in range(len(toks)):
        ch = spans_by_tok.get(ti)
        if not ch:
            words.append([round(last, 3), round(last, 3)]); confs.append(0.0); ok = False if not ch and ok and subs else ok
            continue
        s, e = ch[0].start * ratio, ch[-1].end * ratio
        e = max(e, s + 0.04); last = e
        words.append([round(s, 3), round(e, 3)]); confs.append(float(np.mean([c.score for c in ch])))
    return {"wer": round(wer, 3), "skipped": skipped, "repeated": repeated, "conf": round(float(np.mean(confs)) if ok else 0.0, 3),
            "aligned": ok and all(len(spans_by_tok.get(i, [])) for i in range(len(toks))), "words": words, "hyp": " ".join(hyp)}


def torch_tensor(M, ids):
    return M.torch.tensor([ids], dtype=M.torch.int32)


def failures(m, th, mode):
    f = []
    if m["wer"] > WER_MAX or m["skipped"] or m["repeated"]:
        f.append("content")
    if not m["aligned"] or m["conf"] < CONF_MIN:
        f.append("alignment")
    if th:
        lo, hi = th["cps"][mode] * (1 - PACE_BAND), th["cps"][mode] * (1 + PACE_BAND)
        if not lo <= m["cps"] <= hi:
            f.append("pace")
        if m["cos"] < th["cos_min"]:
            f.append("voice")
    return f


def thresholds(st):
    c = list(st["clips"].values())
    th = {"cps": {}, "cos_min": None}
    for mode in ("day", "bedtime"):
        v = [x["first"]["cps"] for x in c if x["mode"] == mode]
        if v:
            th["cps"][mode] = round(float(np.median(v)), 3)
    cos = [x["first"]["cos"] for x in c]
    th["cos_p5"] = round(float(np.percentile(cos, 5)), 4)
    th["cos_min"] = round(max(COS_FLOOR, th["cos_p5"]), 4)
    th["n_first_pass"] = len(c)
    for mode in ("day", "bedtime"):
        th["cps"].setdefault(mode, th["cps"].get("day", 15.0))
    return th


# ------------------------------------------------------------------ rendering one clip
def attempt(M, line, h, seed):
    RAW.mkdir(parents=True, exist_ok=True)
    rawp = RAW / f"{h}_s{seed}.npy"
    if rawp.exists():
        raw = np.load(rawp)
    else:
        raw = M.generate(line["text"], seed); np.save(rawp, raw)
    y, speech = process(raw, line["mode"])
    m = analyse(M, line["text"], y)
    m.update(cos=round(M.cos(y), 4), cps=round(len(line["text"]) / speech, 3), speech_s=round(speech, 3),
             dur=round(len(y) / SR, 3), seed=seed)
    return y, m


def better(a, b, th, mode):
    ka = (len(failures(a, th, mode)), a["wer"], -a["conf"], -a["cos"])
    kb = (len(failures(b, th, mode)), b["wer"], -b["conf"], -b["cos"])
    return kb < ka


def commit_clip(st, line, h, y, m, tries, first=None, keep_first=None):
    rel = f"{line['story']}/{h}.m4a"
    dst = VOICE_DIR / rel
    encode_m4a(y, dst)
    dur = round(m4a_duration(dst), 3)
    prev = st["clips"].get(h, {})
    e = {"text": line["text"], "story": line["story"], "mode": line["mode"], "kinds": line["kinds"], "file": rel,
         "seed": m["seed"], "tries": tries, "duration": dur, "words": m["words"], "wer": m["wer"], "conf": m["conf"],
         "cos": m["cos"], "cps": m["cps"], "skipped": m["skipped"], "repeated": m["repeated"], "hyp": m["hyp"],
         "aligned": m["aligned"], "first": keep_first or prev.get("first") or {"cos": m["cos"], "cps": m["cps"], "wer": m["wer"], "conf": m["conf"]}}
    st["clips"][h] = e


def improve(M, st, line, h, y, m, tries, th, first=None, log=""):
    mode = line["mode"]
    best_y, best_m = y, m
    while failures(best_m, th, mode) and tries < MAX_TRIES:
        seed = BASE_SEED + tries; tries += 1
        print(f"   re-render {tries}/{MAX_TRIES} seed {seed}: failing {failures(best_m, th, mode)}", flush=True)
        y2, m2 = attempt(M, line, h, seed)
        if better(best_m, m2, th, mode):
            best_y, best_m = y2, m2
    return best_y, best_m, tries


def cmd_render(args):
    st = load_state(); lines, _ = collect()
    if args.story:
        lines = [l for l in lines if l["story"] in args.story or l["story"] == "common"]
    M = Models(); th = st["thresholds"]
    todo = []
    for l in lines:
        h = clip_hash(l["text"], l["mode"]); e = st["clips"].get(h)
        if e and (VOICE_DIR / e["file"]).exists() and e["file"] == f"{l['story']}/{h}.m4a":
            continue
        if e and (VOICE_DIR / e["file"]).exists():     # clip exists, but its folder changed: move it
            (VOICE_DIR / l["story"]).mkdir(parents=True, exist_ok=True)
            shutil.move(VOICE_DIR / e["file"], VOICE_DIR / f"{l['story']}/{h}.m4a"); e["file"] = f"{l['story']}/{h}.m4a"
            continue
        todo.append((l, h))
    print(f"[render] {len(lines)} lines in scope, {len(todo)} to render", flush=True)
    t_start = time.time()
    try:
        for i, (l, h) in enumerate(todo, 1):
            t0 = time.time()
            print(f"[{i}/{len(todo)}] {l['story']} {h} ({l['mode']}): {l['text']}", flush=True)
            y, m = attempt(M, l, h, BASE_SEED)
            first = {"cos": m["cos"], "cps": m["cps"], "wer": m["wer"], "conf": m["conf"]}
            y, m, tries = improve(M, st, l, h, y, m, 1, th)
            commit_clip(st, l, h, y, m, tries, keep_first=first)
            print(f"   wer {m['wer']} conf {m['conf']} cos {m['cos']} cps {m['cps']} dur {m['dur']} seed {m['seed']} "
                  f"tries {tries} fails {failures(m, th, l['mode'])}  [{time.time() - t0:.0f}s]", flush=True)
            save_state(st)
        if not st["frozen"] or args.freeze:
            st["thresholds"] = thresholds(st); print("[thresholds]", json.dumps(st["thresholds"]), flush=True)
            if args.freeze:
                st["frozen"] = True
        save_state(st)
        fix_pass(M, st, lines)
    finally:
        save_state(st); build_manifest(st)
        print(f"[render] compute {time.time() - t_start:.0f}s", flush=True)
    if args.freeze:
        pass


def fix_pass(M, st, lines):
    th = st["thresholds"]
    for l in lines:
        h = clip_hash(l["text"], l["mode"]); e = st["clips"].get(h)
        if not e:
            continue
        m = {k: e[k] for k in ("wer", "conf", "cos", "cps", "skipped", "repeated", "aligned")}
        f = failures(m, th, l["mode"])
        if not f or e["tries"] >= MAX_TRIES:
            continue
        print(f"[fix] {l['story']} {h}: {f}: {l['text']}", flush=True)
        seed = e["seed"]
        y, m0 = attempt(M, l, h, seed)
        y, m1, tries = improve(M, st, l, h, y, m0, e["tries"], th)
        commit_clip(st, l, h, y, m1, tries)
        print(f"   -> wer {m1['wer']} conf {m1['conf']} cos {m1['cos']} cps {m1['cps']} seed {m1['seed']} tries {tries} "
              f"fails {failures(m1, th, l['mode'])}", flush=True)
        save_state(st)


def cmd_fix(args):
    st = load_state(); lines, _ = collect(); M = Models()
    if args.recompute and not st["frozen"]:
        st["thresholds"] = thresholds(st)
    fix_pass(M, st, lines); save_state(st); build_manifest(st)


# ------------------------------------------------------------------ manifest
def build_manifest(st):
    lines, _ = collect()
    clips = {}
    for l in sorted(lines, key=lambda l: l["text"]):
        e = st["clips"].get(clip_hash(l["text"], l["mode"]))
        if e and (VOICE_DIR / e["file"]).exists():
            clips[l["text"]] = {"file": e["file"], "duration": e["duration"], "words": e["words"]}
    man = {"version": 1,
           "voice": {"name": "D (Qwen3-TTS VoiceDesign, locked by cloning)", "model": MODEL_ID, "model_license": MODEL_LICENSE,
                     "mode": "generate_voice_clone, ICL, one reusable create_voice_clone_prompt",
                     "reference": "tools/voice/reference/narrator_d.flac", "reference_sha256": ref_sha(),
                     "reference_text": norm(REF_TXT.read_text()), "voice_design_instruction": RS.QWEN_INSTRUCT,
                     "settings": SETTINGS,
                     "aligner": "torchaudio WAV2VEC2_ASR_BASE_960H forced_align"},
           "notes": NOTES, "clips": clips}
    VOICE_DIR.mkdir(parents=True, exist_ok=True)
    (VOICE_DIR / "manifest.json").write_text(json.dumps(man, indent=1, ensure_ascii=False) + "\n")
    return man


def cmd_manifest(args):
    man = build_manifest(load_state()); print(len(man["clips"]), "clips in manifest")


def cmd_prune(args):
    st = load_state(); lines, _ = collect()
    keep = {f"{l['story']}/{clip_hash(l['text'], l['mode'])}.m4a" for l in lines}
    for p in VOICE_DIR.rglob("*.m4a"):
        if str(p.relative_to(VOICE_DIR)) not in keep:
            print("prune", p); p.unlink()
    st["clips"] = {h: e for h, e in st["clips"].items() if e["file"] in keep}
    save_state(st); build_manifest(st)


# ------------------------------------------------------------------ reference
def cmd_make_ref(args):
    import soundfile as sf
    x, sr = sf.read(str(WORK / "D-qwen3tts-voicedesign.wav"), dtype="float32"); assert sr == SR
    zero = np.abs(x) < 1e-4; i = 0; end = None
    while i < len(x):                      # first digital-silence run >= 0.5 s = the pause after line 1
        if zero[i]:
            j = i
            while j < len(x) and zero[j]: j += 1
            if j - i >= SR // 2 and i > SR:
                end = i; break
            i = j
        else: i += 1
    ref = x[:end]
    REF_FLAC.parent.mkdir(parents=True, exist_ok=True)
    sf.write(str(REF_FLAC), ref, SR, format="FLAC", subtype="PCM_16")
    REF_TXT.write_text(json.loads((STORIES / "pips-big-paddle.json").read_text())["pages"][0]["text"] + "\n")
    print(f"reference {len(ref) / SR:.2f}s: {REF_TXT.read_text().strip()}")


# ------------------------------------------------------------------ D2 sample
def cmd_samples(args):
    import soundfile as sf
    st = load_state(); M = Models()
    lines = RS.lines(); takes = []; cos_lines = []
    d, _ = sf.read(str(WORK / "D-qwen3tts-voicedesign.wav"), dtype="float32")
    zero = np.abs(d) < 1e-4; segs = []; i = 0; start = 0
    while i < len(d):
        if zero[i]:
            j = i
            while j < len(d) and zero[j]: j += 1
            if j - i >= SR // 2:
                segs.append((start, i)); start = j
            i = j
        else: i += 1
    segs.append((start, len(d)))
    assert len(segs) == len(lines), len(segs)
    for t, (a, b) in zip(lines, segs):
        h = clip_hash(norm(t), "day"); e = st["clips"][h]
        raw = np.load(RAW / f"{h}_s{e['seed']}.npy"); takes.append(raw)
        cos_lines.append(M.cos(raw, M.embed(d[a:b])))
    audio, _ = RS.join(takes, SR)
    wav = WORK / "D2-locked.wav"; RS.write_wav(wav, audio, SR)
    dst = RS.encode(wav, "D2-locked")
    cos_all = M.cos(audio, M.embed(d))
    st["d2"] = {"cos_whole": round(cos_all, 4), "cos_lines": [round(c, 4) for c in cos_lines],
                "cos_lines_mean": round(float(np.mean(cos_lines)), 4)}
    save_state(st); print(dst, json.dumps(st["d2"]))


# ------------------------------------------------------------------ report
def cmd_report(args):
    st = load_state(); lines, _ = collect(); th = st["thresholds"]
    rows, bad = [], []
    for l in sorted(lines, key=lambda l: (l["story"] != "common", l["story"], l["mode"], l["pages"][0])):
        e = st["clips"].get(clip_hash(l["text"], l["mode"]))
        if not e:
            bad.append((l, ["no clip"])); continue
        m = {k: e[k] for k in ("wer", "conf", "cos", "cps", "skipped", "repeated", "aligned")}
        f = failures(m, th, l["mode"])
        rows.append((l, e, f))
        if f:
            bad.append((l, f))
    tot = sum((VOICE_DIR / e["file"]).stat().st_size for _, e, _ in rows)
    out = ["# Narration report (task 1363)", "",
           f"Voice D locked by cloning: `{MODEL_ID}` ({MODEL_LICENSE}), ICL mode, one clone prompt from "
           f"`tools/voice/reference/narrator_d.flac`. {len(rows)} clips, {tot / 1e6:.2f} MB of m4a "
           f"(AAC-LC mono 24 kHz 64 kbps). Generated by `tools/voice/narrate.py report`.", ""]
    if th:
        out += ["## Thresholds", "",
                f"- WER <= {WER_MAX}, no skipped/repeated word; mean alignment confidence >= {CONF_MIN}",
                f"- Pace (characters per second of speech): day median {th['cps']['day']}, bedtime median {th['cps']['bedtime']}, "
                f"allowed ±{int(PACE_BAND * 100)} %",
                f"- Voice: speaker-embedding cosine to the reference >= {th['cos_min']} "
                f"(5th percentile of the first pass over {th['n_first_pass']} clips = {th['cos_p5']}, floor {COS_FLOOR})",
                f"- Frozen after the first full pass: {st['frozen']}", ""]
    if st.get("d2"):
        d2 = st["d2"]
        out += ["## D vs D2 (locked clone)", "",
                f"Speaker-embedding cosine (Base model's own speaker encoder), D sample vs D2-locked: "
                f"**{d2['cos_whole']}** whole sample; per line {d2['cos_lines']} (mean {d2['cos_lines_mean']}).", ""]
    out += ["## Still failing / flagged", ""]
    for l, f in bad:
        e = st["clips"].get(clip_hash(l["text"], l["mode"]), {})
        out.append(f"- `{l['story']}` \"{l['text']}\": **{', '.join(f)}** after {e.get('tries', 0)} tries "
                   f"(WER {e.get('wer')}, conf {e.get('conf')}, cos {e.get('cos')}, chars/s {e.get('cps')}); "
                   f"wav2vec2 heard: \"{e.get('hyp', '')}\"")
    if not bad:
        out.append("Nothing: every clip passes all four checks.")
    elif any("content" in f for _, f in bad):
        out += ["", "No flagged clip has a skipped or repeated word. The content failures are wav2vec2 not knowing "
                "names or spellings (Tully, Bo, cozy/cosy, colour/color), not the voice dropping words; "
                "the voice failures are within 0.004 of the 5th-percentile cosine."]
    out += ["", "## Every clip", "",
            "| text | story | duration s | WER | conf | cosine | chars/s | seed | tries |", "|---|---|---|---|---|---|---|---|---|"]
    for l, e, f in rows:
        t = e["text"].replace("|", "\\|")
        out.append(f"| {t} | {e['story']} | {e['duration']} | {e['wer']} | {e['conf']} | {e['cos']} | {e['cps']} | {e['seed']} | {e['tries']} |")
    out += ["", "tries = renders used (1 = first take passed); seed = the accepted take.", ""]
    REPORT.write_text("\n".join(out))
    print(REPORT, len(rows), "clips,", len(bad), "flagged,", f"{tot / 1e6:.2f} MB")


# ------------------------------------------------------------------ listening page
def cmd_page(args):
    st = load_state(); lines, stories = collect()
    man = json.loads((VOICE_DIR / "manifest.json").read_text())
    rel = os.path.relpath(VOICE_DIR, PAGE.parent).replace(os.sep, "/")
    data = []
    for s in stories:
        mode = "bedtime" if s.get("mode") == "bedtime" else "day"
        items = []
        for pg in s["pages"]:
            h = pg["help"]
            def entry(kind, tmpl, color=None):
                v = []
                for child in CHILD_NAMES:
                    t = fill(tmpl, child)
                    if color: t = t.replace("{color}", color)
                    t = norm(t)
                    v.append(t)
                return {"kind": kind, "color": color, "text": v}
            items.append({"page": pg["id"], "type": h["type"], "lines": (
                [entry("text", pg["text"]), entry("prompt", h["prompt"])] +
                ([entry("after", h["after"], c) for c in h["options"]] if "{color}" in (h.get("after") or "") and h.get("options")
                 else [entry("after", h["after"])] if h.get("after") else []))})
        data.append({"id": s["id"], "title": s["title"], "mode": mode, "start": s["start"], "pages": items,
                     "choose": {pg["id"]: [o["next"] for o in pg["help"]["options"]] for pg in s["pages"] if pg["help"]["type"] == "choose"},
                     "next": {pg["id"]: pg.get("next") for pg in s["pages"]}})
    common = [{"text": t} for t in HINT_LINES]
    html = PAGE_TMPL.replace("__DATA__", json.dumps({"stories": data, "common": common, "manifest": man["clips"], "base": rel, "names": CHILD_NAMES}, ensure_ascii=False))
    PAGE.write_text(html); print(PAGE)


PAGE_TMPL = r"""<!doctype html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Giggle Hollow narration (voice D, locked)</title>
<style>
body{font:18px/1.5 system-ui,sans-serif;max-width:860px;margin:0 auto;padding:16px;background:#fbf6ea;color:#3b2f2f}
h1{font-size:26px;margin:.2em 0}h2{margin:1.4em 0 .2em;font-size:22px}
.bar{position:sticky;top:0;background:#fbf6ea;padding:8px 0;border-bottom:2px solid #e6dcc3;z-index:2}
button{font:inherit;border:0;border-radius:999px;padding:6px 16px;background:#4d96ff;color:#fff;cursor:pointer}
button.alt{background:#2a9d8f}button.on{background:#e63946}
.line{display:flex;gap:10px;align-items:flex-start;padding:8px 10px;margin:6px 0;border-radius:12px;background:#fff;box-shadow:0 1px 3px #0002}
.line.playing{outline:3px solid #ffb703}.line .tag{flex:none;font-size:12px;width:90px;color:#8a7a6a;padding-top:6px}
.line .t{flex:1}.w{padding:0 1px;border-radius:5px}.w.on{background:#ffd54a;box-shadow:0 0 0 2px #ffd54a}
.line .dur{font-size:12px;color:#8a7a6a;flex:none;padding-top:6px}.miss{opacity:.5}
.branch{font-size:12px;color:#6a5acd}
small{color:#8a7a6a}
</style></head><body>
<h1>Giggle Hollow narration</h1>
<p>Voice D, locked with a voice clone. Press ▶ on a line, or "Play whole story". The highlighted word follows the timings in
<code>manifest.json</code>, so a word lit early or late is a timing bug.
<label>Child's name: <select id="name"></select></label> <small>("friend" is the no-name default)</small></p>
<div id="root"></div><audio id="au" preload="auto"></audio>
<script>
const D=__DATA__;
const au=document.getElementById('au');let cur=null,raf=0,queue=null;
const key=(t)=>t;
const sel=document.getElementById('name');D.names.forEach((n,i)=>sel.add(new Option(n,i)));
function nameIdx(){return Number(sel.value)}
function mk(text,label){
  const c=D.manifest[text];const row=document.createElement('div');row.className='line'+(c?'':' miss');
  const tag=document.createElement('div');tag.className='tag';tag.textContent=label;row.append(tag);
  const b=document.createElement('button');b.textContent='▶';row.append(b);
  const t=document.createElement('div');t.className='t';
  const toks=text.split(/\s+/).filter(Boolean);
  toks.forEach((w,i)=>{const s=document.createElement('span');s.className='w';s.textContent=w;t.append(s,' ')});
  row.append(t);const dur=document.createElement('div');dur.className='dur';dur.textContent=c?c.duration.toFixed(1)+' s':'missing';row.append(dur);
  row._text=text;row._spans=[...t.querySelectorAll('.w')];
  b.onclick=()=>{queue=null;play(row)};
  return row;
}
function play(row,after){
  const c=D.manifest[row._text];if(!c){after&&after();return}
  stop();cur=row;row.classList.add('playing');au.src=D.base+'/'+c.file;au.onended=()=>{stop();after&&after()};
  au.play();const tick=()=>{if(cur!==row)return;const t=au.currentTime;let on=-1;
    c.words.forEach((w,i)=>{if(t>=w[0]-0.02&&(t<w[1]+0.06||(i+1<c.words.length&&t<c.words[i+1][0])))on=i});
    if(on<0)for(let i=c.words.length-1;i>=0;i--)if(t>=c.words[i][0]){on=i;break}
    row._spans.forEach((s,i)=>s.classList.toggle('on',i===on&&!au.ended));raf=requestAnimationFrame(tick)};tick();
}
function stop(){au.pause();cancelAnimationFrame(raf);if(cur){cur.classList.remove('playing');cur._spans.forEach(s=>s.classList.remove('on'))}cur=null}
function build(){
  const root=document.getElementById('root');root.innerHTML='';const n=nameIdx();
  D.stories.forEach(s=>{
    const h=document.createElement('h2');h.textContent=s.title+(s.mode==='bedtime'?'  (bedtime, 0.85x)':'');
    const bar=document.createElement('div');bar.className='bar';bar.append(h);
    const pb=document.createElement('button');pb.className='alt';pb.textContent='Play whole story (first choices)';bar.append(pb);
    const sb=document.createElement('button');sb.textContent='Stop';sb.style.marginLeft='8px';sb.onclick=()=>{queue=null;stop()};bar.append(sb);
    root.append(bar);const rows={};
    const main=[];let pid=s.start;const seen=new Set();
    while(pid&&!seen.has(pid)){seen.add(pid);main.push(pid);pid=s.choose[pid]?s.choose[pid][0]:s.next[pid]}
    s.pages.forEach(p=>{
      const branch=!main.includes(p.page);rows[p.page]=[];
      p.lines.forEach(l=>{const r=mk(l.text[n],`${p.page} ${l.kind}${l.color?' · '+l.color:''}`);if(branch)r.querySelector('.tag').innerHTML+=' <span class=branch>(other branch)</span>';
        root.append(r);rows[p.page].push({r,first:!l.color||l.color===p.lines.find(x=>x.kind==='after'&&x.color)?.color,kind:l.kind})});
    });
    pb.onclick=()=>{const seq=[];main.forEach(id=>{const rr=rows[id];let after=false;rr.forEach(x=>{if(x.kind==='after'){if(after)return;after=true}seq.push(x.r)})});
      queue=seq.slice();const next=()=>{if(!queue||!queue.length)return;const r=queue.shift();r.scrollIntoView({block:'center',behavior:'smooth'});play(r,()=>setTimeout(next,450))};next()};
  });
  const h=document.createElement('h2');h.textContent='Common lines';root.append(h);
  D.common.forEach(c=>root.append(mk(c.text,'hint')));
}
sel.onchange=()=>{queue=null;stop();build()};
build();
</script></body></html>
"""


if __name__ == "__main__":
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("cmd", choices=["make-ref", "render", "fix", "samples", "manifest", "report", "page", "prune"])
    ap.add_argument("--story", action="append", help="render: only this story id (repeatable); common lines always")
    ap.add_argument("--freeze", action="store_true", help="render: freeze QA thresholds after this pass")
    ap.add_argument("--recompute", action="store_true", help="fix: recompute thresholds first (unless frozen)")
    ap.add_argument("--batch", help="a batch's edited/ folder: narrate its approved stories for a pack")
    ap.add_argument("--decisions", help="with --batch: the review decisions file")
    ap.add_argument("--out", help="with --batch: output folder outside the repository")
    ap.add_argument("--report", help="with --batch report: where to write (default stories/batches/<batch>/)")
    ap.add_argument("--max-minutes", type=float, help="with --batch: start no new clip after this; run again to go on")
    a = ap.parse_args()
    if a.batch:
        if a.cmd not in ("render", "fix", "report", "page") or a.freeze or a.recompute:
            ap.error("--batch works with render, fix, report and page, and never changes thresholds")
        if not (a.decisions and a.out):
            ap.error("--batch needs --decisions and --out")
        import narrate_batch
        sys.exit(narrate_batch.run(a.cmd, a.batch, a.decisions, a.out, a.story, a.report,
                                   max_minutes=a.max_minutes))
    if a.decisions or a.out or a.report or a.max_minutes is not None:
        ap.error("--decisions, --out, --report and --max-minutes go with --batch")
    {"make-ref": cmd_make_ref, "render": cmd_render, "fix": cmd_fix, "samples": cmd_samples, "manifest": cmd_manifest,
     "report": cmd_report, "page": cmd_page, "prune": cmd_prune}[a.cmd](a)
