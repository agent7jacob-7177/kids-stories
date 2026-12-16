"""Converts build/art-svg/*.svg into Compose resources.

Route 1 (Android-vector XML, drawable/) is used when the SVG only uses features VectorDrawable can carry.
Route 2 (PNG rendered by headless Chromium, drawable-xxhdpi/ or drawable-xhdpi/ for setting layers) is used
for items with patterns, gradients, dashes or group opacity. See docs/APP_ARCHITECTURE.md section 6.

usage: python3 tools/art_export/convert.py [--out DIR] [--force vector|png] [--only name ...]
Needs: python3 -m pip install --user playwright (Chromium is cached in ~/.cache/ms-playwright).
"""
import argparse
import json
import pathlib
import re
import sys
import xml.etree.ElementTree as ET

ROOT = pathlib.Path(__file__).resolve().parents[2]
SVG_DIR = ROOT / "build" / "art-svg"
RES = ROOT / "shared/src/commonMain/composeResources"
NS = "{http://www.w3.org/2000/svg}"


class Unsupported(Exception):
    pass


def num(v):
    s = f"{float(v):.3f}".rstrip("0").rstrip(".")
    return "0" if s in ("-0", "") else s


def parse_transform(t):
    ops = []
    for name, args in re.findall(r"(\w+)\(([^)]*)\)", t or ""):
        a = [float(x) for x in re.split(r"[\s,]+", args.strip()) if x]
        if name == "translate":
            ops.append(("translate", a[0], a[1] if len(a) > 1 else 0))
        elif name == "scale":
            ops.append(("scale", a[0], a[1] if len(a) > 1 else a[0]))
        elif name == "rotate":
            ops.append(("rotate", a[0], a[1] if len(a) > 1 else 0, a[2] if len(a) > 2 else 0))
        else:
            raise Unsupported(f"transform {name}")
    return ops


def group_open(op):
    if op[0] == "translate":
        return f'<group android:translateX="{num(op[1])}" android:translateY="{num(op[2])}">'
    if op[0] == "scale":
        return f'<group android:scaleX="{num(op[1])}" android:scaleY="{num(op[2])}">'
    return f'<group android:rotation="{num(op[1])}" android:pivotX="{num(op[2])}" android:pivotY="{num(op[3])}">'


def shape_path(el):
    tag = el.tag.replace(NS, "")
    f = lambda k, d=0: float(el.get(k, d))  # noqa: E731
    if tag == "path":
        return el.get("d")
    if tag in ("circle", "ellipse"):
        cx, cy = f("cx"), f("cy")
        rx, ry = (f("r"), f("r")) if tag == "circle" else (f("rx"), f("ry"))
        return (f"M{num(cx - rx)} {num(cy)}a{num(rx)} {num(ry)} 0 1 0 {num(2 * rx)} 0"
                f"a{num(rx)} {num(ry)} 0 1 0 {num(-2 * rx)} 0z")
    if tag == "rect":
        x, y, w, h = f("x"), f("y"), f("width"), f("height")
        rx = f("rx"); ry = f("ry", rx) if el.get("ry") else rx
        rx, ry = min(rx, w / 2), min(ry, h / 2)
        if not rx:
            return f"M{num(x)} {num(y)}h{num(w)}v{num(h)}h{num(-w)}z"
        return (f"M{num(x + rx)} {num(y)}h{num(w - 2 * rx)}a{num(rx)} {num(ry)} 0 0 1 {num(rx)} {num(ry)}"
                f"v{num(h - 2 * ry)}a{num(rx)} {num(ry)} 0 0 1 {num(-rx)} {num(ry)}"
                f"h{num(-(w - 2 * rx))}a{num(rx)} {num(ry)} 0 0 1 {num(-rx)} {num(-ry)}"
                f"v{num(-(h - 2 * ry))}a{num(rx)} {num(ry)} 0 0 1 {num(rx)} {num(-ry)}z")
    raise Unsupported(f"element {tag}")


INHERITED = ("fill", "stroke", "stroke-width", "stroke-linecap", "stroke-linejoin")


def emit(el, style, out):
    tag = el.tag.replace(NS, "")
    if tag == "defs":
        return
    st = dict(style)
    for k in INHERITED:
        if el.get(k) is not None:
            st[k] = el.get(k)
    for k in ("stroke-dasharray", "filter", "mask", "clip-path"):
        if el.get(k) is not None:
            raise Unsupported(k)
    ops = parse_transform(el.get("transform"))
    for op in ops:
        out.append(group_open(op))
    if tag == "g":
        if el.get("opacity") is not None:
            raise Unsupported("group opacity")
        for child in el:
            emit(child, st, out)
    else:
        fill, stroke = st.get("fill", "#000000"), st.get("stroke", "none")
        if "url(" in fill or "url(" in stroke:
            raise Unsupported("gradient or pattern fill")
        a = [f'android:pathData="{shape_path(el)}"']
        op = el.get("opacity")
        if fill != "none":
            a.append(f'android:fillColor="{fill}"')
            if op:
                a.append(f'android:fillAlpha="{op}"')
        if stroke != "none":
            a += [f'android:strokeColor="{stroke}"', f'android:strokeWidth="{st.get("stroke-width", "1")}"',
                  f'android:strokeLineCap="{st.get("stroke-linecap", "butt")}"',
                  f'android:strokeLineJoin="{st.get("stroke-linejoin", "miter")}"']
            if op:
                a.append(f'android:strokeAlpha="{op}"')
        out.append("<path " + " ".join(a) + "/>")
    for _ in ops:
        out.append("</group>")


def to_vector(svg_text):
    root = ET.fromstring(svg_text)
    vx, vy, vw, vh = [float(x) for x in root.get("viewBox").split()]
    out = []
    for child in root:
        emit(child, {}, out)
    head = ('<?xml version="1.0" encoding="utf-8"?>\n'
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            f'    android:width="{num(vw)}dp" android:height="{num(vh)}dp"\n'
            f'    android:viewportWidth="{num(vw)}" android:viewportHeight="{num(vh)}">\n')
    body = "\n".join("  " + x for x in out)
    if vx or vy:
        body = f'  <group android:translateX="{num(-vx)}" android:translateY="{num(-vy)}">\n{body}\n  </group>'
    return head + body + "\n</vector>\n"


def png_scale(name):
    return 2 if name.startswith("setting_") else 3


def render_pngs(items, out_dirs):
    from playwright.sync_api import sync_playwright
    with sync_playwright() as p:
        b = p.chromium.launch()
        for name in items:
            svg = (SVG_DIR / f"{name}.svg").read_text()
            m = re.search(r'viewBox="([^"]+)"', svg)
            w, h = [float(x) for x in m.group(1).split()[2:]]
            sc = png_scale(name)
            pg = b.new_page(viewport={"width": int(w), "height": int(h)}, device_scale_factor=sc)
            pg.set_content(f'<html><body style="margin:0;background:transparent">{svg}</body></html>')
            dest = out_dirs[sc]
            dest.mkdir(parents=True, exist_ok=True)
            pg.screenshot(path=str(dest / f"{name}.png"), omit_background=True,
                          clip={"x": 0, "y": 0, "width": w, "height": h})
            pg.close()
        b.close()


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", default=str(RES))
    ap.add_argument("--force", choices=["vector", "png"])
    ap.add_argument("--only", nargs="*")
    args = ap.parse_args()
    out = pathlib.Path(args.out)
    names = sorted(json.loads((SVG_DIR / "manifest.json").read_text()))
    if args.only:
        names = [n for n in names if n in args.only]
    vec_dir, dirs = out / "drawable", {3: out / "drawable-xxhdpi", 2: out / "drawable-xhdpi"}
    if not args.only:
        for d in (vec_dir, *dirs.values()):
            if d.exists():
                for f in d.iterdir():
                    f.unlink()
    vec_dir.mkdir(parents=True, exist_ok=True)
    pngs, report = [], {}
    for n in names:
        if args.force == "png":
            pngs.append(n); report[n] = "png (forced)"; continue
        try:
            (vec_dir / f"{n}.xml").write_text(to_vector((SVG_DIR / f"{n}.svg").read_text()))
            report[n] = "vector"
        except Unsupported as e:
            if args.force == "vector":
                report[n] = f"LOST: {e}"
            else:
                pngs.append(n); report[n] = f"png ({e})"
    if pngs:
        render_pngs(pngs, dirs)
    (SVG_DIR / "routes.json").write_text(json.dumps(report, indent=1, sort_keys=True) + "\n")
    kinds = {}
    for r in report.values():
        kinds[r.split(" ")[0]] = kinds.get(r.split(" ")[0], 0) + 1
    print("converted", len(names), kinds, file=sys.stderr)


if __name__ == "__main__":
    main()
