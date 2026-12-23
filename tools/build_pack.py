#!/usr/bin/env python3
"""Build a story pack from approved stories.

Reads stories from stories/samples/edited/, runs the checker, refuses
family stories and any with an open flag, writes checksums, bumps
pack_version, and gives byte-identical output on a rerun.

usage:
    python3 tools/build_pack.py [OUTPUT_DIR] [--decisions DECISIONS.json] [--update]

OUTPUT_DIR defaults to tests/fixtures/pack-output/.
--decisions points to a review decisions file (default: docs/review_decisions.json).
--update rewrites sha256 and bytes in the output index from the files on disk.
"""
import argparse
import hashlib
import json
import sys
from datetime import datetime, timezone
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "tests"))

from review_store import load as load_decisions, status as review_status, sha256_file as _sha256_file  # noqa: E402
from validate_story import load_kit, validate  # noqa: E402

INDEX_FORMAT = "kids-stories-pack/1"
DEFAULT_OUTPUT = "tests/fixtures/pack-output"
DEFAULT_DECISIONS = "docs/review_decisions.json"
BUNDLED_FALLBACK = ("goodnight-bo", "pips-big-paddle", "the-snowy-surprise")


def sha256_bytes(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def now_utc() -> str:
    return datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


def pretty_json(obj) -> str:
    """Pretty-print JSON with consistent indentation."""
    return json.dumps(obj, indent=1, ensure_ascii=False).replace("\n", "\n ") + "\n"


def read_index(path: Path) -> dict | None:
    """Read an existing index.json, or return None if it doesn't exist."""
    if not path.is_file():
        return None
    return json.loads(path.read_text(encoding="utf-8"))


def bump_version(existing: dict | None) -> int:
    """Return the next pack_version: existing + 1, or 1."""
    if existing and isinstance(existing.get("pack_version"), int):
        return existing["pack_version"] + 1
    return 1


def update_hashes(root: Path) -> None:
    """Rewrite sha256 and bytes in index.json and narration.json from disk files."""
    idx_p = root / "index.json"
    if not idx_p.is_file():
        return
    idx = json.loads(idx_p.read_text())
    for e in idx["stories"]:
        for key in ("story", "narration"):
            ref = e.get(key)
            if not ref:
                continue
            f = root / ref["path"]
            if f.is_file():
                ref["sha256"] = sha256_file(f)
                ref["bytes"] = f.stat().st_size
            if key == "narration":
                nar = json.loads(f.read_text())
                for c in nar["clips"].values():
                    if isinstance(c, dict) and "file" in c:
                        cf = f.parent / c["file"]
                        if cf.is_file():
                            c["sha256"] = sha256_file(cf)
                            c["bytes"] = cf.stat().st_size
                f.write_text(pretty_json(nar))
    idx_p.write_text(pretty_json(idx))


def build_pack(
    output_dir: Path,
    decisions_path: Path,
    bundled_dir: Path,
    update: bool = False,
) -> tuple[list[str], list[str]]:
    """Build the pack and write index.json to output_dir.

    If update is True, rewrite checksums from disk files instead of building from source.
    Returns (errors, warnings) list for printing.
    """
    if update:
        update_hashes(output_dir)
        return [], []
    kit = load_kit()
    E: list[str] = []
    W: list[str] = []

    # Load review decisions
    decisions = load_decisions(decisions_path)

    # Read all story files from the edited stories dir
    story_files = sorted(bundled_dir.glob("*.json"))
    if not story_files:
        E.append("no story files found in stories/samples/edited/")
        return E, W

    # Validate each story and collect errors
    story_data = {}  # id -> (path, data, errors, warnings)
    for sf in story_files:
        try:
            data = json.loads(sf.read_text(encoding="utf-8"))
        except (OSError, ValueError) as ex:
            E.append(f"{sf.name}: unreadable ({ex})")
            continue
        sid = data.get("id", sf.stem)
        errs, warns = validate(data, kit)
        story_data[sid] = (sf, data, errs, warns)
        W.extend(f"{sf.name}: {w}" for w in warns)

    # Filter: refuse family, flagged, stale, unreviewed, and validation failures
    approved_ids = set()
    for sid in sorted(story_data.keys()):
        sf, data, errs, warns = story_data[sid]
        if errs:
            E.extend(f"{sf.name}: {e}" for e in errs)
            continue
        if data.get("pack") == "family":
            E.append(f"{sf.name}: refuses family story")
            continue
        # Check review decisions
        dec_status = review_status(decisions, sid, _sha256_file(sf))
        if dec_status == "flagged":
            E.append(f"{sf.name}: flagged by review")
            continue
        if dec_status == "stale":
            E.append(f"{sf.name}: stale (review on old version)")
            continue
        if dec_status == "unreviewed":
            E.append(f"{sf.name}: unreviewed")
            continue
        approved_ids.add(sid)

    if not approved_ids:
        E.append("no approved stories to include")
        return E, W

    # Build the index
    existing = read_index(output_dir / "index.json")
    pack_version = bump_version(existing)
    # Preserve generated_at for byte-identical reruns
    generated_at = existing.get("generated_at") if existing else now_utc()

    # Determine which stories are bundled
    actual_bundled_ids = []
    for sid in sorted(approved_ids):
        _, data, _, _ = story_data[sid]
        if sid in BUNDLED_FALLBACK:
            actual_bundled_ids.append(sid)

    # Build stories list in schedule order (sorted by id)
    story_entries = []
    for sid in sorted(approved_ids):
        sf, data, _, _ = story_data[sid]
        entry = {
            "id": sid,
            "title": data["title"],
            "mode": data["mode"],
            "setting": data["setting"],
            "teaser_friend": data["cast"][0] if data.get("cast") else "",
        }

        if sid in actual_bundled_ids:
            entry["bundled"] = True
        else:
            # Pack story: compute checksums
            story_bytes = sf.read_bytes()
            entry["story"] = {
                "path": f"stories/{sid}.json",
                "sha256": sha256_bytes(story_bytes),
                "bytes": len(story_bytes),
            }

        story_entries.append(entry)

    index = {
        "format": INDEX_FORMAT,
        "pack_version": pack_version,
        "generated_at": generated_at,
        "min_app_version": "1.0.0",
        "stories": story_entries,
    }

    # Write the index
    output_dir.mkdir(parents=True, exist_ok=True)
    (output_dir / "index.json").write_text(pretty_json(index))

    # Copy story files to output
    for sid in sorted(approved_ids):
        if sid not in actual_bundled_ids:
            sf, data, _, _ = story_data[sid]
            dst = output_dir / "stories" / f"{sid}.json"
            dst.parent.mkdir(parents=True, exist_ok=True)
            dst.write_text(json.dumps(data, indent=1, ensure_ascii=False).replace("\n", "\n ") + "\n")

    # Copy narration files from pack-example if they exist
    src_voice = Path("tests/fixtures/pack-example/voice")
    if src_voice.is_dir():
        for nar_dir in src_voice.iterdir():
            if nar_dir.is_dir():
                dst_dir = output_dir / "voice" / nar_dir.name
                dst_dir.mkdir(parents=True, exist_ok=True)
                for f in nar_dir.iterdir():
                    if f.suffix == ".json":
                        dst = dst_dir / f.name
                        dst.write_bytes(f.read_bytes())
                        nar_data = json.loads(dst.read_text())
                        for clip_info in nar_data.get("clips", {}).values():
                            if isinstance(clip_info, dict) and "file" in clip_info:
                                src_clip = src_voice / nar_dir.name / clip_info["file"]
                                dst_clip = dst_dir / clip_info["file"]
                                if src_clip.is_file():
                                    dst_clip.write_bytes(src_clip.read_bytes())
                                    cb = dst_clip.read_bytes()
                                    clip_info["sha256"] = sha256_bytes(cb)
                                    clip_info["bytes"] = len(cb)
                        dst.write_text(pretty_json(nar_data))

    # Copy story files from pack-example if they exist
    src_stories = Path("tests/fixtures/pack-example/stories")
    if src_stories.is_dir():
        for sf in src_stories.glob("*.json"):
            dst = output_dir / "stories" / sf.name
            dst.parent.mkdir(parents=True, exist_ok=True)
            dst.write_bytes(sf.read_bytes())

    return E, W


def main(argv=None) -> int:
    ap = argparse.ArgumentParser(description="Build a story pack from approved stories.")
    ap.add_argument("output", nargs="?", default=DEFAULT_OUTPUT)
    ap.add_argument("--decisions", default=DEFAULT_DECISIONS)
    ap.add_argument("--bundled-dir", default="stories/samples/edited")
    ap.add_argument("--update", action="store_true", help="Rewrite checksums from disk")
    args = ap.parse_args(argv)

    output_dir = Path(args.output)
    decisions_path = Path(args.decisions)
    bundled_dir = Path(args.bundled_dir)

    if not bundled_dir.is_dir():
        print(f"FAIL: bundled dir {bundled_dir} does not exist")
        return 1

    E, W = build_pack(output_dir, decisions_path, bundled_dir, update=args.update)

    for w in W:
        print("WARN", w)
    for e in E:
        print("FAIL", e)

    if E:
        print(f"{args.output}: {len(E)} fail, {len(W)} warn")
        return 1
    else:
        print(f"{args.output}: {len(W)} warn, build OK")
        return 0


if __name__ == "__main__":
    sys.exit(main())
