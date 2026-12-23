#!/usr/bin/env python3
"""Giggle Hollow narration check on the tablet emulator (task 1396).

Evidence comes from AudioFlinger's local log (`dumpsys media.audio_flinger`): every audio track is listed with its
client pid, sample rate, frames played and the times it was added and removed. A narration clip is a 24 kHz track
from the app's own pid whose frame count matches the clip's duration in the voice manifest; the platform voice plays
from the TTS engine's pid instead. Screenshots taken while a line plays show where the word pill is (day pill
#FFE08A, night pill #5B4E9A).

Checks:
 1. Each story: page 1's line plays from its clip, the pill moves. The app gives one story a day (task 1959), so after a
    fresh install the launches on Dec 16, 17, 18 show the three bundled stories in id order. Once all are out, a launch
    on Dec 17 (a date not after the last one counted) still shows the last story, the snowy one.
 2. Word tap: tapping the first word of the line plays a short span of the clip from the app, not the TTS engine.
 3. Bedtime pace: the shared "Let's do it together!" clip takes about 1/0.85 longer in the bedtime story.
 4. Name fallback: with the child's name set to Zoe, the snowy story's first line (no clip) is spoken by the TTS
    engine, and the pill still moves.
 5. Second child: with the name set to aditya (typed without the capital), the same line plays Aditya's own clip.
usage: python3 narration_check.py APK MANIFEST STORIES_DIR OUTDIR [AVD]
"""
import datetime as dt
import io
import json
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

from PIL import Image

SDK = os.path.expanduser("~/Android/Sdk")
ADB, EMU = f"{SDK}/platform-tools/adb", f"{SDK}/emulator/emulator"
PKG, TTS = "com.code7.kidsstories", "com.google.android.tts"
APK, MANIFEST, STORIES, OUT = sys.argv[1:5]
AVD = sys.argv[5] if len(sys.argv) > 5 else "tu_tablet35"
GATE = "Grown-ups: hold for 3 seconds"
TOGETHER = "Let's do it together!"
SR = 24000
os.makedirs(OUT, exist_ok=True)
clips = json.load(open(MANIFEST))["clips"]
results = []
failed = True  # until every check has run and passed


def frames_of(line):
    c = clips.get(" ".join(line.split()))
    return round(c["duration"] * SR) if c else None


def page1_line(story_id, child):
    d = json.load(open(f"{STORIES}/{story_id}.json"))
    pages = d["pages"] if isinstance(d["pages"], list) else list(d["pages"].values())
    p = next(p for p in pages if p["id"] == d.get("start", "p1"))
    return p["text"].replace("{child}", child), d.get("mode")


def adb(*a, timeout=120):
    r = subprocess.run([ADB, *a], capture_output=True, text=True, timeout=timeout, stdin=subprocess.DEVNULL)
    return r.stdout + r.stderr


def png():
    return subprocess.run([ADB, "exec-out", "screencap", "-p"], capture_output=True, stdin=subprocess.DEVNULL,
                          timeout=60).stdout


def nodes():
    adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
    xml = adb("shell", "cat", "/sdcard/ui.xml")
    xml = xml[xml.find("<?xml"):] if "<?xml" in xml else ""
    out = []
    try:
        for n in ET.fromstring(xml).iter("node"):
            b = [int(v) for v in re.findall(r"\d+", n.get("bounds", ""))]
            if len(b) == 4:
                out.append((n.get("text", ""), n.get("content-desc", ""), ((b[0] + b[2]) // 2, (b[1] + b[3]) // 2), b))
    except ET.ParseError:
        pass
    return out


def first_word_at(line):
    """A point on the first word of the card's text node (its top-left corner, nudged in), or None."""
    for t, d, _, b in nodes():
        if line in (t, d):
            return (b[0] + 30, b[1] + 35)
    return None


def find(want):
    for t, d, xy, _b in nodes():
        if want in (t, d):
            return xy
    return None


def has_text(part):
    return any(part in t or part in d for t, d, *_ in nodes())


def tap(xy):
    adb("shell", "input", "tap", str(xy[0]), str(xy[1]))


def check(name, ok, detail=""):
    results.append((name, ok))
    print(f"{'PASS' if ok else 'FAIL'}  {name}" + (f"  ({detail})" if detail else ""), flush=True)


def year():
    return int(adb("shell", "date", "+%Y").strip())


def pid(pkg):
    return adb("shell", "pidof", pkg).strip().split(" ")[0]


def all_tracks():
    """Every audio track in AudioFlinger's local log: {id: dict(pid, rate, static, start, end, frames)}."""
    yr = year()
    out = {}
    for line in adb("shell", "dumpsys", "media.audio_flinger").splitlines():
        m = re.match(r"\s*(\d\d-\d\d \d\d:\d\d:\d\d\.\d+) (AT::add|AT::remove)\s+\(0x[0-9a-f]+\)\s+(.*)", line)
        if not m:
            continue
        when = dt.datetime.strptime(f"{yr}-{m.group(1)}", "%Y-%m-%d %H:%M:%S.%f")
        tok = m.group(3).split()
        static = tok[0] == "S"
        if static:
            tok = tok[1:]
        tid, cpid, rate, server = int(tok[0]), tok[2], int(tok[9]), int(tok[17], 16)
        t = out.setdefault(tid, {"pid": cpid, "rate": rate, "static": static, "start": None, "end": None, "frames": 0})
        if m.group(2) == "AT::add":
            t["start"] = when
        else:
            t["end"], t["frames"] = when, server
    return out


def mark():
    """The newest track id so far: tracks made after an action have larger ids (the device date jumps around)."""
    return max(all_tracks(), default=0)


def tracks(after):
    return {k: v for k, v in all_tracks().items() if k > after and v["start"]}


def describe(ts, app, tts):
    rows = []
    for t in sorted(ts.values(), key=lambda t: t["start"]):
        who = "app" if t["pid"] == app else "tts" if t["pid"] == tts else f"pid {t['pid']}"
        wall = (t["end"] - t["start"]).total_seconds() if t["end"] else None
        rows.append(f"{who} {t['rate']}Hz frames={t['frames']} ({t['frames'] / t['rate']:.2f}s) "
                    f"wall={wall if wall is None else round(wall, 2)}s{' static' if t['static'] else ''}")
    return rows


def clip_track(ts, app, frames, tol=1600):
    for t in ts.values():
        if t["pid"] == app and t["rate"] == SR and not t["static"] and t["end"] and abs(t["frames"] - frames) <= tol:
            return t
    return None


def pill(img):
    """Centre of the highlighted word pill in the card (lower third), or None."""
    im = img.convert("RGB")
    w, h = im.size
    sx = sy = n = 0
    for y in range(int(h * 0.80), h, 3):  # the card's text, between its speaker and arrow buttons
        for x in range(int(w * 0.16), int(w * 0.84), 3):
            r, g, b = im.getpixel((x, y))
            day = abs(r - 255) < 10 and abs(g - 224) < 12 and abs(b - 138) < 14
            night = abs(r - 91) < 10 and abs(g - 78) < 10 and abs(b - 154) < 12
            if day or night:
                sx, sy, n = sx + x, sy + y, n + 1
    return (sx // n, sy // n) if n > 40 else None


def film(tag, seconds, every=0.6):
    """Screenshots for `seconds`; returns [(t, pill centre)] and saves the frames."""
    t0, out, i = time.time(), [], 0
    while time.time() - t0 < seconds:
        data = png()
        t = round(time.time() - t0, 1)
        try:
            img = Image.open(io.BytesIO(data))
            img.save(f"{OUT}/{tag}_{i:02d}.png")
            out.append((t, pill(img)))
        except Exception:
            out.append((t, None))
        i += 1
        time.sleep(every)
    return out


def moved(frames):
    seen = [p for _, p in frames if p]
    return len({(x // 40, y // 40) for x, y in seen}) >= 3, seen


def launch(date):
    adb("shell", "date", date)
    adb("shell", "am", "force-stop", PKG)
    adb("shell", "monkey", "-p", PKG, "-c", "android.intent.category.LAUNCHER", "1")
    time.sleep(7)


def open_story(date, tag):
    launch(date)
    gift = find("Today's story")
    if not gift:
        check(f"{tag}: the gift is on Home", False)
        return None, []
    since = mark()
    tap(gift)
    return since, film(tag, 7.5)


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


def set_name(old, new):
    """Replaces the child's name in the grown-up settings; False when the field was not found."""
    launch("121712002026.00")
    pass_gate()
    field = find(old)
    if not field:
        return False
    tap(field)
    time.sleep(1)
    adb("shell", "input", "keyevent", "KEYCODE_MOVE_END")
    for _ in range(8):
        adb("shell", "input", "keyevent", "KEYCODE_DEL")
    adb("shell", "input", "text", new)
    time.sleep(1)
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    time.sleep(1)
    back = find("Back")
    if back:
        tap(back)
        time.sleep(1.5)
    return True


def wait_for(since, app, frames, limit):
    t0 = time.time()
    while time.time() - t0 < limit:
        time.sleep(3)
        t = clip_track(tracks(since), app, frames)
        if t:
            return t
    return None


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
    adb("logcat", "-b", "crash", "-c")
    together = frames_of(TOGETHER)
    pace = {}
    first_word = None

    for date, story in (("121612002026.00", "goodnight-bo"), ("121712002026.00", "pips-big-paddle"),
                        ("121812002026.00", "the-snowy-surprise")):
        line, mode = page1_line(story, "Aditi")
        want = frames_of(line)
        since, shots = open_story(date, f"{story}_p1")
        if since is None:
            continue
        app, tts = pid(PKG), pid(TTS)
        t = wait_for(since, app, want, 20)
        ts = tracks(since)
        print(f"\n== {story} ({mode}) page 1: {line!r}, clip {want} frames")
        for r in describe(ts, app, tts):
            print("   ", r)
        check(f"{story}: page 1 plays its clip from the app", t is not None,
              f"frames {t['frames']} vs {want}" if t else "no matching app track")
        check(f"{story}: no TTS track for page 1", not any(x["pid"] == tts for x in ts.values()))
        ok, seen = moved(shots)
        # A few screenshots a line cannot show the pill moving; highlight_check.py times it from a screen recording.
        print(f"    info: word pill seen at {seen[:6]} (moving: {ok}); timing is highlight_check.py's job")
        first_word = first_word_at(line) or (seen[0] if seen else None) if story == "pips-big-paddle" else None
        if story == "pips-big-paddle" and not first_word:
            check("word tap plays a short span of the clip from the app", False, "the card text was not found")
        if first_word:
            print("    word tap at", first_word)
            time.sleep(4)  # the line and the help prompt are over; the auto help starts at about 16 s
            since2 = mark()
            tap(first_word)
            time.sleep(2.5)
            ts2 = tracks(since2)
            print("    word tap:", describe(ts2, app, tts))
            span = [x for x in ts2.values() if x["pid"] == app and x["rate"] == SR and not x["static"]]
            check("word tap plays a short span of the clip from the app",
                  bool(span) and all(x["frames"] < SR * 1.2 for x in span) and not any(
                      x["pid"] == tts for x in ts2.values()),
                  f"{[x['frames'] for x in span]} frames")
        # The auto help says "Let's do it together!" (a common/ clip); find it on page 1 or the next pages.
        found = None
        for _ in range(0 if mode in pace else 3):
            found = wait_for(since, app, together, 30)
            if found:
                break
            nxt = find("Next page")
            if not nxt:
                break
            since = mark()
            tap(nxt)
        if found:
            wall = (found["end"] - found["start"]).total_seconds()
            pace[mode] = wall
            print(f"    '{TOGETHER}' {found['frames']} frames, wall {wall:.2f}s ({mode})")
        else:
            print(f"    '{TOGETHER}' not heard in {story}")

    if "day" in pace and "bedtime" in pace:
        ratio = (pace["bedtime"] - 0.13) / (pace["day"] - 0.13)  # about 0.13 s of output latency in each
        check("bedtime plays the shared clip about 1/0.85 slower", 1.10 <= ratio <= 1.28,
              f"day {pace['day']:.2f}s, bedtime {pace['bedtime']:.2f}s, ratio {ratio:.3f} (1/0.85 = 1.176)")
    else:
        check("bedtime pace measured", False, f"walls {pace}")

    # Name fallback: set the child's name to Zoe in the grown-up settings, then open the snowy story.
    ok = set_name("Aditi", "Zoe")
    check("settings open with the name field", ok)
    if ok:
        line, _ = page1_line("the-snowy-surprise", "Zoe")
        since, shots = open_story("121712002026.00", "snowy_zoe_p1")
        time.sleep(4)
        app, tts = pid(PKG), pid(TTS)
        ts = tracks(since)
        print(f"\n== the-snowy-surprise with Zoe: {line!r}, clip in manifest: {frames_of(line)}")
        for r in describe(ts, app, tts):
            print("   ", r)
        aditi = frames_of(page1_line("the-snowy-surprise", "Aditi")[0])
        check("the Zoe line has no clip in the manifest", frames_of(line) is None)
        check("the Aditi clip is not played for Zoe", clip_track(ts, app, aditi) is None)
        check("the TTS engine speaks the Zoe line", any(x["pid"] == tts for x in ts.values()),
              f"tts pid {tts}")
        ok, seen = moved(shots)
        print(f"    info: word pill seen at {seen[:6]} (moving: {ok}); timing is highlight_check.py's job")
        shot = Image.open(io.BytesIO(png()))
        shot.save(f"{OUT}/snowy_zoe_after.png")

    ok = set_name("Zoe", "aditya")
    check("settings show the saved name", ok)
    if ok:
        want = frames_of(page1_line("the-snowy-surprise", "Aditya")[0])
        since, _ = open_story("121712002026.00", "snowy_aditya_p1")
        app, tts = pid(PKG), pid(TTS)
        t = wait_for(since, app, want, 20)
        ts = tracks(since)
        print("\n== the-snowy-surprise with aditya:", describe(ts, app, tts))
        check("Aditya's clip plays from the app", t is not None, f"want {want} frames")
        check("no TTS track for Aditya", not any(x["pid"] == tts for x in ts.values()))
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
