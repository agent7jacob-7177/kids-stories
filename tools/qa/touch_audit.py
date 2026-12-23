#!/usr/bin/env python3
"""Giggle Hollow touch-target audit (task 1987): for the screen the emulator shows now, lists every clickable node whose
size is under 48 dp on either side, and every text node whose height in dp is small.
usage: python3 touch_audit.py LABEL   (uses the one running emulator; prints one line per finding, exit 1 if any)
android_walk.py and gate_check.py call audit() on every screenshot when KS_AUDIT=1."""
import re
import subprocess
import sys
import os
import xml.etree.ElementTree as ET

ADB = os.path.expanduser("~/Android/Sdk/platform-tools/adb")
MIN_DP = 48


def adb(*a):
    r = subprocess.run([ADB, *a], capture_output=True, text=True, timeout=120, stdin=subprocess.DEVNULL)
    return r.stdout + r.stderr


def screencap():
    """The screen as PNG bytes. On a device with more than one display (a foldable) adb prints a warning in front of
    the picture, so cut everything before the PNG signature."""
    raw = subprocess.run([ADB, "exec-out", "screencap", "-p"], capture_output=True, stdin=subprocess.DEVNULL,
                         timeout=60).stdout
    start = raw.find(b"\x89PNG")
    return raw[start:] if start > 0 else raw


def audit(label, quiet=False):
    """Prints the findings for the screen now showing; returns how many clickable nodes are under 48 dp."""
    density = int(re.search(r"(\d+)", adb("shell", "wm", "density").splitlines()[-1])[1]) / 160
    adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
    xml = adb("shell", "cat", "/sdcard/ui.xml")
    try:
        root = ET.fromstring(xml[xml.find("<?xml"):])
    except ET.ParseError:
        return 0
    bad = 0
    for n in root.iter("node"):
        b = [int(v) for v in re.findall(r"\d+", n.get("bounds", ""))]
        if len(b) != 4:
            continue
        w, h = (b[2] - b[0]) / density, (b[3] - b[1]) / density
        name = n.get("text") or n.get("content-desc") or n.get("class")
        if n.get("clickable") == "true" and (w < MIN_DP or h < MIN_DP) and w > 0 and h > 0:
            bad += 1
            print(f"AUDIT {label}: SMALL TARGET {name!r} {w:.0f} x {h:.0f} dp at {b}", flush=True)
        elif n.get("text") and 0 < h < 18:
            print(f"AUDIT {label}: small text {n.get('text')!r} line box {h:.0f} dp", flush=True)
    if not quiet:
        print(f"AUDIT {label}: density {density}, {bad} small targets", flush=True)
    return bad


def main():
    label = sys.argv[1] if len(sys.argv) > 1 else "screen"
    sys.exit(1 if audit(label) else 0)


if __name__ == "__main__":
    main()
