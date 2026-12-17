#!/usr/bin/env python3
"""Task 1396, check 3: the browser prototype, laid out as scripts/publish_test_apk.sh publishes it (player.html next
to voice/manifest.json and the clips), plays the narration clips with highlighting and falls back to speechSynthesis
for a line with no clip.

Headless Chromium has no speech voices, so the "voice" runs inject a fake en-US voice (as a tablet or Mac browser
has) and record speechSynthesis.speak calls. Every run records fetches, audio plays, page errors and which word of
the card is highlighted (#card .w.on) every 250 ms after the gift (today's story) is tapped.
Cases: voice + edited text (page 1 has a clip), voice + ?text=draft (page 1 has no clip), no voice + edited text.

usage: proto_check.py --repo CHECKOUT OUTDIR   lays out CHECKOUT's prototype/dist/player.html and voice files as
                                                  publish_test_apk.sh does, in OUTDIR/site, and serves it itself
       proto_check.py BASE_URL OUTDIR          checks an already served page (e.g. the LAN page)
Run it with a Python that has Playwright and its Chromium (pip install playwright && playwright install chromium):
  python3 -I tools/qa/proto_check.py --repo . /tmp/proto-check
It ends with "N/6 checks passed"; exit status 0 only when all pass.
"""
import functools
import http.server
import json
import pathlib
import shutil
import sys
import threading
import time

from playwright.sync_api import sync_playwright

if sys.argv[1] == "--repo":
    repo, OUT = pathlib.Path(sys.argv[2]).expanduser(), sys.argv[3]
    site = pathlib.Path(OUT) / "site"
    shutil.rmtree(site, ignore_errors=True)
    site.mkdir(parents=True)
    shutil.copy(repo / "prototype/dist/player.html", site / "player.html")
    shutil.copytree(repo / "shared/src/commonMain/composeResources/files/voice", site / "voice")
    handler = functools.partial(http.server.SimpleHTTPRequestHandler, directory=str(site))
    handler.log_message = lambda *a: None
    server = http.server.ThreadingHTTPServer(("127.0.0.1", 0), handler)
    threading.Thread(target=server.serve_forever, daemon=True).start()
    BASE = f"http://127.0.0.1:{server.server_address[1]}"
else:
    BASE, OUT = sys.argv[1], sys.argv[2]
pathlib.Path(OUT).mkdir(parents=True, exist_ok=True)
INSTRUMENT = r"""
window.__log = [];
const log = (...a) => window.__log.push([Math.round(performance.now()), ...a]);
const ofetch = window.fetch.bind(window);
window.fetch = (u, ...a) => { log('fetch', String(u)); return ofetch(u, ...a); };
const oplay = HTMLMediaElement.prototype.play;
HTMLMediaElement.prototype.play = function () { log('audio.play', String(this.src).slice(0, 30)); return oplay.call(this); };
window.addEventListener('error', e => log('error', String(e.message)));
window.addEventListener('unhandledrejection', e => log('unhandledrejection', String((e.reason && e.reason.message) || e.reason)));
"""
FAKE_VOICE = r"""
const fake = { name: 'Samantha', lang: 'en-US', default: true, localService: true, voiceURI: 'Samantha' };
speechSynthesis.getVoices = () => [fake];
window.SpeechSynthesisUtterance = class { constructor(t) { this.text = t; } };
speechSynthesis.speak = u => { log('tts.speak', u.text); setTimeout(() => u.onend && u.onend(), 400); };
speechSynthesis.cancel = () => {};
"""
HL = "[...document.querySelectorAll('#card .w')].findIndex(w => w.classList.contains('on'))"
CARD = "(document.querySelector('#card .txt') || document.querySelector('#card')).innerText.slice(0, 90)"


def run(p, label, query, voice, seconds=12):
    b = p.chromium.launch()  # default autoplay policy: audio may play once the page has had a tap (the gift)
    ctx = b.new_context(viewport={"width": 1280, "height": 800})
    ctx.add_init_script(INSTRUMENT + (FAKE_VOICE if voice else ""))
    pg = ctx.new_page()
    errors = []
    pg.on("pageerror", lambda e: errors.append(str(e)))
    pg.goto(f"{BASE}/player.html{query}")
    pg.wait_for_timeout(1500)
    pg.click("#home .gift")
    t0, hl = time.time(), []
    while time.time() - t0 < seconds:
        hl.append(pg.evaluate(HL))
        pg.wait_for_timeout(250)
    events = pg.evaluate("window.__log")
    card = pg.evaluate(CARD)
    pg.screenshot(path=f"{OUT}/{label}.png")
    b.close()
    steps = [h for k, h in enumerate(hl) if h >= 0 and (k == 0 or h != hl[k - 1])]
    kinds = {}
    for e in events:
        kinds.setdefault(e[1], []).append(e[2] if len(e) > 2 else "")
    print(f"\n== {label}  ({query or 'edited text'}, {'fake voice' if voice else 'no voices'})")
    print("   card:", repr(card))
    print("   highlight steps:", steps[:24], f"({len(steps)} steps)")
    for k, v in kinds.items():
        print(f"   {k} x{len(v)}:", json.dumps(v[:4])[:300])
    print("   page errors:", errors[:3])
    return {"steps": steps, "kinds": kinds, "errors": errors}


with sync_playwright() as p:
    a = run(p, "voice_edited", "", True)
    b = run(p, "voice_draft", "?text=draft", True)
    c = run(p, "novoice_edited", "", False)

checks = [
    ("voice, edited: the manifest is fetched", any("manifest.json" in u for u in a["kinds"].get("fetch", []))),
    ("voice, edited: page 1 plays a clip", bool(a["kinds"].get("audio.play"))),
    ("voice, edited: the highlight moves", len(a["steps"]) >= 3),
    ("voice, edited: no page errors", not a["errors"] and not a["kinds"].get("unhandledrejection")),
    ("voice, draft: the no-clip line goes to speechSynthesis", bool(b["kinds"].get("tts.speak"))),
    ("no voices, edited: page 1 still plays its clip", bool(c["kinds"].get("audio.play"))),
]
print()
for name, ok in checks:
    print(f"{'PASS' if ok else 'FAIL'}  {name}")
print(f"\n{sum(ok for _, ok in checks)}/{len(checks)} checks passed")
sys.exit(0 if all(ok for _, ok in checks) else 1)
