#!/usr/bin/env python3
"""Make a family story pack (.ghpack) from a folder kept OUTSIDE this repo (docs/PACK_FORMAT.md section 12).

usage: python3 tools/build_family_pack.py SRC_DIR OUT.ghpack [--kit kit/kit.json]

SRC_DIR holds
  pack.json                          {"pack_id": "...", "name": "...", "pack_version": 1, "min_app_version": "1.0.0"}
  stories/<id>.json                  family stories (kids-stories/0.1 or 0.2, "pack": "family")
  voice/<id>/narration.json          optional, with its clips voice/<id>/<name>.m4a next to it
The tool writes index.json (with every sha256 and size, and the clip checksums in each narration.json copy), runs the
checks the app runs on the device, and writes the zip. It refuses to read from or write into this repository, so
private family content is never put in a public repo by accident. Exit 0 and one line on success; exit 1 and a
FAIL line otherwise, with nothing written. Stdlib only.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import re
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(Path(__file__).resolve().parent))
from check_pack import LIMITS, NARRATION_FORMAT, SLUG, VERSION, safe_rel  # noqa: E402
from validate_story import FORMATS, load_kit, validate  # noqa: E402

FAMILY_FORMAT = "kids-stories-family-pack/1"
MAX_STORIES = 50
MAX_FILE = 64 * 1024 * 1024
MAX_ENTRIES = 4000
STORY_ID = re.compile(r"[a-z0-9][a-z0-9_-]*")
CLIP_NAME = re.compile(r"[a-z0-9_.-]+\.m4a")
BUNDLED_DIR = ROOT / "stories" / "samples" / "edited"


class BuildError(Exception):
    pass


def inside_repo(path: Path) -> bool:
    p = path.resolve()
    return p == ROOT or ROOT in p.parents


def sha(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def read_json(path: Path, what: str):
    try:
        return json.loads(path.read_text(encoding="utf-8"))
    except (OSError, ValueError) as e:
        raise BuildError(f"{what}: cannot read JSON ({e})")


def dumps(obj) -> bytes:
    return (json.dumps(obj, indent=1, ensure_ascii=False) + "\n").encode("utf-8")


def collect(src: Path, kit: dict, reserved: set[str]) -> tuple[dict, dict[str, bytes]]:
    """Returns (index, files by pack path). Raises BuildError on the first problem."""
    meta = read_json(src / "pack.json", "pack.json")
    pack_id, name, version = meta.get("pack_id"), meta.get("name"), meta.get("pack_version")
    min_app = meta.get("min_app_version", "1.0.0")
    if not isinstance(pack_id, str) or not SLUG.fullmatch(pack_id) or len(pack_id) > LIMITS["id"]:
        raise BuildError("pack.json: pack_id must be a lowercase slug of at most 40 characters")
    if not isinstance(name, str) or not 1 <= len(name) <= 60 or any(ord(c) < 32 for c in name):
        raise BuildError("pack.json: name must be 1 to 60 characters")
    if not isinstance(version, int) or isinstance(version, bool) or version < 1:
        raise BuildError("pack.json: pack_version must be an integer of 1 or more")
    if not isinstance(min_app, str) or not VERSION.fullmatch(min_app):
        raise BuildError("pack.json: min_app_version must be dotted numbers")
    for p in src.rglob("*"):
        if p.is_symlink():
            raise BuildError(f"{p.relative_to(src)}: symbolic links are not allowed")
    story_files = sorted((src / "stories").glob("*.json"))
    if not 1 <= len(story_files) <= MAX_STORIES:
        raise BuildError(f"stories/ must hold 1 to {MAX_STORIES} story files")
    files: dict[str, bytes] = {}
    entries = []
    for f in story_files:
        sid = f.stem
        if not STORY_ID.fullmatch(sid) or len(sid) > LIMITS["id"]:
            raise BuildError(f"{f.name}: bad story id")
        if sid in reserved:
            raise BuildError(f"{sid}: the id is used by a bundled or public story")
        raw = f.read_bytes()
        if len(raw) > LIMITS["story"]:
            raise BuildError(f"{f.name}: over 64 KiB")
        story = read_json(f, f.name)
        if story.get("id") != sid:
            raise BuildError(f"{f.name}: id differs from the file name")
        if story.get("pack") != "family":
            raise BuildError(f"{f.name}: pack must be family")
        if story.get("format") not in FORMATS:
            raise BuildError(f"{f.name}: story format")
        errs, _ = validate(story, kit)
        if errs:
            raise BuildError(f"{f.name}: {errs[0]}")
        total = len(raw)
        files[f"stories/{sid}.json"] = raw
        entry = {"id": sid, "title": story["title"], "mode": story["mode"], "setting": story["setting"],
                 "story": {"path": f"stories/{sid}.json", "sha256": sha(raw), "bytes": len(raw)}, "narration": None}
        nar_file = src / "voice" / sid / "narration.json"
        if nar_file.exists():
            nar = read_json(nar_file, f"voice/{sid}/narration.json")
            if nar.get("format") != NARRATION_FORMAT or nar.get("story") != sid:
                raise BuildError(f"voice/{sid}/narration.json: format or story")
            for text, clip in nar.get("clips", {}).items():
                fname = clip.get("file", "")
                if not CLIP_NAME.fullmatch(fname) or safe_rel(fname):
                    raise BuildError(f"voice/{sid}: bad clip file name")
                cf = src / "voice" / sid / fname
                if not cf.is_file():
                    raise BuildError(f"voice/{sid}/{fname}: clip file is missing")
                data = cf.read_bytes()
                if not 0 < len(data) <= LIMITS["clip"]:
                    raise BuildError(f"voice/{sid}/{fname}: clip size")
                clip["sha256"], clip["bytes"] = sha(data), len(data)
                if f"voice/{sid}/{fname}" not in files:
                    files[f"voice/{sid}/{fname}"] = data
                    total += len(data)
                n = len(text.split())
                words = clip.get("words", [])
                if len(words) != n or any(len(w) != 2 or w[1] < w[0] for w in words) or \
                        any(b[0] < a[1] - 1e-9 for a, b in zip(words, words[1:])) or \
                        (words and words[-1][1] > clip.get("duration", 0) + 1e-6):
                    raise BuildError(f"voice/{sid}/{fname}: word timings")
            nar_bytes = dumps(nar)
            if len(nar_bytes) > LIMITS["narration"]:
                raise BuildError(f"voice/{sid}/narration.json: over 256 KiB")
            total += len(nar_bytes)
            files[f"voice/{sid}/narration.json"] = nar_bytes
            entry["narration"] = {"path": f"voice/{sid}/narration.json", "sha256": sha(nar_bytes), "bytes": len(nar_bytes)}
        if total > LIMITS["per_story"]:
            raise BuildError(f"{sid}: all files of one story are over 4 MiB")
        entries.append(entry)
    stray = [p for p in (src / "voice").rglob("*") if p.is_file() and f"voice/{p.relative_to(src / 'voice').as_posix()}" not in files] \
        if (src / "voice").exists() else []
    if stray:
        raise BuildError(f"voice/{stray[0].relative_to(src / 'voice').as_posix()}: not used by any story")
    index = {"format": FAMILY_FORMAT, "pack_id": pack_id, "name": name, "pack_version": version,
             "generated_at": meta.get("generated_at", "1970-01-01T00:00:00Z"), "min_app_version": min_app,
             "stories": entries}
    files["index.json"] = dumps(index)
    if len(files) > MAX_ENTRIES or sum(map(len, files.values())) > MAX_FILE:
        raise BuildError("the pack is over the size limits")
    for path in files:
        if safe_rel(path):
            raise BuildError(f"{path}: unsafe path")
    return index, files


def write_zip(files: dict[str, bytes], out: Path) -> None:
    tmp = out.with_name(out.name + ".part")
    try:
        with zipfile.ZipFile(tmp, "w") as z:
            for path in sorted(files):
                info = zipfile.ZipInfo(path, date_time=(1980, 1, 1, 0, 0, 0))
                info.create_system = 3
                info.external_attr = 0o100644 << 16
                info.compress_type = zipfile.ZIP_STORED if path.endswith(".m4a") else zipfile.ZIP_DEFLATED
                z.writestr(info, files[path])
        if tmp.stat().st_size > MAX_FILE:
            raise BuildError("the .ghpack file is over 64 MiB")
        tmp.replace(out)
    finally:
        tmp.unlink(missing_ok=True)


def ids_in(folder: Path) -> set[str]:
    return {p.stem for p in folder.glob("*.json") if p.name != "index.json"}


def build(src: Path, out: Path, kit: dict, reserved: set[str]) -> dict:
    if inside_repo(out):
        raise BuildError("refusing to write into the kids-stories repo: keep family packs outside it")
    if inside_repo(src):
        raise BuildError("refusing to read family content from inside the kids-stories repo: keep it outside")
    if out.suffix != ".ghpack":
        raise BuildError("the output file must end in .ghpack")
    if not src.is_dir():
        raise BuildError(f"{src}: not a folder")
    index, files = collect(src, kit, reserved)
    out.parent.mkdir(parents=True, exist_ok=True)
    write_zip(files, out)
    return index


def main(argv=None) -> int:
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("src", type=Path)
    ap.add_argument("out", type=Path)
    ap.add_argument("--kit", type=Path, default=ROOT / "kit" / "kit.json")
    ap.add_argument("--bundled-dir", type=Path, default=BUNDLED_DIR,
                    help="folder of the bundled story files; a family story may not use their ids")
    ap.add_argument("--public-index", type=Path, default=None,
                    help="the published public index.json; a family story may not use any of its ids")
    a = ap.parse_args(argv)
    try:
        reserved = ids_in(a.bundled_dir)
        if a.public_index:
            reserved |= {e["id"] for e in read_json(a.public_index, "public index")["stories"]}
        index = build(a.src, a.out, load_kit(a.kit), reserved)
    except BuildError as e:
        print(f"FAIL: {e}")
        return 1
    print(f"ok: {a.out} ({a.out.stat().st_size} bytes, {len(index['stories'])} stories, pack_version {index['pack_version']})")
    return 0


if __name__ == "__main__":
    sys.exit(main())
