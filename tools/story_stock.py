#!/usr/bin/env python3
"""How many published stories has a child who opens the app every day not seen yet, and when does that run low?

The app sends nothing home, so this counts for the longest possible reader: one who started on the day the first pack
went live (FIRST_DAY) and unlocked one story a day since (docs/PACK_FORMAT.md section 5). Everyone else has more left.

  python3 tools/story_stock.py                        # the live pack, today
  python3 tools/story_stock.py --app-version 1.0.0    # only the stories that app version can play
  python3 tools/story_stock.py --index PACK/index.json --today 2027-02-01

Prints the stock and three dates; exit code 3 when fewer than --low stories are left, 0 otherwise. Stdlib only.
"""
from __future__ import annotations

import argparse
import json
import sys
import urllib.request
from datetime import date, timedelta
from pathlib import Path

LIVE = "https://agent7jacob-7177.github.io/kids-stories/packs/v1/index.json"
FIRST_DAY = date(2026, 12, 24)  # pack 1


def version(text: str) -> tuple[int, ...]:
    return tuple(int(p) for p in text.split("."))


def playable(index: dict, app_version: str | None) -> int:
    """Stories that are not withdrawn and, with an app version, not newer than that app."""
    stories = [s for s in index["stories"] if not s.get("withdrawn")]
    if app_version is None:
        return len(stories)
    default = index.get("min_app_version", "0.1.0")
    return sum(version(s.get("min_app_version", default)) <= version(app_version) for s in stories)


def unseen(total: int, today: date, first_day: date = FIRST_DAY) -> int:
    """Stories still to unlock after today's one."""
    return max(total - max((today - first_day).days + 1, 0), 0)


def low_day(total: int, low: int, first_day: date = FIRST_DAY) -> date:
    """The first day with fewer than `low` stories left."""
    return first_day + timedelta(days=max(total - low, 0))


def last_new_day(total: int, first_day: date = FIRST_DAY) -> date:
    """The day the last story unlocks; repeats start the day after."""
    return first_day + timedelta(days=max(total, 1) - 1)


def main(argv: list[str] | None = None) -> int:
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--index", default=LIVE, help="index.json of a pack: a file or an https address")
    ap.add_argument("--app-version", help="count only what this app version can play, e.g. 1.0.0")
    ap.add_argument("--today", type=date.fromisoformat, default=date.today())
    ap.add_argument("--first-day", type=date.fromisoformat, default=FIRST_DAY)
    ap.add_argument("--low", type=int, default=10)
    a = ap.parse_args(argv)
    if a.index.startswith("https://"):
        with urllib.request.urlopen(a.index, timeout=30) as r:
            index = json.load(r)
    else:
        index = json.loads(Path(a.index).read_text(encoding="utf-8"))
    total = playable(index, a.app_version)
    left = unseen(total, a.today, a.first_day)
    print(f"pack {index['pack_version']}: {total} stories" + (f" for app {a.app_version}" if a.app_version else ""))
    print(f"unseen on {a.today}: {left}")
    print(f"fewer than {a.low} left from: {low_day(total, a.low, a.first_day)}")
    print(f"last new story: {last_new_day(total, a.first_day)}")
    return 3 if left < a.low else 0


if __name__ == "__main__":
    sys.exit(main())
