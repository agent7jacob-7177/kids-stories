"""Voice D says each newer friend's name and sound (task 1968), for a listening check before stories use them.

Same voice lock, settings, QA and frozen thresholds as `narrate.py render`; the app's clips, manifest and
narration_state.json are only read. Story narration itself is still rendered per story by narrate.py.

usage: <qwen3tts venv>/bin/python tools/voice/friend_lines.py [ID ...]   (the `n()` wrapper of README.md, this script)
Writes docs/design/voice/friends/<id>.m4a and README.md with the QA numbers. With friend ids only those clips are
rendered, and the other rows of README.md stay as they are.
"""
import json
import sys

import narrate as N

OUT = N.ROOT / "docs/design/voice/friends"
# Takes picked by two speech recognisers instead of by narrate.py's four seeds ("Takes" in README.md says "picked").
# dot (task 2426): in seeds 1363-1365 the buzz was not heard as one, and seed 1366 never stops generating.
PICKED = {"dot": 1368}


def main(only=()):
    kit = json.loads((N.ROOT / "kit/kit.json").read_text())
    newer = [fid for fid, f in kit["friends"].items() if "since" in f]
    if unknown := set(only) - set(newer):
        raise SystemExit(f"not a newer friend: {', '.join(sorted(unknown))}")
    old = {}
    if only:
        for row in (OUT / "README.md").read_text().splitlines():
            if row.startswith("| "):
                old[row.split("|")[1].strip()] = row
    th = N.load_state()["thresholds"]
    M = N.Models()
    OUT.mkdir(parents=True, exist_ok=True)
    rows = []
    for fid in newer:
        f = kit["friends"][fid]
        if only and fid not in only:
            rows.append(old[f["name"]])
            continue
        line = {"text": f"This is {f['name']} the {f['animal']}. {f['sound']}", "mode": "day"}
        h = N.clip_hash(line["text"], "day")
        y, m = N.attempt(M, line, h, PICKED.get(fid, N.BASE_SEED))
        tries = "picked"
        if fid not in PICKED:
            y, m, tries = N.improve(M, {}, line, h, y, m, 1, th)
        N.encode_m4a(y, OUT / f"{fid}.m4a")
        fails = ", ".join(N.failures(m, th, "day")) or "none"
        rows.append(f"| {f['name']} | {line['text']} | {m['hyp']} | {m['cos']} | {m['conf']} | {tries} | {fails} |")
        print(rows[-1], flush=True)
    (OUT / "README.md").write_text(
        "# Voice D: the newer friends' names and sounds (task 1968)\n\n"
        "Made by `tools/voice/friend_lines.py`. \"Heard\" is what the checker's speech recogniser wrote down; it does "
        "not know invented names or animal sounds, so a `content` flag means: listen to it.\n\n"
        f"Thresholds: speaker similarity at least {th['cos_min']}.\n\n"
        "| Friend | Line | Heard | Voice | Alignment | Takes | Flags |\n|---|---|---|---|---|---|---|\n"
        + "\n".join(rows) + "\n")


if __name__ == "__main__":
    main(sys.argv[1:])
