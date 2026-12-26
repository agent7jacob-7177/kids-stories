import json
import sys
from datetime import date as D, timedelta
from pathlib import Path

import pytest

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "tools"))
from pack_schedule import Schedule, advance  # noqa: E402
from story_stock import last_new_day, low_day, main, playable, unseen  # noqa: E402

START = D(2026, 12, 24)
INDEX = {
    "pack_version": 4,
    "min_app_version": "0.1.0",
    "stories": [{"id": "a"}, {"id": "b", "withdrawn": True}, {"id": "c", "min_app_version": "1.0.1"},
                {"id": "d", "min_app_version": "1.0.10"}],
}


@pytest.mark.parametrize("total", [1, 12, 42])
def test_agrees_with_the_unlock_schedule_every_day(total):
    state = Schedule()
    for n in range(total + 5):
        day = START + timedelta(days=n)
        state = advance(state, day, total)
        assert unseen(total, day, START) == total - state.unlocked


def test_low_day_is_the_first_day_below_the_limit():
    day = low_day(42, 10, START)
    assert day == D(2027, 1, 25)
    assert unseen(42, day, START) == 9
    assert unseen(42, day - timedelta(days=1), START) == 10
    assert last_new_day(42, START) == D(2027, 2, 3)


def test_playable_leaves_out_withdrawn_and_newer_stories():
    assert playable(INDEX, None) == 3
    assert playable(INDEX, "1.0.0") == 1
    assert playable(INDEX, "1.0.9") == 2  # compared as numbers, not as text
    assert playable(INDEX, "1.0.10") == 3


def test_exit_code_says_low(tmp_path, capsys):
    path = tmp_path / "index.json"
    path.write_text(json.dumps(INDEX))
    args = ["--index", str(path), "--first-day", "2026-12-24", "--today", "2026-12-24"]
    assert main(args) == 3
    assert main(args + ["--low", "2"]) == 0
    assert "unseen on 2026-12-24: 2" in capsys.readouterr().out
