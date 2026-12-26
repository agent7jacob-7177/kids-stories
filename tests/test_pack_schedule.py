from datetime import date as D, timedelta
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "tools"))
from pack_schedule import MAX_GAIN, Schedule, advance, todays_position, tomorrows_position  # noqa: E402


def run(total, days, state=Schedule(), playable=None):
    """Open the app on each date; return the state after the last one."""
    for d in days:
        state = advance(state, d, total, playable)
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
    assert tomorrows_position(Schedule(), 0) is None


def test_skipped_stories_repeat_from_the_start_and_tomorrow_follows():
    playable = [True] * 12 + [False] * 30
    day1 = D(2027, 1, 1)
    s12 = run(42, [day1 + timedelta(days=n) for n in range(12)], playable=playable)
    assert (s12.unlocked, todays_position(s12, 42, playable), tomorrows_position(s12, 42, playable)) == (12, 11, 0)
    s13 = advance(s12, day1 + timedelta(days=12), 42, playable)
    assert (s13.unlocked, todays_position(s13, 42, playable), tomorrows_position(s13, 42, playable)) == (13, 0, 1)
    s14 = advance(s13, day1 + timedelta(days=13), 42, playable)
    assert (s14.unlocked, todays_position(s14, 42, playable), tomorrows_position(s14, 42, playable)) == (14, 1, 2)
    s25 = run(42, [day1 + timedelta(days=n) for n in range(14, 25)], s14, playable)
    assert (s25.unlocked, todays_position(s25, 42, playable), tomorrows_position(s25, 42, playable)) == (25, 0, 1)


def test_playable_story_after_a_gap_of_skipped_ones():
    playable = [True, True, True, False, False, False, True, False, False]
    day1 = D(2027, 1, 1)
    s = Schedule()
    seen = []
    nexts = []
    for n in range(9):
        s = advance(s, day1 + timedelta(days=n), len(playable), playable)
        seen.append(todays_position(s, len(playable), playable))
        nexts.append(tomorrows_position(s, len(playable), playable))
    assert seen == [0, 1, 2, 0, 1, 2, 6, 0, 1]
    assert nexts == [1, 2, 0, 1, 2, 6, 0, 1, 2]


def test_nothing_playable_but_the_bundled_two():
    playable = [True, True] + [False] * 40
    day1 = D(2027, 1, 1)
    s = Schedule()
    seen = []
    nexts = []
    for n in range(6):
        s = advance(s, day1 + timedelta(days=n), len(playable), playable)
        seen.append(todays_position(s, len(playable), playable))
        nexts.append(tomorrows_position(s, len(playable), playable))
    assert seen == [0, 1, 0, 1, 0, 1]
    assert nexts == [1, 0, 1, 0, 1, 0]


def test_clock_moved_back_during_skipped_stories():
    playable = [True] * 12 + [False] * 30
    day1 = D(2027, 1, 1)
    s14 = run(42, [day1 + timedelta(days=n) for n in range(14)], playable=playable)
    back = advance(s14, day1 + timedelta(days=9), 42, playable)
    assert (back.unlocked, back.last_day, back.replay) == (14, day1 + timedelta(days=9), 2)
    assert (todays_position(back, 42, playable), tomorrows_position(back, 42, playable)) == (1, 2)
    next_day = advance(back, day1 + timedelta(days=10), 42, playable)
    assert (next_day.unlocked, todays_position(next_day, 42, playable), tomorrows_position(next_day, 42, playable)) == (15, 2, 3)


def test_app_updated_on_day_15_unlocks_skipped_stories_and_shows_newest():
    old_playable = [True] * 12 + [False] * 30
    new_playable = [True] * 42
    day1 = D(2027, 1, 1)
    s14 = run(42, [day1 + timedelta(days=n) for n in range(14)], playable=old_playable)
    assert (s14.unlocked, todays_position(s14, 42, old_playable)) == (14, 1)
    s15 = advance(s14, day1 + timedelta(days=14), 42, new_playable)
    assert (s15.unlocked, s15.replay) == (15, 0)
    assert (todays_position(s15, 42, new_playable), tomorrows_position(s15, 42, new_playable)) == (14, 15)
