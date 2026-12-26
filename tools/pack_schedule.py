#!/usr/bin/env python3
"""Reference for the unlock schedule in docs/PACK_FORMAT.md section 5.

The app (task 1958/1959) must give the same answers as `advance`, `todays_position` and
`tomorrows_position`; tests/test_pack_schedule.py is the table to port. Stdlib only.
"""
from __future__ import annotations

from collections.abc import Sequence
from dataclasses import dataclass, replace
from datetime import date

MAX_GAIN = 30  # most stories one check can unlock after a long gap or a forward clock change


@dataclass(frozen=True)
class Schedule:
    unlocked: int = 0  # how many stories (by position in the index) are unlocked
    last_day: date | None = None  # local calendar day of the last check that was counted
    replay: int = 0  # days counted after the last story, or on days skipped by min_app_version


def _can_play(total: int, playable: Sequence[bool] | None) -> list[bool]:
    if playable is None:
        return [True] * max(total, 0)
    if len(playable) != total:
        raise ValueError(f"playable has {len(playable)} items, expected {total}")
    return [bool(p) for p in playable]


def advance(
    state: Schedule,
    today: date,
    total: int,
    playable: Sequence[bool] | None = None,
) -> Schedule:
    """Run at app start, on resume, and whenever Home is shown. `today` is the device's local date."""
    if total <= 0:
        return state
    can_play = _can_play(total, playable)
    if state.last_day is None:  # first run: the first story is today's
        return Schedule(1, today, 0)
    if today < state.last_day:  # clock moved back: re-anchor, nothing is taken away, nothing is given
        return replace(state, unlocked=min(state.unlocked, total), last_day=today)
    gain = min((today - state.last_day).days, MAX_GAIN)
    unlocked = min(state.unlocked, total)
    replay = state.replay
    if gain == 0:
        # Same day after an app update or newly appended stories: if the newest unlocked position is playable and
        # more stories remain ahead, today's gift is that story rather than a repeat.
        if 0 < unlocked < total and can_play[unlocked - 1]:
            replay = 0
    else:
        for _ in range(gain):
            if unlocked < total:
                replay = 0 if can_play[unlocked] else replay + 1
                unlocked += 1
            else:
                replay += 1
    return Schedule(unlocked, today, replay)


def todays_position(
    state: Schedule,
    total: int,
    playable: Sequence[bool] | None = None,
) -> int | None:
    """Position (0-based) of today's story: the newest unlocked playable one; after the last playable story (or on a
    day whose unlocked story this app skips) a repeat, one different playable story a day, walking the shelf again."""
    if total <= 0 or state.unlocked <= 0:
        return None
    can_play = _can_play(total, playable)
    unlocked = min(state.unlocked, total)
    ready = [i for i in range(unlocked) if can_play[i]]
    if not ready:
        return None
    return ready[-1] if state.replay == 0 else ready[(state.replay - 1) % len(ready)]


def tomorrows_position(
    state: Schedule,
    total: int,
    playable: Sequence[bool] | None = None,
) -> int | None:
    """Position of the story the child will get next: the next playable one to unlock, or the next repeat."""
    if total <= 0 or state.unlocked <= 0:
        return None
    can_play = _can_play(total, playable)
    unlocked = min(state.unlocked, total)
    if unlocked < total and can_play[unlocked]:
        return unlocked
    ready = [i for i in range(unlocked) if can_play[i]]
    if not ready:
        return None
    return ready[state.replay % len(ready)]
