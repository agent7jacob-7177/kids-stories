"""End screen and Animal Friends book comparison images (task 1338): prototype left, app right.

usage: uv run --with playwright --with pillow python docs/design/end/make_compare.py   (after python3 prototype/build.py)
Takes the prototype's end screen (`pips-big-paddle`) and Animal Friends screen (`shot=1`), crops the app goldens
(`end_pip.png`, `end_friends.png`, 1280 x 800) to the 1180 x 820 stage, and writes `docs/design/end/compare_*.png`.
The prototype's friends screen shows every friend met; the app's `end_friends.png` has `pip`, `bo` and `luna` met.
"""
import io
import pathlib

from PIL import Image, ImageDraw
from playwright.sync_api import sync_playwright

ROOT = pathlib.Path(__file__).resolve().parents[3]
HTML = (ROOT / "prototype" / "dist" / "player.html").as_uri()
OUT = pathlib.Path(__file__).resolve().parent
GOLD = ROOT / "app" / "src" / "test" / "screenshots"

CASES = {
    "pip": ("screen=end&story=pips-big-paddle", "end_pip.png"),
    "friends": ("screen=friends", "end_friends.png"),
}
FREEZE = "#banner,#hud,#proto,#finger{display:none!important} *{animation:none!important;transition:none!important}"


def main():
    with sync_playwright() as p:
        b = p.chromium.launch()
        for name, (query, golden_name) in CASES.items():
            pg = b.new_page(viewport={"width": 1180, "height": 820}, device_scale_factor=1)
            pg.goto(f"{HTML}?frame=0&shot=1&look=paper&hint=0&{query}")
            pg.add_style_tag(content=FREEZE)
            pg.wait_for_timeout(1200)
            proto = Image.open(io.BytesIO(pg.screenshot())).convert("RGB")
            pg.close()
            gold = Image.open(GOLD / golden_name).convert("RGB")
            k = gold.height / 820
            sw = round(1180 * k)
            left = (gold.width - sw) // 2
            app = gold.crop((left, 0, left + sw, gold.height)).resize((1180, 820), Image.LANCZOS)
            sheet = Image.new("RGB", (2 * 1180 + 30, 840), "#1c1f2b")
            sheet.paste(proto, (10, 10))
            sheet.paste(app, (1180 + 20, 10))
            d = ImageDraw.Draw(sheet)
            d.text((16, 14), "prototype", fill="#000")
            d.text((1196, 14), "app", fill="#000")
            sheet.save(OUT / f"compare_{name}.png")
            print("wrote", name)
        b.close()


main()
