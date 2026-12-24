"""Final art for the current kit (task 1965): the contact sheet and one full scene per setting.

usage: python3 docs/design/style/render_kit.py [sheet|scenes|all]     (needs playwright + chromium + pillow)
Writes next to this script:
  kit-1.0.png            every public friend in every pose, every prop, the 3 settings at each time
  scene-pond-day.jpg  scene-forest-night.jpg  scene-snowy-hill-day.jpg   (1770 x 1230)
Reads prototype/src/art.js as it is and changes nothing else. The look (shadows by depth, warm light, paper fibre,
night/sunset tint) is done here, as the app's scene code does it; the drawings carry only the plain-vector paper edge.
Matt and Misha (the family elves) stay in art.js but are never drawn here.
"""
import json
import pathlib
import sys

from playwright.sync_api import sync_playwright

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parents[2]
ART_JS = (ROOT / "prototype/src/art.js").read_text()
KIT = json.loads((ROOT / "kit/kit.json").read_text())
W, H = 1180, 820

CSS = r"""
html,body{margin:0;background:#fff;font-family:Fredoka,system-ui,sans-serif}
#stage{position:relative;width:1180px;height:820px;overflow:hidden;background:#bfe6ff;color:#3b2f2f}
.layer{position:absolute;inset:0;pointer-events:none}
.bg{position:absolute;left:0;top:0}
.celestial{position:absolute;transform:translate(-50%,-50%)}
.celestial .eh{display:none}.celestial.bliss .eh{display:inline}.celestial.bliss .eo{display:none}
.cloud{position:absolute;transform:translate(-50%,-50%)}
.far{filter:drop-shadow(0 3px 2.2px rgba(59,42,26,.28))}
.mid{filter:drop-shadow(0 7px 4.5px rgba(59,42,26,.38))}
.prop{position:absolute;transform:translate(-50%,calc(-100% + 40px))}.prop svg{display:block;overflow:visible}
.prop .pp{filter:drop-shadow(0 5px 2.6px rgba(59,42,26,.42))}
.friend{position:absolute;width:180px;height:187px;transform:translate(-50%,calc(-100% + 9px)) scale(calc(var(--s,1) * var(--k,1)));transform-origin:50% calc(100% - 9px)}
.friend.in-tree{--k:.72}
.friend .flook{position:absolute;inset:0;filter:drop-shadow(0 9px 4px rgba(43,30,16,.45))}
.friend.mirror .flook{transform:scaleX(-1)}
.friend svg{width:100%;height:100%;overflow:visible;display:block}
.friend .eh,.friend .es,.friend .brow,.friend .wmouth{display:none}
.friend.pose-sleepy .eo{display:none}.friend.pose-sleepy .es{display:inline}
.friend.pose-worried .brow,.friend.pose-worried .wmouth{display:inline}
.friend.pose-worried .smile{display:none}
.friend.in-tree .shadow,.friend.in-water .shadow{display:none}
.p-snowman:not(.has-nose) .sm-nose,.p-snowman:not(.has-scarf) .sm-scarf{display:none}
.grass-b{filter:drop-shadow(0 -2px 2.2px rgba(59,42,26,.28))}
.grass-f{filter:drop-shadow(0 -3px 3.4px rgba(43,30,16,.40))}
.tint.t-night{background:rgba(24,30,96,.5);mix-blend-mode:multiply}
.tint.t-sunset{background:rgba(255,128,70,.15);mix-blend-mode:multiply}
[data-time=night] .friend .flook{filter:drop-shadow(0 9px 4px rgba(43,30,16,.45)) brightness(.92) saturate(.94)}
.halo{position:absolute;width:var(--r);height:var(--r);transform:translate(-50%,-50%);border-radius:50%;
 background:radial-gradient(circle,rgba(255,228,150,.8),rgba(255,200,97,.3) 42%,rgba(255,200,97,0) 70%);mix-blend-mode:screen}
.twinkle{position:absolute;width:4px;height:4px;border-radius:50%;background:#fff;opacity:.8}
.light{background:radial-gradient(ellipse at 84% 24%,rgba(255,236,170,.30),rgba(255,236,170,0) 50%),radial-gradient(ellipse at 50% 55%,rgba(255,255,255,0) 65%,rgba(60,40,20,.10) 125%)}
.grain{opacity:.32;mix-blend-mode:multiply;background-image:url("data:image/svg+xml;utf8,<svg xmlns='http://www.w3.org/2000/svg' width='300' height='300'><filter id='n'><feTurbulence type='fractalNoise' baseFrequency='.85' numOctaves='3' stitchTiles='stitch'/><feColorMatrix values='0 0 0 0 .55  0 0 0 0 .45  0 0 0 0 .32  0 0 0 .55 0'/></filter><rect width='300' height='300' filter='url(%23n)'/></svg>")}
/* contact sheet */
#sheet{width:1960px;padding:28px 34px 40px;background:#FFF9EE;box-sizing:border-box}
#sheet h1{font:700 40px Fredoka;color:#E8590C;margin:0 0 4px}
#sheet h2{font:600 24px Fredoka;color:#3b2f2f;margin:26px 0 10px;border-bottom:3px solid #F0E2C6;padding-bottom:4px}
#sheet p.note{margin:0 0 6px;font:400 16px Andika,system-ui;color:#6b5a50}
.grid{display:flex;flex-wrap:wrap;gap:12px}
.cell{background:#fff;border-radius:18px;box-shadow:0 3px 0 rgba(0,0,0,.07);display:flex;flex-direction:column;align-items:center;justify-content:flex-end;padding:8px 6px 6px;box-sizing:border-box}
.cell .lab{font:500 15px Fredoka;color:#6b5a50;margin-top:4px;white-space:nowrap}
.cell.fr{width:200px;height:246px}
.cell.fr .friend{position:relative;left:auto;top:auto;transform:none;width:200px;height:208px}
.cell.pr{width:150px;height:170px}
.cell.pr .prop{position:relative;transform:none;left:auto;top:auto;margin-bottom:-30px}
.cell.pr .prop .pp{transform:scale(var(--ps,1));transform-origin:50% calc(100% - 40px)}
.cell.st{width:622px;padding:0 0 6px;overflow:hidden}
.cell.st .thumb{width:622px;height:432px;overflow:hidden;border-radius:18px 18px 0 0;position:relative}
.cell.st .thumb #stage,.cell.st .thumb .stg{position:absolute;left:0;top:0;transform:scale(.5271);transform-origin:0 0}
"""

JS = r"""
const A = window.ART;
const D = (c, h) => { const e = document.createElement('div'); e.className = c; if (h) e.innerHTML = h; return e; };
const place = (el, x, y) => { el.style.left = x + 'px'; el.style.top = y + 'px'; };
const SVG = (inner) => `<svg class="bg" viewBox="0 0 1180 820" width="1180" height="820">${inner}</svg>`;

// one stage: spec = {setting, time, props:[[kind,x,y,color?]], friends:[[id,pose,x,y,{mirror,tree}]], stars:[[x,y]]}
function stageHTML(spec) {
  const set = A.SETTINGS[spec.setting], time = spec.time, st = D('stg'); st.id = spec.id || 'stage';
  st.style.cssText = 'position:relative;width:1180px;height:820px;overflow:hidden';
  st.dataset.time = time;
  const sky = D('layer sky'); sky.style.background = `linear-gradient(${set.sky[time][0]}, ${set.sky[time][1]} 60%)`; st.append(sky);
  if (set.clouds && time !== 'night') {
    for (const [x, y, s] of [[420, 150, 1.3], [760, 270, .9]]) { const c = D('cloud', `<svg viewBox="-80 -60 160 100" width="${160*s}" height="${100*s}">${A.cloud(0,0,1)}</svg>`); place(c, x, y); sky.append(c); }
  }
  if (time === 'night') for (const [x, y] of (spec.stars || [[120,90],[300,60],[470,130],[640,50],[880,90],[1100,70],[200,200],[1120,230],[560,230]])) { const t = D('twinkle'); place(t, x, y); sky.append(t); }
  const [kind, cx, cy] = set.celestial[time];
  const cel = D('celestial bliss', kind === 'sun' ? A.SUN : A.MOON); place(cel, cx, cy); sky.append(cel);
  let mid = A.backdrop(set, 'mid', time);
  if (set.windowGlow) mid = mid.replace(/(class="window"[^>]*?)fill="[^"]*"/, `$1fill="${time === 'night' ? '#FFE27A' : '#FFD56B'}"`);
  st.append(D('layer far', SVG(A.backdrop(set, 'far', time))), D('layer mid', SVG(mid)));
  const props = D('layer props'); st.append(props);
  for (const [k, x, y, c] of spec.props || []) {
    const e = D('prop p-' + k + ' has-nose has-scarf', `<div class="pp">${A.propSVG(k, c ? A.PAINT[c] : undefined)}</div>`); place(e, x, y); props.append(e);
  }
  const fr = D('layer friends'); st.append(fr);
  for (const [id, pose, x, y, o = {}] of spec.friends || []) {
    const e = D(`friend pose-${pose}${o.mirror ? ' mirror' : ''}${o.tree ? ' in-tree' : ''}`, `<div class="flook">${A.friendSVG(id)}</div>`);
    e.style.setProperty('--s', A.FRIENDS[id].scale); place(e, x, y); fr.append(e);
  }
  const g = A.GRASS[spec.setting];
  st.append(D('layer grass-b', SVG(g.back)), D('layer grass-f', SVG(g.front)));
  st.append(D('layer tint t-' + (set.indoors ? 'indoors' : time)));
  const hz = (x, y, r) => { const h = D('halo'); h.style.setProperty('--r', r + 'px'); place(h, x, y); st.append(h); };
  if (time === 'night' && kind === 'moon') hz(cx, cy, 300);
  if (time === 'night') for (const [k, x, y] of spec.props || []) if (k === 'lantern') hz(x, y - 50, 170);
  if (time === 'night') for (const [k, x, y] of spec.props || []) if (k === 'lamp') hz(x, y - 80, 260);
  if (time === 'night' && set.windowGlow) hz(set.windowGlow[0], set.windowGlow[1], 260);
  st.append(D('layer light'), D('layer grain'));
  return st;
}
function mount(spec) { const root = document.getElementById('root'); root.innerHTML = ''; const s = stageHTML(spec); s.id = 'stage'; root.append(s); }

function cellFriend(id, pose) {
  const c = D('cell fr'); const f = D(`friend pose-${pose}`, `<div class="flook">${A.friendSVG(id)}</div>`);
  c.append(f); c.append(D('lab', `${id} · ${pose}`)); return c;
}
function cellProp(k) {
  const c = D('cell pr'); const p = A.PROPS[k]; const big = Math.max(p.w, p.h);
  const e = D('prop p-' + k + ' has-nose has-scarf', `<div class="pp" style="--ps:${Math.min(2.4, 110 / big).toFixed(3)}">${A.propSVG(k)}</div>`);
  c.append(e); c.append(D('lab', k)); return c;
}
function sheet(spec) {
  const root = document.getElementById('root'); root.innerHTML = '';
  const sh = D('', ''); sh.id = 'sheet'; root.append(sh);
  sh.append(D('', `<h1>Kit 1.0, final art: 3 settings, 21 props, 7 friends</h1><p class="note">Made by docs/design/style/render_kit.py from prototype/src/art.js. Public friends only. Shadows, light, tint and paper fibre are added by the render, as the app does; the drawings carry the plain-vector paper edge.</p>`));
  sh.append(D('', '<h2>Friends: happy, sleepy, worried</h2>'));
  const gf = D('grid'); for (const id of spec.friends) for (const p of ['happy', 'sleepy', 'worried']) gf.append(cellFriend(id, p)); sh.append(gf);
  sh.append(D('', '<h2>Props</h2>'));
  const gp = D('grid'); for (const k of spec.props) gp.append(cellProp(k)); sh.append(gp);
  sh.append(D('', '<h2>Settings, every time of day (empty, with front grass)</h2>'));
  const gs = D('grid');
  for (const [sid, time] of spec.settings) {
    const c = D('cell st'); const t = D('thumb'); t.append(stageHTML({ setting: sid, time, id: 'x' })); c.append(t);
    c.append(D('lab', `${sid} · ${time}`)); gs.append(c);
  }
  sh.append(gs);
}
"""

# Where things stand (stage units; spots, zones and props come from art.js)
SCENES = {
    "pond-day": dict(setting="pond", time="day",
        props=[["apple", 110, 252], ["apple", 290, 250], ["apple", 160, 304], ["lily-pad", 618, 490], ["lily-pad", 842, 504],
               ["lily-pad", 925, 532], ["stone", 505, 516], ["flower", 470, 650, "pink"], ["flower", 800, 656, "yellow"]],
        friends=[["pip", "happy", 330, 632, {"mirror": True}], ["fern", "happy", 738, 548, {}], ["bo", "happy", 600, 646, {}]]),
    "forest-night": dict(setting="forest", time="night",
        props=[["lantern", 700, 610], ["mushroom", 400, 652], ["mushroom", 450, 658],
               ["firefly", 380, 440], ["firefly", 500, 380], ["firefly", 660, 450], ["firefly", 760, 390], ["star", 300, 170],
               ["star", 575, 160], ["acorn", 960, 652]],
        friends=[["luna", "sleepy", 250, 630, {"mirror": True}], ["olive", "happy", 1038, 418, {"tree": True}], ["hazel", "sleepy", 560, 642, {"mirror": True}]]),
    "snowy-hill-day": dict(setting="snowy-hill", time="day",
        props=[["snowman", 528, 614], ["sled", 1128, 600], ["gift", 226, 604, "red"], ["carrot", 330, 660], ["bell", 130, 652]],
        friends=[["bo", "happy", 404, 634, {}], ["tully", "worried", 680, 642, {"mirror": True}], ["pip", "happy", 1062, 462, {"tree": True}]]),
}

PUBLIC_FRIENDS = [k for k in ("pip", "fern", "tully", "olive", "bo", "hazel", "luna")]
SETTING_TIMES = [(sid, t) for sid, s in KIT["settings"].items() for t in s["times"]]


def page():
    return (f"<!doctype html><meta charset=utf-8><style>{CSS}</style><div id=root></div><script>{ART_JS}\n</script>"
            f"<script>document.body.insertAdjacentHTML('afterbegin', ART.DEFS);{JS}</script>")


def main():
    what = sys.argv[1] if len(sys.argv) > 1 else "all"
    from PIL import Image
    errs = []
    with sync_playwright() as p:
        b = p.chromium.launch()
        f = HERE / ".tmp_kit.html"
        f.write_text(page())

        def open_page(scale, w=W, h=H):
            pg = b.new_page(viewport={"width": w, "height": h}, device_scale_factor=scale)
            pg.on("pageerror", lambda e: errs.append(str(e)))
            pg.goto(f.as_uri())
            return pg

        assert set(PUBLIC_FRIENDS) <= set(KIT["friends"]), "kit.json lacks a public friend"
        props = list(KIT["props"].keys())
        if what in ("sheet", "all"):
            pg = open_page(1, 1960, 1000)
            pg.evaluate("spec => sheet(spec)", dict(friends=PUBLIC_FRIENDS, props=props, settings=SETTING_TIMES))
            pg.wait_for_timeout(500)
            pg.locator("#sheet").screenshot(path=str(HERE / "kit-1.0.png"))
            pg.close()
        if what in ("scenes", "all"):
            for name, spec in SCENES.items():
                pg = open_page(1.5)
                pg.evaluate("spec => mount(spec)", spec)
                pg.wait_for_timeout(500)
                tmp = HERE / ".tmp_scene.png"
                pg.locator("#stage").screenshot(path=str(tmp))
                Image.open(tmp).convert("RGB").save(HERE / f"scene-{name}.jpg", quality=88)
                tmp.unlink()
                pg.close()
        b.close()
        f.unlink()
    if errs:
        raise SystemExit("page errors: " + "; ".join(errs))


if __name__ == "__main__":
    main()
