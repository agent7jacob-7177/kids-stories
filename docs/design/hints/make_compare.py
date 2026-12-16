"""Hint comparison images (tasks 1334 and 1370): prototype left, app right.

usage: uv run --with playwright --with pillow python docs/design/hints/make_compare.py
Takes the prototype's static hint shot (`shot=1`, so the glow and the still finger are drawn) of a tap page and a colour
page, with animations frozen, crops the app golden (app/src/test/screenshots/hints_<name>.png, 1280 x 800) to the
stage, and writes docs/design/hints/compare_<name>.png. A strip under each pair enlarges the hinted spot.
"""
import io
import pathlib

from PIL import Image, ImageDraw
from playwright.sync_api import sync_playwright

ROOT = pathlib.Path(__file__).resolve().parents[3]
HTML = (ROOT / "prototype" / "dist" / "player.html").as_uri()
OUT = pathlib.Path(__file__).resolve().parent
GOLD = ROOT / "app" / "src" / "test" / "screenshots"

# name -> (prototype query, enlarged box x, y, w, h in stage units); see HintsScreenshotTest
CASES = {
    "tap": ("story=pips-big-paddle&page=p2", (480, 440, 360, 260)),
    "color": ("story=pips-big-paddle&page=p7b", (330, 400, 420, 260)),
}
FREEZE = "#hud,#proto{display:none!important} *{animation:none!important;transition:none!important}"


def main():
    with sync_playwright() as p:
        b = p.chromium.launch()
        for name, (q, box) in CASES.items():
            pg = b.new_page(viewport={"width": 1180, "height": 820}, device_scale_factor=1)
            pg.goto(f"{HTML}?frame=0&shot=1&look=paper&{q}")
            pg.add_style_tag(content=FREEZE)
            pg.wait_for_timeout(1500)
            proto = Image.open(io.BytesIO(pg.screenshot())).convert("RGB")
            pg.close()
            gold = Image.open(GOLD / f"hints_{name}.png").convert("RGB")
            k = gold.height / 820
            sw = round(1180 * k)
            left = (gold.width - sw) // 2
            app = gold.crop((left, 0, left + sw, gold.height)).resize((1180, 820), Image.LANCZOS)
            x, y, w, h = box
            crop = (x, y, x + w, y + h)
            sp, sa = proto.crop(crop), app.crop(crop)
            sp, sa = sp.resize((w * 2, h * 2), Image.LANCZOS), sa.resize((w * 2, h * 2), Image.LANCZOS)
            sheet = Image.new("RGB", (2 * 1180 + 30, 820 + 20 + sp.height + 20), "#1c1f2b")
            sheet.paste(proto, (10, 10))
            sheet.paste(app, (1180 + 20, 10))
            sheet.paste(sp, (10, 840))
            sheet.paste(sa, (1180 + 20, 840))
            d = ImageDraw.Draw(sheet)
            d.text((16, 14), "prototype", fill="#000")
            d.text((1196, 14), "app", fill="#000")
            sheet.save(OUT / f"compare_{name}.png")
            print("wrote", name)
        b.close()


main()
