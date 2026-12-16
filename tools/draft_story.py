#!/usr/bin/env python3
"""Draft one story with the local model, validate it, and send problems back until it passes.

usage: python3 tools/draft_story.py BRIEF.json --out stories/samples/ID.json
         [--endpoint http://localhost:8336/v1] [--model qwen3.6-35b-a3b] [--tries 4] [--polish]
Writes OUT plus OUT with .log.json (attempts, errors, warnings, tokens, seconds). Stdlib only.
"""
from __future__ import annotations

import argparse
import json
import re
import sys
import time
import urllib.request
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from validate_story import FORMAT, load_kit, validate  # noqa: E402

RULES = """You write interactive picture-book stories for children aged 4 to 6, for a tablet app.
The app (or a grown-up) reads each page aloud; the child helps the story along by touching the screen.
You write the story as ONE JSON object in the story format below. Output only the JSON.

HOW THE APP WORKS
- Each page shows one scene (a setting, the friends in it, a few props) and 1-2 short sentences of story text.
- Every page has exactly one help moment: the narrator asks the child to do something on the screen (prompt),
  the child does it, and one short line says what happened (after).
- Exactly TWO pages are choices (type "choose"): the child picks one of two friends, and each option goes to a
  different page. After the FIRST choice the two paths come back together within 2 pages (both lead to the same
  page). After the SECOND choice the paths may come back together, or each end on its own happy ending page.
- Every path from the first page to an ending has 7 to 10 pages. Every path passes both choices.
- Pages that end the story have "end": true and no "next". A choose page has no "next" of its own.

HELP MOMENT TYPES (use at least 5 different types in a story; avoid the same type on two pages in a row)
- tap:    tap a friend or a prop.                fields: target (friend id, or a prop kind that appears once)
- find:   a friend hides behind a prop; the child taps the prop and the friend pops out.
          fields: target (friend whose spot is "hidden" on this page), hide_in (a prop with hide=true on this page)
- count:  count props of one kind.               fields: kind, n (2-5; the page's props have exactly n of that kind)
- say:    the text leads into a friend's sound and the child taps the friend so it says it.
          fields: target (friend id), line (EXACTLY that friend's kit sound)
- rub:    rub a friend (tickle, pat, tuck in) or a prop (polish, warm up).   fields: target
- drag:   move a prop to a friend or to another prop.  fields: item (draggable prop kind), to (friend id or prop kind)
- color:  pick a colour for a prop.              fields: target (colorable prop kind), options (3 different kit colours)
- choose: pick one of two friends.               fields: options [{"who", "label", "next"}, {"who", "label", "next"}]

WRITING RULES
- Words a 5-year-old knows. Short sentences, mostly under 10 words. Playful and concrete: sounds (splish, splash),
  colours, counting, feelings named simply.
- A refrain: one short, catchy line that comes back at least 3 times on every path. Put it in "refrain" too.
- A gentle problem and a warm, happy ending on every path. Both options of every choice are good; no wrong choices.
- Nothing scary or dangerous, no villains, nobody gets hurt, no brands or TV characters. Avoid the words scared,
  scary, bad, hurt, fight, monster, dead.
- text: 1-2 sentences, at most 30 words. prompt: one question to the child, at most 14 words, ending with "?".
  after: one sentence, at most 16 words, saying what happened.
- Call friends by their kit names and use each friend's kit pronoun (Misha is "she", Matt is "he").
  Friends help, share and say thank you.
- The refrain comes back about 3 times on each path, not on every page, and only where it still makes sense.
- The text, the prompt and the after line describe the same action (if the child pats the snowman, the text is about
  patting the snowman). The scene time matches the text (no stars or moon on a day page).
- In a color moment the child picks the colour, so the after line uses {color} where the picked colour goes
  ("A {color} scarf, warm and cozy!"). Never name a colour there yourself.
- The two options of a choice must lead to pages that are really different (a different friend doing a different
  thing), not the same words with another name.
- Bedtime stories: calm and slow, quieter page by page; every ending is at night, with the friend falling asleep
  and a "Good night"; the last help moment is a calm tap or rub.
- {child} is a placeholder for the child's name, allowed only in family-pack stories; use it 2-4 times
  (for example "Can you help, {child}?").

SCENE RULES
- scene.setting is the story's setting; scene.time must be one of the setting's times (it can change during the
  story, e.g. day then sunset).
- friends: [{"who", "spot", "pose"}]. who: a friend from the story's cast. spot: one of the setting's spots, or
  "hidden" for a friend hiding in a find moment. One friend per spot. "water" only for friends whose "can" has
  water, "tree" only for friends whose "can" has tree. pose: happy, sleepy or worried. At most 4 friends.
- props: [{"kind", "count"}]: only kit props allowed in the setting (and time). Each kind appears once per page
  (use count). Every prop or friend that a help moment names must be on that page (friends not hidden, except find).
"""

SKELETON = """STORY FORMAT (structure only; write your own story):
{
  "format": "kids-stories/0.1", "id": "<brief id>", "title": "<title, max 40 chars>",
  "pack": "public|family", "mode": "day|bedtime", "setting": "<setting>", "theme": "<one line>",
  "refrain": "<the refrain>", "cast": ["<friend id>", ...], "start": "p1",
  "pages": [
    {"id": "p1",
     "scene": {"setting": "<setting>", "time": "<time>",
               "friends": [{"who": "<id>", "spot": "<spot>", "pose": "happy"}],
               "props": [{"kind": "<prop>", "count": 3}]},
     "text": "<1-2 sentences>",
     "help": {"type": "count", "kind": "<prop>", "n": 3, "prompt": "<question?>", "after": "<what happened>"},
     "next": "p2"},
    {"id": "p3", "scene": {...}, "text": "...",
     "help": {"type": "choose", "prompt": "<question?>",
              "options": [{"who": "<id>", "label": "<Name the animal>", "next": "p4a"},
                          {"who": "<id>", "label": "<Name the animal>", "next": "p4b"}]}},
    {"id": "p4a", ..., "next": "p5"}, {"id": "p4b", ..., "next": "p5"},
    {"id": "p8a", ..., "end": true}
  ]
}"""


def kit_summary(kit: dict) -> str:
    return json.dumps({
        "settings": {k: {"times": v["times"], "spots": v["spots"], "about": v["notes"]} for k, v in kit["settings"].items()},
        "props": kit["props"],
        "friends": kit["friends"],
        "colors": kit["colors"],
        "poses": kit["poses"],
    }, separators=(",", ":"))


def chat(endpoint: str, model: str, messages: list, thinking: bool, temperature: float, max_tokens: int):
    body = {"model": model, "messages": messages, "temperature": temperature, "top_p": 0.95,
            "max_tokens": max_tokens, "chat_template_kwargs": {"enable_thinking": thinking}}
    req = urllib.request.Request(endpoint.rstrip("/") + "/chat/completions", data=json.dumps(body).encode(),
                                 headers={"Content-Type": "application/json"})
    with urllib.request.urlopen(req, timeout=2400) as r:
        d = json.load(r)
    ch = d["choices"][0]
    content = re.sub(r"<think>.*?</think>", "", ch["message"].get("content") or "", flags=re.S).strip()
    return content, d.get("usage", {}), ch.get("finish_reason")


def extract_json(text: str) -> dict:
    m = re.search(r"```(?:json)?\s*(\{.*\})\s*```", text, re.S)
    s = m.group(1) if m else text[text.find("{"): text.rfind("}") + 1]
    return json.loads(s)


def main(argv=None) -> int:
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("brief", type=Path)
    ap.add_argument("--out", type=Path, required=True)
    ap.add_argument("--endpoint", default="http://localhost:8336/v1")
    ap.add_argument("--model", default="qwen3.6-35b-a3b")
    ap.add_argument("--tries", type=int, default=4)
    ap.add_argument("--polish", action="store_true", help="one read-aloud polish pass after it passes")
    ap.add_argument("--no-think", action="store_true")
    a = ap.parse_args(argv)

    kit = load_kit()
    brief = json.loads(a.brief.read_text())
    system = RULES + "\nKIT (the only settings, props and friends that exist):\n" + kit_summary(kit) + "\n\n" + SKELETON
    user = ("Write this story. Use the brief's id, pack, mode, setting and cast exactly.\nBRIEF:\n"
            + json.dumps(brief, indent=1) + f'\nThe "format" field must be "{FORMAT}".')
    messages = [{"role": "system", "content": system}, {"role": "user", "content": user}]
    attempts: list = []
    log: dict = {"brief": str(a.brief), "model": a.model, "attempts": attempts}
    best = None
    t0 = time.time()

    def attempt(kind: str, temperature: float):
        t = time.time()
        content, usage, finish = chat(a.endpoint, a.model, messages, not a.no_think, temperature, 16000)
        entry = {"kind": kind, "seconds": round(time.time() - t), "usage": usage, "finish": finish}
        try:
            story = extract_json(content)
        except (ValueError, json.JSONDecodeError) as e:
            entry["errors"] = [f"not valid JSON: {e}"]
            attempts.append(entry)
            return content, None, entry["errors"], []
        errs, warns = validate(story, kit)
        entry["errors"], entry["warnings"] = errs, warns
        attempts.append(entry)
        print(f"[{kind}] {entry['seconds']}s, {len(errs)} errors, {len(warns)} warnings", flush=True)
        for e in errs[:12]:
            print("   FAIL", e, flush=True)
        return content, story, errs, warns

    for i in range(a.tries):
        content, story, errs, warns = attempt("draft" if i == 0 else f"repair{i}", 0.8 if i == 0 else 0.4)
        messages.append({"role": "assistant", "content": content})
        if story is not None and not errs:
            best = story
            break
        messages.append({"role": "user", "content": "The story does not pass the checker. Fix every problem below, "
                         "keep everything else the same, and return the whole corrected JSON object only.\n"
                         + "\n".join(f"- {e}" for e in errs)})
    if best is None:
        log["result"] = "failed"
        a.out.with_suffix(".log.json").write_text(json.dumps(log, indent=1))
        print("FAILED after", a.tries, "tries")
        return 1

    if a.polish:
        messages.append({"role": "user", "content": (
            "Now read the story aloud the way a parent reads to a 5-year-old at "
            + ("bedtime" if brief.get("mode") == "bedtime" else "story time")
            + ". Improve the rhythm, the refrain, the word choice and the warmth of the text, prompt and after lines. "
              "Keep every page id, scene, help type and field, choice and next link exactly the same. "
              "Return the whole JSON object only.")})
        content, story, errs, warns = attempt("polish", 0.6)
        if story is not None and not errs:
            best = story
        else:
            log["polish_discarded"] = errs[:10]

    log["result"] = "ok"
    log["total_seconds"] = round(time.time() - t0)
    a.out.parent.mkdir(parents=True, exist_ok=True)
    a.out.write_text(json.dumps(best, indent=1, ensure_ascii=False) + "\n")
    a.out.with_suffix(".log.json").write_text(json.dumps(log, indent=1))
    print("OK", a.out, f"{log['total_seconds']}s")
    return 0


if __name__ == "__main__":
    sys.exit(main())
