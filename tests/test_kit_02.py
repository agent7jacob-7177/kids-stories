"""Kit 0.2 (task 1968): the new settings' test stories pass the checker, an older app skips them, sounds stay quiet."""
import json
import sys
from pathlib import Path

import pytest

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))
sys.path.insert(0, str(ROOT / "tools" / "sfx"))
import render_sfx  # noqa: E402
from build_pack import kit_since  # noqa: E402
from draft_story import kit_summary  # noqa: E402
from validate_story import load_kit, validate  # noqa: E402

KIT = load_kit()
NEW = [k for k, v in KIT["settings"].items() if "since" in v]


def fixture(setting):
    return json.loads((ROOT / "tests" / "fixtures" / "stories" / f"{setting}-fixture.json").read_text())


@pytest.mark.parametrize("setting", NEW)
def test_fixture_story_passes_and_plays_every_time(setting):
    story = fixture(setting)
    assert validate(story, KIT) == ([], [])
    assert {p["scene"]["time"] for p in story["pages"]} == set(KIT["settings"][setting]["times"])


@pytest.mark.parametrize("setting", NEW)
def test_a_story_of_a_new_setting_needs_the_newer_app(setting):
    assert kit_since(fixture(setting), KIT, setting) == "1.0.1"


def test_fixtures_use_every_new_friend_and_prop():
    stories = [fixture(s) for s in NEW]
    friends = {f for s in stories for f in s["cast"]}
    props = {p["kind"] for s in stories for page in s["pages"] for p in page["scene"].get("props", [])}
    assert {k for k, v in KIT["friends"].items() if "since" in v} <= friends
    assert {k for k, v in KIT["props"].items() if "since" in v} <= props


def test_the_writer_is_not_shown_app_versions():
    assert '"since"' not in kit_summary(KIT)


@pytest.mark.parametrize("friend", list(KIT["friends"]))
def test_every_friend_sound_is_short_and_capped(friend):
    samples = render_sfx.render_clip(f"voice_{friend}")
    assert len(samples) <= render_sfx.MAX_DURATION_SECONDS * render_sfx.SAMPLE_RATE
    assert 0.05 < max(map(abs, samples)) <= render_sfx.PEAK_LIMIT
