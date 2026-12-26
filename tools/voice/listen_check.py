#!/usr/bin/env python3
"""Second listen for a batch's narration: transcribe every clip with another recogniser (Whisper large-v3-turbo) on the
GPU and compare it with the text. This is the check behind `publish_pack.py --audio-checked` (docs/PUBLISHING.md).

usage: listen_check.py NARRATION_DIR OUT_JSON      (NARRATION_DIR holds <story id>/narration.json and the clips)
Needs faster-whisper with CUDA libraries, see README.md "Second listen". Prints every clip whose words differ. Most
differences are spelling, names and sound words; render a clip again when it says another word.
"""
import difflib
import glob
import json
import os
import re
import subprocess
import sys

import numpy as np
from faster_whisper import WhisperModel

src, out = sys.argv[1], sys.argv[2]


def norm(t):
    t = t.lower().replace("\u2019", "'").replace("-", " ")
    return re.findall(r"[a-z']+", t)


def decode(path):
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", path, "-ac", "1", "-ar", "16000", "-f", "f32le", "-"],
                         check=True, capture_output=True, stdin=subprocess.DEVNULL).stdout
    return np.frombuffer(raw, np.float32)


model = WhisperModel("large-v3-turbo", device="cuda", compute_type="float16")
rows, cache = [], {}
for path in sorted(glob.glob(os.path.join(src, "*", "narration.json"))):
    data = json.load(open(path))
    folder = os.path.dirname(path)
    for text, clip in data["clips"].items():
        name = clip["file"]
        if name not in cache:
            segs, _ = model.transcribe(decode(os.path.join(folder, name)), language="en", beam_size=5,
                                       condition_on_previous_text=False)
            cache[name] = " ".join(s.text.strip() for s in segs)
            if len(cache) % 25 == 1:
                print(len(cache), name, cache[name], flush=True)
        heard = cache[name]
        a, b = norm(text), norm(heard)
        diff = [(op, " ".join(a[i:j]), " ".join(b[k:m]))
                for op, i, j, k, m in difflib.SequenceMatcher(None, a, b, autojunk=False).get_opcodes()
                if op != "equal"]
        rows.append({"story": data["story"], "file": name, "text": text, "heard": heard, "diff": diff})
json.dump(rows, open(out, "w"), indent=1)
bad = [r for r in rows if r["diff"]]
print(len(rows), "clips,", len(cache), "different files,", len(bad), "with a difference")
for r in bad:
    print(f"{r['story']} {r['file']}\n   text : {r['text']}\n   heard: {r['heard']}\n   diff : {r['diff']}")
