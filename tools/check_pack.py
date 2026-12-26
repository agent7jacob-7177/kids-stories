#!/usr/bin/env python3
"""Check a story pack folder against docs/PACK_FORMAT.md.

usage: python3 tools/check_pack.py PACK_DIR [--bundled-dir stories/samples/edited] [--update]
PACK_DIR holds index.json, stories/ and voice/ as they are published under .../packs/v1/.
Prints FAIL/WARN lines; exit code 1 if any FAIL. --update first rewrites sha256 and bytes in
index.json and in each narration.json from the files on disk (what the pack builder does).
Stdlib only.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from validate_story import FORMATS, load_kit, validate  # noqa: E402

INDEX_FORMAT = "kids-stories-pack/1"
NARRATION_FORMAT = "kids-stories-narration/1"
SLUG = re.compile(r"[a-z0-9]+(-[a-z0-9]+)*")
SHA = re.compile(r"[0-9a-f]{64}")
VERSION = re.compile(r"\d+(\.\d+){0,2}")
PATH = re.compile(r"[a-z0-9_-]+(?:\.[a-z0-9_-]+)*(?:/[a-z0-9_-]+(?:\.[a-z0-9_-]+)*)*")
UTC = re.compile(r"\d{4}-\d\d-\d\dT\d\d:\d\d:\d\dZ")
KIB = 1024
LIMITS = {  # bytes, docs/PACK_FORMAT.md section 7
    "index": 256 * KIB, "story": 64 * KIB, "narration": 256 * KIB, "clip": 256 * KIB,
    "per_story": 4 * KIB * KIB, "stories": 400, "id": 40, "path": 120,
}
BUNDLED_FALLBACK = ("goodnight-bo", "pips-big-paddle")


def sha256(p: Path) -> str:
    return hashlib.sha256(p.read_bytes()).hexdigest()


def safe_rel(path) -> str | None:
    """Return None if `path` is a safe relative pack path, else the reason."""
    if not isinstance(path, str) or not path:
        return "not a string"
    if len(path) > LIMITS["path"]:
        return "longer than 120 characters"
    if "://" in path or path.startswith("/") or "\\" in path or "%" in path or "?" in path or "#" in path:
        return "must be a plain relative path (no scheme, leading slash, backslash, %, ? or #)"
    if any(seg in ("", ".", "..") for seg in path.split("/")):
        return "empty, . or .. segment"
    if not PATH.fullmatch(path):
        return "only a-z 0-9 _ - . and / are allowed"
    return None


def dump(obj) -> str:
    """Pretty JSON, with each [start, end] word pair on one line."""
    text = json.dumps(obj, indent=1, ensure_ascii=False)
    return re.sub(r"\[\s+([\d.]+),\s+([\d.]+)\s+\]", r"[\1, \2]", text) + "\n"


def update_hashes(root: Path) -> None:
    idx_p = root / "index.json"
    idx = json.loads(idx_p.read_text())
    for e in idx["stories"]:
        for key in ("story", "narration"):
            ref = e.get(key)
            if not ref:
                continue
            f = root / ref["path"]
            if key == "narration":
                nar = json.loads(f.read_text())
                for c in nar["clips"].values():
                    cf = f.parent / c["file"]
                    c["sha256"], c["bytes"] = sha256(cf), cf.stat().st_size
                f.write_text(dump(nar))
            ref["sha256"], ref["bytes"] = sha256(f), f.stat().st_size
    idx_p.write_text(dump(idx))


def vnorm(v: str) -> tuple:
    t = [int(x) for x in v.split(".")]
    while len(t) < 3:
        t.append(0)
    return tuple(t)


def check_pack(root: Path, bundled_ids=BUNDLED_FALLBACK, kit=None) -> tuple[list[str], list[str]]:
    kit = kit or load_kit()
    E: list[str] = []
    W: list[str] = []
    root = Path(root)

    def fail(m):
        E.append(m)

    def read_json(p: Path, what: str):
        try:
            return json.loads(p.read_text(encoding="utf-8"))
        except (OSError, ValueError) as ex:
            fail(f"{what}: unreadable ({ex})")
            return None

    def check_file(ref, what, kind, expect_path=None, base: Path = root):
        """Check a {path, sha256, bytes} reference; return the file path or None."""
        if not isinstance(ref, dict):
            fail(f"{what}: must be an object with path, sha256, bytes")
            return None
        why = safe_rel(ref.get("path"))
        if why:
            fail(f"{what}: path {ref.get('path')!r}: {why}")
            return None
        if expect_path and ref["path"] != expect_path:
            fail(f"{what}: path must be {expect_path!r}")
        want_ext = ".m4a" if kind == "clip" else ".json"
        if not ref["path"].endswith(want_ext):
            fail(f"{what}: {kind} files end in {want_ext}")
        if not isinstance(ref.get("sha256"), str) or not SHA.fullmatch(ref["sha256"]):
            fail(f"{what}: sha256 must be 64 lowercase hex characters")
        n = ref.get("bytes")
        if not isinstance(n, int) or isinstance(n, bool) or n <= 0:
            fail(f"{what}: bytes must be a positive integer")
        elif n > LIMITS[kind]:
            fail(f"{what}: {n} bytes is over the {kind} limit of {LIMITS[kind]}")
        f = (base / ref["path"]).resolve()
        if not f.is_relative_to(root.resolve()):
            fail(f"{what}: path leaves the pack folder")
            return None
        if not f.is_file():
            fail(f"{what}: file {ref['path']} is missing")
            return None
        data = f.read_bytes()
        if isinstance(n, int) and len(data) != n:
            fail(f"{what}: bytes says {n}, file has {len(data)}")
        if isinstance(ref.get("sha256"), str) and hashlib.sha256(data).hexdigest() != ref["sha256"]:
            fail(f"{what}: sha256 does not match the file")
        if kind == "clip" and len(data) < 8:
            fail(f"{what}: file is too short to be audio")
        return f

    idx = read_json(root / "index.json", "index.json")
    if idx is None:
        return E, W
    if (root / "index.json").stat().st_size > LIMITS["index"]:
        fail("index.json is over 256 KiB")
    if idx.get("format") != INDEX_FORMAT:
        fail(f"index: format must be {INDEX_FORMAT!r}")
    pv = idx.get("pack_version")
    if not isinstance(pv, int) or isinstance(pv, bool) or pv < 1:
        fail("index: pack_version must be an integer >= 1")
    if not UTC.fullmatch(str(idx.get("generated_at", ""))):
        fail("index: generated_at must look like 2027-01-01T00:00:00Z")
    if not VERSION.fullmatch(str(idx.get("min_app_version", ""))):
        fail("index: min_app_version must be dotted numbers such as 1.0.0")
    stories = idx.get("stories")
    if not isinstance(stories, list) or not stories:
        fail("index: stories must be a non-empty list")
        return E, W
    if len(stories) > LIMITS["stories"]:
        fail(f"index: more than {LIMITS['stories']} stories")

    seen: set[str] = set()
    for pos, e in enumerate(stories):
        sid = e.get("id") if isinstance(e, dict) else None
        at = f"stories[{pos}] {sid}"
        if not isinstance(sid, str) or not SLUG.fullmatch(sid) or len(sid) > LIMITS["id"]:
            fail(f"stories[{pos}]: id must be a lowercase slug of at most 40 characters")
            continue
        if sid in seen:
            fail(f"{at}: duplicate id")
        seen.add(sid)
        if not isinstance(e.get("title"), str) or not e["title"] or len(e["title"]) > 40:
            fail(f"{at}: title missing or longer than 40 characters")
        if e.get("mode") not in ("day", "bedtime"):
            fail(f"{at}: mode must be day or bedtime")
        if e.get("setting") not in kit["settings"]:
            fail(f"{at}: unknown setting {e.get('setting')!r}")
        tf = kit["friends"].get(e.get("teaser_friend"))
        if not tf:
            fail(f"{at}: teaser_friend must be a kit friend")
        elif "public" not in tf.get("packs", []):
            fail(f"{at}: teaser_friend {e['teaser_friend']!r} is not a public friend")
        elif vnorm(tf.get("since", "0")) > vnorm(str(idx.get("min_app_version") or "0")):
            fail(f"{at}: teaser_friend {e['teaser_friend']!r} is newer than the index's min_app_version: older apps "
                 "crash on it, even when they skip the story")
        if "min_app_version" in e and not VERSION.fullmatch(str(e["min_app_version"])):
            fail(f"{at}: min_app_version must be dotted numbers")
        flags = [k for k in ("bundled", "withdrawn") if e.get(k) is True]
        for k in ("bundled", "withdrawn"):
            if k in e and not isinstance(e[k], bool):
                fail(f"{at}: {k} must be true or false")
        if len(flags) == 2:
            fail(f"{at}: bundled and withdrawn cannot both be true")
        if flags:
            if e.get("story") or e.get("narration"):
                fail(f"{at}: a {flags[0]} entry has no story or narration files")
            if e.get("bundled") is True and sid not in bundled_ids:
                fail(f"{at}: marked bundled but no bundled story has this id")
            continue
        if sid in bundled_ids:
            fail(f"{at}: id is a bundled story; mark the entry bundled, never ship a second copy")
        sf = check_file(e.get("story"), f"{at} story", "story", f"stories/{sid}.json")
        total = sf.stat().st_size if sf else 0
        if sf:
            story = read_json(sf, f"{at} story")
            if story is not None:
                errs, warns = validate(story, kit)
                E.extend(f"{at}: {m}" for m in errs)
                W.extend(f"{at}: {m}" for m in warns)
                if story.get("id") != sid:
                    fail(f"{at}: story file id {story.get('id')!r} differs from the index")
                if story.get("format") != FORMATS[-1]:
                    fail(f"{at}: pack stories must be format {FORMATS[-1]!r}")
                if story.get("pack") != "public":
                    fail(f"{at}: a downloadable story must be pack 'public'")
                for k in ("title", "mode", "setting"):
                    if story.get(k) != e.get(k):
                        fail(f"{at}: {k} differs between index and story file")
        nref = e.get("narration")
        if nref is not None:
            nf = check_file(nref, f"{at} narration", "narration", f"voice/{sid}/narration.json")
            if nf:
                total += nf.stat().st_size
                nar = read_json(nf, f"{at} narration")
                if isinstance(nar, dict):
                    if nar.get("format") != NARRATION_FORMAT:
                        fail(f"{at}: narration format must be {NARRATION_FORMAT!r}")
                    if nar.get("story") != sid:
                        fail(f"{at}: narration story must be {sid!r}")
                    clips = nar.get("clips")
                    if not isinstance(clips, dict) or not clips:
                        fail(f"{at}: narration clips must be a non-empty object")
                        clips = {}
                    for text, c in clips.items():
                        cat = f"{at} clip {text[:30]!r}"
                        if text != re.sub(r"\s+", " ", text.strip()):
                            fail(f"{cat}: key must be trimmed with single spaces")
                        cref = dict(c, path=f"voice/{sid}/{c.get('file')}") if isinstance(c, dict) else c
                        if isinstance(c, dict) and (not isinstance(c.get("file"), str) or "/" in c["file"]):
                            fail(f"{cat}: file must be a plain file name beside narration.json")
                            continue
                        cf = check_file(cref, cat, "clip")
                        if cf:
                            total += cf.stat().st_size
                        words = c.get("words") if isinstance(c, dict) else None
                        n = len(text.split())
                        ok = isinstance(words, list) and len(words) == n and all(
                            isinstance(w, list) and len(w) == 2 and 0 <= w[0] <= w[1] for w in words)
                        if not ok:
                            fail(f"{cat}: words must be {n} pairs [start, end] with start <= end")
                        elif any(a[1] > b[0] for a, b in zip(words, words[1:])):
                            fail(f"{cat}: words must not overlap or go backwards")
                        dur = c.get("duration")
                        if not isinstance(dur, (int, float)) or dur <= 0:
                            fail(f"{cat}: duration must be a positive number of seconds")
                        elif ok and words[-1][1] > dur + 0.05:
                            fail(f"{cat}: a word ends after the clip does")
        if total > LIMITS["per_story"]:
            fail(f"{at}: files add up to {total} bytes, over the {LIMITS['per_story']} limit")
    return E, W


def bundled_ids_from(d: Path) -> tuple[str, ...]:
    ids = []
    for f in sorted(d.glob("*.json")):
        try:
            ids.append(json.loads(f.read_text())["id"])
        except (OSError, ValueError, KeyError):
            pass
    return tuple(ids) or BUNDLED_FALLBACK


def main() -> int:
    root = Path(__file__).resolve().parent.parent
    ap = argparse.ArgumentParser()
    ap.add_argument("pack")
    ap.add_argument("--bundled-dir", default=str(root / "stories" / "samples" / "edited"))
    ap.add_argument("--update", action="store_true")
    a = ap.parse_args()
    if a.update:
        update_hashes(Path(a.pack))
    E, W = check_pack(Path(a.pack), bundled_ids_from(Path(a.bundled_dir)))
    for m in W:
        print("WARN", m)
    for m in E:
        print("FAIL", m)
    print(f"{a.pack}: {len(E)} fail, {len(W)} warn")
    return 1 if E else 0


if __name__ == "__main__":
    sys.exit(main())
