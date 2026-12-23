#!/usr/bin/env python3
"""Review page on the home network: read a batch of stories, approve or flag each one. Stdlib only.

usage: python3 tools/review_server.py --bind ADDRESS [--port 8791] [--stories DIR] [--batch NAME] [--decisions-dir DIR]

* ADDRESS is the machine's own home-network address (or 127.0.0.1 to try it locally). It is required: the server
  refuses 0.0.0.0 and :: so it can never listen on every interface, and it answers only loopback and private
  addresses. No login: the network is the boundary (see scripts/lan). Never forward the port.
* Decisions go to DECISIONS_DIR/BATCH.json (docs/REVIEW_FORMAT.md), saved on every click, so a restart loses nothing.
* "Play" opens a story in the prototype player (prototype/build.py).
"""
import argparse
import ipaddress
import json
import re
import sys
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import urlparse

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
sys.path.insert(0, str(HERE))
sys.path.insert(0, str(ROOT / "prototype"))
import build as proto_build  # noqa: E402
import review_store as store  # noqa: E402
import validate_story  # noqa: E402

MAX_BODY = 64 * 1024
PAGE_PARTS = ROOT / "prototype" / "review"


class Batch:
    def __init__(self, stories_dir: Path, name: str, decisions_dir: Path):
        if not store.SLUG.match(name):
            raise SystemExit(f"batch name {name!r}: lowercase letters, digits and hyphens only")
        self.dir, self.name = Path(stories_dir), name
        self.file = Path(decisions_dir) / f"{name}.json"
        self.kit = validate_story.load_kit()

    def files(self) -> list:
        return sorted(p for p in self.dir.glob("*.json") if not p.name.endswith(".log.json"))

    def find(self, sid: str):
        if not store.SLUG.match(sid):
            return None
        p = self.dir / f"{sid}.json"
        return p if p.is_file() else None

    def snapshot(self) -> dict:
        decisions = store.load(self.file)
        items = []
        for f in self.files():
            raw = f.read_bytes()
            try:
                story = json.loads(raw)
                errs, warns = validate_story.validate(story, self.kit)
            except (json.JSONDecodeError, KeyError, TypeError) as e:
                items.append({"id": f.stem, "broken": f"cannot read {f.name}: {e}"})
                continue
            sha = store.sha256_file(f)
            d = decisions.get(story["id"])
            items.append({"id": story["id"], "story": story, "sha256": sha, "errors": errs, "warnings": warns,
                          "status": store.status(decisions, story["id"], sha), "decision": d})
        return {"batch": self.name, "stories": items}


def is_lan(addr: str) -> bool:
    try:
        ip = ipaddress.ip_address(addr.split("%")[0])
    except ValueError:
        return False
    if getattr(ip, "ipv4_mapped", None):
        ip = ip.ipv4_mapped
    return ip.is_loopback or ip.is_private or ip.is_link_local


def review_html() -> str:
    kit = (ROOT / "kit" / "kit.json").read_text().replace("</", "<\\/")
    html = (PAGE_PARTS / "review.html").read_text()
    for key, val in (("/*CSS*/", (PAGE_PARTS / "review.css").read_text()), ("/*KIT*/", kit),
                     ("/*ART*/", (ROOT / "prototype" / "src" / "art.js").read_text()),
                     ("/*GIVEN*/", (ROOT / "prototype" / "src" / "given.js").read_text()),
                     ("/*REVIEW*/", (PAGE_PARTS / "review.js").read_text())):
        assert html.count(key) == 1, key
        html = html.replace(key, val)
    return html


def make_handler(batch: Batch):
    class H(BaseHTTPRequestHandler):
        server_version = "review"
        sys_version = ""

        def log_message(self, *a):  # no access log: nothing about who read what
            pass

        def send(self, code, body, ctype="application/json"):
            data = body if isinstance(body, bytes) else body.encode()
            self.send_response(code)
            self.send_header("Content-Type", ctype + "; charset=utf-8")
            self.send_header("Content-Length", str(len(data)))
            self.send_header("Cache-Control", "no-store")
            self.send_header("X-Content-Type-Options", "nosniff")
            self.send_header("Referrer-Policy", "no-referrer")
            self.end_headers()
            self.wfile.write(data)

        def err(self, code, msg):
            self.send(code, json.dumps({"error": msg}))

        def allowed(self) -> bool:
            if not is_lan(self.client_address[0]):
                self.err(403, "home network only")
                return False
            return True

        def do_GET(self):
            if not self.allowed():
                return
            path = urlparse(self.path).path
            if path == "/":
                return self.send(200, review_html(), "text/html")
            if path == "/api/batch":
                return self.send(200, json.dumps(batch.snapshot(), ensure_ascii=False))
            m = re.fullmatch(r"/play/([a-z0-9-]+)", path)
            if m and batch.find(m.group(1)):
                html, _ = proto_build.build_html([batch.find(m.group(1))])
                start = f"<script>window.KS&&KS.startStory({json.dumps(m.group(1))})</script>"
                return self.send(200, html.replace("</body>", start + "</body>"), "text/html")
            self.err(404, "not found")

        def do_POST(self):
            if not self.allowed():
                return
            if urlparse(self.path).path != "/api/decision":
                return self.err(404, "not found")
            origin = self.headers.get("Origin")
            if origin and urlparse(origin).netloc != self.headers.get("Host"):
                return self.err(403, "cross-site request")
            if "application/json" not in (self.headers.get("Content-Type") or ""):
                return self.err(415, "send JSON")
            try:
                n = int(self.headers.get("Content-Length", "0"))
            except ValueError:
                n = -1
            if not 0 < n <= MAX_BODY:
                return self.err(413, "body too large or empty")
            try:
                d = json.loads(self.rfile.read(n))
                f = batch.find(d.get("story", "") if isinstance(d, dict) else "")
                if not f:
                    return self.err(404, "no such story")
                saved = store.save(batch.file, d, json.loads(f.read_text()), store.sha256_file(f))
            except (json.JSONDecodeError, UnicodeDecodeError):
                return self.err(400, "bad JSON")
            except store.ReviewError as e:
                return self.err(409 if "changed" in str(e) else 400, str(e))
            self.send(200, json.dumps({"saved": saved}, ensure_ascii=False))

    return H


def main(argv=None) -> int:
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--bind", required=True, help="this machine's home-network address, or 127.0.0.1")
    ap.add_argument("--port", type=int, default=8791)
    ap.add_argument("--stories", type=Path, default=ROOT / "stories" / "samples" / "edited")
    ap.add_argument("--batch", default="samples", help="batch name: names the decision file")
    ap.add_argument("--decisions-dir", type=Path, default=Path.home() / ".local" / "share" / "giggle-hollow-review")
    a = ap.parse_args(argv)
    try:
        ip = ipaddress.ip_address(a.bind)
    except ValueError:
        raise SystemExit("--bind must be an IP address")
    if ip.is_unspecified or not (ip.is_private or ip.is_loopback):
        raise SystemExit("--bind must be a private or loopback address, never 0.0.0.0")
    batch = Batch(a.stories, a.batch, a.decisions_dir)
    cls = ThreadingHTTPServer
    cls.address_family = __import__("socket").AF_INET6 if ip.version == 6 else __import__("socket").AF_INET
    srv = cls((a.bind, a.port), make_handler(batch))
    print(f"review page on port {a.port}; {len(batch.files())} stories in batch {batch.name}; decisions in {batch.file}", flush=True)
    try:
        srv.serve_forever()
    except KeyboardInterrupt:
        pass
    return 0


if __name__ == "__main__":
    sys.exit(main())
