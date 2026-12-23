"""The style sample with one new friend, Otto the otter, made in the two possible ways (task 1964).

usage: python3 docs/design/style/render_friend.py   (needs playwright + chromium; otto-ai.png is FLUX.2 [klein] 4B,
seed 52, 4 steps, one of 6 tries, cut out by script)
Writes sample-otto-drawn.jpg (our own vector art) and sample-otto-ai.jpg (FLUX.2 [klein] 4B, cut out by script).
"""
import base64
import importlib.util
import json
import pathlib
import sys

from playwright.sync_api import sync_playwright

HERE = pathlib.Path(__file__).resolve().parent
src = (HERE / "render_sample.py").read_text().rsplit("\nmain()", 1)[0]
rs = importlib.util.module_from_spec(importlib.util.spec_from_loader("render_sample", None))
rs.__file__ = str(HERE / "render_sample.py")
exec(compile(src, "render_sample.py", "exec"), rs.__dict__)

INK, FUR, DARK, CREAM = "#3b2f2f", "#A8653F", "#7E4A2C", "#F6E3C5"


def eye(x, y, r=8.5):
    return f'<circle cx="{x}" cy="{y}" r="{r}" fill="{INK}"/><circle cx="{x + r * .35}" cy="{y - r * .42}" r="{r * .4}" fill="#fff"/>'


# Feet at (0,0), viewBox -100 -198 200 208, parts as in docs/STYLE_GUIDE.md section 3.
OTTO = f"""<svg viewBox="-100 -198 200 208"><g class="fbody">
<g class="tail"><path d="M20 -34 C44 -22 60 -16 78 -26 C92 -34 100 -22 90 -12 C74 4 38 0 14 -8Z" fill="{DARK}"/></g>
<path d="M-42 -54 C-42 -108 42 -108 42 -54 C44 -20 28 -8 0 -8 C-28 -8 -44 -20 -42 -54Z" fill="{FUR}"/>
<ellipse cx="-3" cy="-46" rx="27" ry="33" fill="{CREAM}"/>
<ellipse cx="-24" cy="-8" rx="22" ry="10" fill="{DARK}"/><ellipse cx="22" cy="-8" rx="22" ry="10" fill="{DARK}"/>
<g class="arm-l"><path d="M-40 -74 C-50 -58 -40 -44 -22 -46 C-12 -48 -12 -60 -22 -62 C-28 -64 -30 -70 -28 -78Z" fill="{DARK}"/></g>
<g class="arm-r"><path d="M40 -74 C50 -58 38 -44 18 -46 C8 -48 8 -60 18 -62 C24 -64 28 -70 28 -78Z" fill="{DARK}"/></g>
<g class="head"><circle cx="-42" cy="-154" r="12" fill="{DARK}"/><circle cx="36" cy="-154" r="12" fill="{DARK}"/>
<path d="M-56 -124 C-56 -160 -30 -174 -3 -174 C24 -174 50 -160 50 -124 C50 -98 24 -86 -3 -86 C-30 -86 -56 -98 -56 -124Z" fill="{FUR}"/>
<path d="M-44 -112 C-44 -128 -22 -132 -6 -124 C10 -132 34 -128 34 -112 C34 -96 14 -89 -5 -89 C-24 -89 -44 -96 -44 -112Z" fill="{CREAM}"/>
<ellipse cx="-6" cy="-125" rx="10" ry="7" fill="{INK}"/><circle cx="-3" cy="-127.5" r="2.2" fill="#fff" opacity=".8"/>
<path d="M-22 -108 Q-14 -100 -6 -109 Q2 -100 10 -108" stroke="{INK}" stroke-width="3.8" fill="none" stroke-linecap="round"/>
{eye(-30, -138)}{eye(20, -138)}
<ellipse cx="-42" cy="-120" rx="9" ry="6" fill="#FF8FA3" opacity=".6"/><ellipse cx="34" cy="-120" rx="9" ry="6" fill="#FF8FA3" opacity=".6"/>
</g></g></svg>"""


def main():
    ai = base64.b64encode((HERE / "otto-ai.png").read_bytes()).decode()
    # the picture is cropped to the otter: feet at the bottom edge, as tall as the drawn one
    pic = f'<svg viewBox="-100 -198 200 208"><image href="data:image/png;base64,{ai}" x="-100" y="-176" width="200" height="178" preserveAspectRatio="xMidYMax meet"/></svg>'
    js = rs.JS.replace("%BACK%", rs.tufts(rs.BACK)).replace("%FRONT%", rs.tufts(rs.FRONT)).replace(
        "const light = D('layer glow'); st.append(light);",
        "st.append(D('trunk')); st.append(D('layer glow')); st.append(D('layer glow2'));")
    add = "(()=>{const e=D('friend pose-happy','<div class=\"flook\">'+%s+'</div>');e.style.setProperty('--s',.95);place(e,985,650);document.querySelector('.friends').append(e);})();"
    with sync_playwright() as p:
        b = p.chromium.launch()
        errs = []
        for name, art in (("drawn", OTTO), ("ai", pic)):
            pg = b.new_page(viewport={"width": rs.ra.W, "height": rs.ra.H}, device_scale_factor=1.5)
            pg.on("pageerror", lambda e: errs.append(str(e)))
            f = HERE / ".tmp_friend.html"
            f.write_text(rs.ra.page(js + add % json.dumps(art)).replace("</style>", rs.EXTRA_CSS + "</style>", 1))
            pg.goto(f.as_uri())
            pg.wait_for_timeout(700)
            pg.screenshot(path=str(HERE / f"sample-otto-{name}.jpg"), type="jpeg", quality=90)
            pg.close()
            f.unlink()
        b.close()
    if errs:
        sys.exit("page errors: " + "; ".join(errs))


main()
