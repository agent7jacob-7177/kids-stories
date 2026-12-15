import copy
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))
from validate_story import load_kit, validate  # noqa: E402

KIT = load_kit()
GOOD = json.loads((ROOT / "tests" / "fixtures" / "example.json").read_text())


def errs(story):
    return validate(story, KIT)[0]


def test_example_passes():
    assert errs(GOOD) == []


def test_unknown_friend_on_page_fails():
    s = copy.deepcopy(GOOD)
    s["pages"][0]["scene"]["friends"].append({"who": "luna", "spot": "right"})
    assert any("not in the cast" in e for e in errs(s))


def test_count_must_match_props():
    s = copy.deepcopy(GOOD)
    s["pages"][1]["help"]["n"] = 4
    assert any("count n=4" in e for e in errs(s))


def test_say_line_must_be_kit_sound():
    s = copy.deepcopy(GOOD)
    s["pages"][3]["help"]["line"] = "Moo!"
    assert any("say line" in e for e in errs(s))


def test_broken_next_fails():
    s = copy.deepcopy(GOOD)
    s["pages"][0]["next"] = "nowhere"
    assert any("nowhere" in e for e in errs(s))


def test_child_placeholder_only_in_family_pack():
    s = copy.deepcopy(GOOD)
    s["pages"][0]["text"] = "Good morning, {child}!"
    assert any("family pack" in e for e in errs(s))
    s["pack"] = "family"
    assert not any("family pack" in e for e in errs(s))


def test_family_only_friend_rejected_in_public_pack():
    s = copy.deepcopy(GOOD)
    s["cast"].append("matt")
    assert any("not available in the public pack" in e for e in errs(s))


def test_water_spot_needs_a_swimmer():
    s = copy.deepcopy(GOOD)
    s["pages"][0]["scene"]["friends"] = [{"who": "pip", "spot": "water"}]  # a duckling can swim
    assert errs(s) == []
    s["pages"][0]["scene"]["friends"] = [{"who": "pip", "spot": "left"}, {"who": "bo", "spot": "water"}]
    assert any("cannot be in the water" in e for e in errs(s))


def test_first_choice_must_rejoin():
    s = copy.deepcopy(GOOD)
    # send p4b to the end instead of p5: the first fork no longer rejoins
    p4b = next(p for p in s["pages"] if p["id"] == "p4b")
    p4b.pop("next")
    p4b["end"] = True
    assert errs(s)


def test_banned_word_fails():
    s = copy.deepcopy(GOOD)
    s["pages"][0]["text"] = "Pip saw a scary monster."
    assert any("banned word" in e for e in errs(s))
