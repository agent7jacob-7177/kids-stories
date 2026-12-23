#!/usr/bin/env python3
"""Narration for one batch of pack stories (task 1956). Run it as `narrate.py <cmd> --batch ...`.

  render  clips for the approved stories that are missing; QA and re-render as in the bundled mode
  fix     QA every clip again against the frozen thresholds and re-render failures
  report  size, compute time and flagged clips per story (no model)
  page    DIR/narration.html, the listening page, flagged clips first (no model)

--out DIR (outside the repository) holds what `build_pack.py --narration DIR` reads, DIR/<id>/narration.json and
clips (docs/PACK_FORMAT.md section 3.2), plus the batch's own state: narration_state.json, _clips/ (one file per
distinct line and mode) and _raw/ (model takes). The thresholds come from tools/voice/narration_state.json, which a
batch only reads.
"""
import fcntl
import hashlib
import html
import json
import os
import shutil
import sys
import time
from pathlib import Path

import narrate as N

sys.path.insert(0, str(N.ROOT / "tools"))
import review_store  # noqa: E402
from build_pack import BuildError, refuse_private  # noqa: E402
from check_pack import NARRATION_FORMAT, dump  # noqa: E402

BUNDLED_MANIFEST = N.VOICE_DIR / "manifest.json"
MONTH = 30
METRICS = ("wer", "conf", "cos", "cps", "skipped", "repeated", "aligned")


def key(text):
    """How the app looks a line up (ClipNarrator.normalise): collapsed spaces, case ignored."""
    return N.norm(text).lower()


def mode_of(story):
    return "bedtime" if story.get("mode") == "bedtime" else "day"


def story_lines(story):
    """The lines the app speaks for one story, once each: page text, help prompt, after line (one per colour).
    Choose labels, help.line bubbles and counted numbers are never spoken (StorySession, HelpHost)."""
    out = {}
    for page in story["pages"]:
        h = page["help"]
        spoken = [("text", page["text"]), ("prompt", h["prompt"])]
        after = h.get("after")
        if after is not None:
            colours = h.get("options", []) if "{color}" in after else [None]
            spoken += [("after", after.replace("{color}", c) if c else after) for c in colours]
        for kind, raw in spoken:
            text = N.norm(N.fill(raw, N.CHILD_NAMES[0]))
            if not text:
                continue
            e = out.setdefault(text, {"text": text, "mode": mode_of(story), "story": story["id"],
                                      "kinds": [], "pages": []})
            if kind not in e["kinds"]:
                e["kinds"].append(kind)
            if page["id"] not in e["pages"]:
                e["pages"].append(page["id"])
    return list(out.values())


def bundled_lines():
    """{key: (mode, is_common)} of the clips inside the app. The app prefers these to any pack clip."""
    files = {key(t): c["file"] for t, c in json.loads(BUNDLED_MANIFEST.read_text())["clips"].items()}
    modes = {key(l["text"]): l["mode"] for l in N.collect()[0]}
    return {k: (modes.get(k), f.startswith("common/")) for k, f in files.items()}


def gather(batch, decisions_file, only):
    """(approved [(file, story)], left_out {id: why}), limited to `only` when given."""
    files = sorted(Path(batch).glob("*.json"))
    if not files:
        raise SystemExit(f"{batch}: no story files")
    decisions = review_store.load(Path(decisions_file))
    ok = {str(p) for p in review_store.approved_stories(decisions, files)}
    approved, left_out, seen = [], {}, set()
    for f in files:
        story = json.loads(f.read_text(encoding="utf-8"))
        sid = story.get("id")
        if only and sid not in only:
            continue
        seen.add(sid)
        if str(f) not in ok:
            left_out[sid] = review_store.status(decisions, sid, review_store.sha256_file(f))
            continue
        try:
            if sid != f.stem or not review_store.SLUG.match(sid):
                raise BuildError("the file name must be the story id")
            refuse_private(story, f.name)
        except BuildError as ex:
            left_out[f.stem] = f"approved, but not publishable: {ex}"
            continue
        approved.append((f, story))
    for sid in only or []:
        if sid not in seen:
            raise SystemExit(f"--story {sid}: no such story in {batch}")
    return approved, left_out


def known_stories(batch):
    """Every story file that could end up on a device beside this batch's: bundled, this batch, other batches."""
    dirs = [N.STORIES, Path(batch), *sorted((N.ROOT / "stories/batches").glob("*/edited"))]
    files = {f.resolve(): f for d in dirs for f in sorted(d.glob("*.json"))}
    return [json.loads(f.read_text(encoding="utf-8")) for f in files.values()]


def clashes(stories, others, bundled):
    """Warnings for lines of `stories` that exist in both a day and a bedtime story: the app finds clips by text
    only, so one of the two can get the other's clip."""
    where = {}
    for s in others:
        for l in story_lines(s):
            e = where.setdefault(key(l["text"]), {"day": set(), "bedtime": set()})
            e[l["mode"]].add(f"{s['id']} {'/'.join(l['pages'])}")
    out = {}
    for s in stories:
        for l in story_lines(s):
            k = key(l["text"])
            e = where.get(k, {"day": set(), "bedtime": set()})
            mode, common = bundled.get(k, (None, False))
            if common:
                continue
            if mode and mode != l["mode"]:
                effect = f"the app plays the bundled {mode} clip in the {l['mode']} story too"
            elif not mode and e["day"] and e["bedtime"]:
                effect = "the app plays whichever installed story it reads first, so one mode gets the other's clip"
            else:
                continue
            out[k] = (f"day/bedtime clash \"{l['text']}\": day [{', '.join(sorted(e['day']))}], "
                      f"bedtime [{', '.join(sorted(e['bedtime']))}]; {effect}")
    return [out[k] for k in sorted(out)]


# ------------------------------------------------------------------ state
def frozen_thresholds():
    st = N.load_state()
    if not st.get("frozen") or not st.get("thresholds"):
        raise SystemExit(f"{N.STATE.name}: the thresholds are not frozen; a batch never makes its own")
    return st["thresholds"]


def load_state(out):
    f = out / "narration_state.json"
    st = json.loads(f.read_text()) if f.exists() else {}
    for k in ("clips", "failed"):
        st.setdefault(k, {})
    st.setdefault("load_seconds", 0.0)
    return st


def write_atomic(path, text):
    tmp = path.with_name(path.name + ".tmp")
    tmp.write_text(text, encoding="utf-8")
    tmp.replace(path)


def save_state(out, st):
    write_atomic(out / "narration_state.json", json.dumps(st, indent=1, sort_keys=True, ensure_ascii=False) + "\n")


def clip_path(out, h):
    return out / "_clips" / f"{h}.m4a"


def done(out, st, h):
    e = st["clips"].get(h)
    f = clip_path(out, h)
    return bool(e) and f.is_file() and hashlib.sha256(f.read_bytes()).hexdigest() == e["sha256"]


def wanted(story, bundled):
    """[(hash, line)] a pack has to carry for this story: every spoken line the app has no clip for."""
    return [(N.clip_hash(l["text"], l["mode"]), l) for l in story_lines(story) if key(l["text"]) not in bundled]


# ------------------------------------------------------------------ the real renderer (tests pass a fake one)
class Renderer:
    """render(line, dst, thresholds, prev) writes the m4a to dst and returns its QA numbers."""

    def __init__(self, out):
        N.RAW = out / "_raw"
        self.M = None

    def load(self):
        self.M = N.Models()
        self.M.tts, self.M.w2v

    def render(self, line, dst, th, prev=None):
        h = N.clip_hash(line["text"], line["mode"])
        try:
            if prev:
                y, m = N.attempt(self.M, line, h, prev["seed"])
                y, m, tries = N.improve(self.M, None, line, h, y, m, prev["tries"], th)
                first = prev["first"]
            else:
                y, m = N.attempt(self.M, line, h, N.BASE_SEED)
                first = {k: m[k] for k in ("cos", "cps", "wer", "conf")}
                y, m, tries = N.improve(self.M, None, line, h, y, m, 1, th)
        except Exception:
            for f in N.RAW.glob(f"{h}_s*.npy"):   # a half-written take would fail this line for ever
                f.unlink()
            raise
        N.encode_m4a(y, dst)
        return dict({k: m[k] for k in METRICS}, hyp=m["hyp"], words=m["words"], seed=m["seed"], tries=tries,
                    first=first, duration=round(N.m4a_duration(dst), 3))


def render_one(out, st, renderer, h, line, th, prev=None):
    """Render (or re-render) one clip into _clips and record it. False when it failed."""
    dst = clip_path(out, h)
    dst.parent.mkdir(parents=True, exist_ok=True)
    part = dst.with_name(f"{h}.part.m4a")
    spent = (st["clips"].get(h) or st["failed"].get(h) or {}).get("seconds", 0.0)
    t0 = time.time()
    try:
        m = renderer.render(line, part, th, prev)
        sha = hashlib.sha256(part.read_bytes()).hexdigest()
        size = part.stat().st_size
        part.replace(dst)
    except Exception as ex:   # one bad line never ends the run
        part.unlink(missing_ok=True)
        why = f"{type(ex).__name__}: {ex}"
        print(f"   FAILED {why}", flush=True)
        if not prev:          # a failed re-render keeps the clip it had
            st["failed"][h] = {"text": line["text"], "mode": line["mode"], "story": line["story"], "error": why,
                               "seconds": round(spent + time.time() - t0, 1)}
            save_state(out, st)
        return False
    seconds = round(spent + time.time() - t0, 1)
    owner = st["clips"].get(h, {}).get("story", line["story"])
    st["clips"][h] = dict(m, text=line["text"], mode=line["mode"], story=owner, sha256=sha, bytes=size,
                          seconds=seconds)
    st["failed"].pop(h, None)
    save_state(out, st)
    print(f"   wer {m['wer']} conf {m['conf']} cos {m['cos']} cps {m['cps']} dur {m['duration']} seed {m['seed']} "
          f"tries {m['tries']} fails {N.failures(m, th, line['mode'])}  [{seconds:.0f}s]", flush=True)
    return True


# ------------------------------------------------------------------ pack layout
def word_times(words, duration):
    """check_pack wants pairs in order, not overlapping, inside the clip; the aligner's 40 ms minimum can overlap."""
    out, last = [], 0.0
    for i, (s, e) in enumerate(words):
        s = max(last, min(s, duration))
        nxt = words[i + 1][0] if i + 1 < len(words) else duration
        e = max(s, min(e, nxt, duration))
        out.append([round(s, 3), round(e, 3)])
        last = out[-1][1]
    return out


def write_story(out, st, story, bundled):
    """DIR/<id>/narration.json and its clips, from the finished clips. No clip, no narration.json."""
    folder = out / story["id"]
    clips, names = {}, set()
    for h, line in wanted(story, bundled):
        if not done(out, st, h):
            continue
        e = st["clips"][h]
        name = e["sha256"][:10] + ".m4a"
        folder.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(clip_path(out, h), folder / name)
        names.add(name)
        clips[line["text"]] = {"file": name, "duration": e["duration"], "sha256": e["sha256"], "bytes": e["bytes"],
                               "words": word_times(e["words"], e["duration"])}
    if not folder.is_dir():
        return
    for f in folder.glob("*.m4a"):
        if f.name not in names:
            f.unlink()
    if clips:
        write_atomic(folder / "narration.json",
                     dump({"format": NARRATION_FORMAT, "story": story["id"], "voice": "D", "clips": clips}))
    else:
        (folder / "narration.json").unlink(missing_ok=True)


# ------------------------------------------------------------------ report and page
def summary(out, st, stories, bundled, th):
    """One row per story, and every line that is flagged or has no clip."""
    rows, problems = [], []
    for _, story in stories:
        sid = story["id"]
        lines = wanted(story, bundled)
        have = [(h, l) for h, l in lines if done(out, st, h)]
        for h, l in lines:
            if done(out, st, h):
                e = st["clips"][h]
                why = N.failures(e, th, l["mode"])
                if why:
                    problems.append((sid, l, e, why))
            else:
                problems.append((sid, l, st["failed"].get(h), None))
        nar = out / sid / "narration.json"
        rows.append({"id": sid, "mode": mode_of(story), "lines": len(lines), "clips": len(have),
                     "covered": len(story_lines(story)) - len(lines),
                     # a shared clip's compute time counts once, for the story that rendered it
                     "seconds": sum(e["seconds"] for e in st["clips"].values() if e["story"] == sid)
                     + sum(e["seconds"] for e in st["failed"].values() if e["story"] == sid),
                     "bytes": sum(st["clips"][h]["bytes"] for h, _ in have) + (nar.stat().st_size if nar.exists() else 0),
                     "spoken": sum(st["clips"][h]["duration"] for h, _ in have)})
    problems.sort(key=lambda p: (p[3] is not None, p[0]))   # lines without a clip first
    return rows, problems


def reason(e, why):
    if why is None:
        return f"NO CLIP: {e['error']}" if e else "NO CLIP: not rendered yet"
    return (f"{', '.join(why)} after {e['tries']} tries (WER {e['wer']}, conf {e['conf']}, cos {e['cos']}, "
            f"chars/s {e['cps']}); wav2vec2 heard: \"{e['hyp']}\"")


def write_report(path, batch_name, out, st, stories, left_out, warnings, bundled, th):
    rows, problems = summary(out, st, stories, bundled, th)
    o = [f"# Narration report: batch `{batch_name}`", "",
         "Generated by `tools/voice/narrate.py report --batch ...`. No audio is committed.", "",
         f"Frozen thresholds: WER <= {N.WER_MAX}, no skipped or repeated word, confidence >= {N.CONF_MIN}, "
         f"chars/s within ±{int(N.PACE_BAND * 100)} % of {th['cps']['day']} (day) / {th['cps']['bedtime']} (bedtime), "
         f"voice cosine >= {th['cos_min']}.", "",
         "| story | mode | clips | bundled lines left out | compute s | bytes | spoken s |",
         "|---|---|---|---|---|---|---|"]
    for r in rows:
        o.append(f"| {r['id']} | {r['mode']} | {r['clips']}/{r['lines']} | {r['covered']} | {r['seconds']:.0f} | "
                 f"{r['bytes']} | {r['spoken']:.1f} |")
    tot = {k: sum(r[k] for r in rows) for k in ("lines", "clips", "covered", "seconds", "bytes", "spoken")}
    o.append(f"| **total** | | {tot['clips']}/{tot['lines']} | {tot['covered']} | {tot['seconds']:.0f} | "
             f"{tot['bytes']} | {tot['spoken']:.1f} |")
    full = [r for r in rows if r["lines"] and r["clips"] == r["lines"]]
    o += ["", f"Model loading, not in the table: {st['load_seconds']:.0f} s over all runs."]
    if full:
        avg = {k: sum(r[k] for r in full) / len(full) for k in ("seconds", "bytes", "spoken")}
        o += ["", f"**Estimate for {MONTH} stories** (mean of the {len(full)} fully rendered): "
              f"{avg['seconds'] * MONTH / 3600:.1f} h of compute, {avg['bytes'] * MONTH / 1e6:.1f} MB, "
              f"{avg['spoken'] * MONTH / 60:.0f} min of speech."]
    if left_out:
        o += ["", "## Left out", ""] + [f"- `{s}`: {w}" for s, w in sorted(left_out.items())]
    if warnings:
        o += ["", "## Warnings", ""] + [f"- {w}" for w in warnings]
    o += ["", "## Flagged or missing", ""]
    o += [f"- `{sid}` {'/'.join(l['pages'])} \"{l['text']}\": {reason(e, why)}" for sid, l, e, why in problems]
    if not problems:
        o.append("Nothing: every clip passes all four checks.")
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text("\n".join(o) + "\n", encoding="utf-8")
    print(path, f"{tot['clips']}/{tot['lines']} clips,", len(problems), "flagged or missing")


PAGE = """<!doctype html><html lang="en"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1"><title>Narration: __TITLE__</title>
<style>body{font:18px/1.5 system-ui,sans-serif;max-width:860px;margin:0 auto;padding:16px;background:#fbf6ea;color:#3b2f2f}
.line{padding:8px 10px;margin:6px 0;border-radius:12px;background:#fff}.bad{border-left:6px solid #e63946}
button{font:inherit;border:0;border-radius:999px;padding:4px 14px;margin-right:8px;background:#4d96ff;color:#fff}
.w.on{background:#ffd54a}small{display:block;color:#8a7a6a}</style></head><body>
<h1>Narration: __TITLE__</h1>__BODY__<audio id="au"></audio>
<script>const au=document.getElementById('au');let raf=0;
document.querySelectorAll('button').forEach(b=>b.onclick=()=>{cancelAnimationFrame(raf);
document.querySelectorAll('.w.on').forEach(s=>s.classList.remove('on'));
const w=[...b.parentNode.querySelectorAll('.w')];au.src=b.dataset.src;au.play();
const tick=()=>{const t=au.currentTime;w.forEach(s=>s.classList.toggle('on',!au.ended&&t>=+s.dataset.s&&t<+s.dataset.e));
if(!au.ended)raf=requestAnimationFrame(tick)};tick()});</script></body></html>
"""


def write_page(batch_name, out, st, stories, warnings, bundled, th):
    esc = html.escape

    def row(sid, line, note=""):
        h = N.clip_hash(line["text"], line["mode"])
        cls, inner = "line bad" if note else "line", esc(line["text"])
        if done(out, st, h):
            e = st["clips"][h]
            times = word_times(e["words"], e["duration"])
            inner = f"<button data-src=\"{sid}/{e['sha256'][:10]}.m4a\">▶</button>" + " ".join(
                f'<span class="w" data-s="{a}" data-e="{b}">{esc(w)}</span>'
                for w, (a, b) in zip(line["text"].split(), times))
        where = f"{sid} {'/'.join(line['pages'])} {'/'.join(line['kinds'])} ({line['mode']})"
        return f'<div class="{cls}">{inner}<small>{esc(where)}{" · " + esc(note) if note else ""}</small></div>'

    _, problems = summary(out, st, stories, bundled, th)
    body = "".join(f"<p><b>Warning:</b> {esc(w)}</p>" for w in warnings)
    body += f"<h2>Flagged or missing ({len(problems)})</h2>"
    body += "".join(row(sid, l, reason(e, why)) for sid, l, e, why in problems) or "<p>Nothing flagged.</p>"
    for _, story in stories:
        body += f"<h2>{esc(story['title'])}</h2>"
        body += "".join(row(story["id"], l) for h, l in wanted(story, bundled) if done(out, st, h))
    page = out / "narration.html"
    page.write_text(PAGE.replace("__TITLE__", esc(batch_name)).replace("__BODY__", body), encoding="utf-8")
    print(page)


# ------------------------------------------------------------------ commands
def run(cmd, batch, decisions, out, only=None, report=None, renderer=None, max_minutes=None):
    """Returns the exit code: 1 when a line of an approved story in scope has no clip."""
    batch, out = Path(batch).resolve(), Path(out).resolve()
    if out.is_relative_to(N.ROOT):
        raise SystemExit("--out must be outside the repository (published clips live on gh-pages)")
    name = batch.parent.name if batch.name == "edited" else batch.name
    stories, left_out = gather(batch, decisions, only)
    bundled, th = bundled_lines(), frozen_thresholds()
    warnings = clashes([s for _, s in stories], known_stories(batch), bundled)
    for sid, why in sorted(left_out.items()):
        print(f"left out {sid}: {why}")
    for w in warnings:
        print("WARN", w)

    out.mkdir(parents=True, exist_ok=True)
    with open(out / ".lock", "w") as lock:
        try:
            fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
        except BlockingIOError:
            raise SystemExit(f"{out}: another run is using this folder")
        st = load_state(out)
        if cmd in ("render", "fix"):
            synthesise(cmd, out, st, stories, left_out, bundled, th, renderer or Renderer(out), max_minutes)
        elif cmd == "report":
            write_report(Path(report) if report else N.ROOT / "stories/batches" / name / "narration_report.md",
                         name, out, st, stories, left_out, warnings, bundled, th)
        else:
            write_page(name, out, st, stories, warnings, bundled, th)
        missing = sum(not done(out, st, h) for _, s in stories for h, _ in wanted(s, bundled))
    if missing:
        print(f"{missing} lines have no clip", file=sys.stderr)
    return 1 if missing else 0


def synthesise(cmd, out, st, stories, left_out, bundled, th, renderer, max_minutes=None):
    for sid in left_out:   # an earlier narration.json of a story that is not approved now must not be packed
        (out / sid / "narration.json").unlink(missing_ok=True)
    todo = {}
    for _, story in stories:
        for h, line in wanted(story, bundled):
            if cmd == "render":
                need = not done(out, st, h)
            else:
                e = st["clips"].get(h)
                need = done(out, st, h) and e["tries"] < N.MAX_TRIES and bool(N.failures(e, th, line["mode"]))
            if need:
                todo.setdefault(h, line)
    print(f"[{cmd}] {len(stories)} approved stories, {len(todo)} clips to render", flush=True)
    try:
        if todo:
            t0 = time.time()
            renderer.load()   # outside the per-line guard: without a model the run stops here
            st["load_seconds"] = round(st["load_seconds"] + time.time() - t0, 1)
        stop_at = None if max_minutes is None else time.time() + max_minutes * 60
        for i, (h, line) in enumerate(todo.items(), 1):
            if stop_at is not None and time.time() >= stop_at:
                print(f"--max-minutes reached, {len(todo) - i + 1} clips left; run again to go on", flush=True)
                break
            print(f"[{i}/{len(todo)}] {line['story']} {h} ({line['mode']}): {line['text']}", flush=True)
            render_one(out, st, renderer, h, line, th, st["clips"].get(h) if cmd == "fix" else None)
    finally:
        save_state(out, st)
        for _, story in stories:
            write_story(out, st, story, bundled)
