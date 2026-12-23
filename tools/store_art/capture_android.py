#!/usr/bin/env python3
"""Store screenshots, step 1 (task 1991): real screens of the app on a running Android emulator.

usage: python3 tools/store_art/capture_android.py APK OUTDIR PROFILE      PROFILE = tablet | phone
Needs an emulator that is already booted (hold the desk lease emulator:agent7 first; boot tu_tablet35) and adb in
~/Android/Sdk. Nothing is drawn here: every file is a screenshot of the app. Writes OUTDIR/<scene>.png plus
OUTDIR/meta.json (screen size and density, for make_screens.py). The status bar is switched off while shooting; the thin gesture handle at the bottom stays and make_screens.py paints it out.

The six scenes, in store order (names are the output files):
  01-pond-help   Pip and the Big Paddle, the find help done: "Peekaboo! Fern hops out" (Pip and Fern in view)
  02-pick-friend Pip, the page where the child picks Fern or Tully
  03-bedtime     Goodnight, Bo (bedtime story, forest), the lantern page, narration card complete
  04-gift        Home with today's gift box
  05-friends     the Animal Friends book
  06-grownup     the grown-up lock: Settings after the hold and the question
The device date is moved a day later for each story (the app opens one story a day, see docs/QA.md).
KS_KEEP_ALL=1 also keeps every page of both stories as d<day>_pNN.png in OUTDIR/all (to choose other moments).
The phone profile is the same emulator with `wm size 2400x1080` and `wm density 420` (a 915 x 411 dp phone); reset at the end.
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
ADB = f"{SDK}/platform-tools/adb"
PKG = "com.code7.kidsstories"
APK, OUT, PROFILE = sys.argv[1], sys.argv[2], sys.argv[3]
os.makedirs(f"{OUT}/all", exist_ok=True)
KEEP_ALL = bool(os.environ.get("KS_KEEP_ALL"))
# (story day, page number) -> scene. Pages are numbered in the order the child sees them.
PICK = {(0, 5): "03-bedtime", (1, 3): "01-pond-help"}  # Pip, "Peekaboo! Fern hops out": the find help, done
CHOOSE = (1, 3)  # Pip's pick-a-friend page has no Next arrow (the choice moves on): shot while it waits, before the auto help


def adb(*a, timeout=120, raw=False):
    r = subprocess.run([ADB, *a], capture_output=True, timeout=timeout, stdin=subprocess.DEVNULL)
    return r.stdout if raw else (r.stdout + r.stderr).decode("utf-8", "replace")


def screencap():
    return adb("exec-out", "screencap", "-p", raw=True)


def save(name, png=None):
    with open(f"{OUT}/{name}.png", "wb") as f:
        f.write(png or screencap())


def nodes():
    adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
    xml = adb("shell", "cat", "/sdcard/ui.xml")
    out = []
    try:
        for n in ET.fromstring(xml[xml.find("<?xml"):]).iter("node"):
            b = [int(v) for v in re.findall(r"\d+", n.get("bounds", ""))]
            if len(b) == 4:
                out.append((n.get("text") or n.get("content-desc") or "", b))
    except ET.ParseError:
        pass
    return out


def find(want):
    return next((b for t, b in nodes() if t == want), None)


def tap(b, ms=0):
    x, y = str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2)
    if ms:
        adb("shell", "input", "swipe", x, y, x, y, str(ms), timeout=60)
    else:
        adb("shell", "input", "tap", x, y)
    time.sleep(1.5)


def arrow_visible(b):
    """The Next button is in the tree even while hidden: look for its orange face (#FF9F43)."""
    if not b:
        return False
    im = Image.open(io.BytesIO(screencap())).convert("RGB")
    x0, y0 = (b[0] + b[2]) // 2, (b[1] + b[3]) // 2
    hits = 0
    for dx in range(-40, 41, 8):
        for dy in range(-40, 41, 8):
            if 0 <= x0 + dx < im.width and 0 <= y0 + dy < im.height:
                r, g, bl = im.getpixel((x0 + dx, y0 + dy))
                hits += r > 225 and 130 < g < 185 and bl < 100
    return hits >= 6


def hide_status_bar():
    """No clock, battery or icons while the shots are taken (`cmd statusbar send-disable-flag`, undone at the end)."""
    adb("shell", "cmd", "statusbar", "send-disable-flag", "clock", "system-icons", "notification-icons")


def launch(day):
    d = dt.date.today() + dt.timedelta(days=day)
    adb("shell", "date", d.strftime("%m%d") + "1200" + d.strftime("%Y") + ".00")
    adb("shell", "am", "force-stop", PKG)
    adb("shell", "monkey", "-p", PKG, "-c", "android.intent.category.LAUNCHER", "1")
    time.sleep(7)


def play_story(day):
    gift = find("Today's story")
    if not gift:
        sys.exit(f"day {day}: no gift on Home")
    if day == 0:
        save("04-gift")
    tap(gift)
    for page in range(1, 14):
        t0 = time.time()
        end = False
        if (day, page) == CHOOSE:  # screencap only (a UI dump takes seconds): the narration is done by 7 s, the auto help starts at 16 s
            for sec in (7, 9, 11):
                time.sleep(max(0, sec - (time.time() - t0)))
                save("02-pick-friend" if sec == 9 else f"all/d{day}_choose_t{sec}")
        while time.time() - t0 < 150:
            time.sleep(2)
            end = find("Read again") is not None or find("The End") is not None
            nxt = find("Next page")
            if end or arrow_visible(nxt):
                break
        time.sleep(1.2)
        png = screencap()
        if KEEP_ALL or (day, page) in PICK:
            save(f"all/d{day}_p{page:02d}", png)
        if (day, page) in PICK:
            save(PICK[(day, page)], png)
        print(f"day {day} page {page} end={end}", flush=True)
        if end or not nxt:
            return
        tap(nxt)
        time.sleep(1)


def grownup():
    lock = find("Grown-ups: hold for 3 seconds")
    if not lock:
        sys.exit("no lock on Home")
    tap(lock, 3700)
    time.sleep(1.5)
    q = next((re.search(r"what is (\d+) × (\d+)", t) for t, _ in nodes() if re.search(r"what is (\d+) × (\d+)", t)), None)
    if not q:
        sys.exit("no question after the hold")
    adb("shell", "input", "text", str(int(q[1]) * int(q[2])))
    time.sleep(0.5)
    adb("shell", "input", "keyevent", "KEYCODE_ENTER")
    time.sleep(2)
    chk = find("Check")
    if chk:
        tap(chk)
    time.sleep(2)
    save("06-grownup")


try:
    adb("root")
    time.sleep(2)
    adb("shell", "settings", "put", "global", "auto_time", "0")
    for s in ("window_animation_scale", "transition_animation_scale", "animator_duration_scale"):
        adb("shell", "settings", "put", "global", s, "0")
    if PROFILE == "phone":
        adb("shell", "wm", "size", "2400x1080")
        adb("shell", "wm", "density", "420")
    hide_status_bar()
    adb("uninstall", PKG)
    print("install:", adb("install", "-r", APK, timeout=300).strip().splitlines()[-1])
    size = adb("shell", "wm", "size").strip().splitlines()[-1].split(":")[-1].strip()
    dens = int(re.search(r"\d+", adb("shell", "wm", "density").strip().splitlines()[-1])[0])
    w, h = (int(v) for v in size.split("x"))
    adb("logcat", "-b", "crash", "-c")
    for day in (0, 1):
        launch(day)
        play_story(day)
        adb("shell", "am", "force-stop", PKG)
        launch(day)  # back on Home after the story: the same day, a new launch
        if day == 1:
            tap(find("Animal Friends") or sys.exit("no Animal Friends button"))
            time.sleep(2)
            save("05-friends")
            adb("shell", "input", "keyevent", "KEYCODE_BACK")
            time.sleep(2)
    grownup()
    json.dump({"profile": PROFILE, "width": w, "height": h, "density": dens,
               "cut_top": 0, "cut_bottom": 0}, open(f"{OUT}/meta.json", "w"), indent=1)
    crash = adb("logcat", "-b", "crash", "-d").strip()
    print("crash buffer:", crash[:2000] or "empty")
finally:
    adb("shell", "cmd", "statusbar", "collapse")
    adb("shell", "cmd", "statusbar", "send-disable-flag", "none")
    adb("shell", "wm", "size", "reset")
    adb("shell", "wm", "density", "reset")
    adb("shell", "settings", "put", "global", "auto_time", "1")
