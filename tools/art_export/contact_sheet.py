"""Writes docs/design/art/contact_sheet.png: every exported item as the app renders it (right) next to the
prototype's own rendering of the same item (left, Chromium with prototype/dist/player.html's CSS and ART, no look
filter, no shadow). The app renders come from the Roborazzi test ArtContactSheetTest (build/art-app/*.png).

usage: python3 tools/art_export/contact_sheet.py [--skip-app]
Needs: python3 -m pip install --user playwright pillow
"""
import json
import pathlib
import subprocess
import sys

from PIL import Image, ImageChops, ImageDraw, ImageFont
from playwright.sync_api import sync_playwright

ROOT = pathlib.Path(__file__).resolve().parents[2]
APP = ROOT / "build" / "art-app"
REF = ROOT / "build" / "art-ref"
OUT = ROOT / "docs/design/art/contact_sheet.png"
TILE, LABEL, PAD, COLS = 150, 18, 8, 5

JS = """
([kind, name, a, b, c]) => {
  const host = document.getElementById('cs-host') || Object.assign(document.body.appendChild(document.createElement('div')), {id: 'cs-host'});
  host.style.cssText = 'position:fixed;left:0;top:0;z-index:99999;background:#fff';
  const st = '<style>#cs-host,#cs-host *{animation:none!important;transition:none!important}#cs-host .shadow,#cs-host .psvg>ellipse:first-child[opacity]{display:none}</style>';
  let html, w, h;
  if (kind === 'friend') {
    // c: 'portrait', or the eye variant of task 1335: 'blink' (.eo squashed to scaleY .1) or 'bliss' (the .bliss face).
    const [id, pose, kindOf] = [a, b, c];
    const svg = ART.friendSVG(id, kindOf === 'portrait');
    const eyes = kindOf === 'blink' ? '<style>#cs-host .friend .eo{transform:scaleY(.1)}</style>' : '';
    [w, h] = svg.match(/viewBox="([^"]+)"/)[1].split(/\\s+/).slice(2).map(Number);
    html = `${eyes}<div class="friend pose-${pose}${kindOf === 'bliss' ? ' bliss' : ''}" style="position:static;transform:none;width:${w}px;height:${h}px"><div class="fpop"><div class="fwrap"><div class="flook">${svg}</div></div></div></div>`;
  } else if (kind === 'prop') {
    const svg = ART.propSVG(a, b ? ART.PAINT[b] : undefined);
    const dim = c === 'dim', part = dim ? null : c;
    const only = part === 'ff-body'
      ? '<style>#cs-host .ink>.glow{display:none}</style>'
      : part === 'ff-glow'
        ? '<style>#cs-host .ink>*:not(.glow){display:none}</style>'
        : part ? `<style>#cs-host .ink>*:not(.sm-${part}){display:none}</style>` : '';
    w = ART.PROPS[a].w + 80; h = ART.PROPS[a].h + 80;
    html = `<div class="prop p-${a}${part && !part.startsWith('ff-') ? ' has-nose has-scarf' : ''}${dim ? ' dim' : ''}" style="position:static;transform:none"><div class="pp">${only}${svg}</div></div>`;
  } else if (kind === 'grass') {
    w = 1180; h = 820;
    html = `<svg viewBox="0 0 1180 820" width="1180" height="820">${ART.GRASS[a][b]}</svg>`;
  } else if (kind === 'setting') {
    const set = ART.SETTINGS[a]; w = 1180; h = 820;
    html = `<svg viewBox="0 0 1180 820" width="1180" height="820">${set[b]}</svg>`;
  } else {
    // Sun parts (task 1335): b is 'bliss' (the happy face), 'rays' (rays only), 'disc' or 'disc-bliss' (no rays).
    const base = name.startsWith('sun') ? 'sun' : name, bliss = !!b && b.endsWith('bliss');
    const part = b === 'rays' ? '<style>#cs-host svg>*:not(.rays){display:none}</style>' : b && b.startsWith('disc') ? '<style>#cs-host .rays{display:none}</style>' : '';
    const html0 = {sun: ART.SUN, moon: ART.MOON, hand: ART.HAND, cloud: `<svg viewBox="-80 -60 160 100" width="160" height="100">${ART.cloud(0, 0, 1)}</svg>`}[base];
    w = +html0.match(/ width="([\\d.]+)"/)[1]; h = +html0.match(/ height="([\\d.]+)"/)[1];
    html = kind === 'sky' ? `${part}<div class="celestial ${base}${bliss ? ' bliss' : ''}" style="position:static;transform:none">${html0}</div>` : html0;
  }
  host.innerHTML = st + html;
  if (c === 'scarf' && b) host.querySelectorAll('.sm-scarf').forEach(e => e.setAttribute('fill', ART.PAINT[b]));
  if (kind === 'setting' && ART.SETTINGS[a].windowGlow) host.querySelectorAll('.window').forEach(e => e.setAttribute('fill', c === 'night' ? '#FFE27A' : '#FFD56B'));
  host.style.width = w + 'px'; host.style.height = h + 'px';
  return [w, h];
}
"""


def items():
    names = json.loads((ROOT / "build/art-svg/manifest.json").read_text())
    for n in names:
        p = n.split("_")
        if n in ("sun", "moon"):
            yield n, ("sky", n, None, None, None)
        elif n.startswith("sun_"):  # sun_bliss, sun_rays, sun_disc, sun_disc_bliss
            yield n, ("sky", n, None, n[len("sun_"):].replace("_", "-"), None)
        elif n in ("cloud", "hand"):
            yield n, ("other", n, None, None, None)
        elif p[0] == "friend":
            if p[2] == "portrait":
                yield n, ("friend", n, p[1], "happy", "portrait")
            elif p[2] == "bliss":  # the .bliss face on the happy pose
                yield n, ("friend", n, p[1], "happy", "bliss")
            else:  # friend_<id>_<pose>_blink
                yield n, ("friend", n, p[1], p[2], p[3] if len(p) > 3 else None)
        elif p[0] == "grass":  # grass_<setting>_<back|front>, task 1966
            yield n, ("grass", n, "-".join(p[1:-1]), p[-1], None)
        elif p[0] == "setting":
            yield n, ("setting", n, "-".join(p[1:-2]) if not n.startswith("setting_snowy_hill") else "snowy-hill", p[-1], p[-2])
        else:
            yield n, ("prop", n, None, None, None)


def prop_args(name):
    if name == "prop_lantern_dim":  # the lantern with the prototype's `.prop.dim .lglass` filter (task 1339)
        return "lantern", None, "dim"
    if name == "prop_firefly_body":
        return "firefly", None, "ff-body"
    if name == "prop_firefly_glow":
        return "firefly", None, "ff-glow"
    for part in ("nose", "scarf"):
        if name.startswith("prop_snowman_" + part):
            color = name[len("prop_snowman_scarf_"):] if name.startswith("prop_snowman_scarf_") else None
            return "snowman", color, part

    kit = json.loads((ROOT / "kit/kit.json").read_text())
    for color in kit["colors"]:
        if name.endswith("_" + color):
            return name[len("prop_"):-len(color) - 1].replace("_", "-"), color, None
    return name[len("prop_"):].replace("_", "-"), None, None


def render_refs():
    if not (ROOT / "prototype/dist/player.html").exists():
        subprocess.run([sys.executable, str(ROOT / "prototype/build.py")], check=True)
    REF.mkdir(parents=True, exist_ok=True)
    with sync_playwright() as p:
        b = p.chromium.launch()
        pg = b.new_page(viewport={"width": 1300, "height": 900})
        pg.goto((ROOT / "prototype/dist/player.html").as_uri() + "?frame=0&shot=1&look=flat&screen=home")
        pg.wait_for_timeout(500)
        for name, (kind, _, a, b2, c) in items():
            if kind == "prop":
                a, b2, c = prop_args(name)
            w, h = pg.evaluate(JS, [kind, name, a, b2, c])
            pg.screenshot(path=str(REF / f"{name}.png"), omit_background=True, clip={"x": 0, "y": 0, "width": w, "height": h})
        b.close()


def fit(img):
    s = min(TILE / img.width, TILE / img.height)
    img = img.resize((max(1, round(img.width * s)), max(1, round(img.height * s))), Image.LANCZOS)
    tile = Image.new("RGBA", (TILE, TILE), "#d9d6cf")
    tile.alpha_composite(img, ((TILE - img.width) // 2, (TILE - img.height) // 2))
    return tile


def main():
    if "--skip-app" not in sys.argv:
        env = dict(__import__("os").environ, ART_SHEET="1")
        subprocess.run(["./gradlew", "--no-daemon", "--max-workers=3", "-Dorg.gradle.jvmargs=-Xmx3g",
                        ":app:cleanTestDebugUnitTest", ":app:testDebugUnitTest", "--tests", "*ArtContactSheetTest*"],
                       cwd=ROOT, env=env, check=True, stdout=subprocess.DEVNULL)
    render_refs()
    names = [n for n, _ in items()]
    try:
        font = ImageFont.truetype("/usr/share/fonts/truetype/lato/Lato-Semibold.ttf", 12)
    except OSError:
        font = ImageFont.load_default(12)
    rows = (len(names) + COLS - 1) // COLS
    cw, ch = 2 * TILE + 3 * PAD, TILE + LABEL + PAD
    sheet = Image.new("RGB", (COLS * cw, rows * ch), "#1c1f2b")
    d = ImageDraw.Draw(sheet)
    diffs = {}
    for i, n in enumerate(names):
        ref = Image.open(REF / f"{n}.png").convert("RGBA")
        app = Image.open(APP / f"{n}.png").convert("RGBA")
        if ref.size != app.size:
            diffs[n] = f"SIZE {ref.size} vs {app.size}"
            app = app.resize(ref.size)
        bg = Image.new("RGBA", ref.size, "white")
        diffs[n] = diffs.get(n) or round(sum(ImageChops.difference(Image.alpha_composite(bg, ref).convert("L"),
                                         Image.alpha_composite(bg, app).convert("L")).histogram()[i2] * i2 for i2 in range(256)) / (ref.width * ref.height), 2)
        x, y = (i % COLS) * cw + PAD, (i // COLS) * ch + PAD
        sheet.paste(fit(ref).convert("RGB"), (x, y + LABEL))
        sheet.paste(fit(app).convert("RGB"), (x + TILE + PAD, y + LABEL))
        d.text((x, y), f"{n}  d={diffs[n]}", fill="#f2efe6", font=font)
    OUT.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(OUT, optimize=True)
    worst = sorted(diffs.items(), key=lambda kv: -float(kv[1]) if not str(kv[1]).startswith("SIZE") else -1e9)[:8]
    print("contact sheet", OUT.relative_to(ROOT), sheet.size, "worst mean diffs:", worst, file=sys.stderr)


if __name__ == "__main__":
    main()
