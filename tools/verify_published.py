#!/usr/bin/env python3
"""Download a published pack and check it the way the app will. Stdlib only.

usage: python3 tools/verify_published.py BASE_URL        # e.g. https://<user>.github.io/<repo>/packs/v1/
Fetches index.json and every file it lists (stories, narration.json, clips) with plain GETs and no
redirects followed, checks size and sha256, and prints per file: status, Content-Type, whether
Content-Length is present and equal to the bytes. Exit 1 on any FAIL. WARN lines (a missing
Content-Length, an unexpected Content-Type) do not fail but are worth reading: the app checks
Content-Length against `bytes`. https only; --allow-http is for local tests.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import sys
import urllib.error
import urllib.parse
import urllib.request

LIMITS = {"index": 256 * 1024, "file": 4 * 1024 * 1024}


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *a, **k):
        return None


def get(url: str):
    """(status, headers, body); never follows a redirect."""
    opener = urllib.request.build_opener(NoRedirect)
    req = urllib.request.Request(url, headers={"Accept-Encoding": "identity"})
    try:
        with opener.open(req, timeout=30) as r:
            return r.status, r.headers, r.read(LIMITS["file"] + 1)
    except urllib.error.HTTPError as e:
        return e.code, e.headers, b""


def verify(base: str, allow_http=False, out=print) -> int:
    fails = 0
    if not base.endswith("/"):
        base += "/"
    if not (base.startswith("https://") or (allow_http and base.startswith("http://"))):
        out("FAIL base URL must be https")
        return 1

    def fetch(path, size=None, sha=None, kind="file"):
        nonlocal fails
        status, h, body = get(base + path)
        cl = h.get("Content-Length")
        ct = h.get("Content-Type", "")
        out(f"{status} {path} type={ct or '-'} content-length={'yes' if cl is not None else 'NO'} "
            f"bytes={len(body)}")
        bad = []
        if status != 200:
            bad.append(f"status {status}, must be 200 (redirects are refused by the app)")
        else:
            if len(body) > LIMITS["index" if kind == "index" else "file"]:
                bad.append("over the size limit")
            if size is not None and len(body) != size:
                bad.append(f"index says {size} bytes, got {len(body)}")
            if sha is not None and hashlib.sha256(body).hexdigest() != sha:
                bad.append("sha256 differs from the index")
            if cl is None:
                out(f"WARN {path}: no Content-Length header; the app checks it against bytes")
            elif size is not None and cl != str(size):
                bad.append(f"Content-Length {cl} differs from bytes {size}")
        if path.endswith(".m4a") and "audio" not in ct.lower() and "octet-stream" not in ct.lower():
            out(f"WARN {path}: Content-Type {ct!r}; the app does not depend on it")
        for m in bad:
            out(f"FAIL {path}: {m}")
            fails += 1
        return body if status == 200 and not bad else None

    raw = fetch("index.json", kind="index")
    if raw is None:
        return 1
    try:
        idx = json.loads(raw)
    except ValueError:
        out("FAIL index.json is not JSON")
        return 1
    out(f"pack_version {idx.get('pack_version')}, min_app_version {idx.get('min_app_version')}, "
        f"{len(idx.get('stories', []))} entries")
    for e in idx.get("stories", []):
        for key in ("story", "narration"):
            ref = e.get(key)
            if not ref:
                continue
            body = fetch(ref["path"], ref.get("bytes"), ref.get("sha256"))
            if key == "narration" and body:
                nar = json.loads(body)
                folder = ref["path"].rsplit("/", 1)[0]
                for c in nar.get("clips", {}).values():
                    fetch(f"{folder}/{c['file']}", c.get("bytes"), c.get("sha256"))
    out(f"{base}: {fails} fail")
    return 1 if fails else 0


def main(argv=None) -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("base_url")
    ap.add_argument("--allow-http", action="store_true", help="for local tests only")
    a = ap.parse_args(argv)
    return verify(a.base_url, a.allow_http)


if __name__ == "__main__":
    sys.exit(main())
