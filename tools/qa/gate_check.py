#!/usr/bin/env python3
"""Giggle Hollow grown-up gate check on the tablet emulator (task 1985): the hold, the question with the soft keyboard
up, a wrong and a right answer, Settings, About, a licence page and Back all the way to Home.
usage: python3 gate_check.py APK OUTDIR [AVD]
KS_WM_SIZE ("WxH" pixels) and KS_WM_DENSITY (dpi) make the emulator another screen (phones, task 1987); both are reset."""
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from touch_audit import audit  # noqa: E402

SDK = os.path.expanduser("~/Android/Sdk")
ADB, EMU = f"{SDK}/platform-tools/adb", f"{SDK}/emulator/emulator"
PKG = "com.code7.kidsstories"
GATE = "Grown-ups: hold for 3 seconds"
NOWHERE = [0, 0, 0, 0]
results = []


def adb(*a, timeout=120):
    r = subprocess.run([ADB, *a], capture_output=True, text=True, timeout=timeout, stdin=subprocess.DEVNULL)
    return r.stdout + r.stderr


def shot(out, name):
    png = subprocess.run([ADB, "exec-out", "screencap", "-p"], capture_output=True, stdin=subprocess.DEVNULL,
                         timeout=60).stdout
    with open(f"{out}/{name}.png", "wb") as f:
        f.write(png)
    if os.environ.get("KS_AUDIT"):
        audit(name)


def nodes():
    """(text or description, bounds) of every node on screen."""
    adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
    xml = adb("shell", "cat", "/sdcard/ui.xml")
    try:
        root = ET.fromstring(xml[xml.find("<?xml"):])
    except ET.ParseError:
        return []
    out = []
    for n in root.iter("node"):
        b = [int(v) for v in re.findall(r"\d+", n.get("bounds", ""))]
        if len(b) == 4:
            out.append((n.get("text") or n.get("content-desc") or "", b))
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


def question():
    """(answer, text) of the question on screen, or None."""
    for t, _ in nodes():
        m = re.search(r"what is (\d+) × (\d+)", t)
        if m:
            return int(m[1]) * int(m[2]), t
    return None


def keyboard_top():
    """The y where the soft keyboard starts, or None when it is hidden."""
    if "mInputShown=true" not in adb("shell", "dumpsys", "input_method"):
        return None
    m = re.search(r"type=ime[^\n]*?frame=\[\d+,(\d+)\]", adb("shell", "dumpsys", "window"))
    return int(m[1]) if m else None


def swipe_up():
    """Scrolls the page by dragging up the middle of the screen as it is now (landscape or not): the size is read from
    the screenshot's PNG header."""
    png = subprocess.run([ADB, "exec-out", "screencap", "-p"], capture_output=True, stdin=subprocess.DEVNULL,
                         timeout=60).stdout
    w, h = int.from_bytes(png[16:20], "big"), int.from_bytes(png[20:24], "big")
    adb("shell", "input", "swipe", str(w // 2), str(h * 3 // 4), str(w // 2), str(h // 4), "400")


def check(name, ok, detail=""):
    results.append(ok)
    print(f"{'PASS' if ok else 'FAIL'}  {name}" + (f"  ({detail})" if detail else ""), flush=True)


def walk(apk, out):
    adb("uninstall", PKG)
    print("install:", adb("install", "-r", apk, timeout=300).strip().splitlines()[-1])
    adb("shell", "settings", "put", "secure", "show_ime_with_hard_keyboard", "1")
    adb("logcat", "-b", "crash", "-c")
    adb("shell", "monkey", "-p", PKG, "-c", "android.intent.category.LAUNCHER", "1")
    time.sleep(8)
    lock = find(GATE)
    check("Home shows the lock", lock is not None)
    if not lock:
        shot(out, "no_lock")
        return
    tap(lock, 1500)
    check("a 1.5 s hold does nothing", question() is None)
    tap(lock, 3700)
    time.sleep(1.5)
    q = question()
    shot(out, "1_question")
    check("a 3 s hold asks the question", q is not None, q and q[1])
    if not q:
        return
    top, buttons = keyboard_top(), [find("Cancel"), find("Check")]
    check("the keyboard is up", top is not None, f"top {top}")
    check("Cancel and Check are above the keyboard", all(b and (top is None or b[3] <= top) for b in buttons),
          f"{buttons} keyboard {top}")
    adb("shell", "input", "text", "1")
    if find("Check"):
        tap(find("Check"))
    else:  # a phone held sideways: the buttons are under the keyboard (task 1987), so use the keyboard's own done key
        adb("shell", "input", "keyevent", "KEYCODE_ENTER")
        time.sleep(1.5)
    q2 = question()
    check("a wrong answer gives a new question", q2 is not None and q2[1] != q[1], q2 and q2[1])
    shot(out, "2_wrong")
    if find("Cancel"):
        tap(find("Cancel"))
    else:
        for _ in range(3):
            if question() is None:
                break
            adb("shell", "input", "keyevent", "KEYCODE_BACK")
            time.sleep(1.5)
    check("Cancel closes it", question() is None and find(GATE) is not None)
    tap(lock, 3700)
    time.sleep(1.5)
    q = question()
    adb("shell", "input", "text", str(q[0] if q else 0))
    adb("shell", "input", "keyevent", "KEYCODE_ENTER")
    time.sleep(2)
    shot(out, "3_settings")
    # Settings has the download controls (task 1961) and "Add a story pack" (task 1974), so About can be
    # below the fold: scroll for it.
    about = find("About")
    for _ in range(8):
        if about:
            break
        swipe_up()
        time.sleep(1)
        about = find("About")
    check("the right answer opens Settings", about is not None)
    if not about:
        return
    tap(about)
    shot(out, "4_about")
    page = find("Apache License 2.0")
    for _ in range(4):
        if page:
            break
        swipe_up()
        time.sleep(1)
        page = find("Apache License 2.0")
    version = re.search(r"versionName=(\S+)", adb("shell", "dumpsys", "package", PKG))
    check("About opens, with a licence button", page is not None, f"app {version and version[1]}")
    if page:
        tap(page)
        shot(out, "5_licence")
        check("the licence text shows", any("TERMS AND CONDITIONS" in t for t, _ in nodes()))
        tap(find("Back") or NOWHERE)
        check("Back from the licence is About", find("Version") is not None or find("Credits") is not None)
    tap(find("Back") or NOWHERE)
    shot(out, "6_back_from_about")
    # Settings opens at the top again, where its title is (a small screen may not show "Download stories" there).
    check("Back from About is Settings", find("Grown-ups") is not None and find("Credits") is None)
    tap(find("Back") or NOWHERE)
    check("Back from Settings is Home", find(GATE) is not None)
    crash = adb("logcat", "-b", "crash", "-d").strip()
    check("no crash", not crash, crash[:1500])


def main():
    apk, out = sys.argv[1], sys.argv[2]
    avd = sys.argv[3] if len(sys.argv) > 3 else "tu_tablet35"
    os.makedirs(out, exist_ok=True)
    emu = subprocess.Popen([EMU, "-avd", avd, "-no-window", "-no-audio", "-no-snapshot", "-no-boot-anim"],
                           stdin=subprocess.DEVNULL, stdout=open(f"{out}/emulator.log", "w"), stderr=subprocess.STDOUT)
    done = False
    try:
        adb("wait-for-device", timeout=180)
        for _ in range(120):
            if adb("shell", "getprop", "sys.boot_completed").strip() == "1":
                break
            time.sleep(2)
        time.sleep(5)
        if os.environ.get("KS_WM_SIZE"):
            adb("shell", "wm", "size", os.environ["KS_WM_SIZE"])
        if os.environ.get("KS_WM_DENSITY"):
            adb("shell", "wm", "density", os.environ["KS_WM_DENSITY"])
        if os.environ.get("KS_USER_ROTATION"):
            adb("shell", "settings", "put", "system", "accelerometer_rotation", "0")
            adb("shell", "settings", "put", "system", "user_rotation", os.environ["KS_USER_ROTATION"])
        walk(apk, out)
        done = True
    finally:
        adb("shell", "wm", "size", "reset")
        adb("shell", "wm", "density", "reset")
        adb("emu", "kill")
        try:
            emu.wait(timeout=60)
        except subprocess.TimeoutExpired:
            emu.kill()
    print(f"{sum(results)}/{len(results)} checks passed")
    sys.exit(0 if done and results and all(results) else 1)


if __name__ == "__main__":
    main()
