#!/usr/bin/env python3
"""Writes index.html: src.html with the app's fonts and the kit's drawings (prototype/src/art.js) inlined."""
import base64
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]

page = (HERE / "src.html").read_text()
for mark, name in (("@ANDIKA@", "Andika-Regular"), ("@ANDIKA_BOLD@", "Andika-Bold"), ("@FREDOKA@", "Fredoka")):
    data = (ROOT / "prototype" / "fonts" / f"{name}.woff2").read_bytes()
    page = page.replace(mark, "data:font/woff2;base64," + base64.b64encode(data).decode())
page = page.replace("/*@ART@*/", (ROOT / "prototype" / "src" / "art.js").read_text())
(HERE / "index.html").write_text(page)
