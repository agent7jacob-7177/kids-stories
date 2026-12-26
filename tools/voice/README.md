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
  = friend and `{color}` = each offered colour, "Let's do it together!").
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

## Pack narration (`narrate.py --batch`, task 1956)

Renders the approved stories of one batch for a story pack. Same voice, settings, QA and frozen thresholds as above
(it only reads `narration_state.json`; it never writes it, the app's clips or the manifest). Needs the same venv.
Check `free -g` first (at least 10 GB available), never stop qwen-local, and do not run Gradle during a render.

```sh
B="--batch stories/batches/pilot/edited --decisions $HOME/.local/share/giggle-hollow-review/pilot.json \
   --out $HOME/.cache/kids-stories-voice/batches/pilot"
n render $B           # missing clips only; --story ID (repeatable) limits it; --max-minutes N stops between clips
n fix $B              # re-QA; re-render failures that still have tries left
n report $B           # stories/batches/pilot/narration_report.md (--report PATH to change it)
n page $B             # <out>/narration.html, listening page, flagged clips first
python3 tools/build_pack.py --batch stories/batches/pilot/edited $HOME/.local/share/giggle-hollow-review/pilot.json \
  --previous none --narration $HOME/.cache/kids-stories-voice/batches/pilot --out <new folder>
```

(`n` is the function above; `report` and `page` load no model.)

- **On a GPU** (task 2680): set `NARRATE_DEVICE=cuda:0` and use a second venv with a CUDA build of torch
  (`uv pip install --torch-backend auto qwen-tts soundfile torchaudio`; the CPU venv stays as it is). The voice model
  needs about 8 GB of free GPU memory in `float32`, the same precision as on the CPU, so the clip hashes, the QA and
  the thresholds are the same. The GPU is shared: hold its lease for the whole run, and wait until the memory is free.
- **`--out`** must be outside the repository and is never committed. It holds `<id>/narration.json` and clips
  (`docs/PACK_FORMAT.md` 3.2), and the batch's state: `narration_state.json` (hashes, seeds, QA numbers, compute
  seconds, failed lines), `_clips/` and `_raw/`. Keep the folder: it is what makes a run resumable.
- **Only approved stories** (`review_store.approved_stories()`) are rendered; the rest are listed. A story that is no
  longer approved loses its `narration.json`.
- **Resume:** state is saved after every clip, so run the same command again after a kill. A line that fails is
  recorded, the run goes on, and the exit code is 1 while any line has no clip. Flagged clips do not change the exit code.
- **Spoken lines:** page text, help prompt and after line (one per colour). Choose labels, `help.line` bubbles and
  counted numbers are not spoken.
- **Bundled lines** (same text as a clip in the app's manifest, case ignored) are left out of the pack: the app
  plays its own clip (at the right speed for the story). "Let's do it together!" is one of them.
- **Shared lines:** a line in two stories is rendered once per mode and copied into both stories' folders, because
  either story may be on a device without the other.
- **Day/bedtime lines:** the app looks a clip up by text for the story that is playing: its own clips first, then
  the bundled ones, then any other story's. A clip of the other pace plays at 0.85 speed in a bedtime story and
  1/0.85 in a day story, so a line shared by a day and a bedtime story needs no warning and no edit (task 2235).

## Second listen (`listen_check.py`, tasks 1956 and 2680)

`narrate.py` checks its clips with one recogniser. Before a pack is published, a second one hears every clip:

```sh
U="uv run --no-project --python 3.12 --with faster-whisper --with nvidia-cublas-cu12 --with nvidia-cudnn-cu12==9.*"
L=$($U python -c "import nvidia,os;b=list(nvidia.__path__)[0];print(os.path.join(b,'cublas','lib')+':'+os.path.join(b,'cudnn','lib'))")
LD_LIBRARY_PATH=$L $U python tools/voice/listen_check.py $HOME/.cache/kids-stories-voice/batches/<batch> heard.json
```

It needs the GPU, so hold its lease. Read every line it prints. In month 1 it heard 893 lines, and 7 were recorded again
with new seeds because they sounded like another word.
