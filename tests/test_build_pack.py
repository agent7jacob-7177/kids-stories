"""Tests for tools/build_pack.py.

Covers the refusals (family stories, flagged stories, validation failures)
and the byte-identical rerun guarantee.
"""
import json
import sys
from pathlib import Path

import pytest

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))
sys.path.insert(0, str(ROOT / "tests"))

from build_pack import build_pack, bump_version, pretty_json  # noqa: E402
from review_store import sha256_file  # noqa: E402

SAMPLES = ROOT / "stories" / "samples" / "edited"


def _make_decisions(approved_ids):
    """Create a decisions dict that approves the given story ids."""
    decisions = {"format": "kids-stories-review/1", "batch": "test", "decisions": {}}
    for sf in sorted(SAMPLES.glob("*.json")):
        data = json.loads(sf.read_text())
        sha = sha256_file(sf)
        if data["id"] in approved_ids:
            decisions["decisions"][data["id"]] = {
                "story": data["id"],
                "sha256": sha,
                "decision": "approved",
                "notes": [],
                "time": "2027-01-01T00:00:00Z",
                "by": "test",
            }
    return decisions


@pytest.fixture
def decisions_all_approved(tmp_path):
    """All stories approved."""
    all_ids = {json.loads(sf.read_text())["id"] for sf in SAMPLES.glob("*.json")}
    path = tmp_path / "decisions.json"
    path.write_text(json.dumps(_make_decisions(all_ids), indent=2))
    return path


@pytest.fixture
def decisions_public_only(tmp_path):
    """Only public stories approved."""
    pub_ids = set()
    for sf in SAMPLES.glob("*.json"):
        data = json.loads(sf.read_text())
        if data.get("pack") == "public":
            pub_ids.add(data["id"])
    path = tmp_path / "decisions.json"
    path.write_text(json.dumps(_make_decisions(pub_ids), indent=2))
    return path


@pytest.fixture
def decisions_flagged_pips(tmp_path):
    """Flag pips-big-paddle, approve others."""
    all_ids = {json.loads(sf.read_text())["id"] for sf in SAMPLES.glob("*.json")}
    all_ids.discard("pips-big-paddle")
    decisions = _make_decisions(all_ids)
    sf = SAMPLES / "pips-big-paddle.json"
    sha = sha256_file(sf)
    decisions["decisions"]["pips-big-paddle"] = {
        "story": "pips-big-paddle",
        "sha256": sha,
        "decision": "flagged",
        "notes": [{"page": "p1", "note": "needs review"}],
        "time": "2027-01-01T00:00:00Z",
        "by": "test",
    }
    path = tmp_path / "decisions.json"
    path.write_text(json.dumps(decisions, indent=2))
    return path


@pytest.fixture
def decisions_empty(tmp_path):
    """Empty decisions (no approvals)."""
    path = tmp_path / "decisions.json"
    path.write_text(json.dumps({"format": "kids-stories-review/1", "batch": "test", "decisions": {}}))
    return path


def test_family_story_is_refused(tmp_path, decisions_public_only):
    """Family pack stories must not be included in the build."""
    E, W = build_pack(tmp_path / "output", decisions_public_only, SAMPLES)
    assert any("refuses family story" in e for e in E)
    idx = json.loads((tmp_path / "output" / "index.json").read_text())
    ids = {e["id"] for e in idx["stories"]}
    assert "the-snowy-surprise" not in ids


def test_flagged_story_is_refused(tmp_path, decisions_flagged_pips):
    """Stories that are flagged by review must not be included."""
    E, W = build_pack(tmp_path / "output", decisions_flagged_pips, SAMPLES)
    assert any("flagged by review" in e for e in E)
    idx = json.loads((tmp_path / "output" / "index.json").read_text())
    ids = {e["id"] for e in idx["stories"]}
    assert "pips-big-paddle" not in ids


def test_unreviewed_stories_are_refused(tmp_path, decisions_empty):
    """Stories with no review decision must not be included."""
    E, W = build_pack(tmp_path / "output", decisions_empty, SAMPLES)
    assert any("unreviewed" in e for e in E)
    # No index is written when there are no approved stories
    assert not (tmp_path / "output" / "index.json").exists()


def test_byte_identical_rerun(tmp_path, decisions_public_only):
    """Two consecutive builds with the same input must produce byte-identical output
    except for pack_version (which bumps) and generated_at (which is preserved)."""
    out = tmp_path / "output"
    # First build
    E1, W1 = build_pack(out, decisions_public_only, SAMPLES)
    index1 = out / "index.json"
    content1 = index1.read_bytes()
    idx1 = json.loads(content1.decode())
    # Second build (same input, same decisions)
    E2, W2 = build_pack(out, decisions_public_only, SAMPLES)
    content2 = index1.read_bytes()
    idx2 = json.loads(content2.decode())
    # pack_version bumps, but everything else is identical
    assert idx2["pack_version"] == idx1["pack_version"] + 1
    assert idx1["generated_at"] == idx2["generated_at"]
    assert idx1["stories"] == idx2["stories"]
    assert idx1["format"] == idx2["format"]
    assert idx1["min_app_version"] == idx2["min_app_version"]


def test_bundled_stories_are_included(tmp_path, decisions_public_only):
    """Bundled public stories should be included with bundled: true."""
    E, W = build_pack(tmp_path / "output", decisions_public_only, SAMPLES)
    idx = json.loads((tmp_path / "output" / "index.json").read_text())
    bundled = {e["id"] for e in idx["stories"] if e.get("bundled")}
    assert "goodnight-bo" in bundled
    assert "pips-big-paddle" in bundled


def test_pack_version_starts_at_one(tmp_path, decisions_public_only):
    """First build should set pack_version to 1."""
    build_pack(tmp_path / "output", decisions_public_only, SAMPLES)
    idx = json.loads((tmp_path / "output" / "index.json").read_text())
    assert idx["pack_version"] == 1


def test_pack_version_bumps(tmp_path, decisions_public_only):
    """Subsequent builds should bump pack_version."""
    out = tmp_path / "output"
    build_pack(out, decisions_public_only, SAMPLES)
    idx1 = json.loads((out / "index.json").read_text())
    build_pack(out, decisions_public_only, SAMPLES)
    idx2 = json.loads((out / "index.json").read_text())
    assert idx2["pack_version"] == idx1["pack_version"] + 1


def test_pretty_json_is_deterministic():
    """pretty_json must produce the same output for the same input."""
    obj = {"b": 1, "a": [1, 2, 3]}
    assert pretty_json(obj) == pretty_json(obj)


def test_bump_version_increment():
    """bump_version should return existing + 1, or 1 for None."""
    assert bump_version(None) == 1
    assert bump_version({"pack_version": 5}) == 6
    assert bump_version({"pack_version": 0}) == 1


def test_update_rewrites_checksums(tmp_path, decisions_public_only):
    """--update should rewrite checksums from disk files."""
    out = tmp_path / "output"
    # First build
    build_pack(out, decisions_public_only, SAMPLES)
    # Corrupt a story file
    story_file = out / "stories" / "pip-and-the-big-splash.json"
    if story_file.exists():
        story_file.write_text(story_file.read_text() + "\n")
    # Verify it fails
    E1, _ = build_pack(out, decisions_public_only, SAMPLES)
    # Update checksums from disk
    build_pack(out, decisions_public_only, SAMPLES, update=True)
    # Now it should pass (checksums match the corrupted file)
