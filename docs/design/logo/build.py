"""Logo concepts for Giggle Hollow. Plain shapes only (no filters), so the pick converts to an Android vector.

usage: python3 docs/design/logo/build.py     writes <concept>.svg and concepts.html next to this script
"""
import base64
import pathlib

HERE = pathlib.Path(__file__).resolve().parent
FONT = base64.b64encode((HERE / "../../../prototype/fonts/Fredoka.woff2").read_bytes()).decode()
INK, PAPER = "#3b2f2f", "#FFFBEF"


def eye(x, y, r):
    return (f'<circle cx="{x}" cy="{y}" r="{r}" fill="{INK}"/><circle cx="{x + r * .34}" cy="{y - r * .4}" r="{r * .38}" fill="#fff"/>'
            f'<circle cx="{x - r * .35}" cy="{y + r * .38}" r="{r * .16}" fill="#fff" opacity=".8"/>')


def smile_eye(x, y, r, w):
    return f'<path d="M{x - r} {y + r * .35} Q{x} {y - r * 1.15} {x + r} {y + r * .35}" stroke="{INK}" stroke-width="{w}" fill="none" stroke-linecap="round"/>'


def cheek(x, y, rx, ry):
    return f'<ellipse cx="{x}" cy="{y}" rx="{rx}" ry="{ry}" fill="#FF8FA3" opacity=".75"/>'


def star(x, y, r, c="#FFD447"):
    import math
    p = [(x + math.sin(i * math.pi / 5) * r * (1 if i % 2 == 0 else .5), y - math.cos(i * math.pi / 5) * r * (1 if i % 2 == 0 else .5)) for i in range(10)]
    return f'<path d="M{" L".join(f"{a:.1f} {b:.1f}" for a, b in p)}Z" fill="{c}" stroke="{c}" stroke-width="{r * .3:.1f}" stroke-linejoin="round"/>'


def leaf(x, y, rot, s, c):
    return f'<g transform="translate({x} {y}) rotate({rot}) scale({s})"><path d="M0 0 C-34 -26 -34 -76 0 -104 C34 -76 34 -26 0 0Z" fill="{c}"/><path d="M0 -12 V-74" stroke="{PAPER}" stroke-width="6" stroke-linecap="round" opacity=".55"/></g>'


def olive():
    """Olive looks out of the round hollow of her tree and laughs."""
    leaves = "".join(leaf(*a) for a in [
        (66, 128, -52, 1.25, "#6CC476"), (138, 66, -24, 1.2, "#8AD48F"), (446, 128, 52, 1.25, "#6CC476"), (374, 66, 24, 1.2, "#8AD48F"),
        (64, 470, -128, 1.05, "#8AD48F"), (448, 470, 128, 1.05, "#8AD48F")])
    return f"""
<rect width="512" height="512" fill="#4FA65A"/>{leaves}
<circle cx="256" cy="272" r="206" fill="#2B1E10" opacity=".22"/>
<circle cx="256" cy="260" r="208" fill="{PAPER}"/><circle cx="256" cy="260" r="198" fill="#7A4B2A"/>
<circle cx="256" cy="260" r="172" fill="#33254F"/>
<clipPath id="ol"><path d="M0 0 H512 V260 H428 A172 172 0 0 1 84 260 H0Z"/></clipPath>
<g clip-path="url(#ol)">
<path d="M114 290 L128 112 L226 164Z M398 290 L384 112 L286 164Z" fill="#B47B52" stroke="#B47B52" stroke-width="16" stroke-linejoin="round"/>
<ellipse cx="256" cy="300" rx="150" ry="150" fill="#B47B52"/>
<ellipse cx="256" cy="432" rx="92" ry="80" fill="#F3DDB8"/>
</g>
<circle cx="188" cy="258" r="70" fill="#FFF3DC" stroke="#F2B84B" stroke-width="12"/><circle cx="324" cy="258" r="70" fill="#FFF3DC" stroke="#F2B84B" stroke-width="12"/>
{eye(196, 260, 40)}{eye(316, 260, 40)}
{cheek(146, 330, 22, 14)}{cheek(366, 330, 22, 14)}
<path d="M218 316 Q256 300 294 316 Q290 382 256 386 Q222 382 218 316Z" fill="#8C2F39"/><path d="M234 366 Q256 346 278 366 Q268 384 256 385 Q244 384 234 366Z" fill="#FF8FA3"/>
<path d="M204 320 Q256 254 308 320 Q256 342 204 320Z" fill="#F59E2E"/>"""


def fern():
    """Fern's whole face, giggling with closed eyes."""
    return f"""
<rect width="512" height="512" fill="#FFD54A"/>
<circle cx="256" cy="250" r="236" fill="#FFE58A"/>
<g fill="#2B1E10" opacity=".16"><circle cx="152" cy="180" r="88"/><circle cx="360" cy="180" r="88"/><path d="M-10 540 V372 C20 220 140 192 256 192 C372 192 492 220 522 372 V540Z"/></g>
<g fill="{PAPER}"><circle cx="152" cy="168" r="96"/><circle cx="360" cy="168" r="96"/><path d="M-20 540 V350 C16 206 136 170 256 170 C376 170 496 206 532 350 V540Z"/></g>
<g fill="#66BB4A"><circle cx="152" cy="168" r="84"/><circle cx="360" cy="168" r="84"/><path d="M-20 540 V368 C16 218 136 182 256 182 C376 182 496 218 532 368 V540Z"/></g>
<circle cx="152" cy="166" r="60" fill="#fff"/><circle cx="360" cy="166" r="60" fill="#fff"/>
{smile_eye(152, 170, 36, 18)}{smile_eye(360, 170, 36, 18)}
{cheek(80, 322, 40, 27)}{cheek(432, 322, 40, 27)}
<path d="M134 304 Q256 344 378 304 Q372 452 256 456 Q140 452 134 304Z" fill="#7E2432" stroke="#2F4A22" stroke-width="12" stroke-linejoin="round"/>
<path d="M176 414 Q256 344 336 414 Q306 450 256 450 Q206 450 176 414Z" fill="#FF8FA3"/>
<circle cx="236" cy="262" r="6" fill="#3E7F2B"/><circle cx="276" cy="262" r="6" fill="#3E7F2B"/>"""


def bo():
    """Bo peeks out of a hollow in the hill at bedtime."""
    return f"""
<rect width="512" height="512" fill="#4A3F8F"/><circle cx="256" cy="150" r="250" fill="#5B4FA8"/>
<circle cx="420" cy="92" r="44" fill="#FFE9A8"/><circle cx="402" cy="80" r="38" fill="#5B4FA8"/>
{star(82, 104, 24)}{star(52, 200, 13, "#FFE9A8")}{star(452, 210, 14, "#FFE9A8")}
<path d="M-20 540 V330 C60 236 160 206 256 206 C352 206 452 236 532 330 V540Z" fill="#2B1E10" opacity=".25"/>
<path d="M-20 540 V322 C60 224 160 192 256 192 C352 192 452 224 532 322 V540Z" fill="{PAPER}"/>
<path d="M-20 540 V336 C60 238 160 206 256 206 C352 206 452 238 532 336 V540Z" fill="#57B062"/>
<path d="M74 540 V404 A182 182 0 0 1 438 404 V540Z" fill="#2A1F45"/>
<g><g transform="rotate(-9 204 170)"><ellipse cx="204" cy="172" rx="50" ry="116" fill="#FFFDF8" stroke="#DDD2C4" stroke-width="8"/><ellipse cx="204" cy="180" rx="26" ry="82" fill="#F9B8C6"/></g>
<g transform="rotate(9 308 170)"><ellipse cx="308" cy="172" rx="50" ry="116" fill="#FFFDF8" stroke="#DDD2C4" stroke-width="8"/><ellipse cx="308" cy="180" rx="26" ry="82" fill="#F9B8C6"/></g>
<ellipse cx="256" cy="372" rx="142" ry="132" fill="#FFFDF8" stroke="#DDD2C4" stroke-width="8"/></g>
{eye(200, 352, 30)}{eye(312, 352, 30)}{cheek(154, 404, 27, 19)}{cheek(358, 404, 27, 19)}
<path d="M236 386 Q256 376 276 386 Q270 410 256 412 Q242 410 236 386Z" fill="#F06F98"/>
<path d="M216 420 Q236 428 256 412 Q276 428 296 420 Q290 466 256 468 Q222 466 216 420Z" fill="#8C2F39"/><path d="M236 454 Q256 436 276 454 Q268 467 256 467 Q244 467 236 454Z" fill="#FF8FA3"/>
<path d="M-20 540 V468 Q256 506 532 468 V540Z" fill="#6CC476"/>
<g fill="#FFFDF8" stroke="#DDD2C4" stroke-width="8"><ellipse cx="150" cy="462" rx="44" ry="32"/><ellipse cx="362" cy="462" rx="44" ry="32"/></g>
<path d="M138 454 V474 M162 454 V474 M350 454 V474 M374 454 V474" stroke="#DDD2C4" stroke-width="7" stroke-linecap="round"/>"""


def pip():
    """Pip laughs over the top of an open storybook."""
    return f"""
<rect width="512" height="512" fill="#5EC3EE"/><circle cx="256" cy="230" r="214" fill="#9BDDF7"/>
<circle cx="256" cy="222" r="170" fill="#2B1E10" opacity=".14"/>
<path d="M216 90 C196 26 252 12 258 48 C278 6 336 34 298 96Z" fill="{PAPER}" stroke="{PAPER}" stroke-width="20" stroke-linejoin="round"/>
<circle cx="256" cy="212" r="168" fill="{PAPER}"/><circle cx="256" cy="212" r="156" fill="#FFD54A"/>
<path d="M216 90 C196 26 252 12 258 48 C278 6 336 34 298 96Z" fill="#FFD54A"/>
{eye(186, 200, 31)}{eye(326, 200, 31)}{cheek(142, 262, 28, 20)}{cheek(370, 262, 28, 20)}
<path d="M200 246 Q256 262 312 246 Q306 318 256 322 Q206 318 200 246Z" fill="#8C2F39"/><path d="M228 306 Q256 282 284 306 Q272 321 256 321 Q240 321 228 306Z" fill="#FF8FA3"/>
<path d="M190 248 Q256 186 322 248 Q256 274 190 248Z" fill="#FF9F43"/>
<path d="M26 350 Q150 296 256 362 Q362 296 486 350 V540 H26Z" fill="#2B1E10" opacity=".2"/>
<path d="M22 344 Q150 288 256 352 Q362 288 490 344 V540 H22Z" fill="#E8505B"/>
<path d="M50 340 Q160 288 256 350 V520 Q160 462 50 500Z" fill="{PAPER}"/><path d="M462 340 Q352 288 256 350 V520 Q352 462 462 500Z" fill="#FFF1D0"/>
<path d="M256 350 V520" stroke="#E3CFA0" stroke-width="8"/>
<path d="M96 416 Q160 398 214 422 M96 452 Q146 436 186 450 M298 422 Q352 398 416 416 M298 458 Q340 438 380 446" stroke="#E3CFA0" stroke-width="13" stroke-linecap="round" fill="none"/>"""


CONCEPTS = [("a-olive", "A. Olive in the hollow", olive, "#3F7F49"), ("b-fern", "B. Fern's giggle", fern, "#4E9F35"),
            ("c-pip", "C. Pip and the storybook", pip, "#E8505B"), ("d-bo", "D. Bo at bedtime", bo, "#4A3F8F")]


def svg(fn, uid="", size=""):
    body = fn().replace('id="ol"', f'id="ol{uid}"').replace("url(#ol)", f"url(#ol{uid})")
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" {size}>{body}\n</svg>'


def page():
    n = 0

    def icon(fn, px, cls="ic"):
        nonlocal n
        n += 1
        return f'<span class="{cls}" style="width:{px}px;height:{px}px;border-radius:{px * .225:.1f}px">{svg(fn, n)}</span>'

    cards = ""
    for cid, title, fn, color in CONCEPTS:
        others = ["#F28C6A", "#6FA8DC", "#C9CED6", "#8E7CC3", "#F6C453", "#7FB77E", "#444B59"]
        apps = "".join(f'<div class="app"><span class="ic" style="width:60px;height:60px;border-radius:13.5px;background:{c}"></span><i></i></div>' for c in others)
        home = apps.split('<div class="app">')
        home.insert(3, f'{icon(fn, 60)}<b>Giggle Hollow</b></div>')
        cards += f"""<section id="{cid}"><h2>{title}</h2><div class="row">{icon(fn, 300)}
<div class="col"><div class="lock">{icon(fn, 104)}<span class="wm" style="color:{color}">Giggle<br>Hollow</span></div>
<div class="sizes">{icon(fn, 96)}{icon(fn, 60)}{icon(fn, 48)}{icon(fn, 32)}{icon(fn, 72, 'ic round')}</div></div>
<div class="home">{'<div class="app">'.join(home)}</div></div></section>"""
    return f"""<!doctype html><meta charset="utf-8"><meta name="viewport" content="width=device-width"><title>Giggle Hollow logo</title><style>
@font-face{{font-family:Fredoka;src:url(data:font/woff2;base64,{FONT}) format('woff2');font-weight:300 700}}
*{{box-sizing:border-box}}body{{margin:0;padding:28px;background:#F4F1EA;font-family:Fredoka,sans-serif;color:{INK}}}h1{{margin:0 0 18px;font-weight:600}}
section{{background:#fff;border-radius:24px;padding:22px 26px;margin-bottom:22px;max-width:1240px}}h2{{margin:0 0 14px;font-weight:600;font-size:24px}}
.row{{display:flex;gap:36px;align-items:center;flex-wrap:wrap}}.col{{display:flex;flex-direction:column;gap:30px;width:390px}}
.ic{{display:inline-block;overflow:hidden;flex:none;box-shadow:0 2px 6px #0003}}.ic svg{{display:block;width:100%;height:100%}}.round{{border-radius:50%!important}}
.lock{{display:flex;align-items:center;gap:20px}}.wm{{font-weight:700;font-size:58px;line-height:1.06;letter-spacing:-.5px}}.sizes{{display:flex;gap:18px;align-items:center}}
.home{{width:380px;height:236px;border-radius:26px;background:linear-gradient(160deg,#9EC9E8,#F3C9B4);display:grid;grid-template-columns:repeat(4,1fr);align-content:center;gap:18px 0;padding:10px}}
.app{{display:flex;flex-direction:column;align-items:center;gap:6px;height:84px}}.app b{{font-weight:500;font-size:12px;color:#fff;text-shadow:0 1px 2px #0007;white-space:nowrap}}.app i{{width:38px;height:7px;border-radius:4px;background:#fff9;margin-top:4px}}
</style><h1>Giggle Hollow: four logo ideas</h1>{cards}"""


for cid, _, fn, _ in CONCEPTS:
    (HERE / f"{cid}.svg").write_text(svg(fn, size='width="512" height="512"') + "\n")
(HERE / "concepts.html").write_text(page())
print("ok")
