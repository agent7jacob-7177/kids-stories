"""Store screenshots (task 1991): the captions, the set sizes, and every picture that is committed."""
import importlib.util
import json
import re
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
spec = importlib.util.spec_from_file_location("make_screens", ROOT / "tools/store_art/make_screens.py")
ms = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ms)

BANNED = re.compile(r"\b(best|top|new|free|sale|discount|#1|download|install|play now|kids?|learn\w*|educat\w*|"
                    r"award\w*|\$|\d)\b", re.I)


def test_six_scenes_in_the_agreed_order():
    assert [n for n, _, _ in ms.SCENES] == ["01-pond-help", "02-pick-friend", "03-bedtime", "04-gift", "05-friends", "06-grownup"]


def test_captions_are_two_to_five_words_and_plain():
    for name, caption, _ in ms.SCENES:
        assert 2 <= len(caption.split()) <= 5, name
        assert not BANNED.search(caption), (name, caption)


def test_committed_pictures_have_exact_size_no_alpha_and_are_small():
    seen = 0
    for d, size in ms.SETS.items():
        for f in sorted((ROOT / "docs/store/art" / d).glob("*.*")):
            seen += 1
            im = Image.open(f)
            assert im.size == size, f
            assert im.mode == "RGB", f  # 24-bit, no alpha
            assert f.stat().st_size < 1_000_000, f
    print(seen, "pictures checked")


def test_stage_box_is_centered_and_inside():
    for w, h in ((2560, 1600), (2400, 1080), (2752, 2064)):
        x0, y0, x1, y1 = ms.stage_box(w, h)
        assert 0 <= x0 < x1 <= w and 0 <= y0 < y1 <= h
        assert abs((x1 - x0) / (y1 - y0) - 1180 / 820) < 0.01
