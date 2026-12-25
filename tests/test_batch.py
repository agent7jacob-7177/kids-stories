import json
import shutil
import sys
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))
import draft_story  # noqa: E402
import edit_batch  # noqa: E402
import plan_batch  # noqa: E402
from validate_story import load_kit, validate  # noqa: E402

KIT = load_kit()
TRIAL = ROOT / "stories" / "batches" / "trial"


def existing():
    return plan_batch.read_existing(ROOT / "stories" / "samples", ROOT / "none")


def test_plan_is_deterministic_and_seeded():
    a = plan_batch.plan(KIT, existing(), 10, 7)
    assert a == plan_batch.plan(KIT, existing(), 10, 7)
    assert a != plan_batch.plan(KIT, existing(), 10, 8)


def test_plan_keeps_the_asked_bedtime_share():
    briefs = plan_batch.plan(KIT, existing(), 10, 1, bedtime=3)
    assert Counter(b["mode"] for b in briefs) == {"day": 7, "bedtime": 3}


def test_plan_spreads_and_stays_public():
    briefs = plan_batch.plan(KIT, existing(), 24, 1)
    assert Counter(b["mode"] for b in briefs) == {"day": 12, "bedtime": 12}
    assert {b["setting"] for b in briefs} == set(KIT["settings"])
    assert len({b["theme_key"] for b in briefs}) >= 9
    assert len({b["id"] for b in briefs}) == 24
    assert {f for b in briefs for f in b["cast"]} == {f for f, d in KIT["friends"].items() if "public" in d["packs"]}
    for b in briefs:
        assert b["pack"] == "public" and "{child}" not in json.dumps(b)
        assert b["mode"] in plan_batch.SETTINGS[b["setting"]]
        assert len(set(b["help_types"])) == 5
        for p in b["props"]:
            assert b["setting"] in KIT["props"][p]["settings"]


def test_plan_keeps_sea_animals_near_water():
    for b in plan_batch.plan(KIT, existing(), 30, 1, bedtime=10):
        if "water" not in KIT["settings"][b["setting"]]["spots"]:
            assert not plan_batch.SEA & set(b["cast"]), b["id"]


def test_plan_avoids_what_exists(tmp_path):
    first = plan_batch.plan(KIT, existing(), 1, 3)[0]
    again = plan_batch.plan(KIT, existing() + [{**first, "help": Counter()}], 1, 3)[0]
    assert again["id"] != first["id"] and again["theme_key"] != first["theme_key"]


def test_plan_cli_ignores_its_own_batch(tmp_path):
    args = ["--batch", "b", "--count", "2", "--stories", str(tmp_path)]
    assert plan_batch.main(args) == 0
    first = (tmp_path / "batches" / "b" / "plan.json").read_text()
    assert plan_batch.main(args) == 0
    assert (tmp_path / "batches" / "b" / "plan.json").read_text() == first


def test_draft_puts_hide_in_first():
    s = {"pages": [{"help": {"type": "find", "hide_in": "log"},
                    "scene": {"props": [{"kind": "leaf-pile"}, {"kind": "blanket"}, {"kind": "log"}]}}]}
    draft_story.hiding_prop_first(s)
    assert [p["kind"] for p in s["pages"][0]["scene"]["props"]] == ["log", "leaf-pile", "blanket"]


def test_trial_batch_passes():
    for f in sorted((TRIAL / "edited").glob("*.json")):
        assert validate(json.loads(f.read_text()), KIT) == ([], []), f.name
    assert edit_batch.verify(TRIAL) == 0


def make_batch(tmp_path):
    (tmp_path / "drafts").mkdir()
    for f in edit_batch.stories(TRIAL / "drafts"):
        shutil.copy(f, tmp_path / "drafts" / f.name)
    assert edit_batch.prepare(tmp_path, False) == 0
    return tmp_path / "edited" / "luna-little-band.json"


def change(path, fn):
    s = json.loads(path.read_text())
    fn(s)
    path.write_text(json.dumps(s))


def test_verify_allows_every_text_field(tmp_path):
    f = make_batch(tmp_path)

    def rewrite(s):
        s["title"] = s["refrain"] = "New words"
        for p in s["pages"]:
            p["text"] = "New words."
            p["help"]["prompt"] = "New words?"
            if "after" in p["help"]:
                p["help"]["after"] = "New {color} words."
            if p["help"]["type"] == "choose":
                for o in p["help"]["options"]:
                    o["label"] = KIT["friends"][o["who"]]["name"] + " helps"
    change(f, rewrite)
    assert edit_batch.verify(tmp_path) == 0


def test_verify_page_refrain_may_only_follow_the_story(tmp_path):
    f = make_batch(tmp_path)
    d = tmp_path / "drafts" / f.name
    change(d, lambda s: s["pages"][0].update(refrain=s["refrain"]))
    m = tmp_path / edit_batch.MANIFEST
    manifest = json.loads(m.read_text())
    manifest["drafts"][f.name] = edit_batch.sha(d)
    m.write_text(json.dumps(manifest))
    change(f, lambda s: (s.update(refrain="A new line."), s["pages"][0].update(refrain="A new line.")))
    assert edit_batch.verify(tmp_path) == 0
    change(f, lambda s: s["pages"][0].update(refrain="Something else."))
    assert edit_batch.verify(tmp_path) == 1


def test_checker_warns_when_stars_disappear():
    s = json.loads(next(iter(edit_batch.stories(TRIAL / "drafts"))).read_text())
    for p in s["pages"]:
        p["scene"]["time"] = "night"
        p["scene"]["props"] = [x for x in p["scene"]["props"] if x["kind"] != "star"] + [{"kind": "star", "count": 3}]
    said = lambda: [w for w in validate(s, KIT)[1] if "stars to" in w]  # noqa: E731
    assert said() == []
    s["pages"][-1]["scene"]["props"][-1]["count"] = 1
    assert said()


def test_verify_rejects_structure_changes(tmp_path):
    f = make_batch(tmp_path)
    original = f.read_text()

    def page(s, kind):
        return next(p for p in s["pages"] if p["help"]["type"] == kind)

    changes = {
        "id": lambda s: s["pages"][0].update(id="p0"),
        "fork": lambda s: page(s, "choose")["help"]["options"][0].update(next="p6"),
        "who": lambda s: page(s, "choose")["help"]["options"][0].update(who="bo", label="Bo"),
        "label": lambda s: page(s, "choose")["help"]["options"][0].update(label="Someone else"),
        "help type": lambda s: page(s, "tap")["help"].update(type="rub"),
        "cast": lambda s: s["cast"].append("hazel"),
        "scene": lambda s: s["pages"][0]["scene"].update(time="sunset"),
        "color options": lambda s: page(s, "color")["help"]["options"].reverse(),
        "say line": lambda s: page(s, "say")["help"].update(line="Moo!"),
        "number type": lambda s: page(s, "count")["help"].update(n=3.0),
        "new field": lambda s: s["pages"][0]["help"].update(bubble="Hi"),
        "theme": lambda s: s.update(theme="Other"),
        "emptied text": lambda s: s["pages"][0].update(text=""),
    }
    for name, fn in changes.items():
        f.write_text(original)
        change(f, fn)
        assert edit_batch.verify(tmp_path) == 1, name


def test_verify_rejects_touched_drafts_and_extra_files(tmp_path):
    f = make_batch(tmp_path)
    extra = f.with_name("extra.json")
    extra.write_text("{}")
    assert edit_batch.verify(tmp_path) == 1
    extra.unlink()
    change(tmp_path / "drafts" / f.name, lambda s: s.update(title="Changed"))
    assert edit_batch.verify(tmp_path) == 1


def test_run_calls_claude_with_sonnet_and_records(tmp_path):
    make_batch(tmp_path)
    fake = tmp_path / "fake-claude"
    fake.write_text(f"#!{sys.executable}\nimport json, sys\nsys.stdin.read()\n"
                    "print(json.dumps({'result': ' '.join(sys.argv[1:]), 'total_cost_usd': 0.5}))\n")
    fake.chmod(0o755)
    assert edit_batch.run(tmp_path, str(fake), 30) == 0
    log = json.loads((tmp_path / edit_batch.LOG).read_text())
    assert "--model sonnet" in log["result"] and "--tools Read,Edit" in log["result"] and log["cost_usd"] == 0.5


def test_run_works_in_chunks_and_repeats_only_failed_ones(tmp_path):
    make_batch(tmp_path)
    names = sorted(json.loads((tmp_path / edit_batch.MANIFEST).read_text())["drafts"])
    assert len(names) == 2
    fake = tmp_path / "fake-claude"
    script = (f"#!{sys.executable}\nimport json, sys\nseen = [w for w in sys.stdin.read().split() if w.startswith('edited/')]\n"
              "print(json.dumps({'result': ' '.join(seen), 'is_error': 'edited/%s' in seen, 'total_cost_usd': 0.5}))\n")
    fake.write_text(script % names[1])
    fake.chmod(0o755)
    assert edit_batch.run(tmp_path, str(fake), 30, chunk=1) == 1
    fake.write_text(script % "none")
    assert edit_batch.run(tmp_path, str(fake), 30, chunk=1) == 0
    log = json.loads((tmp_path / edit_batch.LOG).read_text())
    assert [(r["files"], r["ok"]) for r in log["runs"]] == [([names[0]], True), ([names[1]], False), ([names[1]], True)]
    assert log["runs"][0]["result"] == f"edited/{names[0]}" and log["cost_usd"] == 1.5


def test_friends_and_things_stay_in_the_picture():
    from draft_story import carry_scenes
    from validate_story import load_kit, validate
    kit = load_kit()
    story = json.loads((ROOT / "stories/samples/edited/pips-big-paddle.json").read_text())
    before = validate(story, kit)
    pages = {p["id"]: p for p in story["pages"]}
    follow = [(p, pages[p["next"]]) for p in story["pages"] if p.get("next")
              and sum(q.get("next") == p["next"] for q in story["pages"]) == 1]
    a, b = next((a, b) for a, b in follow
                if len({f["who"] for f in a["scene"]["friends"]} & {f["who"] for f in b["scene"]["friends"]}) > 1)
    both = {f["who"] for f in a["scene"]["friends"]} & {f["who"] for f in b["scene"]["friends"]}
    used = json.dumps(b["help"])
    gone = next(w for w in sorted(both) if w not in used)
    b["scene"]["friends"] = [f for f in b["scene"]["friends"] if f["who"] != gone]
    assert f"{b['id']}: {gone}" in carry_scenes(story, kit)
    assert gone in {f["who"] for f in b["scene"]["friends"]}
    assert [len(x) for x in validate(story, kit)] == [len(x) for x in before]
    assert carry_scenes(story, kit) == []


def test_small_things_are_drawn_in_front():
    story = {"pages": [{"scene": {"props": [{"kind": k} for k in ("acorn", "log", "flower", "bush")]}}]}
    draft_story.small_things_in_front(story)
    assert [p["kind"] for p in story["pages"][0]["scene"]["props"]] == ["log", "bush", "acorn", "flower"]
