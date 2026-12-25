#!/usr/bin/env python3
"""Plan a batch of story briefs (docs/STORY_BATCHES.md). Deterministic for a seed. Stdlib only.

usage: python3 tools/plan_batch.py --batch NAME --count N [--seed S] [--bedtime N] [--stories DIR] [--requests DIR]

Requested stories (tools/note_brief.py writes their briefs to tools/briefs) that no batch holds yet come first and
count towards --count. Writes stories/batches/NAME/plan.json and stories/batches/NAME/briefs/<id>.json. It reads every story and brief
under --stories (default stories/) except the batch being planned, and spreads settings, friends, help types,
day and bedtime, seasons and themes against them. Public stories only: no family friends, no child's name.
"""
from __future__ import annotations

import argparse
import json
import random
import re
import sys
from collections import Counter
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from validate_story import load_kit  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
PLAN_FORMAT = "kids-stories-plan/1"
NAME = re.compile(r"^[a-z0-9]+(-[a-z0-9]+)*$")

# What each setting can be. Bedtime stories end at night, so the pond (day, sunset) cannot hold one.
# The forest has no day light, so a "day" story there is an early-evening story at sunset.
SETTINGS = {
    "pond": {"day": ["day", "sunset"]},
    "forest": {"day": ["sunset"], "bedtime": ["sunset", "night"]},
    "snowy-hill": {"day": ["day"], "bedtime": ["night"]},
    "cove": {"day": ["day", "sunset"]},
    "burrow": {"bedtime": ["night"]},
    "orchard": {"day": ["day", "sunset"]},
    "meadow": {"day": ["day"]},
    "puddles": {"day": ["day", "sunset"]},
}
SEASONS = {"pond": ["spring", "summer"], "forest": ["summer", "autumn"], "snowy-hill": ["winter"],
           "cove": ["summer"], "burrow": ["autumn", "winter"], "orchard": ["summer", "autumn"],
           "meadow": ["spring", "summer"], "puddles": ["spring", "autumn"]}

# Sea animals: a seal pup or a crab in an orchard reads oddly; they belong where there is water.
SEA = {"finn", "skip"}

# key, slug word, modes, settings, theme line, problem ("{hero}" is filled in), things to use (kit props).
THEMES = [
    ("asking-for-help", "a-helping-paw", ["day"], ["pond", "snowy-hill", "cove", "orchard", "meadow", "puddles"],
     "It is brave to ask for help, and friends like helping.",
     "{hero} wants to do one thing that feels too big to do alone.", {}),
    ("sharing-a-snack", "picnic", ["day"], ["pond", "forest", "snowy-hill", "cove", "orchard", "meadow", "puddles"],
     "Sharing makes a snack taste better.",
     "{hero} has a few cookies and wants everyone to have one.", {"all": ["cookie"]}),
    ("something-lost", "lost-and-found", ["day"], ["pond", "forest", "snowy-hill", "cove", "orchard", "meadow",
      "puddles"],
     "Looking carefully, together, finds things.",
     "{hero} cannot find a favorite thing, and friends help look in one place after another.",
     {"pond": ["flower", "bush"], "forest": ["acorn", "leaf-pile"], "snowy-hill": ["bell", "snow-pile"],
     "cove": ["shell", "driftwood-pile"], "orchard": ["berry", "leaf-pile"], "meadow": ["dandelion", "bush"],
      "puddles": ["flower", "boots"]}),
    ("a-surprise-present", "surprise", ["day"], ["pond", "forest", "snowy-hill", "cove", "orchard", "meadow",
      "puddles"],
     "Making something kind for a friend feels good.",
     "{hero} gets a little surprise ready for a friend, without the friend peeking.",
     {"pond": ["flower"], "forest": ["flower", "acorn"], "snowy-hill": ["gift", "scarf"],
     "cove": ["shell", "bucket"], "orchard": ["berry", "basket"], "meadow": ["flower", "kite"],
      "puddles": ["flower", "umbrella"]}),
    ("counting-walk", "counting-walk", ["day"], ["pond", "forest", "snowy-hill", "cove", "orchard", "meadow",
      "puddles"],
     "Noticing small things is fun.",
     "{hero} goes for a slow walk and finds something to count at every stop.",
     {"pond": ["stone", "apple", "lily-pad"], "forest": ["mushroom", "acorn"], "snowy-hill": ["bell", "gift"],
     "cove": ["shell", "stone"], "orchard": ["apple", "berry"], "meadow": ["dandelion", "flower"],
      "puddles": ["puddle", "stone"]}),
    ("making-music", "little-band", ["day"], ["pond", "forest", "snowy-hill", "cove", "orchard", "meadow", "puddles"],
     "Every friend has a sound, and together they make a song.",
     "{hero} wants to make a song, and each friend adds their own sound.", {"snowy-hill": ["bell"]}),
    ("warming-up", "warm-and-cozy", ["day"], ["snowy-hill", "puddles"],
     "Friends keep each other warm.",
     "{hero} has chilly paws, and friends help with warm things one at a time.",
     {"snowy-hill": ["scarf", "blanket"],
     "puddles": ["scarf", "umbrella"]}),
    ("tidy-up", "tidy-up", ["day"], ["pond", "forest", "cove", "orchard", "meadow", "puddles"],
     "Putting things back together is a game.",
     "The wind blew {hero}'s things about, and friends help put each one back.",
     {"pond": ["apple", "flower"], "forest": ["acorn", "leaf-pile"],
     "cove": ["shell", "bucket"], "orchard": ["apple", "basket"], "meadow": ["flower", "kite"],
      "puddles": ["umbrella", "boots"]}),
    ("cannot-sleep", "sleepy-time", ["bedtime"], ["forest", "snowy-hill", "burrow"],
     "Winding down for sleep, one calm step at a time.",
     "{hero} is wide awake at bedtime, and friends help {hero} get sleepy.",
     {"forest": ["blanket", "lantern"], "snowy-hill": ["blanket", "lantern"],
     "burrow": ["blanket", "lamp"]}),
    ("counting-stars", "star-count", ["bedtime"], ["forest", "snowy-hill"],
     "Saying good night to the sky.",
     "{hero} wants to say good night to the stars before sleeping.", {"all": ["star"]}),
    ("a-cozy-bed", "cozy-bed", ["bedtime"], ["forest", "snowy-hill", "burrow"],
     "A bed feels best when friends help make it.",
     "{hero} is making a soft, snug bed for the night.",
     {"forest": ["leaf-pile", "blanket"], "snowy-hill": ["blanket", "snow-pile"],
     "burrow": ["quilt-bed", "blanket"]}),
    ("night-noises", "quiet-sounds", ["bedtime"], ["forest", "snowy-hill", "burrow"],
     "The little sounds at night are friends saying good night.",
     "{hero} hears a soft little sound at bedtime and finds out which friend made it.",
     {"forest": ["log", "bush"], "snowy-hill": ["snow-pile", "bell"],
     "burrow": ["quilt-bed", "bell"]}),
    ("first-night-out", "sleepover", ["bedtime"], ["forest", "snowy-hill", "burrow"],
     "Trying something new is easier next to a friend.",
     "{hero} is having a first sleepover and wants it to feel like home.", {"all": ["blanket"]}),
]

HELP_TYPES = ["tap", "find", "count", "say", "rub", "drag", "color"]  # every story also has 2 "choose" pages
HELP_PER_STORY = 5
STOPWORDS = set("a an and are at be for from has have in is it its of on one the their them they to with "
                "s who something things thing feels makes make".split())


def content_words(text: str) -> set:
    return {w for w in re.findall(r"[a-z]+", (text or "").lower()) if len(w) > 1 and w not in STOPWORDS}


def similarity(a: str, b: str) -> float:
    x, y = content_words(a), content_words(b)
    return len(x & y) / len(x | y) if x and y else 0.0


def read_existing(stories_dir: Path, skip: Path) -> list:
    """Stories and not-yet-drafted briefs, one record per id, drafts and edits of one story merged."""
    found: dict = {}
    for f in sorted(stories_dir.rglob("*.json")):
        if f.name.endswith(".log.json") or f.is_relative_to(skip):
            continue
        d = json.loads(f.read_text())
        if not isinstance(d, dict) or "id" not in d or "cast" not in d:
            continue
        rec = found.setdefault(d["id"], {"id": d["id"], "setting": d.get("setting"), "mode": d.get("mode"),
                                         "cast": d["cast"], "hero": d.get("hero") or d["cast"][0],
                                         "theme": d.get("theme", ""), "theme_key": d.get("theme_key"),
                                         "help": Counter()})
        rec["theme_key"] = rec["theme_key"] or d.get("theme_key")
        types = d.get("help_types") or [p.get("help", {}).get("type") for p in d.get("pages", [])]
        rec["help"] = rec["help"] or Counter(t for t in types if t in HELP_TYPES)
    return [found[k] for k in sorted(found)]


class Plan:
    def __init__(self, kit: dict, existing: list, seed: int, quota: dict | None = None):
        self.quota = quota
        self.kit, self.rng = kit, random.Random(seed)
        self.friends = [f for f, d in kit["friends"].items() if "public" in d["packs"]]
        self.taken = list(existing)
        self.ids = {r["id"] for r in existing}
        self.count = {k: Counter() for k in ("setting", "mode", "season", "theme", "hero", "friend", "help")}
        for r in existing:
            self.tally(r)
        self.made = Counter()  # modes in this batch: a batch is half day, half bedtime

    def tally(self, r: dict) -> None:
        c = self.count
        c["setting"][r["setting"]] += 1
        c["mode"][r["mode"]] += 1
        c["season"][r.get("season")] += 1
        c["theme"][r.get("theme_key")] += 1
        c["hero"][r["hero"]] += 1
        c["friend"].update(r["cast"])
        c["help"].update(r["help"])

    def least(self, items: list, *keys) -> list:
        """items ordered by their counts under `keys`, ties broken by the seed."""
        order = list(items)
        self.rng.shuffle(order)
        return sorted(order, key=lambda i: tuple(self.count[k][i] for k in keys))

    def out_of_place(self, friend: str, setting: str) -> bool:
        """A duckling, frog or turtle on a snowy hill, or a sea animal away from water: allowed, but picked last."""
        if friend in SEA and "water" not in self.kit["settings"][setting]["spots"]:
            return True
        return setting == "snowy-hill" and "water" in self.kit["friends"][friend]["can"]

    def pick_cast(self, hero: str, setting: str) -> list:
        others = self.least([f for f in self.friends if f != hero], "friend")
        return [hero] + sorted(others, key=lambda f: self.out_of_place(f, setting))[:3]

    def cost(self, theme: tuple, setting: str, mode: str, hero: str, cast: list) -> float:
        """Lower is better. Big numbers are near-duplicates of something that exists."""
        key, line = theme[0], theme[4]
        worst = 0.0
        for r in self.taken:
            score = 0.0
            same_theme = r.get("theme_key") == key or similarity(line, r["theme"]) >= 0.4
            if same_theme:
                score += 40 + (40 if r["setting"] == setting or r["hero"] == hero else 0)
            if r["setting"] == setting and r["hero"] == hero and r["mode"] == mode:
                score += 30
            if r["setting"] == setting and set(r["cast"]) == set(cast):
                score += 30
            worst = max(worst, score)
        c = self.count
        return (worst + 12 * c["setting"][setting] / max(1, len(self.taken)) * len(SETTINGS)
                + 4 * c["theme"][key] + 3 * c["hero"][hero] + c["friend"][hero]
                + 25 * self.out_of_place(hero, setting))

    def next_brief(self) -> dict:
        modes = ["day", "bedtime"]
        self.rng.shuffle(modes)
        if self.quota:  # keep to the asked share of bedtime stories, spread through the batch
            mode = max(self.quota, key=lambda m: ((self.quota[m] - self.made[m]) / max(1, self.quota[m]), m))
        else:
            mode = min(modes, key=lambda m: (self.made[m], self.count["mode"][m]))
        candidates = []
        for theme in THEMES:
            if mode not in theme[2]:
                continue
            for setting in theme[3]:
                if mode not in SETTINGS[setting]:
                    continue
                for hero in self.friends:
                    cast = self.pick_cast(hero, setting)
                    candidates.append((self.cost(theme, setting, mode, hero, cast), self.rng.random(),
                                       theme, setting, hero, cast))
        _, _, theme, setting, hero, cast = min(candidates, key=lambda c: (c[0], c[1]))
        return self.add(self.brief(theme, setting, mode, hero, cast))

    def add(self, brief: dict) -> dict:
        self.made[brief["mode"]] += 1
        rec = {**brief, "help": Counter(brief["help_types"])}
        self.taken.append(rec)
        self.ids.add(brief["id"])
        self.tally(rec)
        return brief

    def brief(self, theme: tuple, setting: str, mode: str, hero: str, cast: list,
              season: str | None = None) -> dict:
        key, slug, _, _, line, problem, things = theme
        season = season or self.least(SEASONS[setting], "season")[0]
        types = self.least(HELP_TYPES, "help")[:HELP_PER_STORY]
        if mode == "bedtime" and not {"tap", "rub"} & set(types):
            types[-1] = self.least(["tap", "rub"], "help")[0]
        friends = self.kit["friends"]
        name = lambda f: friends[f]["name"]  # noqa: E731
        h1, h2, h3 = cast[1:4]
        base = f"{hero}-{slug}"
        sid, n = base, 2
        while sid in self.ids:
            sid, n = f"{base}-{n}", n + 1
        props = sorted(set(things.get(setting, []) + things.get("all", [])))
        hiding = sorted(p for p, d in self.kit["props"].items() if d.get("hide") and setting in d["settings"])
        cast_line = ", ".join(f"{name(f)} the {friends[f]['animal']} ({friends[f]['pronoun']})" for f in cast)
        times = SETTINGS[setting][mode]
        light = ("It starts at sunset and ends at night." if len(times) == 2 and mode == "bedtime" else
                 "It is night on every page." if times == ["night"] else
                 "It can start by day and end at sunset." if len(times) == 2 else
                 f"Every page is at {times[0]}.")
        return {
            "id": sid, "pack": "public", "mode": mode, "setting": setting, "season": season,
            "theme_key": key, "theme": line, "hero": hero, "cast": cast,
            "premise": f"{problem.format(hero=name(hero))} It is {season}. Friends: {cast_line}. {light}",
            "help_types": types,
            "choices": [f"First choice: who helps {name(hero)} first, {name(h1)} or {name(h2)}. Each one helps in "
                        "a different way (a different action with a different thing).",
                        f"Second choice: who joins {name(hero)} at the end, {name(h3)} or {name(h1)}. Each one "
                        "brings a different ending."],
            "props": props,
            "ideas": (f"Use these help types besides the two choices: {', '.join(types)}. "
                      + (f"Things that fit: {', '.join(props)}. " if props else "")
                      + (f"Hiding places here: {', '.join(hiding)}. " if "find" in types else "")
                      + "Write American English."),
        }


def plan(kit: dict, existing: list, count: int, seed: int, bedtime: int | None = None,
         requests: list | tuple = ()) -> list:
    p = Plan(kit, existing, seed, None if bedtime is None else {"day": count - bedtime, "bedtime": bedtime})
    briefs = [p.add(r) for r in requests]
    return briefs + [p.next_brief() for _ in range(count - len(briefs))]


def open_requests(folder: Path, existing: list) -> list:
    """Requested briefs that are not a story or in a batch yet, oldest note first."""
    taken = {r["id"] for r in existing}
    found = [json.loads(f.read_text()) for f in sorted(folder.glob("*.json"))]
    found = [b for b in found if "request" in b and b["id"] not in taken]
    for b in found:
        if b["pack"] != "public":
            raise SystemExit(f"{folder}: {b['id']} is not a public story; it does not belong in this repository")
    return sorted(found, key=lambda b: (b["request"], b["id"]))


def main(argv=None) -> int:
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--batch", required=True)
    ap.add_argument("--count", type=int, required=True)
    ap.add_argument("--seed", type=int, default=1)
    ap.add_argument("--bedtime", type=int, help="how many of them are bedtime stories (default half)")
    ap.add_argument("--stories", type=Path, default=ROOT / "stories")
    ap.add_argument("--requests", type=Path, default=ROOT / "tools" / "briefs")
    a = ap.parse_args(argv)
    if not NAME.match(a.batch) or len(a.batch) > 40:
        raise SystemExit("--batch: lowercase letters, digits and hyphens, at most 40")
    if not 1 <= a.count <= 60:
        raise SystemExit("--count: 1 to 60")
    if a.bedtime is not None and not 0 <= a.bedtime <= a.count:
        raise SystemExit("--bedtime: 0 to --count")
    out = a.stories / "batches" / a.batch
    if (out / "drafts").exists():
        raise SystemExit(f"{out} already has drafts; plan under a new batch name")
    existing = read_existing(a.stories, out)
    requests = open_requests(a.requests, existing)
    if len(requests) > a.count:
        raise SystemExit(f"--count: {len(requests)} requested stories are waiting, so at least {len(requests)}")
    briefs = plan(load_kit(), existing, a.count, a.seed, a.bedtime, requests)
    (out / "briefs").mkdir(parents=True, exist_ok=True)
    for old in (out / "briefs").glob("*.json"):
        old.unlink()
    for b in briefs:
        (out / "briefs" / f"{b['id']}.json").write_text(json.dumps(b, indent=1) + "\n")
        print(f"{b['id']}: {b['mode']}, {b['setting']}, {b['season']}, {b['theme_key']}, "
              f"cast {'/'.join(b['cast'])}, help {'/'.join(b['help_types'])}")
    (out / "plan.json").write_text(json.dumps(
        {"format": PLAN_FORMAT, "batch": a.batch, "seed": a.seed, "stories": [b["id"] for b in briefs]},
        indent=1) + "\n")
    return 0


if __name__ == "__main__":
    sys.exit(main())
