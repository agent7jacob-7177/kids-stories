"""Batch narration (task 1956). The renderer is faked: no voice model, no torch, no ffmpeg."""
import json
import sys
from pathlib import Path

import pytest

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))
sys.path.insert(0, str(ROOT / "tools" / "voice"))
pytest.importorskip("numpy")   # narrate.py imports it
import narrate  # noqa: E402
import narrate_batch as NB  # noqa: E402
import review_store  # noqa: E402
from build_pack import build  # noqa: E402
from check_pack import check_pack  # noqa: E402

PILOT = ROOT / "stories" / "batches" / "pilot" / "edited"
SHARED = 'Can you howl "Awoo!" with Luna?'   # in hazel-tidy-up and tully-surprise, both day


class Fake:
    def __init__(self, fail=(), die_after=None, conf=0.9):
        self.fail, self.die_after, self.conf = set(fail), die_after, conf
        self.texts, self.loaded = [], False

    def load(self):
        self.loaded = True

    def render(self, line, dst, th, prev=None):
        if self.die_after is not None and len(self.texts) >= self.die_after:
            raise KeyboardInterrupt
        self.texts.append(line["text"])
        if line["text"] in self.fail:
            raise RuntimeError("the model choked")
        dst.write_bytes(f"audio {line['mode']} {line['text']}".encode())
        n = len(line["text"].split())
        return {"wer": 0.0, "conf": self.conf, "cos": 0.99, "cps": th["cps"][line["mode"]], "skipped": 0,
                "repeated": 0, "aligned": True, "hyp": line["text"], "seed": 1363, "tries": 1,
                "first": {}, "duration": float(n), "words": [[i, i + 1.04] for i in range(n)]}


def batch(tmp, ids, unapproved=(), edit=None):
    d = tmp / "mybatch" / "edited"
    d.mkdir(parents=True)
    decisions = tmp / "mybatch.json"
    for sid in [*ids, *unapproved]:
        story = json.loads((PILOT / f"{sid}.json").read_text())
        if edit:
            edit(story)
        f = d / f"{sid}.json"
        f.write_text(json.dumps(story))
        if sid in ids:
            sha = review_store.sha256_file(f)
            review_store.save(decisions, {"story": sid, "sha256": sha, "decision": "approved"}, story, sha)
    return d, decisions


def go(tmp, b, renderer, cmd="render", **kw):
    return NB.run(cmd, b[0], b[1], tmp / "out", renderer=renderer, **kw)


def narration(tmp, sid):
    return json.loads((tmp / "out" / sid / "narration.json").read_text())["clips"]


def test_only_approved_and_the_format_passes_check_pack(tmp_path, capsys):
    b = batch(tmp_path, ["hazel-tidy-up"], unapproved=["olive-picnic"])
    state_before = narrate.STATE.read_bytes()
    fake = Fake()
    assert go(tmp_path, b, fake) == 0
    assert "left out olive-picnic: unreviewed" in capsys.readouterr().out
    assert len(fake.texts) == 27 and not (tmp_path / "out" / "olive-picnic").exists()
    clips = narration(tmp_path, "hazel-tidy-up")
    assert set(clips) == set(fake.texts)
    for colour in ("red", "blue", "yellow"):
        assert f"A {colour} flower makes the tidy spot look lovely." in clips
    assert "Luna the wolf pup" not in clips   # choose labels are not spoken
    build([b], None, tmp_path / "pack", narration=tmp_path / "out")
    errs, _ = check_pack(tmp_path / "pack")   # also: overlapping word times were clamped
    assert errs == []
    assert len(list((tmp_path / "pack" / "voice" / "hazel-tidy-up").glob("*.m4a"))) == 27
    assert narrate.STATE.read_bytes() == state_before


def test_an_edited_story_is_no_longer_narrated(tmp_path):
    b = batch(tmp_path, ["hazel-tidy-up"])
    assert go(tmp_path, b, Fake()) == 0
    f = b[0] / "hazel-tidy-up.json"
    f.write_text(f.read_text() + "\n")
    fake = Fake()
    assert go(tmp_path, b, fake) == 0 and fake.texts == [] and not fake.loaded
    assert not (tmp_path / "out" / "hazel-tidy-up" / "narration.json").exists()


def test_resume_never_renders_a_finished_clip_again(tmp_path):
    b = batch(tmp_path, ["hazel-tidy-up"])
    with pytest.raises(KeyboardInterrupt):
        go(tmp_path, b, Fake(die_after=5))
    assert len(narration(tmp_path, "hazel-tidy-up")) == 5
    second = Fake()
    assert go(tmp_path, b, second) == 0
    assert len(second.texts) == 22 and len(narration(tmp_path, "hazel-tidy-up")) == 27
    third = Fake()
    assert go(tmp_path, b, third) == 0 and third.texts == []


def test_max_minutes_stops_between_clips(tmp_path):
    b = batch(tmp_path, ["hazel-tidy-up"])
    fake = Fake()
    assert go(tmp_path, b, fake, max_minutes=0) == 1 and fake.texts == []
    assert go(tmp_path, b, fake) == 0 and len(fake.texts) == 27


def test_one_failing_line_is_recorded_and_the_run_goes_on(tmp_path):
    b = batch(tmp_path, ["hazel-tidy-up"])
    fake = Fake(fail=[SHARED])
    assert go(tmp_path, b, fake) == 1
    assert len(fake.texts) == 27 and len(narration(tmp_path, "hazel-tidy-up")) == 26
    assert go(tmp_path, b, None, cmd="page") == 1
    page = (tmp_path / "out" / "narration.html").read_text()
    assert page.index("the model choked") < page.index("Hazel&#x27;s Tidy Game</h2>")
    retry = Fake()
    assert go(tmp_path, b, retry) == 0 and retry.texts == [SHARED]


def test_shared_line_is_rendered_once_and_carried_by_both_stories(tmp_path):
    b = batch(tmp_path, ["hazel-tidy-up", "tully-surprise"])
    fake = Fake()
    assert go(tmp_path, b, fake) == 0
    assert fake.texts.count(SHARED) == 1
    assert narration(tmp_path, "hazel-tidy-up")[SHARED] == narration(tmp_path, "tully-surprise")[SHARED]


def test_bundled_lines_are_left_to_the_app(tmp_path, capsys):
    b = batch(tmp_path, ["pip-cozy-bed"])
    fake = Fake()
    assert go(tmp_path, b, fake) == 0
    log_line = "Can you tap the log to find Fern?"   # bundled from the day story pips-big-paddle
    assert log_line not in fake.texts
    out = capsys.readouterr().out
    assert f'WARN day/bedtime clash "{log_line}"' in out and "bundled day clip in the bedtime story" in out


def test_day_and_bedtime_clash_inside_a_batch(tmp_path, capsys):
    def edit(story):
        if story["id"] == "tully-surprise":
            story["mode"] = "bedtime"
    b = batch(tmp_path, ["hazel-tidy-up", "tully-surprise"], edit=edit)
    fake = Fake()
    assert go(tmp_path, b, fake) == 0
    assert fake.texts.count(SHARED) == 2   # one clip per mode; the app still picks by text alone
    assert narration(tmp_path, "hazel-tidy-up")[SHARED] != narration(tmp_path, "tully-surprise")[SHARED]
    assert f'WARN day/bedtime clash "{SHARED}"' in capsys.readouterr().out


def test_flagged_first_with_reason_and_report(tmp_path):
    b = batch(tmp_path, ["hazel-tidy-up"])
    assert go(tmp_path, b, Fake(conf=0.5)) == 0   # flagged is not missing
    assert go(tmp_path, b, None, cmd="page") == 0
    page = (tmp_path / "out" / "narration.html").read_text()
    assert "Flagged or missing (27)" in page and "alignment after 1 tries" in page
    again = Fake()
    assert go(tmp_path, b, again, cmd="fix") == 0 and len(again.texts) == 27   # tries were left
    assert go(tmp_path, b, None, cmd="report", report=tmp_path / "r.md") == 0
    report = (tmp_path / "r.md").read_text()
    assert "| hazel-tidy-up | day | 27/27 | 0 |" in report and "Estimate for 30 stories" in report
    assert "Nothing: every clip passes" in report


def test_out_inside_the_repository_is_refused(tmp_path):
    b = batch(tmp_path, ["hazel-tidy-up"])
    with pytest.raises(SystemExit):
        NB.run("render", b[0], b[1], ROOT / "nope", renderer=Fake())
