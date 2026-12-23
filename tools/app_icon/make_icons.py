"""The app icon (Fern's giggle, Jacob's pick of 2026-12-23, task 2243): one drawing, every file the apps and stores need.

usage: uvx --with cairosvg --with pillow python tools/app_icon/make_icons.py
Writes the Android vector drawables, the iOS icon and launch logo, docs/store/art/play-icon-512.png and
docs/design/logo/icon.svg. Coordinates are a 512x512 icon; the drawing runs past its edges for Android's moving mask.
"""
import io
import math
import pathlib

import cairosvg
from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parents[2]
LINE, GREEN, PAPER, WHITE = "#23401F", "#66BB4A", "#FFFBEF", "#FFFFFF"


def circle(x, y, r):
    return f"M{x - r},{y}a{r},{r} 0 1,1 {2 * r},0a{r},{r} 0 1,1 {-2 * r},0Z"


def ellipse(x, y, rx, ry):
    return f"M{x - rx},{y}a{rx},{ry} 0 1,1 {2 * rx},0a{rx},{ry} 0 1,1 {-2 * rx},0Z"


def head(top, side):
    """The dome of the head; it leaves the icon at the bottom and both sides."""
    return (f"M-60,660C-60,520 -40,{side + 40} -20,{side}C16,{side - 150} 136,{top} 256,{top}"
            f"C376,{top} 496,{side - 150} 532,{side}C552,{side + 40} 572,520 572,660Z")


MOUTH = "M142,306Q256,344 370,306C368,412 326,456 256,456C186,456 144,412 142,306Z"
SMILES = ("M124,184Q158,112 192,184", "M320,184Q354,112 388,184")

BACKGROUND = [dict(d="M-140,-140H652V652H-140Z", fill="#FFD54A"), dict(d=circle(256, 250, 236), fill="#FFE58A")]
FACE = [
    dict(d=circle(158, 180, 90), fill="#2B1E10", alpha=.14), dict(d=circle(354, 180, 90), fill="#2B1E10", alpha=.14),
    dict(d=head(184, 366), fill="#2B1E10", alpha=.14),
    dict(d=circle(158, 168, 97), fill=PAPER), dict(d=circle(354, 168, 97), fill=PAPER), dict(d=head(168, 350), fill=PAPER),
    dict(d="M210,86Q256,150 302,86V190H210Z", fill=PAPER),
    dict(d=circle(158, 168, 84), fill=GREEN), dict(d=circle(354, 168, 84), fill=GREEN), dict(d=head(181, 366), fill=GREEN),
    dict(d=circle(158, 166, 61), fill=WHITE), dict(d=circle(354, 166, 61), fill=WHITE),
    dict(d=SMILES[0], stroke=LINE, width=20), dict(d=SMILES[1], stroke=LINE, width=20),
    dict(d=ellipse(78, 310, 35, 23), fill="#FF9A8B"), dict(d=ellipse(434, 310, 35, 23), fill="#FF9A8B"),
    dict(d=circle(236, 264, 8), fill=LINE), dict(d=circle(276, 264, 8), fill=LINE),
    dict(d=MOUTH, fill="#8A2636"), dict(d="M172,418Q256,346 340,418Q308,456 256,456Q204,456 172,418Z", fill="#FF8FA3"),
    dict(d=MOUTH, stroke=LINE, width=15),
]
# Themed icons (Android 13) use the shape only: the closed eyes and the laugh are holes in it.
def smile_hole(cx, w=24):
    """The outline of a thick round-ended smile line, as a closed path."""
    pts = [((1 - t) ** 2 * (cx - 34) + 2 * t * (1 - t) * cx + t * t * (cx + 34), (1 - t) ** 2 * 166 + 2 * t * (1 - t) * 86 + t * t * 166)
           for t in (k / 16 for k in range(17))]
    up, down = [], []
    for k, (x, y) in enumerate(pts):
        (ax, ay), (bx, by) = pts[max(k - 1, 0)], pts[min(k + 1, 16)]
        n = math.hypot(bx - ax, by - ay)
        nx, ny = (by - ay) / n * w / 2, -(bx - ax) / n * w / 2
        up.append(f"{x + nx:.1f},{y + ny:.1f}")
        down.append(f"{x - nx:.1f},{y - ny:.1f}")
    return f"M{'L'.join(up)}A{w / 2},{w / 2} 0 0,1 {down[-1]}L{'L'.join(down[-2::-1])}A{w / 2},{w / 2} 0 0,1 {up[0]}Z"


MONO = [dict(d=circle(158, 168, 84) + smile_hole(158), fill=WHITE, evenodd=True),
        dict(d=circle(354, 168, 84) + smile_hole(354), fill=WHITE, evenodd=True),
        dict(d=head(181, 366) + MOUTH, fill=WHITE, evenodd=True)]


def svg(shapes, clip=False):
    out = ""
    for s in shapes:
        out += (f'<path d="{s["d"]}" fill="{s.get("fill", "none")}"' + (f' fill-opacity="{s["alpha"]}"' if "alpha" in s else "")
                + (' fill-rule="evenodd"' if s.get("evenodd") else "")
                + (f' stroke="{s["stroke"]}" stroke-width="{s["width"]}" stroke-linecap="round" stroke-linejoin="round"' if "stroke" in s else "")
                + "/>\n")
    if clip:
        out = f'<defs><clipPath id="c"><circle cx="256" cy="256" r="256"/></clipPath></defs><g clip-path="url(#c)">\n{out}</g>\n'
    return f'<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512" viewBox="0 0 512 512">\n{out}</svg>\n'


def vector(shapes, note, circle_clip=False):
    """An adaptive icon layer: 108 dp, of which the middle 72 dp show the 512x512 icon."""
    s = f"{72 / 512:.6f}"
    out = ""
    for p in shapes:
        a = [f'android:pathData="{p["d"]}"']
        if "fill" in p:
            a.insert(0, f'android:fillColor="{p["fill"]}"')
        if "alpha" in p:
            a.append(f'android:fillAlpha="{p["alpha"]}"')
        if p.get("evenodd"):
            a.append('android:fillType="evenOdd"')
        if "stroke" in p:
            a += [f'android:strokeColor="{p["stroke"]}"', f'android:strokeWidth="{p["width"]}"',
                  'android:strokeLineCap="round"', 'android:strokeLineJoin="round"']
        out += "        <path\n            " + "\n            ".join(a) + " />\n"
    if circle_clip:
        out = f'        <clip-path android:pathData="{circle(256, 256, 256)}" />\n' + out
    return f"""<?xml version="1.0" encoding="utf-8"?>
<!-- {note} Generated by tools/app_icon/make_icons.py: do not edit. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <group
        android:scaleX="{s}"
        android:scaleY="{s}"
        android:translateX="18"
        android:translateY="18">
{out}    </group>
</vector>
"""


def png(shapes, px, clip=False):
    return Image.open(io.BytesIO(cairosvg.svg2png(bytestring=svg(shapes, clip).encode(), output_width=px, output_height=px)))


def main():
    res = ROOT / "app/src/main/res/drawable"
    (res / "ic_launcher_background.xml").write_text(vector(BACKGROUND, "App icon, back layer."))
    (res / "ic_launcher_foreground.xml").write_text(vector(FACE, "App icon, front layer: Fern laughing."))
    (res / "ic_launcher_monochrome.xml").write_text(vector(MONO, "App icon for themed icons."))
    (res / "ic_splash.xml").write_text(vector(BACKGROUND + FACE, "Start screen: the icon as a round badge.", circle_clip=True))
    (ROOT / "docs/design/logo/icon.svg").write_text(svg(BACKGROUND + FACE))
    assets = ROOT / "iosApp/iosApp/Assets.xcassets"
    # Apple refuses an icon with transparency, so RGB; the system rounds the corners itself.
    png(BACKGROUND + FACE, 1024).convert("RGB").save(assets / "AppIcon.appiconset/AppIcon-1024.png", optimize=True)
    for scale in (1, 2, 3):
        png(BACKGROUND + FACE, 128 * scale, clip=True).save(assets / f"LaunchLogo.imageset/LaunchLogo@{scale}x.png", optimize=True)
    store = ROOT / "docs/store/art"
    store.mkdir(parents=True, exist_ok=True)
    png(BACKGROUND + FACE, 512).convert("RGBA").save(store / "play-icon-512.png", optimize=True)
    png([dict(d="M0,0H512V512H0Z", fill="#3B4A63")] + MONO, 512).save(ROOT / "docs/design/logo/monochrome.png", optimize=True)
    print("ok")


if __name__ == "__main__":
    main()
