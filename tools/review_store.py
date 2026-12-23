#!/usr/bin/env python3
"""Review decisions: one JSON file per batch (docs/REVIEW_FORMAT.md). Stdlib only.

Used by the review page (tools/review_server.py) and meant for the build tools, which should call
`approved_stories()` and ship only what it returns.

usage: python3 tools/review_store.py DECISIONS.json STORY.json [STORY.json ...]   # print the status of each story
"""
import hashlib
import json
import os
import re
import sys
import tempfile
import threading
from datetime import datetime, timezone
from pathlib import Path

FORMAT = "kids-stories-review/1"
DECISIONS = ("approved", "flagged")
SLUG = re.compile(r"^[a-z0-9][a-z0-9-]{0,39}$")
SHA = re.compile(r"^[0-9a-f]{64}$")
MAX_NOTE = 600
MAX_BY = 40
_LOCK = threading.Lock()


class ReviewError(ValueError):
    """The decision is not valid; the message is safe to show to the reviewer."""


def sha256_file(path: Path) -> str:
    return hashlib.sha256(Path(path).read_bytes()).hexdigest()


def now() -> str:
    return datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


def load(path: Path) -> dict:
    """The decisions in a batch file, keyed by story id. A missing file is an empty batch."""
    path = Path(path)
    if not path.exists():
        return {}
    doc = json.loads(path.read_text())
    if doc.get("format") != FORMAT:
        raise ReviewError(f"{path}: unknown format {doc.get('format')!r}")
    return doc.get("decisions", {})


def check_decision(d: dict, story: dict) -> dict:
    """Validate a decision for `story` (the parsed story file) and return it in file form."""
    if not isinstance(d, dict):
        raise ReviewError("decision must be an object")
    if d.get("story") != story.get("id"):
        raise ReviewError("story id does not match")
    if d.get("decision") not in DECISIONS:
        raise ReviewError("decision must be approved or flagged")
    if not isinstance(d.get("sha256"), str) or not SHA.match(d["sha256"]):
        raise ReviewError("sha256 must be 64 hex characters")
    pages = {p["id"] for p in story.get("pages", [])}
    notes = []
    for n in d.get("notes") or []:
        if not isinstance(n, dict) or n.get("page") not in pages:
            raise ReviewError("a note names a page that is not in the story")
        text = " ".join(str(n.get("note", "")).split())
        if not text:
            continue
        if len(text) > MAX_NOTE:
            raise ReviewError(f"a note is longer than {MAX_NOTE} characters")
        notes.append({"page": n["page"], "note": text})
    if d["decision"] == "flagged" and not notes:
        raise ReviewError("a flagged story needs a note on at least one page")
    out = {"story": story["id"], "sha256": d["sha256"], "decision": d["decision"], "notes": notes, "time": now()}
    by = " ".join(str(d.get("by", "")).split())[:MAX_BY]
    if by:
        out["by"] = by
    return out


def save(path: Path, decision: dict, story: dict, current_sha: str) -> dict:
    """Validate and record one decision (replacing any earlier one for the story), atomically."""
    path = Path(path)
    out = check_decision(decision, story)
    if out["sha256"] != current_sha:
        raise ReviewError("the story file changed after this page was loaded; reload and review the new version")
    with _LOCK:
        decisions = load(path)
        decisions[out["story"]] = out
        doc = {"format": FORMAT, "batch": path.stem, "decisions": dict(sorted(decisions.items()))}
        path.parent.mkdir(parents=True, exist_ok=True)
        fd, tmp = tempfile.mkstemp(dir=path.parent, prefix=".review-", suffix=".tmp")
        try:
            with os.fdopen(fd, "w") as f:
                json.dump(doc, f, indent=2, ensure_ascii=False)
                f.write("\n")
                f.flush()
                os.fsync(f.fileno())
            os.replace(tmp, path)
        except BaseException:
            if os.path.exists(tmp):
                os.unlink(tmp)
            raise
    return out


def status(decisions: dict, story_id: str, story_sha: str) -> str:
    """approved | flagged | stale (decided on an older version of the file) | unreviewed"""
    d = decisions.get(story_id)
    if not d:
        return "unreviewed"
    if d.get("sha256") != story_sha:
        return "stale"
    return d["decision"]


def approved_stories(decisions: dict, story_files: list) -> list:
    """The story files that are approved in their current form. An edited file is not approved."""
    out = []
    for f in story_files:
        f = Path(f)
        sid = json.loads(f.read_text())["id"]
        if status(decisions, sid, sha256_file(f)) == "approved":
            out.append(f)
    return out


def main(argv=None) -> int:
    argv = sys.argv[1:] if argv is None else argv
    if len(argv) < 2:
        print(__doc__)
        return 2
    decisions = load(Path(argv[0]))
    for f in map(Path, argv[1:]):
        sid = json.loads(f.read_text())["id"]
        print(f"{sid}: {status(decisions, sid, sha256_file(f))}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
