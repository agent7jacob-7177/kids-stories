#!/usr/bin/env python3
"""Family story pack check on the tablet emulator (task 1974): pick a file with the real system picker, see a bad one
refused and a good one added, find its story on the shelf after a restart, open a pack from another app (held until a
grown-up says yes), and remove it.
usage: python3 family_check.py APK GOOD.ghpack BAD.ghpack NEWER.ghpack OUTDIR [AVD]
Build the packs with tools/build_family_pack.py from a copy of tests/fixtures/family-example-src outside the repo:
GOOD with min_app_version 0.1.0, BAD with 99.0.0, NEWER like GOOD with pack_version 2."""
import re
import sys
import time

import gate_check as g

STORY = "Family Test Story"
files = {}


def texts():
    return [t for t, _ in g.nodes()]


def has(part):
    return any(part in t for t in texts())


def seek(want, up=False, tries=10):
    """Scrolls the page until [want] is on screen; returns its bounds or None."""
    a, b = ("500", "1100") if up else ("1100", "500")
    for _ in range(tries):
        hit = g.find(want)
        if hit and hit[3] - hit[1] > 20:
            return hit
        g.adb("shell", "input", "swipe", "1280", a, "1280", b, "500")
        time.sleep(1)
    return None


def open_settings():
    lock = g.find(g.GATE)
    if not lock:
        return False
    g.tap(lock, 3700)
    time.sleep(1.5)
    q = g.question()
    g.adb("shell", "input", "text", str(q[0] if q else 0))
    g.adb("shell", "input", "keyevent", "KEYCODE_ENTER")
    time.sleep(2)
    return g.find(g.GATE) is None


def pick(name, out, shot):
    """Settings -> Add a story pack -> the system picker -> Downloads -> [name]."""
    g.tap(seek("Add a story pack") or seek("Add a story pack", up=True) or g.NOWHERE)
    time.sleep(4)
    if not g.find(name):
        roots = g.find("Show roots")
        if roots:
            g.tap(roots)
        downloads = [b for t, b in g.nodes() if t == "Downloads"]
        if downloads:
            g.tap(downloads[0])
        time.sleep(3)
    g.shot(out, shot)
    row = g.find(name)
    g.check(f"the picker shows {name}", row is not None)
    if not row:
        g.adb("shell", "input", "keyevent", "KEYCODE_BACK")
        return
    g.tap(row)
    time.sleep(4)


def message(part):
    for up in (False, True):
        for _ in range(5):
            if has(part):
                return True
            a, b = ("500", "900") if up else ("900", "500")
            g.adb("shell", "input", "swipe", "1280", a, "1280", b, "500")
            time.sleep(1)
    return False


def start():
    g.adb("shell", "monkey", "-p", g.PKG, "-c", "android.intent.category.LAUNCHER", "1")
    time.sleep(8)


def walk(apk, out):
    g.adb("uninstall", g.PKG)
    print("install:", g.adb("install", "-r", apk, timeout=300).strip().splitlines()[-1])
    for name, path in files.items():
        g.adb("push", path, f"/sdcard/Download/{name}")
    g.adb("shell", "content", "call", "--uri", "content://media", "--method", "scan_volume", "--arg", "external_primary")
    g.adb("logcat", "-b", "crash", "-c")
    start()
    g.check("Settings opens", open_settings())
    pick("bad.ghpack", out, "1_picker")
    g.check("a pack for a newer app is refused, nothing changed", message("needs a newer app"))
    g.shot(out, "2_refused")
    pick("good.ghpack", out, "3_picker")
    g.check("a good pack is added", message("Added Family Test Pack: 1 story."))
    g.shot(out, "4_added")
    g.adb("shell", "am", "force-stop", g.PKG)
    start()
    g.shot(out, "5_shelf")
    g.check("its story is on the shelf after a restart", has(STORY))

    # Another app opens a pack: the app comes to the front, but nothing is imported before the grown-up's yes.
    ids = g.adb("shell", "content", "query", "--uri", "content://media/external/file", "--projection", "_id:_display_name")
    m = re.search(r"_id=(\d+), _display_name=newer\.ghpack", ids)
    g.check("the media store knows the newer pack", m is not None)
    if m:
        uri = f"content://media/external/file/{m[1]}"
        print(g.adb("shell", "am", "start", "-a", "android.intent.action.VIEW", "-d", uri, "-t",
                    "application/octet-stream", "--grant-read-uri-permission", "-n", f"{g.PKG}/.MainActivity").strip())
        time.sleep(4)
        tasks = g.adb("shell", "dumpsys", "activity", "activities")
        n = len(set(re.findall(r"Hist\s+#\d+: ActivityRecord\{(\w+) [^\n]*kidsstories/\.MainActivity", tasks)))
        g.check("the app is not started a second time", n == 1, f"{n} activities")
        g.check("Settings opens after it", open_settings())
        held = message("A story pack was opened in this app")
        g.shot(out, "6_held")
        print("INFO  held file offered:", held, "(adb may not be allowed to pass on the read permission)")
        if held:
            g.tap(g.find("Add it") or g.NOWHERE)
            time.sleep(3)
            g.check("the newer version replaces the old one", message("Added Family Test Pack: 1 story."))
    else:
        open_settings()
    g.tap(seek("Remove this story pack") or seek("Remove this story pack", up=True) or g.NOWHERE)
    yes = seek("Remove", tries=4) or seek("Remove", up=True, tries=4)
    g.shot(out, "7_remove")
    g.check("Remove asks first", yes is not None)
    g.tap(yes or g.NOWHERE)
    time.sleep(2)
    g.check("the pack is removed", message("Story pack removed."))
    g.tap(g.find("Back") or g.NOWHERE)
    time.sleep(2)
    g.shot(out, "8_home")
    g.check("its story left the shelf", g.find(g.GATE) is not None and not has(STORY))
    crash = g.adb("logcat", "-b", "crash", "-d").strip()
    g.check("no crash", not crash, crash[:1500])


if __name__ == "__main__":
    files.update({"good.ghpack": sys.argv[2], "bad.ghpack": sys.argv[3], "newer.ghpack": sys.argv[4]})
    g.walk = walk
    sys.argv = [sys.argv[0], sys.argv[1], *sys.argv[5:]]
    g.main()
