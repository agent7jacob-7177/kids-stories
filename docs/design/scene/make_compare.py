"""Scene comparison images (task 1327): prototype left, app right.

usage: uv run --with playwright --with pillow python docs/design/scene/make_compare.py
Takes prototype scene shots (no card, banner or buttons) and joins each with the matching Roborazzi golden
(app/src/test/screenshots/scene_<setting>_<time>.png) into docs/design/scene/compare_<setting>_<time>.png.
"""
import pathlib

from PIL import Image, ImageDraw
from playwright.sync_api import sync_playwright

ROOT = pathlib.Path(__file__).resolve().parents[3]
HTML = (ROOT / "prototype" / "dist" / "player.html").as_uri()
OUT = pathlib.Path(__file__).resolve().parent
GOLD = ROOT / "app" / "src" / "test" / "screenshots"

# setting_time -> prototype query (same page as the golden; see SceneScreenshotTest). The snow-fixture cases need the
# prototype built with it: python3 prototype/build.py stories/samples/edited/*.json tests/fixtures/stories/snow-fixture.json
CASES = {
    "pond_day": "story=pips-big-paddle&page=p1",
    "pond_sunset": "story=pips-big-paddle&page=p7a",
    "forest_sunset": "story=goodnight-bo&page=p1",
    "forest_night": "story=goodnight-bo&page=p5",
    "snowy-hill_day": "story=snow-fixture&page=p1",
    "snowy-hill_night": "story=snow-fixture&page=p9a&nose=1&scarf=blue",
    "memory_snowy-hill_day": "story=snow-fixture&page=p6&nose=1&scarf=pink",
}
HIDE = "#card,#banner,#hud,#proto,#finger,.glow::before{display:none!important} *{animation-play-state:paused!important}"


def main():
    with sync_playwright() as p:
        b = p.chromium.launch()
        for name, q in CASES.items():
            pg = b.new_page(viewport={"width": 1180, "height": 820}, device_scale_factor=1)
            pg.goto(f"{HTML}?frame=0&shot=1&look=paper&hint=0&{q}")
            pg.add_style_tag(content=HIDE)
            if name.startswith("memory"):
                pg.evaluate("""() => { const S = window.KS.S; S.mem.color = {scarf: 'pink'};
                  document.querySelectorAll('.p-scarf .paint').forEach(e => e.setAttribute('fill', '#FF7EB6'));
                  document.querySelectorAll('.p-snowman .sm-scarf .paint, .p-snowman .sm-scarf').forEach(e => e.setAttribute('fill', '#FF7EB6')); }""")
            pg.wait_for_timeout(900)
            proto = OUT / f"_proto_{name}.png"
            pg.screenshot(path=str(proto))
            pg.close()
            gold = GOLD / f"scene_{name}.png"
            if not gold.exists():
                print("no golden yet:", gold.name)
                continue
            a = Image.open(proto).convert("RGB")
            g = Image.open(gold).convert("RGB")
            h = 800
            a = a.resize((round(a.width * h / a.height), h))
            g = g.resize((round(g.width * h / g.height), h))
            im = Image.new("RGB", (a.width + g.width + 12, h + 30), "white")
            im.paste(a, (0, 30)); im.paste(g, (a.width + 12, 30))
            d = ImageDraw.Draw(im)
            d.text((8, 8), f"prototype  -  {name}", fill="black")
            d.text((a.width + 20, 8), "app (Roborazzi golden)", fill="black")
            im.save(OUT / f"compare_{name}.png")
            proto.unlink()
            print("wrote", f"compare_{name}.png")
        b.close()


main()
