"""Option A renders for the art-options page (task 1963): the pond scene with Pip and Fern,
drawn from the repo's own art (prototype/src/art.js), as it is today and polished.

usage: python3 docs/design/art-options/render_a.py   (needs playwright + chromium)
Writes a-today.png, a-paper.png, a-polished.png and a-poses.png next to this script.
"""
import pathlib
from playwright.sync_api import sync_playwright

HERE = pathlib.Path(__file__).resolve().parent
ART_JS = (HERE / "../../../prototype/src/art.js").resolve().read_text()
W, H = 1180, 820

# Shared scene: Pip (left spot) and Fern (water spot) at the pond, day.
SCENE_JS = r"""
const A = window.ART, set = A.SETTINGS.pond;
const D = (c, h) => { const e = document.createElement('div'); e.className = c; if (h) e.innerHTML = h; return e; };
const place = (el, x, y) => { el.style.left = x + 'px'; el.style.top = y + 'px'; };
function build(look) {
  const st = document.getElementById('stage'); st.className = 'look-' + look; st.innerHTML = '';
  const sky = D('layer sky'); sky.style.background = `linear-gradient(${set.sky.day[0]}, ${set.sky.day[1]} 60%)`; st.append(sky);
  for (const [x, y, s] of [[420, 150, 1.3], [760, 270, .9]]) { const c = D('cloud', `<svg viewBox="-80 -60 160 100" width="${160*s}" height="${100*s}">${A.cloud(0,0,1)}</svg>`); place(c, x, y); sky.append(c); }
  const sun = D('celestial', A.SUN); place(sun, ...set.celestial.day.slice(1)); sun.classList.add('bliss'); sky.append(sun);
  st.append(D('layer far', `<svg class="bg" viewBox="0 0 1180 820" width="1180" height="820">${set.far}</svg>`));
  st.append(D('layer mid', `<svg class="bg" viewBox="0 0 1180 820" width="1180" height="820">${set.mid}</svg>`));
  const props = D('layer props'); st.append(props);
  const put = (kind, [x, y]) => { const e = D('prop', `<div class="pp">${A.propSVG(kind)}</div>`); place(e, x, y); props.append(e); };
  set.zones.water.slice(0, 3).forEach((p, i) => put(i == 1 ? 'stone' : 'lily-pad', p));
  put('lily-pad', set.zones.water[3]); put('stone', set.zones.water[4]);
  put('flower', set.zones.front[0]); put('flower', set.zones.front[1]);
  const fr = D('layer friends'); st.append(fr);
  const friend = (id, pose, [x, y], mirror) => { const e = D(`friend pose-${pose}${mirror ? ' mirror' : ''}`, `<div class="flook">${A.friendSVG(id)}</div>`); e.style.setProperty('--s', A.FRIENDS[id].scale); place(e, x, y); fr.append(e); return e; };
  friend('pip', 'happy', [380, 650], true);
  friend('fern', 'happy', [760, 566], false);
  st.append(D('layer grain'));
}
function poses() {
  const st = document.getElementById('stage'); st.className = 'look-flat strip'; st.innerHTML = '<div class="layer sky" style="background:#EAF6FF"></div>';
  ['happy', 'sleepy', 'worried'].forEach((p, i) => { const e = D(`friend pose-${p}`, `<div class="flook">${A.friendSVG('pip')}</div>`); e.style.setProperty('--s', 1.5); place(e, 230 + i * 360, 560); st.append(e); });
}
"""

CSS = r"""
html,body{margin:0;background:#fff}
#stage{position:relative;width:1180px;height:820px;overflow:hidden}
.layer{position:absolute;inset:0}.bg{position:absolute;inset:0}
.cloud{position:absolute;transform:translate(-50%,-50%)}.celestial{position:absolute;transform:translate(-50%,-50%)}
.celestial .eh{display:none}.celestial.bliss .eh{display:inline}.celestial.bliss .eo{display:none}
.prop{position:absolute;transform:translate(-50%,calc(-100% + 40px))}.prop svg{display:block;overflow:visible}
.friend{position:absolute;width:180px;height:187px;transform:translate(-50%,calc(-100% + 9px)) scale(calc(var(--s,1)));transform-origin:50% calc(100% - 9px)}
.friend.mirror .flook{transform:scaleX(-1)}
.friend .flook{position:absolute;inset:0}.friend svg{width:100%;height:100%;overflow:visible;display:block}
.friend .eh,.friend .es,.friend .brow{display:none}
.friend.pose-sleepy .eo{display:none}.friend.pose-sleepy .es{display:inline}
.friend.pose-worried .brow{display:inline}
/* the prototype's own paper look */
.look-paper .far,.look-paper .mid,.look-paper .props .pp,.look-paper .friend .flook{filter:url(#f-paper)}
.look-paper .grain,.look-polished .grain{background-image:url("data:image/svg+xml;utf8,<svg xmlns='http://www.w3.org/2000/svg' width='300' height='300'><filter id='n'><feTurbulence type='fractalNoise' baseFrequency='.9' numOctaves='2' stitchTiles='stitch'/><feColorMatrix values='0 0 0 0 .5  0 0 0 0 .45  0 0 0 0 .4  0 0 0 .4 0'/></filter><rect width='300' height='300' filter='url(%23n)'/></svg>");opacity:.32;pointer-events:none}
/* our polish: white paper edge, depth-scaled shadows, paper fibre, warm light, vignette, tufts */
.look-polished .far{filter:url(#p-far)}.look-polished .mid{filter:url(#p-mid)}
.look-polished .props .pp{filter:url(#p-prop)}.look-polished .friend .flook{filter:url(#p-friend)}
.look-polished .sky{filter:saturate(1.05)}
.light{background:radial-gradient(ellipse at 84% 24%,rgba(255,236,170,.30),rgba(255,236,170,0) 50%),radial-gradient(ellipse at 50% 55%,rgba(255,255,255,0) 65%,rgba(60,40,20,.10) 125%);pointer-events:none}
"""

DEFS = r"""
<svg width="0" height="0" style="position:absolute"><defs>
<filter id="p-far" x="-5%" y="-5%" width="110%" height="115%">
 <feTurbulence type="fractalNoise" baseFrequency="0.02" numOctaves="2" seed="4" result="n"/>
 <feDisplacementMap in="SourceGraphic" in2="n" scale="5" xChannelSelector="R" yChannelSelector="G" result="d"/>
 <feMorphology in="d" operator="dilate" radius="2" result="dil"/><feFlood flood-color="#FFFBEF"/><feComposite in2="dil" operator="in" result="edge"/>
 <feMerge result="paper"><feMergeNode in="edge"/><feMergeNode in="d"/></feMerge>
 <feDropShadow in="paper" dx="0" dy="3" stdDeviation="2.2" flood-color="#3B2A1A" flood-opacity=".28"/></filter>
<filter id="p-mid" x="-5%" y="-5%" width="110%" height="115%">
 <feTurbulence type="fractalNoise" baseFrequency="0.02" numOctaves="2" seed="9" result="n"/>
 <feDisplacementMap in="SourceGraphic" in2="n" scale="5" xChannelSelector="R" yChannelSelector="G" result="d"/>
 <feMorphology in="d" operator="dilate" radius="3" result="dil"/><feFlood flood-color="#FFFBEF"/><feComposite in2="dil" operator="in" result="edge"/>
 <feMerge result="paper"><feMergeNode in="edge"/><feMergeNode in="d"/></feMerge>
 <feDropShadow in="paper" dx="0" dy="7" stdDeviation="4.5" flood-color="#3B2A1A" flood-opacity=".38"/></filter>
<filter id="p-prop" x="-20%" y="-20%" width="140%" height="150%">
 <feTurbulence type="fractalNoise" baseFrequency="0.7" numOctaves="1" seed="3" result="n"/>
 <feDisplacementMap in="SourceGraphic" in2="n" scale="1.6" xChannelSelector="R" yChannelSelector="G" result="d"/>
 <feMorphology in="d" operator="dilate" radius="2.5" result="dil"/><feFlood flood-color="#FFFBEF"/><feComposite in2="dil" operator="in" result="edge"/>
 <feMerge result="paper"><feMergeNode in="edge"/><feMergeNode in="d"/></feMerge>
 <feDropShadow in="paper" dx="0" dy="5" stdDeviation="2.6" flood-color="#3B2A1A" flood-opacity=".42"/></filter>
<filter id="p-friend" x="-20%" y="-20%" width="140%" height="150%">
 <feTurbulence type="fractalNoise" baseFrequency="0.7" numOctaves="1" seed="5" result="n"/>
 <feDisplacementMap in="SourceGraphic" in2="n" scale="1.6" xChannelSelector="R" yChannelSelector="G" result="d"/>
 <feMorphology in="d" operator="dilate" radius="4" result="dil"/><feFlood flood-color="#FFFBEF"/><feComposite in2="dil" operator="in" result="edge"/>
 <feMerge result="paper"><feMergeNode in="edge"/><feMergeNode in="d"/></feMerge>
 <feDropShadow in="paper" dx="0" dy="9" stdDeviation="4" flood-color="#2B1E10" flood-opacity=".45"/></filter>
</defs></svg>"""

TUFTS = "".join(
    f'<path d="M{x} 820 q{-6} -{h} {-10} -{h+14} q8 6 12 {h} q4 -{h-4} 14 -{h+8} q-6 {h} -4 {h+14}Z" fill="{c}"/>'
    for x, h, c in [(60, 40, "#4C9A3F"), (150, 56, "#5DAF4B"), (330, 36, "#4C9A3F"), (560, 48, "#5DAF4B"),
                    (860, 40, "#4C9A3F"), (1010, 60, "#5DAF4B"), (1130, 44, "#4C9A3F")])


def page(extra=""):
    return f"""<!doctype html><meta charset=utf-8><style>{CSS}</style>{DEFS}
<div id=stage></div><script>{ART_JS}\n</script>
<script>document.body.insertAdjacentHTML('afterbegin', ART.DEFS);{SCENE_JS}{extra}</script>"""


def main():
    with sync_playwright() as p:
        b = p.chromium.launch()
        errs = []
        def shot(name, js, look_wait=500):
            pg = b.new_page(viewport={"width": W, "height": H})
            pg.on("pageerror", lambda e: errs.append(str(e)))
            f = HERE / f".tmp_{name}.html"
            f.write_text(page(js))
            pg.goto(f.as_uri()); pg.wait_for_timeout(look_wait)
            pg.screenshot(path=str(HERE / f"{name}.png"), clip=({'x':0,'y':330,'width':W,'height':330} if name=='a-poses' else None)); pg.close(); f.unlink()
        # today: the flat vector art the app draws now
        shot("a-today", "build('flat')")
        # the prototype's paper pop-up filter
        shot("a-paper", "build('paper')")
        # polished: our extra paper work on the same drawings
        tufts = TUFTS.replace("'", "\\'")
        shot("a-polished", "build('polished');(function(){const st=document.getElementById('stage');"
             f"const g=D('layer tufts','<svg viewBox=\"0 0 1180 820\" width=\"1180\" height=\"820\" style=\"filter:url(#p-prop)\">{tufts}</svg>');"
             "st.insertBefore(g, st.querySelector('.grain'));st.insertBefore(D('layer light'), st.querySelector('.grain'));})()")
        shot("a-poses", "poses()")
        b.close()
        if errs:
            raise SystemExit("page errors: " + "; ".join(errs))

if __name__ == "__main__":
    main()
