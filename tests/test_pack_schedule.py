import sys
from datetime import date as D
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "tools"))
from pack_schedule import MAX_GAIN, Schedule, advance, todays_position  # noqa: E402


def run(total, days, state=Schedule()):
    """Open the app on each date; return the state after the last one."""
    for d in days:
        state = advance(state, d, total)
    return state


def test_first_open_unlocks_one():
    s = advance(Schedule(), D(2027, 1, 1), 5)
    assert (s.unlocked, todays_position(s, 5)) == (1, 0)


def test_same_day_twice_gives_nothing():
    s = run(5, [D(2027, 1, 1), D(2027, 1, 1), D(2027, 1, 1)])
    assert s.unlocked == 1


def test_one_story_a_day():
    s = run(5, [D(2027, 1, d) for d in range(1, 4)])
    assert (s.unlocked, todays_position(s, 5)) == (3, 2)


def test_missed_days_all_unlock_and_today_is_the_newest():
    s = run(10, [D(2027, 1, 1), D(2027, 1, 5)])
    assert (s.unlocked, todays_position(s, 10)) == (5, 4)


def test_after_the_last_story_the_shelf_repeats_one_a_day():
    s = run(3, [D(2027, 1, d) for d in range(1, 4)])
    assert (s.unlocked, todays_position(s, 3)) == (3, 2)
    positions = []
    for d in range(4, 8):
        s = advance(s, D(2027, 1, d), 3)
        positions.append(todays_position(s, 3))
    assert positions == [0, 1, 2, 0] and s.unlocked == 3


def test_days_past_the_end_are_not_banked_for_new_stories():
    s = run(3, [D(2027, 1, 1), D(2027, 1, 20)])  # all out, then 17 days idle
    s = advance(s, D(2027, 1, 21), 8)  # a pack with 5 more arrives
    assert (s.unlocked, todays_position(s, 8)) == (4, 3)


def test_clock_moved_back_never_locks_and_gives_nothing():
    s = run(10, [D(2027, 1, 1), D(2027, 1, 4)])
    back = advance(s, D(2027, 1, 2), 10)
    assert back.unlocked == s.unlocked == 4 and back.last_day == D(2027, 1, 2)
    assert advance(back, D(2027, 1, 3), 10).unlocked == 5  # back on real time: one a day again


def test_clock_moved_far_forward_is_capped():
    s = run(100, [D(2027, 1, 1), D(2030, 1, 1)])
    assert s.unlocked == 1 + MAX_GAIN


def test_total_shrinks_never_goes_over():
    s = run(10, [D(2027, 1, d) for d in range(1, 8)])
    assert advance(s, D(2027, 1, 8), 4).unlocked == 4


def test_empty_pack_changes_nothing():
    assert advance(Schedule(), D(2027, 1, 1), 0) == Schedule()
    assert todays_position(Schedule(), 0) is None
