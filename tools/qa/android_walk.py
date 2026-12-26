#!/usr/bin/env python3
"""Giggle Hollow device walk: for each of N days, set the emulator's date a day later, so the app unlocks the next
bundled story (one a day since task 1959; with no index the order is the story ids) and it is today's,
open the gift, and let every page's help run by itself (the auto help), then tap Next until the end screen.
Screenshots every page after its help. usage: python3 android_walk.py APK OUTDIR [AVD] [DAYS] [FIRST_DAY]
The app is installed fresh and launched on every day from 0, because the schedule counts the days it has seen;
days before FIRST_DAY are launched but not walked.
KS_WM_SIZE ("WxH" in pixels) and KS_WM_DENSITY (dpi) make the emulator a different screen with `wm size` and `wm density`
(phone, foldable and tablet walks of task 1987); both are reset at the end.
KS_USER_ROTATION (0-3) turns the screen: a tablet is held upright with 1 (Android 16+ does not keep the app sideways there).
KS_PAGE_S (default 150) is how long a page may take before the walk calls it stuck: a bedtime page at bedtime pace
with its auto help (the breathing page of goodnight-bo) can take more than 60 s on the emulator.
Story pack walk (task 1962): KS_ONLINE_S=120 leaves the app open that long on day 0, so it downloads the published pack;
KS_OFFLINE_FROM=1 turns airplane mode on before that day; KS_PCAP=1 records the traffic in OUTDIR/traffic.pcap.
Pack update walk (task 2680): KS_HOLD_FLAG=FILE writes OUTDIR/ready after day 0 and waits (KS_HOLD_S, default 3600) until FILE
exists, so a new pack can be published while the app holds the old one; KS_STAY_S=40 leaves the app open that long on every
later day before it goes offline, for its daily check. KS_WALK_DAYS=13,14 walks only those days. With any of these the walk
prints the installed pack version each day.
Update walk (task 1994): KS_UPDATE_APK=new.apk KS_UPDATE_DAY=2 installs that build over the first one before day 2.
Long play (task 1994): KS_SOAK=1 keeps the same app process for every day (Home button, next date, back to the app) and
prints the memory after each story; the walk fails when the process changed."""
import datetime as dt
import os
import re
import subprocess
import sys
import time
import io
import xml.etree.ElementTree as ET

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from touch_audit import audit, screencap  # noqa: E402

SDK = os.path.expanduser("~/Android/Sdk")
ADB, EMU = f"{SDK}/platform-tools/adb", f"{SDK}/emulator/emulator"
PKG = "com.code7.kidsstories"
APK, OUT = sys.argv[1], sys.argv[2]
AVD = sys.argv[3] if len(sys.argv) > 3 else "tu_tablet35"
DAYS = int(sys.argv[4]) if len(sys.argv) > 4 else 3
FIRST = int(sys.argv[5]) if len(sys.argv) > 5 else 0
PAGE_S = int(os.environ.get("KS_PAGE_S", "150"))
ONLINE_S = int(os.environ.get("KS_ONLINE_S", "0"))
OFFLINE_FROM = int(os.environ.get("KS_OFFLINE_FROM", "-1"))
SOAK = bool(os.environ.get("KS_SOAK"))
HOLD_FLAG = os.environ.get("KS_HOLD_FLAG", "")
HOLD_S = int(os.environ.get("KS_HOLD_S", "3600"))
STAY_S = int(os.environ.get("KS_STAY_S", "0"))
WALK_DAYS = {int(v) for v in os.environ.get("KS_WALK_DAYS", "").split(",") if v.strip()}
PCAP = ["-tcpdump", f"{OUT}/traffic.pcap"] if os.environ.get("KS_PCAP") else []
os.makedirs(OUT, exist_ok=True)
problems = ["the walk did not finish"]  # cleared once every day has been walked


def adb(*a, timeout=120):
    r = subprocess.run([ADB, *a], capture_output=True, text=True, timeout=timeout, stdin=subprocess.DEVNULL)
    return r.stdout + r.stderr


def shot(name):
    png = screencap()
    with open(f"{OUT}/{name}.png", "wb") as f:
        f.write(png)
    if os.environ.get("KS_AUDIT"):
        audit(name)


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


def arrow_visible(xy):
    """The card's Next button is in the tree even while hidden, so look for its orange face (#FF9F43) instead."""
    if not xy:
        return False
    png = screencap()
    try:
        im = Image.open(io.BytesIO(png)).convert("RGB")
    except Exception:
        return False
    x0, y0 = xy
    hits = 0
    for dx in range(-40, 41, 8):
        for dy in range(-40, 41, 8):
            x, y = x0 + dx, y0 + dy
            if 0 <= x < im.width and 0 <= y < im.height:
                r, g, b = im.getpixel((x, y))
                if r > 225 and 130 < g < 185 and b < 100:
                    hits += 1
    return hits >= 6


def pack_version():
    index = adb("shell", "cat", f"/data/data/{PKG}/files/packs/index.json")
    found = re.search(r'"pack_version"\s*:\s*(\d+)', index)
    return found.group(1) if found else "none"


def texts():
    return [t for t, _, _ in nodes() if t]


emu = subprocess.Popen([EMU, "-avd", AVD, "-no-window", "-no-audio", "-no-snapshot", "-no-boot-anim", *PCAP],
                       stdin=subprocess.DEVNULL, stdout=open(f"{OUT}/emulator.log", "w"), stderr=subprocess.STDOUT)
try:
    adb("wait-for-device", timeout=180)
    for _ in range(120):
        if adb("shell", "getprop", "sys.boot_completed").strip() == "1":
            break
        time.sleep(2)
    print("root:", adb("root").strip()[:80])
    time.sleep(3)
    adb("wait-for-device", timeout=60)
    adb("shell", "settings", "put", "global", "auto_time", "0")
    for s in ("window_animation_scale", "transition_animation_scale", "animator_duration_scale"):
        adb("shell", "settings", "put", "global", s, "0")
    if os.environ.get("KS_WM_SIZE"):
        adb("shell", "wm", "size", os.environ["KS_WM_SIZE"])
    if os.environ.get("KS_WM_DENSITY"):
        adb("shell", "wm", "density", os.environ["KS_WM_DENSITY"])
    if os.environ.get("KS_USER_ROTATION"):  # 1 = turned a quarter: a tablet held upright
        adb("shell", "settings", "put", "system", "accelerometer_rotation", "0")
        adb("shell", "settings", "put", "system", "user_rotation", os.environ["KS_USER_ROTATION"])
    print("screen:", adb("shell", "wm", "size").strip().replace("\n", " "), adb("shell", "wm", "density").strip().replace("\n", " "))
    adb("uninstall", PKG)
    print("install:", adb("install", "-r", APK, timeout=300).strip().splitlines()[-1])
    adb("logcat", "-b", "crash", "-c")
    base = dt.date.today()
    first_pid = None
    for day in range(DAYS):
        d = base + dt.timedelta(days=day)
        adb("shell", "date", d.strftime("%m%d") + "1200" + d.strftime("%Y") + ".00")
        print(f"\n== day {day}: device date", adb("shell", "date").strip())
        if SOAK and day:
            home = find("Home")
            if home:
                tap(home)
                time.sleep(3)
            adb("shell", "input", "keyevent", "3")
            time.sleep(2)
        else:
            adb("shell", "am", "force-stop", PKG)
        if os.environ.get("KS_UPDATE_APK") and day == int(os.environ.get("KS_UPDATE_DAY", "1")):
            print("update:", adb("install", "-r", os.environ["KS_UPDATE_APK"], timeout=300).strip().splitlines()[-1],
                  adb("shell", "dumpsys", "package", PKG, "|", "grep", "versionName").strip())
        if day == OFFLINE_FROM:
            adb("shell", "cmd", "connectivity", "airplane-mode", "enable")
            time.sleep(3)
            print("airplane mode:", adb("shell", "cmd", "connectivity", "airplane-mode").strip(),
                  "| ping:", adb("shell", "ping", "-c", "1", "-W", "3", "8.8.8.8").strip().splitlines()[-1][:80])
        adb("shell", "monkey", "-p", PKG, "-c", "android.intent.category.LAUNCHER", "1")
        time.sleep(7)
        if day == 0 and ONLINE_S:
            time.sleep(ONLINE_S)
            print("installed:", adb("shell", "find", f"/data/data/{PKG}/files", "-name", "*.json").strip())
        if day and STAY_S and not 0 <= OFFLINE_FROM <= day:
            time.sleep(STAY_S)
        if HOLD_FLAG or STAY_S or WALK_DAYS:
            print(f"pack version on day {day}: {pack_version()}", flush=True)
        if day == 0 and HOLD_FLAG:
            open(f"{OUT}/ready", "w").close()
            limit = time.time() + HOLD_S
            while not os.path.exists(HOLD_FLAG):
                if time.time() > limit:
                    raise SystemExit(f"FAIL: no {HOLD_FLAG} after {HOLD_S} s")
                time.sleep(5)
        if day < FIRST or (WALK_DAYS and day not in WALK_DAYS):
            continue
        shot(f"d{day}_00_home")
        gift = find("Today's story")
        print("gift:", gift)
        if not gift:
            problems.append(f"day {day}: no gift on Home")
            continue
        tap(gift)
        page = 0
        while page < 16:
            page += 1
            t0 = time.time()
            nxt, end = None, False
            mid_done = False
            while time.time() - t0 < PAGE_S:
                time.sleep(2)
                if not mid_done and time.time() - t0 > 19:
                    shot(f"d{day}_{page:02d}a_help")  # the auto help (16 s) is under way
                    mid_done = True
                end = find("The End") is not None or find("Read again") is not None
                xy = find("Next page")
                if end:
                    break
                if arrow_visible(xy):
                    nxt = xy
                    break
            card = [t for t in texts() if len(t) > 25][:2]
            shot(f"d{day}_{page:02d}b_after")
            print(f"page {page}: {round(time.time() - t0)} s, arrow={'yes' if nxt else 'no'}, end={end}, text={card}")
            if end or not nxt:
                if not end:
                    print(f"  stuck: no arrow after {PAGE_S} s; buttons:", [d_ for _, d_, _ in nodes() if d_])
                    problems.append(f"day {day} page {page}: stuck")
                break
            tap(nxt)
            time.sleep(2)
        if SOAK:
            pid = adb("shell", "pidof", PKG).strip()
            mem = adb("shell", "dumpsys", "meminfo", PKG)
            row = {k: int(v) // 1024 for k, v in re.findall(r"^\s*(Java Heap|Native Heap|Graphics|TOTAL PSS):\s+(\d+)", mem, re.M)}
            print(f"memory after day {day}: pid {pid} MB {row}", flush=True)
            first_pid = first_pid or pid
            if pid != first_pid:
                problems.append(f"day {day}: the app process changed ({first_pid} -> {pid or 'none'})")
    missed = sorted(d for d in WALK_DAYS if not FIRST <= d < DAYS)
    if missed:
        problems.append(f"days {missed} were not walked: DAYS is {DAYS}")
    problems.remove("the walk did not finish")
    crash = adb("logcat", "-b", "crash", "-d").strip()
    print("\ncrash buffer:", crash[:3000] or "empty")
    if crash:
        problems.append("crash buffer not empty")
finally:
    adb("shell", "wm", "size", "reset")
    adb("shell", "wm", "density", "reset")
    adb("shell", "settings", "put", "global", "auto_time", "1")
    if OFFLINE_FROM >= 0:  # the AVD keeps this setting after a power-off: the next user of the emulator would be offline
        adb("shell", "cmd", "connectivity", "airplane-mode", "disable")
        time.sleep(3)
        print("airplane mode after the walk:", adb("shell", "cmd", "connectivity", "airplane-mode").strip())
    adb("emu", "kill")
    try:
        emu.wait(timeout=60)
    except Exception:
        emu.kill()
if problems:
    print("FAIL:", "; ".join(problems))
sys.exit(1 if problems else 0)
