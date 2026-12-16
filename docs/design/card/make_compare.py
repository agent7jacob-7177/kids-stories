"""Card comparison images (task 1328): prototype left, app right.

usage: uv run --with playwright --with pillow python docs/design/card/make_compare.py
Takes the prototype's shot of each page with the same word highlighted and the arrow shown or hidden, crops the app
golden (app/src/test/screenshots/card_<name>.png, 1280 x 800) to the stage, and writes docs/design/card/compare_<name>.png.
A second strip under each pair is the card alone, enlarged, for judging font, size and highlight.
"""
import pathlib

from PIL import Image, ImageDraw
from playwright.sync_api import sync_playwright

ROOT = pathlib.Path(__file__).resolve().parents[3]
HTML = (ROOT / "prototype" / "dist" / "player.html").as_uri()
OUT = pathlib.Path(__file__).resolve().parent
GOLD = ROOT / "app" / "src" / "test" / "screenshots"

# name -> (prototype query, highlighted word, arrow shown); see CardScreenshotTest
CASES = {
    "page": ("story=pips-big-paddle&page=p1", 3, False),
    "next": ("story=pips-big-paddle&page=p1", 3, True),
    "bedtime": ("story=goodnight-bo&page=p1", 3, True),
    "long": ("story=goodnight-bo&page=p4b", 11, False),
}
FREEZE = "#banner,#hud,#proto,#finger{display:none!important} *{animation:none!important;transition:none!important}"


def main():
    with sync_playwright() as p:
        b = p.chromium.launch()
        for name, (q, word, nxt) in CASES.items():
            pg = b.new_page(viewport={"width": 1180, "height": 820}, device_scale_factor=1)
            pg.goto(f"{HTML}?frame=0&shot=1&look=paper&hint=0&{q}")
            pg.add_style_tag(content=FREEZE)
            pg.wait_for_timeout(1200)
            pg.evaluate(
                """([word, nxt]) => {
                  const card = document.querySelector('#card'); card.classList.remove('away');
                  document.querySelectorAll('#card .w').forEach((w, k) => w.classList.toggle('on', k === word));
                  document.querySelector('#card .next').classList.toggle('show', nxt);
                }""",
                [word, nxt],
            )
            pg.wait_for_timeout(300)
            proto = Image.open(__import__("io").BytesIO(pg.screenshot())).convert("RGB")
            card_box = pg.evaluate("(() => { const r = document.querySelector('#card').getBoundingClientRect(); return [r.x, r.y, r.width, r.height]; })()")
            pg.close()
            gold = Image.open(GOLD / f"card_{name}.png").convert("RGB")
            k = gold.height / 820
            sw = round(1180 * k)
            left = (gold.width - sw) // 2
            app = gold.crop((left, 0, left + sw, gold.height)).resize((1180, 820), Image.LANCZOS)
            x, y, w, h = card_box
            box = (int(x) - 12, int(y) - 12, int(x + w) + 12, int(y + h) + 12)
            strip_p, strip_a = proto.crop(box), app.crop(box)
            sheet = Image.new("RGB", (2 * 1180 + 30, 820 + 20 + strip_p.height + 20), "#1c1f2b")
            sheet.paste(proto, (10, 10))
            sheet.paste(app, (1180 + 20, 10))
            sheet.paste(strip_p, (10, 840))
            sheet.paste(strip_a, (1180 + 20, 840))
            d = ImageDraw.Draw(sheet)
            d.text((16, 14), "prototype", fill="#000")
            d.text((1196, 14), "app", fill="#000")
            sheet.save(OUT / f"compare_{name}.png")
            print("wrote", name)
        b.close()


main()
