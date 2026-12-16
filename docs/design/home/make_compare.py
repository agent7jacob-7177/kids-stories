"""Home screen comparison images (task 1337): prototype left, app right.

usage: uv run --with playwright --with pillow python docs/design/home/make_compare.py   (after python3 prototype/build.py)
Takes the prototype's home screen (frozen, as `shot=1` does), crops the app golden (app/src/test/screenshots/home_<name>.png,
1280 x 800) to the stage, and writes docs/design/home/compare_<name>.png. The prototype's shelf shows every other story;
the app's shows only stories read, so the "gift" case hides the prototype's shelf books (the app's shelf is empty then).
The prototype's title says "Pop-Up Pals"; the app's says "Giggle Hollow".
"""
import io
import pathlib

from PIL import Image, ImageDraw
from playwright.sync_api import sync_playwright

ROOT = pathlib.Path(__file__).resolve().parents[3]
HTML = (ROOT / "prototype" / "dist" / "player.html").as_uri()
OUT = pathlib.Path(__file__).resolve().parent
GOLD = ROOT / "app" / "src" / "test" / "screenshots"

CASES = {"gift": "#home .book{display:none!important}", "shelf": ""}
FREEZE = "#banner,#hud,#proto,#finger{display:none!important} *{animation:none!important;transition:none!important}"


def main():
    with sync_playwright() as p:
        b = p.chromium.launch()
        for name, extra in CASES.items():
            pg = b.new_page(viewport={"width": 1180, "height": 820}, device_scale_factor=1)
            pg.goto(f"{HTML}?frame=0&shot=1&look=paper&hint=0&screen=home")
            pg.add_style_tag(content=FREEZE + extra)
            pg.wait_for_timeout(1200)
            proto = Image.open(io.BytesIO(pg.screenshot())).convert("RGB")
            pg.close()
            gold = Image.open(GOLD / f"home_{name}.png").convert("RGB")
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
