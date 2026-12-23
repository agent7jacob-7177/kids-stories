#!/usr/bin/env python3
"""Frame times and memory of one or more release APKs on the tablet emulator, same scenes, same steps (task 1966).

usage: python3 perf_compare.py OUT.json LABEL=APK [LABEL=APK ...]      (hold the emulator lease first: desk-lease)
For each APK: install fresh, launch on days 0 to 2 (the app unlocks one bundled story a day, see docs/QA.md), and on
each day open the gift and measure the story's first page: wait 3 s, `dumpsys gfxinfo` reset, tap the first friend
three times and then leave the scene alone for 22 s (the idle moves and the auto help run), read `dumpsys gfxinfo`
(frames, janky frames, 50th/90th/95th/99th percentile frame time) and `dumpsys meminfo` (PSS, graphics, native, java).
The scene is named by the first card text. The numbers are an emulator's (software GL on a PC): compare builds with
each other, never with a tablet. Needs the Android SDK, as android_walk.py does.
"""
import datetime as dt
import json
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

SDK = os.path.expanduser("~/Android/Sdk")
ADB, EMU = f"{SDK}/platform-tools/adb", f"{SDK}/emulator/emulator"
PKG = "com.code7.kidsstories"
AVD = os.environ.get("KS_AVD", "tu_tablet35")
OUT = sys.argv[1]
APKS = [a.split("=", 1) for a in sys.argv[2:]]
STAGE_W, STAGE_H = 1180, 820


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
                out.append((n.get("text", ""), ((b[0] + b[2]) // 2, (b[1] + b[3]) // 2)))
    except ET.ParseError:
        pass
    return out


def tap(x, y):
    adb("shell", "input", "tap", str(int(x)), str(int(y)))


def stage_point(sx, sy):
    """Screen pixels of a stage point (the stage is scaled to fit and centred; layers are drawn at 1.04)."""
    m = re.search(r"(\d+)x(\d+)", adb("shell", "wm", "size").splitlines()[-1])
    w, h = int(m[1]), int(m[2])
    if h > w:
        w, h = h, w
    k = min(w / STAGE_W, h / STAGE_H)
    ox, oy = (w - STAGE_W * k) / 2, (h - STAGE_H * k) / 2
    return ox + (STAGE_W / 2 + (sx - STAGE_W / 2) * 1.04) * k, oy + (STAGE_H / 2 + (sy - STAGE_H / 2) * 1.04) * k


def gfx():
    t = adb("shell", "dumpsys", "gfxinfo", PKG)
    g = lambda pat: (re.search(pat, t) or [None, None])[1]
    return {
        "frames": int(g(r"Total frames rendered: (\d+)") or 0),
        "janky": int(g(r"Janky frames: (\d+)") or 0),
        "p50_ms": int(g(r"50th percentile: (\d+)ms") or 0),
        "p90_ms": int(g(r"90th percentile: (\d+)ms") or 0),
        "p95_ms": int(g(r"95th percentile: (\d+)ms") or 0),
        "p99_ms": int(g(r"99th percentile: (\d+)ms") or 0),
    }


def mem():
    t = adb("shell", "dumpsys", "meminfo", PKG)
    g = lambda pat: int((re.search(pat, t) or [0, 0])[1])
    return {
        "total_pss_kb": g(r"TOTAL PSS:\s+(\d+)") or g(r"TOTAL\s+(\d+)"),
        "java_heap_kb": g(r"Java Heap:\s+(\d+)"),
        "native_heap_kb": g(r"Native Heap:\s+(\d+)"),
        "graphics_kb": g(r"Graphics:\s+(\d+)"),
    }


emu = subprocess.Popen([EMU, "-avd", AVD, "-no-window", "-no-audio", "-no-snapshot", "-no-boot-anim"],
                       stdin=subprocess.DEVNULL, stdout=subprocess.DEVNULL, stderr=subprocess.STDOUT)
results = []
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
    adb("shell", "wm", "size", "reset")  # another walk may have left a phone-sized override on the AVD
    adb("shell", "wm", "density", "reset")
    print("screen:", adb("shell", "wm", "size").strip().replace("\n", " "), adb("shell", "wm", "density").strip().replace("\n", " "))
    for label, apk in APKS:
        adb("uninstall", PKG)
        print(label, "install:", adb("install", "-r", apk, timeout=300).strip().splitlines()[-1])
        base = dt.date.today()
        for day in range(3):  # Build 3 has a third (family) story first; only Bo's and Pip's pages are measured
            d = base + dt.timedelta(days=day)
            adb("shell", "date", d.strftime("%m%d") + "1200" + d.strftime("%Y") + ".00")
            adb("shell", "am", "force-stop", PKG)
            adb("shell", "monkey", "-p", PKG, "-c", "android.intent.category.LAUNCHER", "1")
            time.sleep(7)
            gift = next((xy for t, xy in nodes() if t == "Today's story"), None)
            if not gift:
                print(label, f"day {day}: no gift")
                continue
            tap(*gift)
            time.sleep(4)
            if any(t == "Today's story" for t, _ in nodes()):  # still on Home: tap the present itself
                tap(gift[0], gift[1] - 260)
                time.sleep(5)
            card = next((t for t, _ in nodes() if len(t) > 25), "")
            scene = "forest sunset (Bo p1)" if "Bo" in card else "pond day (Pip p1)" if "Pip" in card else card[:30]
            if "Bo" not in card and "Pip" not in card:
                continue
            adb("shell", "dumpsys", "gfxinfo", PKG, "reset")
            fx, fy = stage_point(*(600, 580) if "Bo" in card else (330, 570))  # the friend on `middle` / `left`
            for _ in range(3):
                tap(fx, fy)
                time.sleep(1.2)
            time.sleep(22)
            shot = subprocess.run([ADB, "exec-out", "screencap", "-p"], capture_output=True).stdout
            with open(f"{os.path.splitext(OUT)[0]}-{label}-d{day}.png", "wb") as f:
                f.write(shot)
            r = {"build": label, "day": day, "scene": scene, **gfx(), **mem()}
            print(json.dumps(r))
            results.append(r)
        print(label, "apk bytes:", os.path.getsize(apk))
finally:
    adb("shell", "settings", "put", "global", "auto_time", "1")
    adb("emu", "kill")
    try:
        emu.wait(timeout=60)
    except Exception:
        emu.kill()
with open(OUT, "w") as f:
    json.dump(results, f, indent=1)
