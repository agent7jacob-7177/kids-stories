"""The camera entries of the Android manifest that no screen test would miss (task 1979)."""

import xml.etree.ElementTree as ET
from pathlib import Path

A = "{http://schemas.android.com/apk/res/android}"
ROOT = ET.parse(Path(__file__).parents[1] / "app/src/main/AndroidManifest.xml").getroot()


def test_large_screens_do_not_restart_the_app_when_the_camera_opens():
    # Android reads these only from <application>; without them the restart turns the camera off at once.
    values = {p.get(A + "name"): p.get(A + "value") for p in ROOT.findall("application/property")}
    assert values["android.window.PROPERTY_CAMERA_COMPAT_ALLOW_FORCE_ROTATION"] == "false"
    assert values["android.window.PROPERTY_CAMERA_COMPAT_ALLOW_REFRESH"] == "false"


def test_devices_without_a_camera_still_get_the_app():
    needed = {f.get(A + "name"): f.get(A + "required") for f in ROOT.findall("uses-feature")}
    assert needed["android.hardware.camera"] == "false"
    assert needed["android.hardware.camera.autofocus"] == "false"
