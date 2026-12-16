"""Render the prototype: screenshots of chosen pages, a design board, and demo videos.

usage: uv run --with playwright --with pillow python prototype/render.py shots|board|video|all [OUT_DIR]
Shots are taken at 1180x820 (the stage size) with ?frame=0, so one screenshot is one tablet screen.
Console errors are printed; a run with page errors exits 1.
"""
import pathlib
import shutil
import subprocess
import sys

from playwright.sync_api import sync_playwright

HERE = pathlib.Path(__file__).resolve().parent
HTML = (HERE / "dist" / "player.html").as_uri()
OUT = pathlib.Path(sys.argv[2]) if len(sys.argv) > 2 else HERE / "build"
MODE = sys.argv[1] if len(sys.argv) > 1 else "all"
W, H = 1180, 820

# name, query, caption
SHOTS = [
    ("01_home", "screen=home", "Home: today's story is a gift to open; past stories stay on the shelf"),
    ("02_pip_count", "story=pips-big-paddle&page=p1", "Count the lily pads (the narrator counts along)"),
    ("03_pip_choose", "story=pips-big-paddle&page=p3", "A choice that changes the story"),
    ("04_pip_find", "story=pips-big-paddle&page=p4a", "Find Fern: she is hiding behind the log"),
    ("05_pip_drag", "story=pips-big-paddle&page=p5", "Drag the flower to Pip"),
    ("06_bo_color", "story=goodnight-bo&page=p2", "Bedtime: pick the blanket's colour"),
    ("07_bo_lantern", "story=goodnight-bo&page=p5", "Bedtime at night: tap the lantern to turn it down"),
    ("08_bo_choose", "story=goodnight-bo&page=p7", "Who sings the lullaby?"),
    ("09_snow_find", "story=the-snowy-surprise&page=p2", "Family pack: find Luna in the snow"),
    ("10_snow_carrot", "story=the-snowy-surprise&page=p5", "Give the snow friend a carrot nose"),
    ("11_snow_night", "story=the-snowy-surprise&page=p9a&nose=1&scarf=blue", "Night at the little house: pat Matt and he whispers \"Merry Christmas, Aditi!\""),
    ("12_end", "screen=end&story=pips-big-paddle", "The end: paths found, and who's coming tomorrow"),
    ("13_friends", "screen=friends", "Animal Friends: every friend she has met, to tap and pet"),
]
LOOKS = ["paper", "flat", "water"]


def shoot(b, query, path, look="paper", wait=900):
    pg = b.new_page(viewport={"width": W, "height": H}, device_scale_factor=1.5)
    errs = []
    pg.on("pageerror", lambda e: errs.append(str(e)))
    pg.on("console", lambda m: errs.append(m.text) if m.type == "error" else None)
    pg.goto(f"{HTML}?frame=0&shot=1&look={look}&{query}")
    pg.wait_for_timeout(wait)
    pg.screenshot(path=str(path))
    pg.close()
    return errs


def board(files, out, cols=3, cap_h=62, scale=0.42):
    from PIL import Image, ImageDraw, ImageFont
    font = ImageFont.truetype("/usr/share/fonts/truetype/lato/Lato-Semibold.ttf", 22)
    tw, th = int(W * scale), int(H * scale)
    rows = (len(files) + cols - 1) // cols
    pad = 18
    img = Image.new("RGB", (cols * (tw + pad) + pad, rows * (th + cap_h + pad) + pad), "#1c1f2b")
    d = ImageDraw.Draw(img)
    for i, (f, cap) in enumerate(files):
        x, y = pad + (i % cols) * (tw + pad), pad + (i // cols) * (th + cap_h + pad)
        im = Image.open(f).convert("RGB").resize((tw, th), Image.LANCZOS)
        img.paste(im, (x, y))
        words, line, lines = cap.split(), "", []
        for w_ in words:
            if d.textlength((line + " " + w_).strip(), font=font) > tw - 8:
                lines.append(line); line = w_
            else:
                line = (line + " " + w_).strip()
        lines.append(line)
        for k, ln in enumerate(lines[:2]):
            d.text((x + 4, y + th + 6 + k * 26), ln, fill="#e8e6f2", font=font)
    img.save(out, quality=88)
    return out


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    bad = 0
    with sync_playwright() as p:
        b = p.chromium.launch()
        if MODE in ("shots", "board", "all"):
            for name, q, cap in SHOTS:
                errs = shoot(b, q, OUT / f"{name}.png")
                if errs:
                    bad += 1
                    print(name, "ERRORS:", errs[:3])
            for look in LOOKS:
                errs = shoot(b, "story=pips-big-paddle&page=p3&hint=0", OUT / f"look_{look}.png", look)
                errs += shoot(b, "story=the-snowy-surprise&page=p9a&nose=1&scarf=blue&hint=0", OUT / f"look_{look}_night.png", look)
                if errs:
                    bad += 1
                    print("look", look, "ERRORS:", errs[:3])
        if MODE in ("board", "all"):
            board([(OUT / f"{n}.png", c) for n, _, c in SHOTS[:12]], OUT / "board_pages.jpg")
            board([(OUT / f"look_{lk}.png", f"{lbl}") for lk, lbl in zip(LOOKS, ["Paper pop-up", "Soft flat", "Watercolour"])] +
                  [(OUT / f"look_{lk}_night.png", f"{lbl} at night") for lk, lbl in zip(LOOKS, ["Paper pop-up", "Soft flat", "Watercolour"])],
                  OUT / "board_looks.jpg")
        if MODE in ("smoke", "all"):
            # play every path of every story on fast auto-help and check each one reaches the end screen without errors
            paths = {sid: ["0,0", "0,1", "1,0", "1,1"] for sid in ("pips-big-paddle", "goodnight-bo", "the-snowy-surprise")}
            for sid, combos in paths.items():
                for ch in combos:
                    pg = b.new_page(viewport={"width": W, "height": H})
                    errs = []
                    pg.on("pageerror", lambda e: errs.append(str(e)))
                    pg.goto(f"{HTML}?frame=0&mute=1&speed=6&demo={sid}&choices={ch}")
                    ok = False
                    for _ in range(240):
                        pg.wait_for_timeout(250)
                        if pg.evaluate("document.querySelector('#end').classList.contains('show')"):
                            ok = True
                            break
                    path = pg.evaluate("window.KS.S.path.join('>')")
                    pg.close()
                    print(f"smoke {sid} choices={ch}: {'END' if ok else 'STUCK'} path={path}" + (f" ERRORS={errs[:2]}" if errs else ""))
                    bad += (not ok) or bool(errs)
        if MODE in ("video", "all"):
            vd = OUT / "vid"
            shutil.rmtree(vd, ignore_errors=True)
            for name, q, secs in [("demo_pip", "demo=pips-big-paddle&choices=1,0&look=paper&speed=1.25", 180),
                                  ("demo_snow", "demo=the-snowy-surprise&choices=1,0&look=water&speed=1.25", 200)]:
                ctx = b.new_context(viewport={"width": W, "height": H}, record_video_dir=str(vd / name),
                                    record_video_size={"width": W, "height": H})
                pg = ctx.new_page()
                errs = []
                pg.on("pageerror", lambda e: errs.append(str(e)))
                pg.goto(f"{HTML}?frame=0&mute=1&{q}")
                for _ in range(secs * 2):
                    pg.wait_for_timeout(500)
                    if pg.evaluate("document.querySelector('#end').classList.contains('show')"):
                        pg.wait_for_timeout(3500)
                        break
                ctx.close()
                if errs:
                    bad += 1
                    print(name, "ERRORS:", errs[:3])
                webm = next((vd / name).glob("*.webm"))
                subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", str(webm), "-vf", "fps=30,scale=1180:-2",
                                "-c:v", "libx264", "-pix_fmt", "yuv420p", "-crf", "24", "-movflags", "+faststart",
                                str(OUT / f"{name}.mp4")], check=True)
        b.close()
    print("ok" if not bad else f"{bad} with errors", OUT)
    sys.exit(1 if bad else 0)


if __name__ == "__main__":
    main()
