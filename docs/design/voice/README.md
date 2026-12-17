# Narrator voice samples (task 1360)

Four candidate narrators for Giggle Hollow, all rendered offline on this
machine's CPU (12 cores, `OMP_NUM_THREADS=6`, no GPU, no cloud), all reading
the same text and normalised to -16 LUFS. **Listen in [`index.html`](index.html)**
(works offline; the audio is in `samples/`). Regenerate with
[`tools/voice/`](../../../tools/voice/README.md).

Text (`stories/samples/edited/pips-big-paddle.json`, page 1), one take per
line with a 0.7 s pause: the page text, the help prompt, the "after" line, and
"Let's do it together!".

| | Engine | Voice | Weights licence and terms | Weights size | CPU speed (compute s per audio s) | Word timings | Notes |
|---|---|---|---|---|---|---|---|
| **A** | Kokoro-82M | `af_heart`, speed 0.9 | Apache-2.0 (model card). No watermark, no attribution term. The card lists two CC-BY clips in the training set (Koniwa `tnc`, SIWIS) for other languages; it still states the weights are Apache-2.0 and deployable commercially. | 327 MB | 0.36 | **native** (token start/end from the English pipeline) | Grade A in VOICES.md, the best-rated Kokoro voice. Warm, even, a touch "audiobook". |
| **B** | Kokoro-82M | `af_bella`, speed 0.9 | as A | 327 MB | 0.27 | **native** | Grade A- (target quality A, "HH hours" of training data); the next best US-English voice. Picked over `af_nicole` (B-, ASMR-style, breathy, wrong for a narrator) and the British `bf_emma` (B-). |
| **C** | Chatterbox (Resemble AI) | built-in default voice, exaggeration 0.6, cfg_weight 0.3 | MIT (model card). **Every output carries Resemble's PerTh imperceptible watermark** (it survives MP3/AAC); the model card lists it as built in, and we did not try to disable it. Nothing we found forbids shipping watermarked audio, but we would be shipping it. | ~3.2 GB (T3 2.1 GB + S3Gen 1.1 GB) | 4.4 | **no** (aligned instead, see below) | No speed control. The default `cfg_weight` 0.5 read fast, so it is lowered to 0.3 for a calmer pace. Output varies between runs (seeded here). |
| **D** | Qwen3-TTS-12Hz-1.7B **VoiceDesign** | text description of a warm, gentle female storyteller (see `render_samples.py`) | Apache-2.0 (model card). No watermark. | 4.5 GB (LM 3.8 GB + codec 0.7 GB) | 7.6 | **no** (aligned instead) | First choice of the brief, and it worked. 140 s compute for the whole text; about 5.5 min wall-clock including the first model load. |

Speed is generation time only (model load excluded) divided by audio length,
and the audio length includes the three 0.7 s pauses. Kokoro's A figure
includes first-run warm-up.

## What was tried for D

1. **Qwen3-TTS VoiceDesign** (Apache-2.0): worked on the first run on CPU in
   float32 with no flash-attn. Well under the 10-minute limit, so VoxCPM2 and
   Orpheus 3B were not tried. (Orpheus 3B would have needed its Llama 3.2
   community licence terms noted; not relevant now.) `sox` is missing on the host,
   which only prints a warning.

## Word timings

| Engine | Native word/token timestamps? |
|---|---|
| Kokoro | Yes. `KPipeline` yields tokens with `start_ts`/`end_ts` for English; 40 words came back for the 40 source words (A, B). Raw output is in `~/.cache/kids-stories-voice/work/*.native-timings.json`, not committed. |
| Chatterbox | No. |
| Qwen3-TTS | No. |

**Forced aligner test** (`render_samples.py align`): torchaudio
`forced_align` with `WAV2VEC2_ASR_BASE_960H` (the torchaudio bundle is
trained on LibriSpeech, a permissive licence; no MMS) on the known text. The
four lines are aligned separately, using the exact silences that we insert
between takes as boundaries, so a bad word cannot shift later lines. Runs on
CPU, small model. Results are in
[`samples/C-chatterbox-default.words.json`](samples/C-chatterbox-default.words.json)
(the one asked for) and, as a second data point,
[`samples/D-qwen3tts-voicedesign.words.json`](samples/D-qwen3tts-voicedesign.words.json).

How well it matched:

- All 40 source words got a span, in order, with no overlaps and a minimum
  duration of 40 ms (two CTC frames).
- Mean per-word confidence 0.94 (C) and 0.95 (D). Weak words: "wants" in C
  (0.20; not investigated why) and "pads" in D (0.54, last word before
  a pause). The next word starts right after, so the highlight is off by at most
  a few tens of ms.
- Independent check against the audio energy: no word span lies in near-silence
  (one 30 ms "it" in D is nearly silent), first-word onset is within 0.1 s of
  the first audible frame, and each line's last word ends 0.05-0.25 s before the line's audio stops
  (trailing breath/tail). About 78% of audible frames fall inside a word
  span; the rest is the tails of words and breaths between words, because CTC
  spans are tight (a highlight would change a little early and hold a little
  late if we extend each span to the next start).
- Not checked: by ear, frame by frame. A listen-through with the highlight is
  the real test once the pipeline exists.

Conclusion: native for Kokoro, aligned (this method) for Chatterbox/Qwen3-TTS,
good enough for highlighting a 5-year-old's picture book.

## Decision

Jacob picks by ear in `index.html`. If A or B wins, it is cheapest by far (fast, small,
native timings, no watermark). C and D are heavier (3-5 GB, 4-8x slower than real
time on CPU), which is fine offline, but they need the aligner.

## Narration (task 1363)

Jacob picked D. VoiceDesign invents a new voice on every call, so the app clips
are rendered with the **Base** model (`Qwen/Qwen3-TTS-12Hz-1.7B-Base`, Apache-2.0)
cloning the first line of D (`tools/voice/reference/narrator_d.flac` + `.txt`),
one reusable clone prompt for every line. `samples/D2-locked.m4a` is D's four
sample lines through the clone. Every clip, its QA numbers and the list of
anything still flagged are in [`narration_report.md`](narration_report.md);
**listen to all of it, words lighting up, in [`narration.html`](narration.html)**.
The clips and `manifest.json` are in
`shared/src/commonMain/composeResources/files/voice/`; see
[`tools/voice/README.md`](../../../tools/voice/README.md) for the tool.
