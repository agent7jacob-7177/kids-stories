#!/usr/bin/env python3
"""Fail when a built app holds a private family name (task 1984).

usage: python3 tools/check_private_names.py APP [APP ...]

APP is an .apk, .aab or .ipa (any zip), a folder, or any other file. Every zip entry is opened, also inside other zips
and inside gzip data, and every entry name and content is read as UTF-8 (which covers ASCII, Java/Kotlin dex strings
and compose resources) and as UTF-16 in both byte orders and both alignments (resources.arsc, Kotlin/Native strings).
Letters are split into words and into camel-case parts, and one to three neighbouring words are compared.

The list below holds SHA-256 hashes of lower-case words and phrases, not the words, so this public file is not a list
of names. A word is a hit when its hash is in the list. The two kit ids (the art of those friends stays in the app,
and a family pack needs them) are allowed as the id (all lower case) or as a constant (ALL CAPS, the sound's enum
name); the same word with only its first letter in capitals, as a person's name is written, is a hit.

A name glued inside a longer all-lower-case word, or written with a different letter or spelling, is not found; so the
scan is a net under the real fix (the names are not in the app's sources), not a replacement for it.

The report names the file, the entry and how it was read, and gives the first 12 characters of the hash; it never
prints the word itself, because CI logs of this public repository are public. Exit status 1 when anything is found,
2 when nothing could be read.
"""
from __future__ import annotations

import gzip
import hashlib
import io
import re
import sys
import zipfile
from pathlib import Path

# hash of the lower-case word or phrase -> True when the exact lower-case form is allowed (a kit id)
BLOCKLIST: dict[str, bool] = {
    "a0394e8f2b0cc7a67573efa8eb2f72b0b2711421b0159fd8ff81ea63f2096247": False,
    "265719f4e7ee032fe4a0c5ed5735a0530545e4f35c8648155dc5450330327e2a": False,
    "4f31fa50e5bd5ff45684e560fc24aeee527a43739ab611c49c51098a33e2b469": True,
    "bd576611e860bf15883a37b8d628c77e6dfb519757793a9d759fd861da067f77": True,
    "96d337f4c9e6a875603436d6513988f1863008b0514bc83c78b087a4728057bb": False,
    "bb2e2e33e0c704828580da2c4fa3d2204ca0e45e3cdb703ce0674296fc417df6": False,
}

MAX_DEPTH = 4
MAX_ENTRY = 512 * 1024 * 1024
RUN = re.compile(r"[^\W\d_]+")
CAMEL = re.compile(r"[A-Z]+(?![a-z])|[A-Z]?[a-z]+|[^\W\d_a-zA-Z]+")
ZIP_MAGIC = b"PK\x03\x04"


def digest(text: str) -> str:
    return hashlib.sha256(text.lower().encode("utf-8")).hexdigest()


def views(data: bytes):
    """The ways a byte string may hold text: UTF-8, and UTF-16 little and big endian at either alignment."""
    yield "utf-8", data.decode("utf-8", errors="replace")
    for offset in (0, 1):
        chunk = data[offset:]
        chunk = chunk[: len(chunk) // 2 * 2]
        yield f"utf-16-le+{offset}", chunk.decode("utf-16-le", errors="replace")
        yield f"utf-16-be+{offset}", chunk.decode("utf-16-be", errors="replace")


def words_of(text: str) -> list[str]:
    """Letter runs split into camel-case parts, in order; a run that was split also adds itself as one word."""
    out: list[str] = []
    for run in RUN.findall(text):
        parts = CAMEL.findall(run)
        out.extend(parts)
        if len(parts) > 1:
            out.append(run)
    return out


def find_in_text(text: str, blocklist: dict[str, bool]) -> list[str]:
    """Hashes (the first 12 characters) of every blocked word or phrase in [text]."""
    found: list[str] = []
    for run in RUN.findall(text):
        parts = CAMEL.findall(run) or [run]
        candidates = [(p, 1) for p in parts]
        if len(parts) > 1:
            candidates.append((run, 1))
        for word, _ in candidates:
            h = digest(word)
            if h in blocklist and not (blocklist[h] and word in (word.lower(), word.upper())):
                found.append(h[:12])
    # phrases: neighbouring parts, separated by anything that is not a letter or by a camel-case boundary
    seq = [p for r in RUN.findall(text) for p in (CAMEL.findall(r) or [r])]
    for size in (2, 3):
        for i in range(len(seq) - size + 1):
            h = digest(" ".join(seq[i : i + size]))
            if h in blocklist:
                found.append(h[:12])
    return found


def scan_bytes(label: str, data: bytes, blocklist: dict[str, bool], depth: int = 0) -> list[str]:
    hits: list[str] = []
    if data.startswith(ZIP_MAGIC) and depth < MAX_DEPTH:
        # A zip is read entry by entry (its stored entries would only repeat the same hit under the outer name).
        try:
            return scan_zip(label, io.BytesIO(data), blocklist, depth + 1)
        except zipfile.BadZipFile:
            pass
    for enc, text in views(data):
        for h in find_in_text(text, blocklist):
            hits.append(f"{label} [{enc}] hash {h}")
    if depth < MAX_DEPTH and data[:2] == b"\x1f\x8b":
        try:
            inner = gzip.GzipFile(fileobj=io.BytesIO(data)).read(MAX_ENTRY)
        except (OSError, EOFError):
            inner = b""
        if inner:
            hits += scan_bytes(label + "!gz", inner, blocklist, depth + 1)
    return list(dict.fromkeys(hits))


def scan_zip(label: str, source, blocklist: dict[str, bool], depth: int = 0) -> list[str]:
    hits: list[str] = []
    with zipfile.ZipFile(source) as z:
        for info in z.infolist():
            name = f"{label}!{info.filename}"
            for enc, text in views(info.filename.encode("utf-8")):
                for h in find_in_text(text, blocklist):
                    hits.append(f"{name} [entry name, {enc}] hash {h}")
            if info.is_dir():
                continue
            with z.open(info) as f:
                data = f.read(MAX_ENTRY)
            hits += scan_bytes(name, data, blocklist, depth)
    return list(dict.fromkeys(hits))


def scan_path(path: Path, blocklist: dict[str, bool] | None = None) -> list[str]:
    """Every hit in [path]: a file (zip or not) or a folder of files. Raises FileNotFoundError when it is missing."""
    blocklist = BLOCKLIST if blocklist is None else blocklist
    if not path.exists():
        raise FileNotFoundError(path)
    if path.is_dir():
        hits: list[str] = []
        for child in sorted(p for p in path.rglob("*") if p.is_file()):
            for enc, text in views(str(child.relative_to(path)).encode("utf-8")):
                for h in find_in_text(text, blocklist):
                    hits.append(f"{child} [file name, {enc}] hash {h}")
            hits += scan_path(child, blocklist)
        return list(dict.fromkeys(hits))
    return scan_bytes(str(path), path.read_bytes(), blocklist)


def main(argv: list[str]) -> int:
    if not argv:
        print(__doc__)
        return 2
    total = 0
    for arg in argv:
        try:
            hits = scan_path(Path(arg))
        except (OSError, zipfile.BadZipFile) as e:
            print(f"ERROR cannot read {arg}: {type(e).__name__}")
            return 2
        for hit in hits:
            print("PRIVATE NAME FOUND:", hit)
        total += len(hits)
        print(f"{arg}: {'FAIL, ' + str(len(hits)) + ' hit(s)' if hits else 'ok, no private names'}")
    return 1 if total else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
