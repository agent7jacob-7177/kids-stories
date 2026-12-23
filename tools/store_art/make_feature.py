"""Google Play feature graphic (task 1972): 1024 x 500, 24-bit PNG, no alpha. Three layouts, one recommended.

usage: python3 tools/store_art/make_feature.py     (needs playwright + chromium + pillow)
Writes docs/store/art/play-feature-1024x500.png (the recommended layout) and docs/store/art/feature-options.png
(all three at full size and at 340 px wide). Also keeps the three layouts as feature-a/b/c.png beside it.
Nothing is drawn here: the pond, Pip and Bo come from prototype/src/art.js through docs/design/style/render_kit.py
(same shadows, light and grain as the app), Fern's laughing face from tools/app_icon/make_icons.py, the words are
Fredoka Bold from prototype/fonts, the one line is docs/store/texts.json (apple.subtitle).
Matt and Misha are never drawn.
"""
import importlib.util
import json
import pathlib
import sys
import types

from PIL import Image, ImageDraw, ImageFont
from playwright.sync_api import sync_playwright

ROOT = pathlib.Path(__file__).resolve().parents[2]
OUT = ROOT / "docs/store/art"
RECOMMENDED = "b"
W, H = 1024, 500


def load(name, path):
    spec = importlib.util.spec_from_file_location(name, path)
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


rk = load("render_kit", ROOT / "docs/design/style/render_kit.py")
try:
    import cairosvg  # noqa: F401
except ImportError:  # only the vector shapes are needed from make_icons, not its PNG output
    sys.modules["cairosvg"] = types.ModuleType("cairosvg")
icons = load("make_icons", ROOT / "tools/app_icon/make_icons.py")

LINE = json.loads((ROOT / "docs/store/texts.json").read_text())["apple"]["subtitle"]  # "Gentle stories to play along"
FONT = (ROOT / "prototype/fonts/Fredoka.woff2").as_uri()


def fern_face():
    """Fern's laughing face from the app icon, without its yellow badge (Play asks for no art that copies the icon)."""
    shapes = icons.svg(icons.FACE).split("\n", 1)[1].rsplit("</svg>", 1)[0]
    return shapes


FACE = fern_face()

CSS = rk.CSS + """
@font-face{font-family:Fredoka;src:url(FONTURL) format('woff2');font-weight:300 700}
html,body{margin:0;background:#fff}
#frame{position:relative;width:1024px;height:500px;overflow:hidden;background:#bfe6ff}
#cam{position:absolute;left:0;top:0;transform-origin:0 0}
.ttl{position:absolute;font:700 var(--fs) Fredoka;line-height:.92;color:#FFFBEF;letter-spacing:.01em;
 -webkit-text-stroke:calc(var(--fs) * .13) #2F5D27;paint-order:stroke fill;
 text-shadow:0 calc(var(--fs) * .06) 0 #2F5D27,0 calc(var(--fs) * .12) calc(var(--fs) * .1) rgba(43,30,16,.45)}
.tag{position:absolute;font:600 var(--fs) Fredoka;color:#2F5D27;background:#FFFBEF;border-radius:999px;
 padding:.28em .9em .3em;box-shadow:0 4px 0 rgba(43,30,16,.22),0 8px 10px rgba(43,30,16,.25);white-space:nowrap}
.face{position:absolute;filter:drop-shadow(0 8px 5px rgba(43,30,16,.42))}
.face svg{display:block;overflow:visible}
""".replace("FONTURL", FONT)

# Where the friends stand (stage units, 1180 x 820; the camera moves the stage into the 1024 x 500 frame).
JS = rk.JS + """
function feature(o) {
  const root = document.getElementById('root'); root.innerHTML = '';
  const fr = D('', ''); fr.id = 'frame'; root.append(fr);
  const cam = D('', ''); cam.id = 'cam'; fr.append(cam);
  const st = stageHTML({ setting: 'pond', time: 'day', props: o.props, friends: o.friends });
  cam.append(st);
  cam.style.transform = `translate(${o.tx}px,${o.ty}px) scale(${o.s})`;
  const sun = st.querySelector('.celestial');
  sun.style.left = ((o.sun[0] - o.tx) / o.s) + 'px'; sun.style.top = ((o.sun[1] - o.ty) / o.s) + 'px';
  sun.style.transform = `translate(-50%,-50%) scale(${o.sunScale || 1})`;
  const clouds = st.querySelectorAll('.cloud');
  o.clouds.forEach((c, i) => { if (clouds[i]) { clouds[i].style.left = ((c[0] - o.tx) / o.s) + 'px'; clouds[i].style.top = ((c[1] - o.ty) / o.s) + 'px'; } });
  const f = D('face', `<svg viewBox="-20 60 552 440" width="${o.face.w}" height="${o.face.w * 440 / 552}">FACE</svg>`);
  f.style.left = (o.face.x - o.face.w / 2) + 'px'; f.style.top = (o.face.y) + 'px'; fr.append(f);
  // the face sits behind the front grass: re-stack the grass layers over it
  f.style.zIndex = 1; for (const g of st.querySelectorAll('.grass-b,.grass-f')) { g.style.zIndex = 2; }
  cam.style.zIndex = 0;
  for (const t of o.text) { const e = D(t.cls, t.html); e.style.cssText = t.css; fr.append(e); }
}
""".replace("FACE", FACE)

# Each layout: camera (tx, ty, s maps stage -> frame), sun and cloud places in FRAME pixels, friends in STAGE units.
LAYOUTS = {
    # A: the name on the left over the meadow; Pip, Fern's laugh and Bo in a row on the right.
    "a": dict(
        tx=-150, ty=-320, s=1.0, sun=(895, 26), sunScale=.45, clouds=[(250, 70), (600, 62)],
        props=[["lily-pad", 760, 505], ["lily-pad", 905, 520]],
        friends=[["pip", "happy", 722, 700, {"mirror": True}], ["bo", "happy", 1062, 705, {}]],
        face=dict(x=765, y=262, w=225),
        text=[dict(cls="ttl", html="Giggle<br>Hollow", css="--fs:112px;left:62px;top:70px"),
              dict(cls="tag", html=LINE, css="--fs:25px;left:62px;top:372px")]),
    # B: Fern's big laugh on the left; the name and the line on the right; Pip and Bo under them.
    "b": dict(
        tx=-156, ty=-320, s=1.0, sun=(960, 48), sunScale=.42, clouds=[(430, 60), (700, 30)],
        props=[],
        friends=[["pip", "happy", 800, 772, {"mirror": True}], ["bo", "happy", 1030, 776, {}]],
        face=dict(x=225, y=122, w=400),
        text=[dict(cls="ttl", html="Giggle<br>Hollow", css="--fs:92px;left:560px;top:30px"),
              dict(cls="tag", html=LINE, css="--fs:27px;left:546px;top:222px")]),
    # C: the name across the top; Fern's laugh and the friends along the bottom, the middle left open.
    "c": dict(
        tx=-38, ty=-238, s=.9, sun=(930, 170), sunScale=.45, clouds=[(120, 250), (700, 175)],
        props=[["flower", 700, 668, "yellow"], ["lily-pad", 800, 520], ["stone", 650, 530]],
        friends=[["pip", "happy", 960, 704, {"mirror": True}], ["bo", "happy", 1115, 712, {}]],
        face=dict(x=160, y=268, w=240),
        text=[dict(cls="ttl", html="Giggle Hollow", css="--fs:100px;left:50%;transform:translateX(-50%);white-space:nowrap;top:24px"),
              dict(cls="tag", html=LINE, css="--fs:24px;left:600px;transform:translateX(-50%);top:424px")]),
}


def render(names):
    html = (f"<!doctype html><meta charset=utf-8><style>{CSS}</style><div id=root></div><script>{rk.ART_JS}\n</script>"
            f"<script>document.body.insertAdjacentHTML('afterbegin', ART.DEFS);{JS}</script>")
    tmp = pathlib.Path(__file__).resolve().parent / ".tmp_feature.html"
    tmp.write_text(html)
    errs, shots = [], {}
    with sync_playwright() as p:
        b = p.chromium.launch()
        for n in names:
            pg = b.new_page(viewport={"width": W, "height": H}, device_scale_factor=1)
            pg.on("pageerror", lambda e: errs.append(str(e)))
            pg.goto(tmp.as_uri())
            pg.evaluate("o => feature(o)", LAYOUTS[n])
            pg.evaluate("document.fonts.ready")
            pg.wait_for_timeout(500)
            path = OUT / f".tmp_{n}.png"
            pg.locator("#frame").screenshot(path=str(path))
            shots[n] = Image.open(path).convert("RGB")  # 24-bit, no alpha
            path.unlink()
            pg.close()
        b.close()
    tmp.unlink()
    if errs:
        raise SystemExit("page errors: " + "; ".join(errs))
    return shots


def options_page(shots):
    font = ImageFont.truetype(str(ROOT / "shared/src/commonMain/composeResources/font/fredoka_semibold.ttf"), 28)
    small = ImageFont.truetype(str(ROOT / "shared/src/commonMain/composeResources/font/andika_regular.ttf"), 20)
    notes = {"a": "A  Name left, three friends right", "b": "B  Fern's big laugh left, name right (recommended)",
             "c": "C  Name on top, friends along the bottom"}
    pad, row = 30, H + 84
    page = Image.new("RGB", (W + 340 + 3 * pad, pad + 3 * row), "#FFF9EE")
    d = ImageDraw.Draw(page)
    for i, n in enumerate("abc"):
        y = pad + i * row
        d.text((pad, y), notes[n], font=font, fill="#3b2f2f")
        page.paste(shots[n], (pad, y + 42))
        page.paste(shots[n].resize((340, round(340 * H / W)), Image.LANCZOS), (W + 2 * pad, y + 42))
        d.text((W + 2 * pad, y + 42 + 166 + 8), "at 340 px wide", font=small, fill="#6b5a50")
    page.save(OUT / "feature-options.png", optimize=True)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    shots = render(list("abc"))
    for n, im in shots.items():
        im.save(OUT / f"feature-{n}.png", optimize=True)
    shots[RECOMMENDED].save(OUT / "play-feature-1024x500.png", optimize=True)
    options_page(shots)
    print("ok")


if __name__ == "__main__":
    main()
