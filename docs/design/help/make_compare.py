"""Help-moment comparison images (task 1329): prototype left, app right, banner and card enlarged below.

usage: python3 prototype/build.py && uv run --with playwright --with pillow python docs/design/help/make_compare.py
Takes the prototype's shot of pips-big-paddle p2 with the prompt banner showing, and again with the `after` banner and the
next arrow (the DOM is set to what `afterHelp` leaves), crops the app goldens (app/src/test/screenshots/help_<name>.png,
1280 x 800) to the stage and writes docs/design/help/compare_<name>.png.
"""
import io
import pathlib

from PIL import Image, ImageDraw
from playwright.sync_api import sync_playwright

ROOT = pathlib.Path(__file__).resolve().parents[3]
HTML = (ROOT / "prototype" / "dist" / "player.html").as_uri()
OUT = pathlib.Path(__file__).resolve().parent
GOLD = ROOT / "app" / "src" / "test" / "screenshots"
FREEZE = "#hud,#proto,#finger{display:none!important} *{animation:none!important;transition:none!important}"
SPARK = '<svg viewBox="-13 -13 26 26" width="34" height="34"><path d="M0 -13 L3 -3 L13 0 L3 3 L0 13 L-3 3 L-13 0 L-3 -3Z" fill="#FFE45C" stroke="#fff" stroke-width="1.5"/></svg>'
AFTER = "Quack, quack! Pip calls out for help."

CASES = {"banner": False, "after": True}


def main():
    with sync_playwright() as p:
        b = p.chromium.launch()
        for name, after in CASES.items():
            pg = b.new_page(viewport={"width": 1180, "height": 820}, device_scale_factor=1)
            pg.goto(f"{HTML}?frame=0&shot=1&look=paper&hint=0&story=pips-big-paddle&page=p2")
            pg.add_style_tag(content=FREEZE)
            pg.wait_for_timeout(1200)
            if after:
                pg.evaluate(
                    """([text, spark]) => {
                      const b = document.querySelector('#banner'); b.className = 'after';
                      b.querySelector('.btext').textContent = text; b.querySelector('.bicon').innerHTML = spark;
                      document.querySelector('#card .next').classList.add('show');
                    }""",
                    [AFTER, SPARK],
                )
            pg.wait_for_timeout(300)
            proto = Image.open(io.BytesIO(pg.screenshot())).convert("RGB")
            boxes = pg.evaluate(
                "['#banner','#card'].map(s => { const r = document.querySelector(s).getBoundingClientRect(); return [r.x, r.y, r.width, r.height]; })"
            )
            pg.close()
            gold = Image.open(GOLD / f"help_{name}.png").convert("RGB")
            k = gold.height / 820
            sw = round(1180 * k)
            left = (gold.width - sw) // 2
            app = gold.crop((left, 0, left + sw, gold.height)).resize((1180, 820), Image.LANCZOS)
            strips = []
            for x, y, w, h in boxes:
                box = (int(x) - 12, int(y) - 12, int(x + w) + 12, int(y + h) + 12)
                strips.append((proto.crop(box), app.crop(box)))
            height = 820 + 20 + sum(sp.height + 10 for sp, _ in strips) + 10
            sheet = Image.new("RGB", (2 * 1180 + 30, height), "#1c1f2b")
            sheet.paste(proto, (10, 10))
            sheet.paste(app, (1180 + 20, 10))
            y0 = 840
            for sp, sa in strips:
                sheet.paste(sp, (10, y0))
                sheet.paste(sa, (1180 + 20, y0))
                y0 += sp.height + 10
            d = ImageDraw.Draw(sheet)
            d.text((16, 14), "prototype", fill="#000")
            d.text((1196, 14), "app", fill="#000")
            sheet.save(OUT / f"compare_{name}.png")
            print("wrote", name)
        b.close()


main()
