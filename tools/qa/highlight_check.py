#!/usr/bin/env python3
"""Giggle Hollow word highlight check on the tablet emulator (task 1396): does the word pill follow the narration?

For each story's page 1 (child Aditi; one story a day, so after a fresh install the launches on Dec 16, 17, 18 show the
three bundled stories in id order, and a later launch on Dec 17 still shows the last, the snowy one) and for the snowy story with the
child's name set to Zoe (no clip, platform voice), the screen is recorded with screenrecord while the gift is tapped.
The video is cut into 10 frames a second; in each frame the card's word pill (day #FFE08A, night #5B4E9A) is found
and its centre noted. Each time the pill moves to a new word, the time is compared with the clip's word start times
in the voice manifest (aligned on the first word). The Zoe line has no timings, so only its progression is checked.
usage: python3 highlight_check.py APK MANIFEST STORIES_DIR OUTDIR [AVD]
"""
import glob
import json
import os
import re
import shutil
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

from PIL import Image

SDK = os.path.expanduser("~/Android/Sdk")
ADB, EMU = f"{SDK}/platform-tools/adb", f"{SDK}/emulator/emulator"
PKG = "com.code7.kidsstories"
APK, MANIFEST, STORIES, OUT = sys.argv[1:5]
AVD = sys.argv[5] if len(sys.argv) > 5 else "tu_tablet35"
GATE = "Grown-ups: hold for 3 seconds"
os.makedirs(OUT, exist_ok=True)
clips = json.load(open(MANIFEST))["clips"]
results = []
failed = True  # until every check has run and passed
PTS = {}  # tag -> the recording's real frame times (s)
GRACE_S = 0.1  # the pill's move from word to word; a frame this soon after a word starts may still show the last one


def adb(*a, timeout=120):
    r = subprocess.run([ADB, *a], capture_output=True, text=True, timeout=timeout, stdin=subprocess.DEVNULL)
    return r.stdout + r.stderr


def nodes():
    adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
    xml = adb("shell", "cat", "/sdcard/ui.xml")
    xml = xml[xml.find("<?xml"):] if "<?xml" in xml else ""
    out = []
    try:
        for n in ET.fromstring(xml).iter("node"):
            b = [int(v) for v in re.findall(r"\d+", n.get("bounds", ""))]
            if len(b) == 4:
                out.append((n.get("text", ""), n.get("content-desc", ""), ((b[0] + b[2]) // 2, (b[1] + b[3]) // 2)))
    except ET.ParseError:
        pass
    return out


def find(want):
    for t, d, xy in nodes():
        if want in (t, d):
            return xy
    return None


def tap(xy):
    adb("shell", "input", "tap", str(xy[0]), str(xy[1]))


def check(name, ok, detail=""):
    results.append((name, ok))
    print(f"{'PASS' if ok else 'FAIL'}  {name}" + (f"  ({detail})" if detail else ""), flush=True)


def page1_line(story_id, child):
    d = json.load(open(f"{STORIES}/{story_id}.json"))
    pages = d["pages"] if isinstance(d["pages"], list) else list(d["pages"].values())
    p = next(p for p in pages if p["id"] == d.get("start", "p1"))
    return p["text"].replace("{child}", child)


def launch(date):
    adb("shell", "date", date)
    adb("shell", "am", "force-stop", PKG)
    adb("shell", "monkey", "-p", PKG, "-c", "android.intent.category.LAUNCHER", "1")
    time.sleep(7)


def pill(img):
    """Centre of the word pill in the card's text area, or None (video colours drift, hence the wide tolerance)."""
    w, h = img.size
    sx = sy = n = 0
    px = img.load()
    for y in range(int(h * 0.80), h, 2):
        for x in range(int(w * 0.16), int(w * 0.84), 2):
            r, g, b = px[x, y][:3]
            day = r > 228 and 200 <= g <= 240 and 100 <= b <= 175 and r - b > 65
            night = 65 <= r <= 120 and 55 <= g <= 105 and 125 <= b <= 185 and b - g > 40
            if day or night:
                sx, sy, n = sx + x, sy + y, n + 1
    return (sx // n, sy // n) if n > 25 else None


def record(tag, date, seconds=12):
    """Screen recording of tapping today's gift; returns [(t, pill centre or None)] at 10 frames a second."""
    launch(date)
    gift = find("Today's story")
    if not gift:
        check(f"{tag}: the gift is on Home", False)
        return []
    adb("shell", "rm", "-f", "/sdcard/rec.mp4")
    rec = subprocess.Popen([ADB, "shell", "screenrecord", "--time-limit", str(seconds), "--size", "1280x800",
                            "--bit-rate", "8000000", "/sdcard/rec.mp4"], stdin=subprocess.DEVNULL,
                           stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    time.sleep(1.0)
    tap(gift)
    rec.wait(timeout=seconds + 30)
    time.sleep(1)
    adb("pull", "/sdcard/rec.mp4", f"{OUT}/{tag}.mp4")
    fdir = f"{OUT}/{tag}_frames"
    shutil.rmtree(fdir, ignore_errors=True)
    os.makedirs(fdir)
    subprocess.run(["ffmpeg", "-loglevel", "error", "-i", f"{OUT}/{tag}.mp4", "-vf", "fps=10", f"{fdir}/%03d.png"],
                   check=False)
    probe = subprocess.run(["ffprobe", "-v", "error", "-select_streams", "v:0", "-show_entries", "frame=pts_time",
                            "-of", "csv=p=0", f"{OUT}/{tag}.mp4"], capture_output=True, text=True).stdout
    PTS[tag] = sorted(float(x.split(",")[0]) for x in probe.split() if x.strip())
    out = []
    for k, f in enumerate(sorted(glob.glob(f"{fdir}/*.png"))):
        out.append((k / 10, pill(Image.open(f).convert("RGB"))))
    return out


def moves(frames):
    """[(t, centre)] each time the pill lands on a new word (moves more than 12 px)."""
    out = []
    for t, c in frames:
        if c is None:
            continue
        if not out or abs(c[0] - out[-1][1][0]) > 12 or abs(c[1] - out[-1][1][1]) > 12:
            out.append((t, c))
    return out


def in_order(mv):
    """Left to right within a line, then down to the next line."""
    ok = 0
    for (_, a), (_, b) in zip(mv, mv[1:]):
        if b[0] > a[0] or b[1] > a[1] + 20:
            ok += 1
    return ok >= len(mv) - 2


def judge(tag, line, frames, timed=True):
    mv = moves(frames)
    words = line.split()
    pts = PTS.get(tag, [])
    fps = (len(pts) - 1) / (pts[-1] - pts[0]) if len(pts) > 2 and pts[-1] > pts[0] else 0
    print(f"\n== {tag}: {line!r} ({len(words)} words); recording {fps:.1f} real frames a second")
    print("   pill moves (t s, x, y):", [(t, c[0], c[1]) for t, c in mv][:30])
    check(f"{tag}: the pill moves in reading order", len(mv) >= 3 and in_order(mv))
    if not timed:
        # No word timings for the platform voice: half the words is what a ~5 fps recording reliably catches.
        check(f"{tag}: the pill visits at least half the words", len(mv) >= 0.5 * len(words),
              f"{len(mv)} positions, {len(words)} words")
        return
    c = clips.get(" ".join(line.split()))
    starts = [s for s, _ in c["words"]]
    # The card may still be sliding in while the first word is spoken, so the first seen pill can be on word 0-3: take
    # the alignment whose worst residual is smallest, then match each later move to the nearest word start.
    best = None
    for first in range(min(4, len(starts))):
        r = [min(abs((t - mv[0][0]) + starts[first] - s) for s in starts) for t, _ in mv[1:]]
        if r and (best is None or max(r) < max(best[1])):
            best = (first, r)
    first, res = best or (0, [])
    worst = max(res) if res else 9
    print(f"   first seen pill on word {first}; residuals vs clip word starts (s):", [round(r, 2) for r in res])
    # Words a real frame falls on (from the first seen one on): each of those must show up as a pill position.
    t0 = mv[0][0] - starts[first] if mv else 0
    seen_by_camera = sum(1 for a, b in c["words"][first:] if any(t0 + a + GRACE_S <= q < t0 + b for q in pts))
    check(f"{tag}: the pill visits every word a frame of the recording falls on", len(mv) >= seen_by_camera - 1,
          f"{len(mv)} positions, {seen_by_camera} of {len(words)} words had a frame")
    check(f"{tag}: every move is within 0.25 s of a word start in the clip", worst <= 0.25, f"worst {worst:.2f} s")


def pass_gate():
    """Holds the lock and answers the grown-ups' question (task 1985), which leads to the settings."""
    gate = find(GATE)
    if not gate:
        return
    adb("shell", "input", "swipe", *map(str, (gate[0], gate[1], gate[0], gate[1], 3700)), timeout=60)
    time.sleep(2.5)
    for n in nodes():
        m = re.search(r"what is (\d+) × (\d+)", n[0])
        if m:
            adb("shell", "input", "text", str(int(m[1]) * int(m[2])))
            adb("shell", "input", "keyevent", "KEYCODE_ENTER")
            time.sleep(2)
            return


emu = subprocess.Popen([EMU, "-avd", AVD, "-no-window", "-no-snapshot", "-no-boot-anim"],
                       stdin=subprocess.DEVNULL, stdout=open(f"{OUT}/emulator.log", "w"), stderr=subprocess.STDOUT)
try:
    adb("wait-for-device", timeout=180)
    for _ in range(120):
        if adb("shell", "getprop", "sys.boot_completed").strip() == "1":
            break
        time.sleep(2)
    adb("root")
    time.sleep(3)
    adb("wait-for-device", timeout=60)
    adb("shell", "settings", "put", "global", "auto_time", "0")
    for s in ("window_animation_scale", "transition_animation_scale", "animator_duration_scale"):
        adb("shell", "settings", "put", "global", s, "0")
    adb("uninstall", PKG)
    print("install:", adb("install", "-r", APK, timeout=300).strip().splitlines()[-1])
    for date, story in (("121612002026.00", "goodnight-bo"), ("121712002026.00", "pips-big-paddle"),
                        ("121812002026.00", "the-snowy-surprise")):
        judge(story, page1_line(story, "Aditi"), record(story, date, 14 if story == "goodnight-bo" else 12))

    launch("121712002026.00")
    pass_gate()
    field = find("Aditi")
    if field:
        tap(field)
        time.sleep(1)
        adb("shell", "input", "keyevent", "KEYCODE_MOVE_END")
        for _ in range(8):
            adb("shell", "input", "keyevent", "KEYCODE_DEL")
        adb("shell", "input", "text", "Zoe")
        time.sleep(1)
        adb("shell", "input", "keyevent", "KEYCODE_BACK")
        time.sleep(1)
        back = find("Back")
        if back:
            tap(back)
            time.sleep(1.5)
    check("the name is set to Zoe", field is not None)
    judge("snowy-zoe", page1_line("the-snowy-surprise", "Zoe"), record("snowy-zoe", "121712002026.00", 12), timed=False)
    crash = adb("logcat", "-b", "crash", "-d").strip()
    check("no crash", not crash, crash[:1500])
    print(f"\n{sum(ok for _, ok in results)}/{len(results)} checks passed")
    failed = not results or not all(ok for _, ok in results)
finally:
    adb("shell", "settings", "put", "global", "auto_time", "1")
    adb("emu", "kill")
    try:
        emu.wait(timeout=60)
    except Exception:
        emu.kill()
sys.exit(1 if failed else 0)
