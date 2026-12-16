"""Convert the prototype's woff2 fonts to static TTFs for Android and iOS.

usage: uv run --with fonttools --with brotli python tools/fonts/convert_fonts.py

Andika: Regular and Bold are converted as they are. Fredoka is a variable font (wght 400-700), so one static
instance is written per weight that player.css uses (500, 600, 700). Output goes to
shared/src/commonMain/composeResources/font/. Compose resource names must be lower-case with underscores.
"""
import pathlib

from fontTools.ttLib import TTFont
from fontTools.varLib import instancer

ROOT = pathlib.Path(__file__).resolve().parents[2]
SRC = ROOT / "prototype" / "fonts"
OUT = ROOT / "shared" / "src" / "commonMain" / "composeResources" / "font"
FREDOKA_WEIGHTS = {500: "medium", 600: "semibold", 700: "bold"}


def save(font, name):
    font.flavor = None
    font.save(OUT / name)
    print("wrote", name)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for style, name in (("Regular", "andika_regular.ttf"), ("Bold", "andika_bold.ttf")):
        save(TTFont(SRC / f"Andika-{style}.woff2"), name)
    for weight, label in FREDOKA_WEIGHTS.items():
        font = instancer.instantiateVariableFont(TTFont(SRC / "Fredoka.woff2"), {"wght": weight}, inplace=False)
        save(font, f"fredoka_{label}.ttf")


main()
