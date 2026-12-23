"""Sample scene for the style guide (task 1964): option A, polished. Pond, day, Pip and Fern, with an empty,
lit place in the right third for one more friend.

usage: python3 docs/design/style/render_sample.py   (needs playwright + chromium)
Writes sample-a.png (2360x1640) next to this script. Uses prototype/src/art.js as it is; changes nothing else.
Pass --with-spot to also write sample-a-spot.png, the same scene with the free place marked (for the guide's check).
"""
import importlib.util, pathlib, sys
from playwright.sync_api import sync_playwright

HERE = pathlib.Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location("render_a", HERE / "../art-options/render_a.py")
ra = importlib.util.module_from_spec(spec); spec.loader.exec_module(ra)

# The free place: the setting's "right" spot (stage units). Nothing is drawn within 150 units of it.
FREE = (1010, 630)

# Two rows of grass in front: a back row (lighter, smaller) and a front row (darker, bigger), each with its own
# paper edge and shadow, so the front row is clearly nearer than the friends.
def tufts(row):
    out = []
    for x, h, c in row:
        out.append(f'<path d="M{x} 826 q-7 -{h} -12 -{h+16} q10 7 14 {h} q5 -{h-4} 17 -{h+10} q-8 {h} -5 {h+16}Z" fill="{c}"/>')
    return "".join(out)

BACK = [(40, 30, "#6DBB57"), (210, 36, "#74C25E"), (430, 28, "#6DBB57"), (655, 34, "#74C25E"), (880, 30, "#6DBB57"),
        (1070, 36, "#74C25E"), (1160, 30, "#6DBB57")]
FRONT = [(70, 58, "#3F8F3A"), (170, 72, "#4C9A3F"), (340, 54, "#3F8F3A"), (560, 66, "#4C9A3F"), (760, 52, "#3F8F3A"),
         (950, 62, "#4C9A3F"), (1130, 70, "#3F8F3A")]
# the tufts must not stand in the free place (y 700+ is below it, but keep a gap)
assert all(abs(x - FREE[0]) > 40 for x, _, _ in BACK + FRONT)

JS = r"""
function sample() {
  const A = window.ART, set = A.SETTINGS.pond, st = document.getElementById('stage');
  st.className = 'look-polished'; st.innerHTML = '';
  const sky = D('layer sky'); sky.style.background = `linear-gradient(${set.sky.day[0]}, ${set.sky.day[1]} 60%)`; st.append(sky);
  for (const [x, y, s] of [[420, 150, 1.3], [760, 270, .9]]) { const c = D('cloud', `<svg viewBox="-80 -60 160 100" width="${160*s}" height="${100*s}">${A.cloud(0,0,1)}</svg>`); place(c, x, y); sky.append(c); }
  const sun = D('celestial bliss', A.SUN); place(sun, ...set.celestial.day.slice(1)); sky.append(sun);
  st.append(D('layer far', `<svg class="bg" viewBox="0 0 1180 820" width="1180" height="820">${set.far}</svg>`));
  st.append(D('layer mid', `<svg class="bg" viewBox="0 0 1180 820" width="1180" height="820">${set.mid}</svg>`));
  const props = D('layer props'); st.append(props);
  const put = (kind, [x, y]) => { const e = D('prop', `<div class="pp">${A.propSVG(kind)}</div>`); place(e, x, y); props.append(e); };
  const w = set.zones.water;
  put('lily-pad', w[0]); put('stone', w[4]); put('stone', w[1]); put('lily-pad', w[2]); put('lily-pad', w[3]);
  put('flower', [470, 662]); put('flower', [612, 668]); put('flower', [92, 650]);
  const light = D('layer glow'); st.append(light);            // light under the friends: the free place
  const fr = D('layer friends'); st.append(fr);
  const friend = (id, pose, [x, y], mirror) => { const e = D(`friend pose-${pose}${mirror ? ' mirror' : ''}`, `<div class="flook">${A.friendSVG(id)}</div>`); e.style.setProperty('--s', A.FRIENDS[id].scale); place(e, x, y); fr.append(e); return e; };
  friend('pip', 'happy', [380, 650], true);
  friend('fern', 'happy', [738, 566], false);
  const front = D('layer front', `<svg viewBox="0 0 1180 820" width="1180" height="820">
     <g style="filter:url(#p-far)">%BACK%</g><g style="filter:url(#p-prop)">%FRONT%</g></svg>`);
  st.append(front);
  st.append(D('layer light'));
  st.append(D('layer grain'));
}
sample();
"""

EXTRA_CSS = """
.glow{background:radial-gradient(ellipse 250px 80px at 1010px 650px,rgba(255,248,200,.78),rgba(255,244,176,.40) 55%,rgba(255,240,170,0) 100%),
 radial-gradient(ellipse 380px 130px at 1010px 650px,rgba(255,236,160,.34),rgba(255,236,160,0) 100%),
 radial-gradient(ellipse 120px 300px at 1010px 330px,rgba(255,240,180,.16),rgba(255,240,180,0) 100%)}
.glow2{background:radial-gradient(ellipse 130px 40px at 1010px 660px,rgba(255,255,225,.45),rgba(255,255,225,0) 100%);
 mix-blend-mode:soft-light}
.trunk{position:absolute;left:96px;top:700px;width:180px;height:30px;border-radius:50%;background:radial-gradient(ellipse at center,rgba(43,30,16,.34),rgba(43,30,16,0) 70%)}
.front svg{display:block}
"""

SPOT_JS = """(function(){const st=document.getElementById('stage');const d=D('layer');
d.innerHTML='<svg viewBox="0 0 1180 820" width="1180" height="820"><circle cx="1010" cy="630" r="150" fill="none" stroke="#C1121F" stroke-width="3" stroke-dasharray="10 8"/></svg>';st.append(d);})()"""


def main():
    page_js = JS.replace("%BACK%", tufts(BACK)).replace("%FRONT%", tufts(FRONT))
    page_js = page_js.replace("const light = D('layer glow'); st.append(light);",
                              "st.append(D('trunk')); st.append(D('layer glow')); st.append(D('layer glow2'));")
    with sync_playwright() as p:
        b = p.chromium.launch(); errs = []
        def shot(name, extra=""):
            pg = b.new_page(viewport={"width": ra.W, "height": ra.H}, device_scale_factor=2)
            pg.on("pageerror", lambda e: errs.append(str(e)))
            f = HERE / f".tmp_{name}.html"
            html = ra.page(page_js + extra).replace("</style>", EXTRA_CSS + "</style>", 1)
            f.write_text(html); pg.goto(f.as_uri()); pg.wait_for_timeout(600)
            pg.screenshot(path=str(HERE / f"{name}.png")); pg.close(); f.unlink()
        shot("sample-a")
        if "--with-spot" in sys.argv: shot("sample-a-spot", SPOT_JS)
        b.close()
        if errs: raise SystemExit("page errors: " + "; ".join(errs))

main()
