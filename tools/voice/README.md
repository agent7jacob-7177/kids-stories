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
