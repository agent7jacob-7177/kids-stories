# Narrator voice samples

`render_samples.py` regenerates the four samples in `docs/design/voice/samples/`
(A, B Kokoro; C Chatterbox; D Qwen3-TTS VoiceDesign) and the aligned word
timings. Each engine gets its own venv outside the repo so their pins never
clash. Raw WAVs and per-sample timing/speed logs go to
`~/.cache/kids-stories-voice/work/` (not committed).

## Setup (once)

```sh
V=~/.cache/kids-stories-voice
for e in kokoro chatterbox qwen3tts align; do mkdir -p $V/$e && (cd $V/$e && env -u PYTHONPATH uv venv --python 3.12 .venv); done
P() { env -u PYTHONPATH uv pip install --python $V/$1/.venv/bin/python --torch-backend cpu "${@:2}"; }

# A, B: Kokoro-82M. misaki needs the spaCy English model, which spaCy cannot
# fetch itself inside a uv venv, so install the wheel directly.
P kokoro kokoro soundfile pip \
  "en-core-web-sm @ https://github.com/explosion/spacy-models/releases/download/en_core_web_sm-3.8.0/en_core_web_sm-3.8.0-py3-none-any.whl"

# C: Chatterbox. The PerTh watermarker imports pkg_resources; without
# setuptools<81 it silently becomes None and loading fails with
# "'NoneType' object is not callable".
P chatterbox chatterbox-tts soundfile "setuptools<81"

# D: Qwen3-TTS VoiceDesign (sox is optional; its absence only prints a warning)
P qwen3tts qwen-tts soundfile

# word-timing check (torchaudio forced_align, WAV2VEC2_ASR_BASE_960H)
P align torch torchaudio soundfile numpy
```

System tools needed: `ffmpeg`, `espeak-ng`.

## Run

One model at a time (other agents build on this host). Every run is CPU only,
6 threads, 10 GB RAM cap:

```sh
run() { e=$1; shift; CUDA_VISIBLE_DEVICES= OMP_NUM_THREADS=6 env -u PYTHONPATH \
  systemd-run --user --scope -q -p MemoryMax=10G -p MemorySwapMax=2G \
  ~/.cache/kids-stories-voice/$e/.venv/bin/python tools/voice/render_samples.py "$@"; }

run kokoro kokoro                  # A-kokoro-af_heart, B-kokoro-af_bella
run chatterbox chatterbox          # C-chatterbox-default
run qwen3tts qwen3tts              # D-qwen3tts-voicedesign (slow on CPU)
run align align --sample C-chatterbox-default   # writes <sample>.words.json
```

Each render writes a WAV at the model's rate (24 kHz), normalises to -16 LUFS
with ffmpeg `loudnorm`, and encodes AAC 96 kbps `.m4a`. The text is read from
`stories/samples/edited/pips-big-paddle.json` (page 1 text, help prompt, help
after) plus "Let's do it together!", one take per line with a 0.7 s pause.

## Narration clips (`narrate.py`, task 1363)

Renders the clips the app plays, with word timings. One venv (`qwen3tts`) is
enough; add nothing. The Base model must be in the HF cache once
(`huggingface_hub.snapshot_download("Qwen/Qwen3-TTS-12Hz-1.7B-Base")`); after that
it runs offline (`HF_HUB_OFFLINE=1`).

```sh
n() { HF_HUB_OFFLINE=1 CUDA_VISIBLE_DEVICES= OMP_NUM_THREADS=8 env -u PYTHONPATH \
  systemd-run --user --scope -q -p MemoryMax=12G -p MemorySwapMax=2G \
  ~/.cache/kids-stories-voice/qwen3tts/.venv/bin/python -u tools/voice/narrate.py "$@"; }
n render                # new/changed lines only; QA + re-render; rebuilds manifest.json
n render --story ID     # one story (plus the common lines)
n fix                   # re-QA all clips against the frozen thresholds
n samples && n report && n page
```

- **Voice lock**: `reference/narrator_d.flac` (7.3 s, cut from D's raw sample) and
  its transcript `narrator_d.txt`; `generate_voice_clone` in ICL mode with one
  `create_voice_clone_prompt`.
- **What is spoken**: see `collect()`; it mirrors every `VOICE.say` in
  `prototype/src/player.js` (page text, help prompt, after line with `{child}`
  = Aditi/Aditya/friend and `{color}` = each offered colour, "Let's do it together!").
  Not rendered because the player never speaks them: choose labels (card text only),
  count numbers (`numberAt` draws digits; `NUMBERS` is unused), bubbles
  ("Yum!", "Peekaboo!", `help.line`; animal sounds are SFX), the end screen and home screen.
- **Cache**: clip file = `<story>/<sha1(text, reference, settings, tempo)[:10]>.m4a`;
  `narration_state.json` keeps the QA numbers and thresholds. Change the reference
  or `SETTINGS` and everything re-renders.
- **QA** (re-render up to 3 more seeds): WER <= 0.2 with no skipped/repeated word;
  alignment confidence >= 0.75; chars/s within the median +-35 % (bedtime median for
  bedtime); speaker-embedding cosine >= max(0.75, 5th percentile of the first pass).
  wav2vec2 does not know names ("Tully" reads as "till he"), so a name can fail the
  content check however good the take is; those are listed in the report as flagged.
- Bedtime clips are slowed with `atempo=0.85` before alignment.
