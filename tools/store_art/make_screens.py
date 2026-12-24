#!/usr/bin/env python3
"""Store screenshots, step 2 (task 1991): frame raw captures of the app into the store sizes.

usage: python3 tools/store_art/make_screens.py RAWDIR SET [OUTDIR]
  RAWDIR  a folder of raw captures named like the scenes below (01-pond-help.png ... 05-friends.png), from
          tools/store_art/capture_android.py (Android) or tools/store_art/capture_ipad.sh (iPad simulator, run on a Mac).
          A meta.json beside them (written by capture_android.py) marks an Android capture.
  SET     apple-ipad13 | play-phone | play-tablet7 | play-tablet10 | all (all needs RAWDIR to hold tablet/ and phone/ ... see ALL)
  OUTDIR  default docs/store/art/<SET>/ ; files are NN-name.jpg, 24-bit RGB (JPEG), no alpha, exact size.
Nothing is drawn but the frame: the raw screenshot is cut to the app's stage (the fixed 1180 x 820 picture; this drops the
status bar and any letterbox), a short caption is set in Fredoka over a paper background, and the screen sits large below
it with rounded corners and a soft shadow. No device frame, no badge, no price, no name of a child.
"""
import json
import pathlib
import sys

from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

ROOT = pathlib.Path(__file__).resolve().parents[2]
FONT = ROOT / "shared/src/commonMain/composeResources/font/fredoka_semibold.ttf"
STAGE = (1180, 820)
PAPER = (255, 246, 222)
INK = (47, 93, 39)  # the deep green of the feature graphic

# The five scenes, in store order (06-grownup is still captured but not used: plain, with a row cut off). Captions: 2 to 5 words, American spelling, consistent with docs/store/texts.json
# and CLAIMS.md (every caption restates a claim that CLAIMS.md proves). tests/test_store_screens.py checks them.
# The third field says how a raw screenshot is cut: "stage" = to the fixed 1180 x 820 stage (story pages, which are
# letterboxed with plain bars), "full" = the whole screen (iPad: status bar painted out, home indicator cut) (Home, the friends book and Settings
# fill the screen, and the lock sits beyond the stage on Home).
SCENES = [
    ("01-pond-help", "Find the hiding friend", "stage"),
    ("02-pick-friend", "Pick a friend", "stage"),
    ("03-bedtime", "Sleepy bedtime stories", "stage"),
    ("04-gift", "Open a story each day", "full"),
    ("05-friends", "Meet the animal friends", "full"),
]
IOS_BAR = (16, 54)  # rows of the iPad simulator's status bar text, px at 2x (measured: 24 to 46; the lock starts at 65)
IOS_CUT = (0, 48)  # the home indicator, px at 2x; the status bar is painted out, since a cut would touch the lock
# Store sizes (px) and the layout. Apple: 13-inch iPad landscape 2752 x 2064. Google: any side 320..3840, 16:9 landscape
# for large screens. See docs/store/SOURCES.md.
SETS = {
    "apple-ipad13": (2752, 2064),
    "play-phone": (1920, 1080),
    "play-tablet7": (1920, 1080),
    "play-tablet10": (2560, 1440),
}


def stage_box(w, h):
    """The rectangle the fixed stage fills in a w x h screenshot (scaled to fit and centered)."""
    s = min(w / STAGE[0], h / STAGE[1])
    sw, sh = round(STAGE[0] * s), round(STAGE[1] * s)
    x0, y0 = (w - sw) // 2, (h - sh) // 2
    return x0, y0, x0 + sw, y0 + sh


def clean_gesture_bar(im):
    """Paints out the thin gesture handle Android draws near the bottom edge (a bar about 200 px wide on a tablet, 110 on a
    phone, a different grey or white from what is behind it). Found by looking, in the last 120 rows, for rows where the
    middle pixel differs strongly from the pixels 300 px left and right; its rows are then blended from the row above to
    the row below, over the width where it differs."""
    w, h = im.size
    px = im.load()
    far = round(w * 0.1)
    diff = lambda a, b: sum(abs(p - q) for p, q in zip(a, b))  # noqa: E731
    rows = [y for y in range(h - 120, h)
            if diff(px[w // 2, y], px[w // 2 - far, y]) > 90 and diff(px[w // 2, y], px[w // 2 + far, y]) > 90]
    runs, cur = [], []
    for y in rows:  # contiguous runs of such rows
        if cur and y != cur[-1] + 1:
            runs.append(cur)
            cur = []
        cur.append(y)
    runs.append(cur)
    runs = [r for r in runs if 4 <= len(r) <= 16]  # the handle is 8 to 10 px; taller runs are picture content
    if not runs:
        return im
    rows = runs[-1]  # the one nearest the bottom edge
    top, bot = rows[0] - 1, rows[-1] + 2
    y = rows[len(rows) // 2]
    ref = px[w // 2 - far, y]
    x0 = x1 = w // 2
    while x0 > 0 and diff(px[x0, y], ref) > 40:
        x0 -= 1
    while x1 < w - 1 and diff(px[x1, y], px[w // 2 + far, y]) > 40:
        x1 += 1
    x0, x1 = x0 - 4, x1 + 5
    above, below = im.crop((x0, top - 1, x1, top)), im.crop((x0, bot, x1, bot + 1))
    for yy in range(top, bot):
        im.paste(Image.blend(above, below, (yy - top + 0.5) / (bot - top)), (x0, yy))
    return im


def screen(path, meta, mode):
    im = Image.open(path).convert("RGB")
    if im.height > im.width:  # simctl saves a landscape iPad in portrait pixels
        im = im.rotate(90, expand=True)
    im = clean_gesture_bar(im)
    if mode == "stage":
        return im.crop(stage_box(*im.size))
    if not meta:  # iPad: blend the plain row above the status bar text into the plain row below it
        y0, y1 = IOS_BAR
        above, below = im.crop((0, y0 - 1, im.width, y0)), im.crop((0, y1, im.width, y1 + 1))
        for y in range(y0, y1):
            im.paste(Image.blend(above, below, (y - y0 + 0.5) / (y1 - y0)), (0, y))
    top, bot = (0, 0) if meta else IOS_CUT  # Android: bars are off and the handle painted out
    return im.crop((0, top, im.width, im.height - bot))


def rounded(im, r):
    m = Image.new("L", im.size, 0)
    ImageDraw.Draw(m).rounded_rectangle((0, 0, im.width - 1, im.height - 1), r, fill=255)
    out = Image.new("RGBA", im.size)
    out.paste(im, (0, 0))
    out.putalpha(m)
    return out


def frame(shot, caption, size):
    W, H = size
    bg = Image.new("RGB", size, PAPER)
    band = round(H * 0.15)  # the caption band: well under Google's 20 percent limit for taglines
    margin = round(H * 0.035)
    avail_w, avail_h = W - 2 * margin, H - band - margin
    s = min(avail_w / shot.width, avail_h / shot.height)
    sw, sh = round(shot.width * s), round(shot.height * s)
    shot = shot.resize((sw, sh), Image.LANCZOS)
    r = round(H * 0.025)
    card = rounded(shot, r)
    x, y = (W - sw) // 2, band + (avail_h - sh) // 2
    # soft shadow
    sh_l = Image.new("RGBA", size, (0, 0, 0, 0))
    ImageDraw.Draw(sh_l).rounded_rectangle((x, y + round(H * 0.012), x + sw, y + sh + round(H * 0.012)), r, fill=(43, 30, 16, 90))
    sh_l = sh_l.filter(ImageFilter.GaussianBlur(H * 0.012))
    bg = Image.alpha_composite(bg.convert("RGBA"), sh_l)
    # a thin cream paper edge, then the screen
    edge = round(H * 0.006)
    ed = Image.new("RGBA", size, (0, 0, 0, 0))
    ImageDraw.Draw(ed).rounded_rectangle((x - edge, y - edge, x + sw + edge, y + sh + edge), r + edge, fill=(255, 251, 239, 255))
    bg = Image.alpha_composite(bg, ed)
    bg.alpha_composite(card, (x, y))
    out = bg.convert("RGB")
    d = ImageDraw.Draw(out)
    fs = round(band * 0.56)
    font = ImageFont.truetype(str(FONT), fs)
    while d.textlength(caption, font=font) > W - 2 * margin and fs > 10:
        fs -= 2
        font = ImageFont.truetype(str(FONT), fs)
    tw = d.textlength(caption, font=font)
    ty = (band - margin * 0.3) / 2
    d.text(((W - tw) / 2, ty), caption, font=font, fill=INK, anchor="lm")
    return out


def main():
    raw = pathlib.Path(sys.argv[1])
    which = sys.argv[2]
    meta_f = raw / "meta.json"
    meta = json.loads(meta_f.read_text()) if meta_f.exists() else None
    out = pathlib.Path(sys.argv[3]) if len(sys.argv) > 3 else ROOT / "docs/store/art" / which
    out.mkdir(parents=True, exist_ok=True)
    for name, caption, mode in SCENES:
        src = raw / f"{name}.png"
        if not src.exists():
            print(f"waiting for raw capture: {src}")
            continue
        img = frame(screen(src, meta, mode), caption, SETS[which])
        assert img.mode == "RGB" and img.size == SETS[which]
        # JPEG, not PNG: the app's paper grain makes a 24-bit PNG of these pictures 1.2 to 3 MB; both stores take JPEG.
        dest = out / f"{name}.jpg"
        img.save(dest, quality=92, subsampling=0, optimize=True)
        print(dest, dest.stat().st_size // 1024, "KB")


if __name__ == "__main__":
    main()
