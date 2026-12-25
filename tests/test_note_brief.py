import json
import sys
from pathlib import Path

import pytest

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))
import note_brief  # noqa: E402
import plan_batch  # noqa: E402
from validate_story import load_kit  # noqa: E402

KIT = load_kit()
PLAN = {"slug": "first-snow", "mode": "day", "setting": "snowy-hill", "season": "winter", "hero": "luna",
        "others": ["bo", "clover", "ember"], "theme": "New things can be fun.",
        "problem": "{hero} has never seen snow.", "props": ["snowman", "scarf"]}
FAMILY_ONLY = next(f for f, d in KIT["friends"].items() if "public" not in d["packs"])


def run(monkeypatch, tmp_path, answers, *args, idea="A story about the first snow day."):
    answers = list(answers)
    monkeypatch.setattr(note_brief, "chat", lambda *a: (json.dumps(answers.pop(0)), {}, "stop"))
    text = tmp_path / "idea.txt"
    text.write_text(idea)
    return note_brief.main(["7", "--text-file", str(text), *args])


def test_note_body_keeps_lines_that_look_like_fields():
    shown = "=== Note ===\n  id: 7\n  body: An idea\nsetting: snow\n\n  state: happy\n  created_by: someone\n  state: open\n"
    assert note_brief.note_body(shown) == "An idea\nsetting: snow\n\n  state: happy"
    with pytest.raises(SystemExit):
        note_brief.note_body("  body: \n  created_by: someone\n")


def test_public_brief(monkeypatch, tmp_path):
    out = tmp_path / "briefs"
    assert run(monkeypatch, tmp_path, [PLAN], "--pack", "public", "--out-dir", str(out)) == 0
    b = json.loads((out / "luna-first-snow.json").read_text())
    planned = plan_batch.plan(KIT, [], 1, 1)[0]
    assert set(b) == set(planned) | {"request"}
    assert (b["pack"], b["request"], b["season"]) == ("public", 7, "winter")
    assert b["cast"] == ["luna", "bo", "clover", "ember"] and "Luna has never seen snow." in b["premise"]
    assert "A story about" not in json.dumps(b)
    with pytest.raises(SystemExit, match="already has a brief"):
        run(monkeypatch, tmp_path, [PLAN], "--pack", "public", "--out-dir", str(out))


def test_a_wrong_plan_goes_back_to_the_model(monkeypatch, tmp_path):
    bad = {**PLAN, "mode": "bedtime", "setting": "pond"}
    assert run(monkeypatch, tmp_path, [bad, PLAN], "--pack", "public", "--out-dir", str(tmp_path / "o")) == 0
    assert run(monkeypatch, tmp_path, [bad] * 2, "--pack", "public", "--out-dir", str(tmp_path / "p"),
               "--tries", "2") == 1
    assert not list((tmp_path / "p").glob("*.json"))


@pytest.mark.parametrize("change", [
    {"slug": "First Snow"}, {"setting": "moon"}, {"season": "summer"}, {"others": ["bo", "bo", "ember"]},
    {"others": ["bo", "ember"]}, {"others": ["bo", "ember", FAMILY_ONLY]}, {"props": ["umbrella"]}, {"props": []},
    {"problem": "Luna is sad."}, {"problem": "{hero} and {child} play."}, {"theme": None}, {"others": "bo"}])
def test_problems_are_found(change):
    assert note_brief.problems(PLAN, KIT, "public") == []
    assert note_brief.problems({**PLAN, **change}, KIT, "public")


def test_private_names_are_refused_as_public(monkeypatch, tmp_path):
    name = KIT["friends"][FAMILY_ONLY]["name"]
    with pytest.raises(SystemExit, match="--pack family"):
        run(monkeypatch, tmp_path, [PLAN], "--pack", "public", "--out-dir", str(tmp_path / "o"), idea=f"{name} skates.")
    assert note_brief.problems({**PLAN, "theme": f"{name} skates."}, KIT, "public")


def test_family_brief_stays_out_of_this_repository(monkeypatch, tmp_path):
    for args in ([], ["--out-dir", str(ROOT / "tools" / "briefs")], ["--out-dir", str(ROOT)]):
        with pytest.raises(SystemExit, match="private folder"):
            run(monkeypatch, tmp_path, [PLAN], "--pack", "family", *args)
    plan = {**PLAN, "others": ["bo", "ember", FAMILY_ONLY]}
    assert run(monkeypatch, tmp_path, [plan], "--pack", "family", "--out-dir", str(tmp_path / "o")) == 0
    b = json.loads((tmp_path / "o" / "luna-first-snow.json").read_text())
    assert b["pack"] == "family" and "{child}" in b["ideas"]


def test_requests_come_first_in_the_next_batch(tmp_path):
    req = {**plan_batch.plan(KIT, [], 1, 5)[0], "id": "luna-first-snow", "request": 7}
    folder = tmp_path / "requests"
    folder.mkdir()
    (folder / "luna-first-snow.json").write_text(json.dumps(req))
    (folder / "old-sample.json").write_text(json.dumps({"id": "old-sample", "pack": "public"}))

    def batch(name, count):
        args = ["--batch", name, "--count", str(count), "--bedtime", "2", "--stories", str(tmp_path / "stories"),
                "--requests", str(folder)]
        assert plan_batch.main(args) == 0
        return json.loads((tmp_path / "stories" / "batches" / name / "plan.json").read_text())["stories"]

    first = batch("one", 4)
    assert first[0] == "luna-first-snow" and len(first) == 4 and "old-sample" not in first
    assert batch("one", 4) == first
    modes = [json.loads(f.read_text())["mode"] for f in (tmp_path / "stories/batches/one/briefs").glob("*.json")]
    assert modes.count("bedtime") == 2
    assert "luna-first-snow" not in batch("two", 4)


def test_a_family_request_is_never_planned(tmp_path):
    (tmp_path / "x.json").write_text(json.dumps({"id": "x", "pack": "family", "request": 7}))
    with pytest.raises(SystemExit, match="not a public story"):
        plan_batch.open_requests(tmp_path, [])
