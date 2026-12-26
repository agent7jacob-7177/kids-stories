#!/usr/bin/env python3
"""Build a story pack (docs/PACK_FORMAT.md) from approved stories. Stdlib only.

usage: python3 tools/build_pack.py --batch EDITED_DIR DECISIONS.json [--batch ...] \\
           --previous PACK_DIR|none [--narration DIR] --out NEW_DIR [--min-app-version 0.1.0] [--withdraw ID ...]

* Ships only what review_store.approved_stories() returns for each batch. A story that is not pack
  "public", has a {child} fill-in, or names matt or misha stops the build. Flagged, unreviewed and
  stale stories are left out (and listed); a published story that is no longer approved stops the
  build unless it is named with --withdraw.
* Append-only: the previous pack's entries keep their positions. New stories are appended in a
  deterministic order that alternates day and bedtime, settings and heroes.
* Nothing changed -> the output is byte-identical to the previous pack (pack_version and
  generated_at included). Otherwise pack_version is one higher.
* Built in a temporary folder next to --out, checked with check_pack, then renamed. On any
  failure --out is not created.
Never reads tests/fixtures.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import shutil
import sys
import tempfile
from datetime import datetime, timezone
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import review_store  # noqa: E402
from check_pack import VERSION, bundled_ids_from, check_pack, dump, update_hashes, vnorm  # noqa: E402
from validate_story import load_kit  # noqa: E402

ROOT = HERE.parent
DEFAULT_MIN_APP = "0.1.0"
PRIVATE_FRIENDS = ("matt", "misha")
PRIVATE_WORD = re.compile(r"\b(matt|misha)\b", re.I)
ENTRY_KEYS = ("id", "title", "mode", "setting", "teaser_friend")


class BuildError(Exception):
    pass


def vtuple(v: str) -> tuple:
    return tuple(int(x) for x in v.split("."))


def strings(obj):
    if isinstance(obj, str):
        yield obj
    elif isinstance(obj, dict):
        for k, v in obj.items():
            yield k
            yield from strings(v)
    elif isinstance(obj, list):
        for v in obj:
            yield from strings(v)


def refuse_private(story: dict, where: str) -> None:
    """Family pack, {child}, matt or misha anywhere in the story: stop."""
    if story.get("pack") != "public":
        raise BuildError(f"{where}: pack is {story.get('pack')!r}, only 'public' stories are published")
    for s in strings(story):
        if "{child}" in s.lower():
            raise BuildError(f"{where}: has a {{child}} fill-in, which is for family stories only")
        if PRIVATE_WORD.search(s) or s in PRIVATE_FRIENDS:
            raise BuildError(f"{where}: names a family-only friend (matt or misha)")


def kit_since(story: dict, kit: dict, where: str) -> str | None:
    """Newest app version any kit item in the story needs, from an optional "since" on the item.
    Items without "since" are taken to be in the first release (kit version 0.1). A "since" that is
    not dotted numbers cannot be read: the story is refused."""
    used = []
    scenes = [p.get("scene") or {} for p in story.get("pages", [])]
    used.append(("settings", story.get("setting")))
    for who in story.get("cast", []):
        used.append(("friends", who))
    for sc in scenes:
        used.append(("settings", sc.get("setting")))
        used += [("friends", f.get("who")) for f in sc.get("friends", [])]
        used += [("props", p.get("kind")) for p in sc.get("props", [])]
    best = None
    for table, name in used:
        item = kit.get(table, {}).get(name)
        if not isinstance(item, dict) or "since" not in item:
            continue
        since = item["since"]
        if not isinstance(since, str) or not VERSION.fullmatch(since):
            raise BuildError(f"{where}: kit {table[:-1]} {name!r} has a version I cannot read ({since!r})")
        if best is None or vnorm(since) > vnorm(best):
            best = since
    return best


def hero(story: dict, kit: dict) -> str:
    for who in story.get("cast", []):
        if "public" in kit["friends"].get(who, {}).get("packs", []):
            return who
    raise BuildError(f"{story.get('id')}: no public friend in the cast")


def entry_from(story: dict, kit: dict, teaser: str | None = None) -> dict:
    return {"id": story["id"], "title": story["title"], "mode": story["mode"],
            "setting": story["setting"], "teaser_friend": teaser or hero(story, kit)}


def safe_teaser(e: dict, story: dict | None, kit: dict, pos: int, min_app_version: str) -> str:
    """A friend every app that reads this index can draw. Home shows the teaser of tomorrow's story even when the
    app skips that story (min_app_version), and an app without that friend's picture crashes on start (task 2680)."""
    def known(who):
        f = kit["friends"].get(who, {})
        return "public" in f.get("packs", []) and vnorm(f.get("since", "0")) <= vnorm(min_app_version)
    if known(e["teaser_friend"]):
        return e["teaser_friend"]
    for who in (story or {}).get("cast", []):
        if known(who):
            return who
    everyone = sorted(who for who in kit["friends"] if known(who))
    if not everyone:
        raise BuildError(f"{e['id']}: no friend that every app knows")
    return everyone[pos % len(everyone)]


def order_new(new: list[dict], history: list[dict]) -> list[dict]:
    """Deterministic append order. Greedy: each pick scores lower for a different mode than the last
    entry, a setting and hero not used in the last two, then the id. Depends only on the set of new
    entries and the tail of the existing schedule, never on input order."""
    left = sorted(new, key=lambda e: e["id"])
    seq = list(history)
    out = []
    while left:
        def cost(e):
            c = 0
            if seq and e["mode"] == seq[-1]["mode"]:
                c += 100
            c += 10 * sum(1 for x in seq[-2:] if x["setting"] == e["setting"])
            c += 10 * sum(1 for x in seq[-2:] if x["teaser_friend"] == e["teaser_friend"])
            return (c, e["id"])
        pick = min(left, key=cost)
        left.remove(pick)
        out.append(pick)
        seq.append(pick)
    return out


def sig(index: dict) -> str:
    d = {k: v for k, v in index.items() if k not in ("pack_version", "generated_at")}
    return json.dumps(d, sort_keys=True)


def load_previous(prev: Path | None) -> dict | None:
    if prev is None:
        return None
    try:
        idx = json.loads((prev / "index.json").read_text(encoding="utf-8"))
    except (OSError, ValueError) as ex:
        raise BuildError(f"previous pack {prev}: cannot read index.json ({ex})")
    if idx.get("format") != "kids-stories-pack/1" or not isinstance(idx.get("stories"), list):
        raise BuildError(f"previous pack {prev}: not a kids-stories-pack/1 index")
    return idx


def gather(batches, kit, notes):
    """{id: (story_file, story_dict)} of approved stories; leaves the rest out, listed in notes."""
    found: dict[str, tuple[Path, dict]] = {}
    left_out: dict[str, str] = {}
    for edited, decisions_file in batches:
        edited = Path(edited)
        files = sorted(edited.glob("*.json"))
        if not files:
            raise BuildError(f"{edited}: no story files")
        decisions = review_store.load(Path(decisions_file))
        approved = {str(p) for p in review_store.approved_stories(decisions, files)}
        for f in files:
            story = json.loads(f.read_text(encoding="utf-8"))
            sid = story.get("id")
            refuse_private(story, f"{f.name}")
            if sid != f.stem:
                raise BuildError(f"{f}: file name must be the story id ({sid})")
            state = review_store.status(decisions, sid, review_store.sha256_file(f))
            if str(f) not in approved:
                left_out[sid] = state
                notes.append(f"left out {sid}: {state}")
                continue
            if sid in found:
                raise BuildError(f"{sid} is approved in two batches ({found[sid][0]} and {f})")
            found[sid] = (f, story)
    return found, left_out


def build(batches, previous, out, *, narration=None, min_app_version=DEFAULT_MIN_APP, now=None,
          withdraw=(), bundled_dir=None, kit=None, notes=None) -> dict:
    """Build the pack into `out` (new or empty). Returns the index. Raises BuildError."""
    notes = [] if notes is None else notes
    kit = kit or load_kit()
    out = Path(out)
    if not VERSION.fullmatch(min_app_version):
        raise BuildError(f"min_app_version {min_app_version!r} must be dotted numbers")
    if out.exists() and (not out.is_dir() or any(out.iterdir())):
        raise BuildError(f"{out} exists and is not empty")
    prev_dir = None if previous in (None, "none") else Path(previous)
    prev = load_previous(prev_dir)
    bundled_dir = Path(bundled_dir) if bundled_dir else ROOT / "stories" / "samples" / "edited"

    bundled = []  # public bundled stories, sorted by id (the schedule with no index)
    for f in sorted(bundled_dir.glob("*.json")):
        s = json.loads(f.read_text(encoding="utf-8"))
        if s.get("pack") == "public":
            bundled.append(s)
    bundled_ids = set(bundled_ids_from(bundled_dir))

    found, left_out = gather(batches, kit, notes)
    for sid in found:
        if sid in bundled_ids:
            raise BuildError(f"{sid} is a bundled story id; pack stories need their own ids")
    withdraw = set(withdraw)

    entries: list[dict] = []
    if prev:
        prev_ids = {e["id"] for e in prev["stories"]}
        for sid in withdraw:
            if sid not in prev_ids:
                raise BuildError(f"--withdraw {sid}: not in the previous pack")
        for e in prev["stories"]:
            sid = e["id"]
            if e.get("bundled") or e.get("withdrawn"):
                if sid in found:
                    raise BuildError(f"{sid} is {'bundled' if e.get('bundled') else 'withdrawn'} in the "
                                     "previous pack; an id is never reused")
                entries.append(e)
            elif sid in withdraw:
                w = {k: e[k] for k in ENTRY_KEYS}
                w["withdrawn"] = True
                entries.append(w)
            elif sid in found:
                entries.append(dict(entry_from(found[sid][1], kit, e["teaser_friend"])))
            else:
                why = left_out.get(sid, "its file was not in any batch given")
                raise BuildError(f"published story {sid} is not approved now ({why}); fix it, or "
                                 f"withdraw it on purpose with --withdraw {sid}")
    else:
        if withdraw:
            raise BuildError("--withdraw needs a previous pack")
    have = {e["id"] for e in entries}
    # bundled public stories come first, as PACK_FORMAT.md says
    first = [{**entry_from(s, kit), "bundled": True} for s in bundled if s["id"] not in have]
    if prev and first:
        raise BuildError("bundled stories missing from the previous pack: " + ", ".join(e["id"] for e in first))
    new = [entry_from(s, kit) for sid, (f, s) in found.items() if sid not in have]
    history = [e for e in entries]
    entries = first + entries + order_new(new, history)

    # per-story min_app_version, from the kit items a story uses
    for e in entries:
        if e.get("bundled") or e.get("withdrawn"):
            continue
        story = found[e["id"]][1]
        since = kit_since(story, kit, e["id"])
        e.pop("min_app_version", None)
        if since and vnorm(since) > vnorm(min_app_version):
            e["min_app_version"] = since

    for pos, e in enumerate(entries):
        e["teaser_friend"] = safe_teaser(e, found[e["id"]][1] if e["id"] in found else None, kit, pos, min_app_version)

    if not found and not prev:
        raise BuildError("no approved stories to publish")

    now = now or datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")
    out.parent.mkdir(parents=True, exist_ok=True)
    tmp = Path(tempfile.mkdtemp(dir=out.parent, prefix=".build-"))
    try:
        for e in entries:
            if e.get("bundled") or e.get("withdrawn"):
                continue
            sid = e["id"]
            src = found[sid][0]
            (tmp / "stories").mkdir(exist_ok=True)
            shutil.copyfile(src, tmp / "stories" / f"{sid}.json")
            e["story"] = {"path": f"stories/{sid}.json", "sha256": "0" * 64, "bytes": 1}
            nref = add_narration(tmp, sid, narration, prev_dir, prev)
            if nref:
                e["narration"] = nref
        index = {"format": "kids-stories-pack/1", "pack_version": (prev["pack_version"] + 1) if prev else 1,
                 "generated_at": now, "min_app_version": min_app_version, "stories": entries}
        (tmp / "index.json").write_text(dump(index), encoding="utf-8")
        update_hashes(tmp)  # hashes what is on disk; story bytes are the source bytes
        index = json.loads((tmp / "index.json").read_text(encoding="utf-8"))
        if prev and sig(index) == sig(prev):
            index["pack_version"], index["generated_at"] = prev["pack_version"], prev["generated_at"]
            (tmp / "index.json").write_text(dump(index), encoding="utf-8")
        elif prev and index["pack_version"] != prev["pack_version"] + 1:
            raise BuildError("internal: pack_version must be one higher")
        for e in index["stories"]:  # the bytes written are the bytes hashed
            if e.get("story"):
                f = tmp / e["story"]["path"]
                if f.read_bytes() != found[e["id"]][0].read_bytes():
                    raise BuildError(f"{e['id']}: written story differs from its source")
        bundled_ids_t = tuple(bundled_ids)
        errs, warns = check_pack(tmp, bundled_ids_t, kit)
        notes.extend(f"WARN {m}" for m in warns)
        if errs:
            raise BuildError("check_pack failed:\n" + "\n".join(f"  FAIL {m}" for m in errs))
        if out.exists():
            out.rmdir()
        os.rename(tmp, out)
    except BaseException:
        shutil.rmtree(tmp, ignore_errors=True)
        raise
    return index


def add_narration(tmp: Path, sid: str, narration, prev_dir, prev):
    """Copy a story's narration into tmp/voice/<sid>/ (content-named clips). Returns the index ref
    (hashes are filled in by update_hashes) or None. Falls back to the previous pack's narration."""
    src = None
    if narration:
        for cand in (Path(narration) / "voice" / sid, Path(narration) / sid):
            if (cand / "narration.json").is_file():
                src = cand
                break
    if src is None and prev:
        old = next((e for e in prev["stories"] if e["id"] == sid), None)
        if old and old.get("narration"):
            cand = prev_dir / "voice" / sid
            ref = old["narration"]
            data = (prev_dir / ref["path"]).read_bytes()
            if hashlib.sha256(data).hexdigest() != ref["sha256"]:
                raise BuildError(f"{sid}: previous narration does not match the previous index")
            src = cand
    if src is None:
        return None
    nar = json.loads((src / "narration.json").read_text(encoding="utf-8"))
    dest = tmp / "voice" / sid
    dest.mkdir(parents=True)
    for text, c in nar.get("clips", {}).items():
        name = c.get("file")
        if not isinstance(name, str) or "/" in name or not (src / name).is_file():
            raise BuildError(f"{sid}: clip file {name!r} is missing beside narration.json")
        data = (src / name).read_bytes()
        good = hashlib.sha256(data).hexdigest()[:10] + ".m4a"
        (dest / good).write_bytes(data)
        c["file"] = good
    (dest / "narration.json").write_text(dump(nar), encoding="utf-8")
    return {"path": f"voice/{sid}/narration.json", "sha256": "0" * 64, "bytes": 1}


def main(argv=None) -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--batch", nargs=2, action="append", metavar=("EDITED_DIR", "DECISIONS"), required=True)
    ap.add_argument("--previous", required=True, help="previous pack folder, or the word none")
    ap.add_argument("--narration", help="folder with <id>/narration.json and clips (or voice/<id>/...)")
    ap.add_argument("--out", required=True)
    ap.add_argument("--min-app-version", default=DEFAULT_MIN_APP)
    ap.add_argument("--withdraw", action="append", default=[], metavar="ID")
    ap.add_argument("--bundled-dir", default=None)
    ap.add_argument("--now", help="generated_at override, e.g. 2027-01-01T00:00:00Z (tests)")
    a = ap.parse_args(argv)
    notes: list[str] = []
    try:
        idx = build(a.batch, a.previous, a.out, narration=a.narration, min_app_version=a.min_app_version,
                    now=a.now, withdraw=a.withdraw, bundled_dir=a.bundled_dir, notes=notes)
    except BuildError as ex:
        for n in notes:
            print(n, file=sys.stderr)
        print(f"REFUSED: {ex}", file=sys.stderr)
        return 1
    for n in notes:
        print(n)
    print(f"built {a.out}: pack_version {idx['pack_version']}, {len(idx['stories'])} entries")
    return 0


if __name__ == "__main__":
    sys.exit(main())
