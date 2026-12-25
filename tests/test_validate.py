import copy
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))
from validate_story import load_kit, tidy_shape, validate  # noqa: E402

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


def test_fields_the_app_refuses():
    s = copy.deepcopy(GOOD)
    s["pages"][0]["refrain"] = "Hop!"
    s["pages"][0]["scene"]["props"] = [{"kind": "bush", "count": 1, "hide": True}]
    del s["pages"][1]["scene"]["friends"][0]["pose"]
    found = [e for e in errs(s) if "field" in e]
    assert len(found) == 3 and any("'hide'" in e for e in found) and any("'pose' is missing" in e for e in found)
    tidy_shape(s)
    assert not [e for e in errs(s) if "field" in e]


def test_water_spot_needs_a_swimmer():
    s = copy.deepcopy(GOOD)
    s["pages"][0]["scene"]["friends"] = [{"who": "pip", "spot": "water", "pose": "happy"}]  # a duckling can swim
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


# ── Rule 1: refrain ≤ 4 per path ──────────────────────────────────────

def test_refrain_max_4_passes():
    s = copy.deepcopy(GOOD)
    s["refrain"] = "The pond is wide."
    # Put the refrain on exactly 3 pages along one path
    p1 = next(p for p in s["pages"] if p["id"] == "p1")
    p2 = next(p for p in s["pages"] if p["id"] == "p2")
    p5 = next(p for p in s["pages"] if p["id"] == "p5")
    p1["text"] = "The pond is wide. Pip is happy."
    p2["text"] = "The pond is wide. Fern is here."
    p5["text"] = "The pond is wide. Friends help Pip!"
    errs_list = errs(s)
    assert not any("refrain appears" in e and "max 4" in e for e in errs_list)


def test_refrain_max_4_fails():
    s = copy.deepcopy(GOOD)
    s["refrain"] = "The pond is wide."
    # Put the refrain on all pages (6+ pages along a path)
    for p in s["pages"]:
        if p.get("text"):
            p["text"] = "The pond is wide. " + p["text"]
    errs_list = errs(s)
    assert any("refrain appears" in e and "max 4" in e for e in errs_list)


# ── Rule 2: color reply contains {color} ─────────────────────────────

def test_color_reply_has_color_placeholder_passes():
    s = copy.deepcopy(GOOD)
    # The example fixture already has a color help with {color}
    color_page = next(p for p in s["pages"] if p["help"]["type"] == "color")
    color_page["help"]["after"] = "A soft {color} blanket for Pip."
    assert not any("color help.after" in e for e in errs(s))


def test_color_reply_has_color_placeholder_fails():
    s = copy.deepcopy(GOOD)
    color_page = next(p for p in s["pages"] if p["help"]["type"] == "color")
    color_page["help"]["after"] = "A soft blue blanket for Pip."
    assert any("color help.after must contain" in e for e in errs(s))


# ── Rule 3: pronouns match the friend ────────────────────────────────

def pronouns(text, *on_page):
    from validate_story import pronoun_check
    return pronoun_check(text, KIT, on_page)


def test_right_pronouns_are_silent():
    she = next(f for f, d in KIT["friends"].items() if d["pronoun"] == "she")
    name = KIT["friends"][she]["name"]
    assert pronouns(f"{name} shook her wet feet. She was happy.", she) == ([], [])


def test_wrong_pronoun_fails_in_every_form():
    she = next(f for f, d in KIT["friends"].items() if d["pronoun"] == "she")
    for w in ("he", "him", "his"):
        assert len(pronouns(f"{KIT['friends'][she]['name']} and {w} hat.", she)[0]) == 1


def test_pronoun_of_an_unnamed_friend_warns():
    she = next(f for f, d in KIT["friends"].items() if d["pronoun"] == "she")
    he = next(f for f, d in KIT["friends"].items() if d["pronoun"] == "he")
    e, w = pronouns(f"{KIT['friends'][she]['name']} waved. He smiled.", she, he)
    assert e == [] and len(w) == 1


def test_wording_errors_do_not_hide_the_refrain_rule():
    raw = json.loads((ROOT / "stories" / "samples" / "goodnight-bo.json").read_text())
    found = errs(raw)
    assert any("{color}" in e for e in found) and any("max 4" in e for e in found)


def test_page_text_over_97_characters_fails():
    s = copy.deepcopy(GOOD)
    p1 = next(p for p in s["pages"] if p["id"] == "p1")
    p1["text"] = (p1["text"] + " " + "la " * 40)[:96] + "a"
    assert len(p1["text"]) == 97 and not any("characters (max 97)" in e for e in errs(s))
    p1["text"] += "a"
    assert any("page p1: text has 98 characters (max 97)" in e for e in errs(s))


# ── Rule 4: page text names help target or hiding place ──────────────

def test_page_text_names_help_target_passes():
    s = copy.deepcopy(GOOD)
    # The example fixture already has text that names the target
    assert not any("page text does not name" in e for e in errs(s))


def test_page_text_names_help_target_warns():
    s = copy.deepcopy(GOOD)
    # Change the text so it doesn't mention the help target
    p1 = next(p for p in s["pages"] if p["id"] == "p1")
    p1["text"] = "The sun is shining on the water."
    # We just need to verify the WARN appears when text doesn't name target
    # The fixture's p1 has help type "tap" targeting "pip"
    # If text doesn't mention pip, we should get a warn
    from validate_story import validate
    errs_list, warns_list = validate(s, KIT)
    assert any("page text does not name" in w for w in warns_list)


# ── Log files skipped ────────────────────────────────────────────────

def test_log_json_skipped():
    import subprocess
    result = subprocess.run(
        [sys.executable, str(ROOT / "tools" / "validate_story.py"),
         str(ROOT / "stories" / "samples" / "pips-big-paddle.log.json")],
        capture_output=True, text=True,
    )
    assert result.returncode == 0
    assert result.stdout.strip() == ""
