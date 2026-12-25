#!/usr/bin/env python3
"""The text edit of a drafted batch, and the proof that only text changed (docs/STORY_BATCHES.md). Stdlib only.

usage: python3 tools/edit_batch.py prepare BATCH_DIR          # drafts -> edited/, plus one edit_prompt.md
       python3 tools/edit_batch.py run     BATCH_DIR          # one Claude Code Sonnet run per 10 stories
       python3 tools/edit_batch.py verify  BATCH_DIR          # FAIL on any change outside the text fields
       python3 tools/edit_batch.py report  BATCH_DIR          # time, tokens and cost per story

BATCH_DIR is stories/batches/<batch>, holding drafts/*.json from tools/draft_story.py.
`run` uses the `claude` CLI and whatever login it already has (meant to be the subscription login).
"""
from __future__ import annotations

import argparse
import copy
import hashlib
import json
import subprocess
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from validate_story import load_kit  # noqa: E402

MANIFEST, PROMPT, LOG = "edit_manifest.json", "edit_prompt.md", "edit_log.json"
STORY_TEXT = ("title", "refrain")
PAGE_TEXT = ("text",)
HELP_TEXT = ("prompt", "after", "bubble")
OPTION_TEXT = ("label",)

INSTRUCTIONS = """# Text edit: batch "{batch}"

You are the editor of picture-book stories for children aged 4 to 6. A small local model wrote these drafts. Their
structure is sound and checked; their writing is not. Rewrite the writing so a parent would enjoy reading it aloud.
Expect to rewrite the text on almost every page.

## Files
Edit these files in place, and no others (paths are relative to the current directory):
{files}

Read each file completely, and follow every path through it, before you change anything.

## What you may change
Only these string fields: `title`, `refrain`, each page's `text`, `help.prompt`, `help.after`, `help.bubble` (only
where it already exists), and the `label` of each choice option.

Everything else must stay exactly as it is: every id, `format`, `theme`, `cast`, `start`, `next`, `end`, every
`scene` (setting, time, friends, spots, poses, props, counts), every help `type` and its fields (`target`,
`hide_in`, `kind`, `n`, `item`, `to`, `line`, color `options`), each option's `who` and `next`. Do not add or
remove any field or page. A script compares your files with the drafts and rejects the whole batch otherwise.
Use targeted edits; do not rewrite a whole file.

## Rules (from the review of the first sample stories)
1. Refrain: one short line in the third person. It appears word for word on 3 pages of every path (never more
   than 4), only at key moments: typically once before the first choice, once between the choices, once on each
   ending. Put the same line in the `refrain` field (and in a page's own `refrain` field where
   the draft has one). Take it off every other page.
2. Every page's text leads into that page's help moment: the text, the prompt and the after line are about the
   same action on the same thing. If the child taps a leaf pile to find a friend, the text is about the hiding.
3. After a color choice the after line uses `{{color}}` where the picked color goes, and no other line on a later
   page names a color for that thing.
4. Pronouns come from this table, in every line: {pronouns}.
5. Tell the whole story in the third person, in one tense. Only speech in quotes and the refrain's own words differ.
6. The sky in the words matches `scene.time`: no stars, moon or "good night" on a day or sunset page unless the
   page really says goodbye to the day; no sun at night.
7. Name the friend being helped, or for a find moment the hiding place, in the page text.
8. Titles are natural and at most 40 characters.
9. Say only what the picture shows: a friend or a thing named as present must be in that page's scene. Do not
   invent things the child cannot see (no gift, grass hut or song book if the scene has none). Props and sky must
   make sense from one page to the next; where a thing from an earlier page is still in the picture, let it be.
10. A page that two branches lead to must read well after either of them: do not mention what only one branch did.
11. The two options of a choice lead to pages that feel different: a different friend doing a different thing, and
    the choice prompt tells the child what is being decided, so both choices matter.
12. Every story has a small wish or problem at the start and a warm ending on every path that answers it.
13. Bedtime stories are calm and get quieter page by page; every ending says "Good night".
14. Words a 5-year-old knows, American spelling, short sentences. Text: 1-2 sentences, at most 30 words
    and at most 97 characters, spaces included.
    Prompt: one question ending with "?", at most 14 words. After: one sentence, at most 16 words.
    Label: at most 24 characters and it names its friend. Never use: scared, scary, bad, hurt, fight, monster, dead.
    No {{child}} and no placeholder other than {{color}} in a color page's after line.

## When text cannot fix it
If a page cannot be made to make sense without changing something you may not change, do your best with the text
and report it. End your answer with one line per such problem, `STRUCTURE: <story id> <page id>: <what is wrong>`,
or the single line `STRUCTURE: none`.
"""


def sha(path: Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


def stories(folder: Path) -> list:
    return sorted(p for p in folder.glob("*.json") if not p.name.endswith(".log.json"))


def no_duplicate_keys(pairs):
    d = dict(pairs)
    if len(d) != len(pairs):
        raise ValueError("a key appears twice in one object")
    return d


def load(path: Path) -> dict:
    return json.loads(path.read_text(), object_pairs_hook=no_duplicate_keys)


def mask(story: dict) -> dict:
    """The story with every editable string blanked. A field that is not a string is left as it is."""
    s = copy.deepcopy(story)

    def blank(obj, keys):
        if isinstance(obj, dict):
            for k in keys:
                if isinstance(obj.get(k), str) and obj[k].strip():
                    obj[k] = "<text>"

    line = s.get("refrain")
    blank(s, STORY_TEXT)
    for p in s.get("pages", []):
        # Some drafts repeat the refrain in a page field. It may follow the story's new line, and nothing else.
        if isinstance(p, dict) and isinstance(p.get("refrain"), str) and p["refrain"] == line:
            p["refrain"] = "<the story's refrain>"
        blank(p, PAGE_TEXT)
        h = p.get("help")
        blank(h, HELP_TEXT)
        for o in (h or {}).get("options", []):
            blank(o, OPTION_TEXT)  # color options are plain strings, so they are never blanked
    return s


def differences(a, b, at: str = "") -> list:
    """Paths where two JSON values differ (types count: 1, 1.0 and true are different)."""
    if type(a) is not type(b):
        return [f"{at}: {json.dumps(a)[:60]} became {json.dumps(b)[:60]}"]
    if isinstance(a, dict):
        out = [f"{at}.{k}: removed" for k in a if k not in b] + [f"{at}.{k}: added" for k in b if k not in a]
        for k in a:
            if k in b:
                out += differences(a[k], b[k], f"{at}.{k}")
        return out
    if isinstance(a, list):
        if len(a) != len(b):
            return [f"{at}: {len(a)} items became {len(b)}"]
        out = []
        for i, (x, y) in enumerate(zip(a, b)):
            label = x.get("id") if isinstance(x, dict) else None
            out += differences(x, y, f"{at}[{label or i}]")
        return out
    return [] if a == b else [f"{at}: {json.dumps(a)[:60]} became {json.dumps(b)[:60]}"]


def compare(draft: dict, edited: dict, kit: dict) -> list:
    out = [d.lstrip(".") for d in differences(mask(draft), mask(edited))]
    if out:
        return out
    # A label is text, but it must still name the friend it picks, or the fork changes in the child's eyes.
    for p in edited["pages"]:
        for o in p["help"].get("options", []):
            if isinstance(o, dict):
                name = kit["friends"][o["who"]]["name"]
                if name.lower() not in o["label"].lower():
                    out.append(f"pages[{p['id']}]: choice label {o['label']!r} does not name {name}")
    return out


def prepare(batch: Path, force: bool) -> int:
    drafts = stories(batch / "drafts")
    if not drafts:
        raise SystemExit(f"no drafts in {batch / 'drafts'}")
    edited = batch / "edited"
    if edited.exists() and stories(edited) and not force:
        raise SystemExit(f"{edited} already holds stories; --force throws those edits away")
    edited.mkdir(exist_ok=True)
    for old in stories(edited):
        old.unlink()
    for d in drafts:
        (edited / d.name).write_bytes(d.read_bytes())
    kit = load_kit()
    text = INSTRUCTIONS.format(
        batch=batch.resolve().name, files="\n".join(f"- edited/{d.name}" for d in drafts),
        pronouns=", ".join(f"{f['name']} is \"{f['pronoun']}\"" for f in kit["friends"].values()
                           if "public" in f["packs"]))
    (batch / PROMPT).write_text(text)
    (batch / MANIFEST).write_text(json.dumps({"drafts": {d.name: sha(d) for d in drafts}}, indent=1) + "\n")
    (batch / LOG).unlink(missing_ok=True)
    print(f"{len(drafts)} stories ready; prompt in {batch / PROMPT}")
    return 0


def run(batch: Path, claude: str, timeout: int, chunk: int = 10) -> int:
    """One Sonnet run per `chunk` stories (thirty at once do not fit one context). Every run is logged, and running
    this again edits only the stories whose run did not succeed."""
    prompt = (batch / PROMPT).read_text()
    names = sorted(json.loads((batch / MANIFEST).read_text())["drafts"])
    log = json.loads((batch / LOG).read_text()) if (batch / LOG).exists() else {}
    runs = log.get("runs", [])
    edited = {n for r in runs if r["ok"] for n in r["files"]}
    names = [n for n in names if n not in edited]
    ok = True
    for i in range(0, len(names), chunk):
        part = names[i:i + chunk]
        others = {f"- edited/{n}" for n in names + sorted(edited) if n not in part}
        text = "\n".join(line for line in prompt.split("\n") if line not in others)
        entry = run_once(batch, claude, timeout, text)
        runs.append({"files": part, **entry})
        ok = ok and entry["ok"]
        costs = [r["cost_usd"] for r in runs if r["cost_usd"] is not None]
        log = {"editor": "claude --model sonnet", "ok": ok, "seconds": sum(r["seconds"] for r in runs),
               "cost_usd": round(sum(costs), 6) if costs else None,
               "result": "\n\n".join(r["result"] or "" for r in runs if r["ok"]), "runs": runs}
        (batch / LOG).write_text(json.dumps(log, indent=1) + "\n")
    return 0 if ok else 1


def run_once(batch: Path, claude: str, timeout: int, prompt: str) -> dict:
    # The tools can only read and edit, and edits are accepted only inside the working directory (the batch).
    cmd = [claude, "-p", "--model", "sonnet", "--output-format", "json", "--strict-mcp-config",
           "--tools", "Read,Edit", "--permission-mode", "acceptEdits"]
    t0 = time.time()
    try:
        r = subprocess.run(cmd, input=prompt, cwd=batch, capture_output=True, text=True, timeout=timeout)
    except subprocess.TimeoutExpired:
        r = subprocess.CompletedProcess(cmd, 124, "", f"timed out after {timeout}s")
    seconds = round(time.time() - t0)
    try:
        env = json.loads(r.stdout)
    except json.JSONDecodeError:
        env = {}
    ok = r.returncode == 0 and bool(env) and not env.get("is_error")
    print(env.get("result") or r.stdout[-2000:] or r.stderr[-2000:])
    print(("OK" if ok else "FAILED"), f"after {seconds}s")
    return {"ok": ok, "seconds": seconds,
            "cost_usd": env.get("total_cost_usd"),  # the CLI's list-price figure; a subscription is not billed it
            "turns": env.get("num_turns"), "usage": env.get("usage"), "result": env.get("result")}


def verify(batch: Path) -> int:
    kit = load_kit()
    wanted = json.loads((batch / MANIFEST).read_text())["drafts"]
    bad = []
    for folder in ("drafts", "edited"):
        have = {p.name for p in stories(batch / folder)}
        bad += [f"{folder}/{n}: missing" for n in sorted(set(wanted) - have)]
        bad += [f"{folder}/{n}: not part of the prepared batch" for n in sorted(have - set(wanted))]
    for name, digest in sorted(wanted.items()):
        d, e = batch / "drafts" / name, batch / "edited" / name
        if not d.exists() or not e.exists():
            continue
        if sha(d) != digest:
            bad.append(f"drafts/{name}: changed since prepare")
            continue
        try:
            found = compare(load(d), load(e), kit)
        except (ValueError, KeyError, TypeError, AttributeError) as err:
            found = [f"cannot read: {err}"]
        bad += [f"{name}: {f}" for f in found]
        if not found:
            print(f"{name}: only text fields differ")
    for b in bad:
        print("FAIL", b)
    print("FAILED" if bad else f"OK: {len(wanted)} stories, ids, forks, help types and cast unchanged")
    return 1 if bad else 0


def report(batch: Path) -> int:
    names = [p.name for p in stories(batch / "drafts")]
    if not names:
        raise SystemExit("no drafts")
    log = json.loads((batch / LOG).read_text()) if (batch / LOG).exists() else {}
    share = log["seconds"] / len(names) if log.get("seconds") is not None else None
    cost = log["cost_usd"] / len(names) if log.get("cost_usd") is not None else None
    print("| Story | Draft (local) | Attempts | Tokens (local) | Edit share | Edit list price |")
    print("|---|---|---|---|---|---|")
    for n in names:
        d = json.loads((batch / "drafts" / n).with_suffix(".log.json").read_text())
        tokens = sum(a.get("usage", {}).get("total_tokens", 0) for a in d["attempts"])
        print(f"| {n.removesuffix('.json')} | {d['total_seconds']} s, $0 | {len(d['attempts'])} | {tokens} | "
              f"{'not recorded' if share is None else f'{share:.0f} s'} | "
              f"{'not measured' if cost is None else f'${cost:.3f}'} |")
    if log:
        print(f"\nEditor: {log.get('editor')}")
    return 0


def main(argv=None) -> int:
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("step", choices=["prepare", "run", "verify", "report"])
    ap.add_argument("batch", type=Path)
    ap.add_argument("--force", action="store_true", help="prepare: throw away existing edits")
    ap.add_argument("--claude", default="claude", help="run: the CLI to call")
    ap.add_argument("--timeout", type=int, default=3600, help="run: seconds per Sonnet run")
    ap.add_argument("--chunk", type=int, default=10, help="run: stories per Sonnet run")
    a = ap.parse_args(argv)
    if a.step == "prepare":
        return prepare(a.batch, a.force)
    if a.step == "run":
        return run(a.batch, a.claude, a.timeout, max(1, a.chunk))
    return verify(a.batch) if a.step == "verify" else report(a.batch)


if __name__ == "__main__":
    sys.exit(main())
