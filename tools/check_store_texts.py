#!/usr/bin/env python3
"""Check the store texts in docs/store/ (task 1990).

usage: python3 tools/check_store_texts.py [STORE_DIR]      (default: docs/store)

Reads STORE_DIR/texts.json and checks:
  - length limits (characters; the Apple keywords field in UTF-8 bytes) and that no field is empty,
  - the Apple keywords rules (no space after a comma, no word already in the name or subtitle, no repeats),
  - British spellings from a short list (in texts.json and in every .md file),
  - claims and names the listing must not contain (children's names, "COPPA", "educational", superlatives,
    a "bedtime mode" switch, the MIT licence, and so on).
Prints FAIL lines and exits 1 if there are any. Stdlib only.
"""
from __future__ import annotations

import json
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import check_private_names  # noqa: E402  (the hashed list of names; this file holds none in clear)

ROOT = Path(__file__).resolve().parent.parent

# (store, field) -> (limit, unit). Limits are from docs/store/SOURCES.md, which records the page and date of each.
LIMITS = {
    ("apple", "name"): (30, "chars"),
    ("apple", "subtitle"): (30, "chars"),
    ("apple", "promotional_text"): (170, "chars"),
    ("apple", "keywords"): (100, "bytes"),
    ("apple", "description"): (4000, "chars"),
    ("apple", "whats_new"): (4000, "chars"),
    ("apple", "review_notes"): (4000, "chars"),
    ("google", "title"): (30, "chars"),
    ("google", "short_description"): (80, "chars"),
    ("google", "full_description"): (4000, "chars"),
    ("google", "release_notes"): (500, "chars"),
}
URLS = {("apple", "support_url"), ("apple", "privacy_url"), ("google", "privacy_url")}

# British spellings that must be American in this repo. Matched as whole words, any case.
BRITISH = [
    "colour", "colours", "coloured", "colourful", "favourite", "favourites", "grey", "behaviour", "neighbour",
    "neighbours", "centre", "centres", "licence", "licences", "realise", "organise", "recognise", "personalise",
    "customise", "programme", "cosy", "pyjamas", "mum", "mummy", "whilst", "travelling", "labelled", "cancelled",
    "catalogue", "theatre", "metre", "honour", "flavour", "humour", "storey", "learnt", "spelt", "dreamt",
    "analyse", "apologise", "enrol", "fulfil", "skilful", "jewellery", "tyre", "plough", "sceptical",
]

# Things a listing text must not say. (regex, reason). Matched case-insensitively.
FORBIDDEN = [
    (r"\bcoppa\b", "no legal-compliance claims"),
    (r"\bgdpr\b", "no legal-compliance claims"),
    (r"\bcompliant\b|\bcompliance\b|\bcertified\b", "no legal-compliance claims"),
    (r"\beducational\b|\beducation\b", "no education claims"),
    (r"\blearn(s|ed|ing)?\b", "no learning-outcome claims"),
    (r"\bteach(es|ing)?\b|\bschool readiness\b|\bimprove[sd]?\b|\bboosts?\b|\bdevelop(s|ment)?\b", "no outcome claims"),
    (r"\bbest\b|\bgreatest\b|\b#1\b|\bnumber one\b|\bmost popular\b|\btop-rated\b|\bamazing\b|\bultimate\b", "no superlatives"),
    (r"\bbedtime mode\b|\bturn(ed)? on bedtime\b", "bedtime is a property of a story, not a setting"),
    (r"\bmit\b|\bopen[- ]source\b", "the licence is not for the listing"),
    (r"\bfamily (story|stories|pack)\b|\bprivate (story|pack)\b", "family stories are not in the store version"),
    (r"pop-?up pals", "old working title"),
    (r"gigglehollow\.(com|app)", "not our domain"),
    (r"\bpremium\b|\bupgrade\b|\bunlock(ed)? with\b|\bin-app purchases? (available|offered)", "nothing is sold"),
    (r"\bstreaks?\b|\bdaily rewards?\b", "no streaks"),
    (r"\bfor kids\b|\bkids app\b", "'for kids' wording is reserved for the Kids Category; say 'young children'"),
    (r"\bhelps? (your )?(child|kids?) (learn|grow|develop)", "no outcome claims"),
]
# The names an app must not hold, and also the developer's first name, which only the URLs and the address may carry.
STORE_BLOCKLIST = {**check_private_names.BLOCKLIST,
                   "c35d6aaf3b3885dfc9f36cddf48a65e93a919e13165fbbcfc0f9de5636279559": False}
# Only the review note may name the host (the listing does not talk about GitHub).
LISTING_ONLY = [(r"\bgithub\b", "hosting is not for the listing")]
# The word 'new' is fine; 'free' is fine (Jacob decided free). Contact must be the support address.
CONTACT = "support@agent7jacob.com"
PRIVACY_URL = "https://agent7jacob.com/privacy/giggle-hollow/"


def words(s: str) -> set[str]:
    return set(re.findall(r"[a-z0-9']+", s.lower()))


def british(text: str) -> list[str]:
    found = []
    for w in BRITISH:
        if re.search(rf"\b{re.escape(w)}\b", text, re.I):
            found.append(w)
    return found


def check_texts(texts: dict) -> list[str]:
    errs: list[str] = []
    for (store, field), (limit, unit) in LIMITS.items():
        val = texts.get(store, {}).get(field)
        if not isinstance(val, str) or not val.strip():
            errs.append(f"{store}.{field}: missing or empty")
            continue
        n = len(val.encode("utf-8")) if unit == "bytes" else len(val)
        if n > limit:
            errs.append(f"{store}.{field}: {n} {unit}, limit {limit}")
        if val != val.strip():
            errs.append(f"{store}.{field}: starts or ends with whitespace")
    for store, field in URLS:
        val = texts.get(store, {}).get(field)
        if not isinstance(val, str) or not val.startswith("https://"):
            errs.append(f"{store}.{field}: must be an https URL")
    for store in ("apple", "google"):
        if texts.get(store, {}).get("privacy_url") != PRIVACY_URL:
            errs.append(f"{store}.privacy_url: must be {PRIVACY_URL}")
    for store, field, val in iter_strings(texts):
        if field.endswith("_url"):
            continue
        for w in british(val):
            errs.append(f"{store}.{field}: British spelling '{w}'")
        # A listing names no one in the family. Capitalised, as a name is written (a kit id in lower case is no name).
        plain = re.sub(r"https?://\S+|\S+@\S+|[\w.-]+\.(?:com|io|app)\b", " ", val)  # the support address, the privacy page and the host name the developer
        for h in check_private_names.find_in_text(plain, STORE_BLOCKLIST):
            errs.append(f"{store}.{field}: a private name (hash {h}; do not name the family)")
        for pat, why in FORBIDDEN + ([] if field == "review_notes" else LISTING_ONLY):
            m = re.search(pat, val, re.I)
            if m:
                errs.append(f"{store}.{field}: '{m.group(0)}' ({why})")
        if "@" in val and CONTACT not in val:
            errs.append(f"{store}.{field}: email other than {CONTACT}")
    errs += check_keywords(texts)
    errs += check_names(texts)
    return errs


def iter_strings(texts: dict):
    for store, fields in texts.items():
        if not isinstance(fields, dict):
            continue
        for field, val in fields.items():
            if isinstance(val, str):
                yield store, field, val


def check_keywords(texts: dict) -> list[str]:
    kw = texts.get("apple", {}).get("keywords")
    if not isinstance(kw, str) or not kw:
        return []
    errs = []
    if ", " in kw or " ," in kw or kw != kw.strip():
        errs.append("apple.keywords: no spaces around commas")
    items = [k for k in kw.split(",")]
    if any(not k for k in items):
        errs.append("apple.keywords: empty keyword")
    seen: set[str] = set()
    used = words(texts["apple"].get("name", "")) | words(texts["apple"].get("subtitle", ""))
    for k in items:
        kl = k.lower()
        if kl in seen:
            errs.append(f"apple.keywords: '{k}' repeated")
        seen.add(kl)
        for w in words(k):
            if w in used:
                errs.append(f"apple.keywords: '{w}' is already in the name or subtitle")
    return errs


def check_names(texts: dict) -> list[str]:
    """The Apple name and the Google title are the app's name; the subtitle must not repeat it."""
    errs = []
    a, g = texts.get("apple", {}), texts.get("google", {})
    if a.get("name") != "Giggle Hollow":
        errs.append("apple.name: must be 'Giggle Hollow'")
    if g.get("title") != "Giggle Hollow":
        errs.append("google.title: must be 'Giggle Hollow'")
    return errs


def check_dir(store_dir: Path) -> list[str]:
    errs: list[str] = []
    tj = store_dir / "texts.json"
    if not tj.is_file():
        return [f"{tj}: not found"]
    try:
        texts = json.loads(tj.read_text(encoding="utf-8"))
    except json.JSONDecodeError as e:
        return [f"{tj}: not valid JSON ({e})"]
    errs += check_texts(texts)
    for md in sorted(store_dir.glob("*.md")):
        for w in british(md.read_text(encoding="utf-8")):
            errs.append(f"{md.name}: British spelling '{w}'")
    return errs


def main(argv: list[str]) -> int:
    d = Path(argv[1]) if len(argv) > 1 else ROOT / "docs" / "store"
    errs = check_dir(d)
    for e in errs:
        print("FAIL", e)
    if not errs:
        print("store texts OK")
    return 1 if errs else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
