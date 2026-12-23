#!/usr/bin/env python3
"""Reference for the unlock schedule in docs/PACK_FORMAT.md section 5.

The app (task 1958/1959) must give the same answers as `advance` and `todays_position`;
tests/test_pack_schedule.py is the table to port. Stdlib only.
"""
from __future__ import annotations

from dataclasses import dataclass, replace
from datetime import date

MAX_GAIN = 30  # most stories one check can unlock after a long gap or a forward clock change


@dataclass(frozen=True)
class Schedule:
    unlocked: int = 0  # how many stories (by position in the index) are unlocked
    last_day: date | None = None  # local calendar day of the last check that was counted
    replay: int = 0  # days counted after the last story, to pick which story repeats


def advance(state: Schedule, today: date, total: int) -> Schedule:
    """Run at app start, on resume, and whenever Home is shown. `today` is the device's local date."""
    if total <= 0:
        return state
    if state.last_day is None:  # first run: the first story is today's
        return Schedule(1, today, 0)
    if today < state.last_day:  # clock moved back: re-anchor, nothing is taken away, nothing is given
        return replace(state, unlocked=min(state.unlocked, total), last_day=today)
    gain = min((today - state.last_day).days, MAX_GAIN)
    room = max(total - state.unlocked, 0)
    unlocked = state.unlocked + min(gain, room)
    # Days past the last story are not banked for stories added later; they only move the repeat along.
    replay = state.replay + (gain - min(gain, room)) if unlocked >= total else 0
    return Schedule(min(unlocked, total), today, replay)


def todays_position(state: Schedule, total: int) -> int | None:
    """Position (0-based) of today's story: the newest unlocked one; after the last story a repeat,
    one different story a day, walking the shelf again from the start."""
    if total <= 0 or state.unlocked <= 0:
        return None
    unlocked = min(state.unlocked, total)
    return unlocked - 1 if unlocked < total or state.replay == 0 else (state.replay - 1) % total
