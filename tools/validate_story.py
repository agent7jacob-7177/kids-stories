#!/usr/bin/env python3
"""Validate a story file against docs/STORY_FORMAT.md and kit/kit.json.

usage: python3 tools/validate_story.py [--kit kit/kit.json] STORY.json [...]
Prints FAIL/WARN lines per file; exit code 1 if any file fails. Stdlib only.
"""
from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
FORMATS = ("kids-stories/0.1", "kids-stories/0.2")  # 0.2: docs/STORY_FORMAT.md, docs/PACK_FORMAT.md
FORMAT = FORMATS[0]  # what tools/draft_story.py writes
HELP_TYPES = {"tap", "find", "count", "say", "rub", "drag", "color", "choose"}
BANNED = {
    "die", "died", "dies", "dead", "death", "kill", "killed", "blood", "monster", "monsters", "gun", "guns",
    "hate", "stupid", "dumb", "ugly", "shut", "scary", "scared", "terrified", "witch", "ghost", "hurt", "hurts",
    "bleed", "fight", "punch", "weapon", "devil", "hell", "damn", "cry-baby", "naughty", "bad",
}
PATH_MIN, PATH_MAX = 7, 10
MAX_PAGES = 18

GENDER = {"he": "he", "him": "he", "his": "he", "himself": "he",
          "she": "she", "her": "she", "hers": "she", "herself": "she"}


def words(s: str) -> list[str]:
    return re.findall(r"[A-Za-z{}'-]+", s or "")


def sentences(s: str) -> int:
    parts = [p for p in re.split(r"[.!?]+(?:\s|$)", (s or "").strip()) if p.strip()]
    return max(1, len(parts))


def norm(s: str) -> str:
    return re.sub(r"[^a-z ]", "", (s or "").lower()).strip()


def pronoun_check(text: str, kit: dict, on_page) -> tuple[list[str], list[str]]:
    """(errors, warnings) for he/she words in one line of text. FAIL: no friend on the page or named in the line
    has that pronoun. WARN: somebody on the page has it, but the friends the line names do not."""
    toks = [w.lower().removesuffix("'s") for w in words(text)]
    named = {f for f, d in kit["friends"].items() if d["name"].lower() in toks}
    have = {kit["friends"][f]["pronoun"] for f in named | {f for f in on_page if f in kit["friends"]}}
    have_named = {kit["friends"][f]["pronoun"] for f in named}
    E, W = [], []
    for w in dict.fromkeys(t for t in toks if t in GENDER):
        g = GENDER[w]
        if g not in have and "{child}" not in text:
            E.append(f"pronoun {w!r} fits no friend here (see pronoun in kit.json)")
        elif g not in have or (named and g not in have_named):
            W.append(f"pronoun {w!r} does not fit {', '.join(sorted(named)) or 'a friend here'}: check who it means")
    return E, W


def names_help_target(text: str, h: dict, kit: dict) -> bool:
    """True when the page text names the friend the child helps or the place they hide. A prop target (count the
    mushrooms) is left out: the prompt names it, and a warning on every such page would only be noise."""
    keys = [k for k in (h.get("target"), h.get("hide_in")) if isinstance(k, str) and k]
    if h.get("target") not in kit["friends"]:
        return True
    low = text.lower()
    return not keys or any(n.lower() in low for k in keys
                           for n in (kit["friends"].get(k, {}).get("name", k), k.replace("-", " ")))


def load_kit(path: Path | None = None) -> dict:
    return json.loads((path or ROOT / "kit" / "kit.json").read_text())


# The app's models (shared/.../content): field -> required. Its decoder is strict, so any other field, and any missing
# required one, makes the app refuse the whole story.
SHAPE = {
    "story": {k: True for k in ("format", "id", "title", "pack", "mode", "setting", "theme", "refrain", "cast",
                                "start", "pages")},
    "page": {"id": True, "scene": True, "text": True, "help": True, "next": False, "end": False},
    "scene": {"setting": True, "time": True, "friends": False, "props": False},
    "friend": {"who": True, "spot": True, "pose": True},
    "prop": {"kind": True, "count": False},
    "option": {"who": True, "label": True, "next": True},
    "tap": {"target": True}, "rub": {"target": True}, "say": {"target": True, "line": True},
    "find": {"target": True, "hide_in": True}, "count": {"kind": True, "n": True},
    "drag": {"item": True, "to": True}, "color": {"target": True, "options": True}, "choose": {"options": True},
}


def shape_parts(story: dict):
    """(where, object, allowed fields) for every object in the story."""
    yield "story", story, SHAPE["story"]
    for p in story.get("pages") or []:
        at = f"page {p.get('id')}"
        yield at, p, SHAPE["page"]
        sc, h = p.get("scene") or {}, p.get("help") or {}
        yield f"{at} scene", sc, SHAPE["scene"]
        for fr in sc.get("friends") or []:
            yield f"{at} friend {fr.get('who')}", fr, SHAPE["friend"]
        for pr in sc.get("props") or []:
            yield f"{at} prop {pr.get('kind')}", pr, SHAPE["prop"]
        if h.get("type") in SHAPE:
            yield f"{at} help", h, {"type": True, "prompt": True, "after": False, **SHAPE[h["type"]]}
            if h["type"] == "choose":
                for o in h.get("options") or []:
                    yield f"{at} option", o, SHAPE["option"]


def shape_errors(story: dict) -> list[str]:
    out = []
    for at, obj, fields in shape_parts(story):
        out += [f"{at}: the app does not know the field {k!r}" for k in obj if k not in fields]
        out += [f"{at}: field {k!r} is missing" for k, needed in fields.items() if needed and k not in obj]
    return out


def tidy_shape(story: dict) -> None:
    """What a draft may get wrong without harm: extra fields go, and a friend without a pose is happy."""
    for _, obj, fields in list(shape_parts(story)):
        for k in [k for k in obj if k not in fields]:
            del obj[k]
        if fields is SHAPE["friend"]:
            obj.setdefault("pose", "happy")


# Longer page text wraps to three lines on a sideways phone, and the text card then covers the picture (task 2428).
MAX_TEXT_CHARS = 97


def validate(story: dict, kit: dict) -> tuple[list[str], list[str]]:
    E: list[str] = []
    W: list[str] = []
    fail, warn = E.append, W.append
    style = []  # wording errors, see below

    # ---- top level
    if story.get("format") not in FORMATS:
        fail(f"format must be one of {', '.join(FORMATS)}")
    sid = story.get("id", "")
    if not re.fullmatch(r"[a-z0-9]+(-[a-z0-9]+)*", sid or ""):
        fail("id must be a lowercase slug")
    title = story.get("title", "")
    if not title or len(title) > 40:
        fail("title missing or longer than 40 characters")
    pack = story.get("pack")
    if pack not in ("public", "family"):
        fail("pack must be public or family")
    mode = story.get("mode")
    if mode not in ("day", "bedtime"):
        fail("mode must be day or bedtime")
    setting = story.get("setting")
    if setting not in kit["settings"]:
        fail(f"unknown setting {setting!r}")
        return E, W
    sdef = kit["settings"][setting]
    cast = story.get("cast") or []
    if not cast or len(set(cast)) != len(cast):
        fail("cast must be a non-empty list of unique friend ids")
    for c in cast:
        f = kit["friends"].get(c)
        if not f:
            fail(f"cast: unknown friend {c!r}")
        elif pack and pack not in f.get("packs", ["public"]):
            fail(f"cast: {c} is not available in the {pack} pack")
    pages = story.get("pages") or []
    if not pages:
        fail("no pages")
        return E, W
    if len(pages) > MAX_PAGES:
        fail(f"{len(pages)} pages; at most {MAX_PAGES}")
    byid: dict[str, dict] = {}
    for p in pages:
        pid = p.get("id")
        if not pid or pid in byid:
            fail(f"page id missing or duplicate: {pid!r}")
            continue
        byid[pid] = p
    start = story.get("start")
    if start not in byid:
        fail(f"start {start!r} is not a page id")
        return E, W

    placeholder = kit.get("child_placeholder", "{child}")
    refrain = norm(story.get("refrain", ""))

    # ---- per page
    for pid, p in byid.items():
        at = f"page {pid}"
        sc = p.get("scene") or {}
        if sc.get("setting") != setting:
            fail(f"{at}: scene.setting must be {setting!r}")
        time = sc.get("time")
        if time not in sdef["times"]:
            fail(f"{at}: time {time!r} not allowed in {setting} ({sdef['times']})")
        friends = sc.get("friends") or []
        props = sc.get("props") or []
        if len(friends) > 4:
            fail(f"{at}: at most 4 friends on a page")
        on_page: dict[str, dict] = {}
        spots: dict[str, str] = {}
        for fr in friends:
            who, spot = fr.get("who"), fr.get("spot")
            if who not in cast:
                fail(f"{at}: friend {who!r} is not in the cast")
                continue
            if who in on_page:
                fail(f"{at}: {who} listed twice")
            on_page[who] = fr
            if spot != "hidden" and spot not in sdef["spots"]:
                fail(f"{at}: {who} spot {spot!r} not in {sdef['spots'] + ['hidden']}")
            elif spot in ("water", "tree") and spot not in kit["friends"][who].get("can", []):
                fail(f"{at}: {who} cannot be in the {spot}")
            if spot != "hidden":
                if spot in spots:
                    fail(f"{at}: {who} and {spots[spot]} share spot {spot!r}")
                spots[spot] = who
            if fr.get("pose", "happy") not in kit["poses"]:
                fail(f"{at}: {who} pose {fr.get('pose')!r} not in {kit['poses']}")
        kinds: dict[str, int] = {}
        for pr in props:
            k, n = pr.get("kind"), pr.get("count", 1)
            kd = kit["props"].get(k)
            if not kd:
                fail(f"{at}: unknown prop {k!r}")
                continue
            if k in kinds:
                fail(f"{at}: prop {k} listed twice (use count)")
            if setting not in kd["settings"]:
                fail(f"{at}: prop {k} not available in {setting}")
            if "times" in kd and time not in kd["times"]:
                fail(f"{at}: prop {k} only at {kd['times']}")
            if not isinstance(n, int) or n < 1 or n > kd.get("count_max", 1):
                fail(f"{at}: prop {k} count {n!r} must be 1..{kd.get('count_max', 1)}")
            kinds[k] = n if isinstance(n, int) else 1
        hidden = [w for w, fr in on_page.items() if fr.get("spot") == "hidden"]

        # text fields
        text = p.get("text", "")
        nw = len(words(text))
        if not text:
            fail(f"{at}: text missing")
        elif nw > 40:
            fail(f"{at}: text has {nw} words (max 30)")
        elif nw > 30:
            warn(f"{at}: text has {nw} words (aim for 30 or fewer)")
        if len(text) > MAX_TEXT_CHARS:
            style.append(f"{at}: text has {len(text)} characters (max {MAX_TEXT_CHARS})")
        if sentences(text) > 3:
            warn(f"{at}: text has {sentences(text)} sentences (aim for 1-2)")
        h = p.get("help") or {}
        prompt, after = h.get("prompt", ""), h.get("after", "")
        for line in (text, prompt, after):
            err, wrn = pronoun_check(line, kit, on_page)
            style += [f"{at}: {e}" for e in err]
            W += [f"{at}: {w}" for w in wrn]
        if not prompt.strip().endswith("?"):
            fail(f"{at}: help.prompt must be a question ending with '?'")
        if len(words(prompt)) > 16:
            fail(f"{at}: help.prompt has {len(words(prompt))} words (max 14)")
        if h.get("type") != "choose":
            if not after:
                fail(f"{at}: help.after missing")
            elif len(words(after)) > 20:
                fail(f"{at}: help.after has {len(words(after))} words (max 16)")
        for field, s in (("text", text), ("prompt", prompt), ("after", after)):
            for w in words(s):
                if w.lower().strip("'") in BANNED:
                    fail(f"{at}: {field} uses a banned word {w!r}")
            for ph in re.findall(r"\{[^}]*\}", s or ""):
                if ph == kit.get("color_placeholder", "{color}") and field == "after" and h.get("type") == "color":
                    continue  # the player fills in the colour the child picked
                if ph != placeholder:
                    fail(f"{at}: unknown placeholder {ph}")
                elif pack != "family":
                    fail(f"{at}: {placeholder} only allowed in the family pack")
        if time == "day" and re.search(r"\b(stars?|moon|night)\b", text, re.I) and not re.search(r"good ?night", text, re.I):
            warn(f"{at}: text mentions stars/moon/night but the scene is day")
        if time == "night" and re.search(r"\bsun (is )?(shin|up)", text, re.I):
            warn(f"{at}: text mentions the sun but the scene is night")

        # help moment
        t = h.get("type")
        if t not in HELP_TYPES:
            fail(f"{at}: help.type {t!r} not in {sorted(HELP_TYPES)}")
            continue

        def is_friend(x):
            return x in on_page and on_page[x].get("spot") != "hidden"

        def is_prop(x):
            return x in kinds

        if t in ("tap", "rub"):
            tg = h.get("target")
            if not (is_friend(tg) or (is_prop(tg) and kinds.get(tg) == 1)):
                fail(f"{at}: {t} target {tg!r} must be a visible friend or a single prop on the page")
        elif t == "find":
            tg, hide = h.get("target"), h.get("hide_in")
            if tg not in hidden:
                fail(f"{at}: find target {tg!r} must be a friend with spot 'hidden' on the page")
            if hide not in kinds or not kit["props"].get(hide, {}).get("hide"):
                fail(f"{at}: find hide_in {hide!r} must be a hiding prop on the page")
            elif hide != next((pr.get("kind") for pr in props
                               if kit["props"].get(pr.get("kind"), {}).get("hide")), hide):
                warn(f"{at}: list {hide!r} before the other hiding props, or the app draws the friend behind those")
        elif t == "count":
            k, n = h.get("kind"), h.get("n")
            if k not in kinds:
                fail(f"{at}: count kind {k!r} not on the page")
            elif not isinstance(n, int) or not 2 <= n <= 5 or kinds[k] != n:
                fail(f"{at}: count n={n!r} must be 2-5 and equal the page's {k} count ({kinds.get(k)})")
        elif t == "say":
            tg = h.get("target")
            if not is_friend(tg):
                fail(f"{at}: say target {tg!r} must be a visible friend on the page")
            elif h.get("line") != kit["friends"][tg]["sound"]:
                fail(f"{at}: say line must be {kit['friends'][tg]['sound']!r} for {tg}")
        elif t == "drag":
            item, to = h.get("item"), h.get("to")
            if item not in kinds or not kit["props"][item].get("draggable"):
                fail(f"{at}: drag item {item!r} must be a draggable prop on the page")
            if not (is_friend(to) or (is_prop(to) and to != item)):
                fail(f"{at}: drag to {to!r} must be a visible friend or another prop on the page")
        elif t == "color":
            tg, opts = h.get("target"), h.get("options") or []
            if tg not in kinds or not kit["props"][tg].get("colorable"):
                fail(f"{at}: color target {tg!r} must be a colourable prop on the page")
            if len(opts) != 3 or len(set(opts)) != 3 or any(o not in kit["colors"] for o in opts):
                fail(f"{at}: color options must be 3 different kit colours")
            if "{color}" not in after:
                style.append(f"{at}: color help.after must contain {{color}}")
        elif t == "choose":
            opts = h.get("options") or []
            if len(opts) != 2:
                fail(f"{at}: choose needs exactly 2 options")
            for o in opts:
                if o.get("who") not in cast:
                    fail(f"{at}: choose option who {o.get('who')!r} not in cast")
                if not o.get("label") or len(o.get("label", "")) > 24:
                    fail(f"{at}: choose option label missing or over 24 characters")
                if o.get("next") not in byid:
                    fail(f"{at}: choose option next {o.get('next')!r} is not a page")
            if len({o.get("next") for o in opts}) != len(opts):
                fail(f"{at}: choose options must go to different pages")
            if p.get("next") or p.get("end"):
                fail(f"{at}: a choose page has no next/end of its own")
        if t != "choose":
            if p.get("end") and p.get("next"):
                fail(f"{at}: page has both next and end")
            elif not p.get("end") and p.get("next") not in byid:
                fail(f"{at}: next {p.get('next')!r} is not a page (or set end: true)")
        if t != "choose" and not names_help_target(text, h, kit):
            warn(f"{at}: page text does not name the help target or its hiding place")

    # Wording errors do not stop the path checks below; structure errors do.
    if E:
        return E + style, W

    # ---- graph
    def succ(pid):
        p = byid[pid]
        h = p.get("help") or {}
        if h.get("type") == "choose":
            return [o["next"] for o in h["options"]]
        return [] if p.get("end") else [p["next"]]

    paths: list[list[str]] = []

    def dfs(pid, path):
        if pid in path:
            fail(f"cycle at {pid}")
            return
        path = path + [pid]
        nxt = succ(pid)
        if not nxt:
            paths.append(path)
        for n in nxt:
            dfs(n, path)
            if len(paths) > 64:
                return

    dfs(start, [])
    if E:
        return E + style, W
    reach = {x for pth in paths for x in pth}
    for pid in byid:
        if pid not in reach:
            fail(f"page {pid} is never reached")
    chooses = [pid for pid in byid if (byid[pid].get("help") or {}).get("type") == "choose"]
    if len(chooses) != 2:
        fail(f"story has {len(chooses)} choose pages; needs exactly 2")
    for pth in paths:
        if not PATH_MIN <= len(pth) <= PATH_MAX:
            fail(f"path {'>'.join(pth)} has {len(pth)} pages (must be {PATH_MIN}-{PATH_MAX})")
        if sum(1 for x in pth if x in chooses) != len(chooses):
            fail(f"path {'>'.join(pth)} does not pass every choice")
        types = [byid[x]["help"]["type"] for x in pth]
        for a, b, x in zip(types, types[1:], pth[1:]):
            if a == b:
                warn(f"same help type {a!r} twice in a row (at {x})")
        stars = [(x, sum(pr.get("count", 1) for pr in (byid[x].get("scene") or {}).get("props") or []
                         if pr.get("kind") == "star")) for x in pth]
        for (_, a), (x, b) in zip(stars, stars[1:]):
            if b < a:
                warn(f"page {x}: the sky goes from {a} stars to {b}; keep the number or let it grow")
        if refrain:
            hits = sum(1 for x in pth if refrain in norm(byid[x].get("text", "")))
            if hits < 2:
                warn(f"refrain appears {hits}x on path ending {pth[-1]} (aim for 3)")
            if hits > 4:
                fail(f"refrain appears {hits}x on path ending {pth[-1]} (max 4)")
    # rejoin: first choice must rejoin within 2 pages; second may rejoin or end within 3 pages each
    def within(pid, k):
        seen, frontier = {pid}, {pid}
        for _ in range(k - 1):
            frontier = {n for f in frontier for n in succ(f)}
            seen |= frontier
        return seen

    def depth_from_start(pid):
        return min(pth.index(pid) for pth in paths if pid in pth)

    for i, c in enumerate(sorted(chooses, key=depth_from_start)):
        a, b = (o["next"] for o in byid[c]["help"]["options"])
        joined = within(a, 3) & within(b, 3)
        if i == 0 and not joined:
            fail(f"first choice {c}: paths must come back together within 2 pages")
        if i == 1 and not joined:
            tails = [pth for pth in paths if c in pth]
            if any(len(pth) - pth.index(c) - 1 > 3 for pth in tails):
                fail(f"second choice {c}: paths must rejoin within 2 pages or end within 3")
    used = {byid[x]["help"]["type"] for x in byid}
    if len(used) < 4:
        fail(f"only {len(used)} help types used; use at least 5")
    elif len(used) < 5:
        warn(f"only {len(used)} help types used; aim for 5+")
    # language
    all_text = " ".join(byid[x].get("text", "") for x in byid)
    nw, ns = len(words(all_text)), sum(sentences(byid[x].get("text", "")) for x in byid)
    if ns and nw / ns > 12:
        warn(f"average sentence is {nw / ns:.1f} words (aim for 10 or fewer)")
    if pack == "family" and placeholder not in json.dumps(story):
        warn(f"family story never uses {placeholder}")
    # bedtime
    if mode == "bedtime":
        for pth in paths:
            last = byid[pth[-1]]
            if last["scene"]["time"] != "night":
                fail(f"bedtime ending {pth[-1]} must be at night")
            if last["help"]["type"] not in ("tap", "rub"):
                warn(f"bedtime ending {pth[-1]} should be a calm tap or rub")
            if not re.search(r"night|sleep", last.get("text", "") + last["help"].get("after", ""), re.I):
                warn(f"bedtime ending {pth[-1]} should say good night")
    return E + shape_errors(story) + style, W


def main(argv=None) -> int:
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--kit", type=Path, default=ROOT / "kit" / "kit.json")
    ap.add_argument("files", nargs="+", type=Path)
    a = ap.parse_args(argv)
    kit = load_kit(a.kit)
    bad = 0
    for f in a.files:
        if f.name.endswith(".log.json"):
            continue
        try:
            story = json.loads(f.read_text())
        except (OSError, json.JSONDecodeError) as e:
            print(f"{f}: FAIL: cannot read JSON: {e}")
            bad += 1
            continue
        errs, warns = validate(story, kit)
        print(f"{f}: {'FAIL' if errs else 'PASS'} ({len(errs)} errors, {len(warns)} warnings)")
        for e in errs:
            print(f"  FAIL: {e}")
        for w in warns:
            print(f"  WARN: {w}")
        bad += bool(errs)
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
