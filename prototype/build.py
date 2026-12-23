#!/usr/bin/env python3
"""Inline the prototype (CSS, fonts, art, player, kit, stories) into one file: prototype/dist/player.html.

usage: python3 prototype/build.py [--child NAME] [STORY.json ...]
Without story files it uses the three samples in stories/samples (today's story first).
"""
import argparse
import base64
import json
import pathlib

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parent
SAMPLES = ["pips-big-paddle", "goodnight-bo", "the-snowy-surprise"]


def font(name: str) -> str:
    return "data:font/woff2;base64," + base64.b64encode((HERE / "fonts" / name).read_bytes()).decode()


def build_html(files: list, child: str = "Aditi") -> tuple:
    """Return (html, stories) for the given story files."""
    sdir = ROOT / "stories" / "samples"
    stories = [json.loads(f.read_text()) for f in files if f.exists()]
    if not stories:
        stories = [json.loads((ROOT / "tests" / "fixtures" / "example.json").read_text())]
    drafts = [json.loads((sdir / f"{s['id']}.json").read_text()) for s in stories if (sdir / f"{s['id']}.json").exists()]
    kit = json.loads((ROOT / "kit" / "kit.json").read_text())
    data = json.dumps({"kit": kit, "stories": stories, "drafts": drafts or stories, "child": child}, ensure_ascii=False).replace("</", "<\\/")
    css = ((HERE / "src" / "player.css").read_text()
           .replace("__ANDIKA_R__", font("Andika-Regular.woff2"))
           .replace("__ANDIKA_B__", font("Andika-Bold.woff2"))
           .replace("__FREDOKA__", font("Fredoka.woff2")))
    html = (HERE / "src" / "index.html").read_text()
    for key, val in (("/*CSS*/", css), ("/*DATA*/", data), ("/*ART*/", (HERE / "src" / "art.js").read_text()),
                     ("/*GIVEN*/", (HERE / "src" / "given.js").read_text()),
                     ("/*PLAYER*/", (HERE / "src" / "player.js").read_text())):
        assert html.count(key) == 1, key
        html = html.replace(key, val)
    return html, stories


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("stories", nargs="*", type=pathlib.Path)
    ap.add_argument("--child", default="Aditi")
    ap.add_argument("--out", type=pathlib.Path, default=HERE / "dist" / "player.html")
    a = ap.parse_args()
    sdir = ROOT / "stories" / "samples"
    files = a.stories or [(sdir / "edited" / f"{s}.json") if (sdir / "edited" / f"{s}.json").exists() else sdir / f"{s}.json" for s in SAMPLES]
    html, stories = build_html(files, a.child)
    a.out.parent.mkdir(parents=True, exist_ok=True)
    a.out.write_text(html)
    print(f"{a.out} {len(html) // 1024} KB, {len(stories)} stories: {', '.join(s['id'] for s in stories)}")


if __name__ == "__main__":
    main()
