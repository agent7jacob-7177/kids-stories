#!/usr/bin/env python3
"""Makes the test pictures for the drawing cut-out (task 1979): invented drawings "photographed" on a table.

Nobody's real drawing or photo is used. Each case gives <name>.jpg (the photo) and <name>.png (the truth):
  red channel    255 where there is crayon or pencil: must be kept
  green channel  255 inside the drawing's outline, white areas too: must be kept
  blue channel   255 on the sheet of paper (not checked, for looking)

    python3 tools/drawings/make_fixtures.py <out dir> [width]
"""
import math
import random
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

W, H = 1280, 960  # the photo while it is made
SW, SH = 1400, 1000  # the sheet of paper


def noise(shape, scale, rng):
    """Smooth noise, 0 to 1."""
    h, w = shape
    small = rng.random((max(2, int(h / scale) + 2), max(2, int(w / scale) + 2)))
    im = Image.fromarray((small * 255).astype("uint8")).resize((w, h), Image.BICUBIC)
    return np.asarray(im, float) / 255


class Sheet:
    def __init__(self, seed, paper=(250, 249, 246), wax=0.55):
        self.rng = np.random.default_rng(seed)
        self.rnd = random.Random(seed)
        self.rgb = np.ones((SH, SW, 3)) * np.array(paper) / 255
        self.rgb *= 1 - 0.02 * noise((SH, SW), 3, self.rng)[..., None]
        self.ink = Image.new("L", (SW, SH), 0)
        self.inside = Image.new("L", (SW, SH), 0)
        self.wax = wax  # how much of the paper's grain shows through

    def _lay(self, mask, color, cover):
        m = np.asarray(mask.filter(ImageFilter.GaussianBlur(1.2)), float) / 255
        grain = noise((SH, SW), 4, self.rng) * 0.6 + noise((SH, SW), 1.6, self.rng) * 0.4
        m = m * np.clip(1 - self.wax * np.clip((grain - 0.45) * 5, 0, 1), 0, 1) * cover
        c = np.array(color) / 255
        self.rgb = self.rgb * (1 - m[..., None] * (1 - c))
        self.ink = Image.fromarray(np.maximum(np.asarray(self.ink), np.asarray(mask)))

    def _wobble(self, pts, amount):
        out = []
        for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
            n = max(2, int(math.hypot(x1 - x0, y1 - y0) / 14))
            out += [(x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n) for i in range(n)]
        out.append(pts[-1])
        dx = dy = 0.0
        res = []
        for x, y in out:
            dx = dx * 0.8 + self.rnd.gauss(0, amount)
            dy = dy * 0.8 + self.rnd.gauss(0, amount)
            res.append((x + dx, y + dy))
        return res

    def line(self, pts, color, width=16, cover=0.9, wobble=1.2):
        m = Image.new("L", (SW, SH), 0)
        d = ImageDraw.Draw(m)
        for x, y in self._dense(self._wobble(pts, wobble)):
            r = width / 2 * self.rnd.uniform(0.85, 1.1)
            d.ellipse([x - r, y - r, x + r, y + r], fill=255)
        self._lay(m, color, cover)

    @staticmethod
    def _dense(pts):
        for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
            n = max(1, int(math.hypot(x1 - x0, y1 - y0) / 2))
            for i in range(n):
                yield x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n
        yield pts[-1]

    def scribble(self, poly, color, width=18, gap=20, cover=0.75):
        """Fills a shape the way a child does: back and forth, with paper showing."""
        clip = Image.new("L", (SW, SH), 0)
        ImageDraw.Draw(clip).polygon(poly, fill=255)
        m = Image.new("L", (SW, SH), 0)
        d = ImageDraw.Draw(m)
        ys = [p[1] for p in poly]
        xs = [p[0] for p in poly]
        y = min(ys)
        left = True
        last = None
        while y < max(ys) + gap:
            a = (min(xs) if left else max(xs), y + self.rnd.uniform(-6, 6))
            if last:
                d.line([last, a], fill=255, width=width)
            last = a
            left = not left
            y += gap
        m = Image.fromarray(np.minimum(np.asarray(m), np.asarray(clip)))
        self._lay(m, color, cover)

    def body(self, poly):
        """An area that belongs to the drawing whatever its colour."""
        ImageDraw.Draw(self.inside).polygon(poly, fill=255)


def oval(cx, cy, rx, ry, a0=0, a1=360, n=60, turn=0.0):
    pts = []
    for i in range(n + 1):
        a = math.radians(a0 + (a1 - a0) * i / n)
        x, y = rx * math.cos(a), ry * math.sin(a)
        t = math.radians(turn)
        pts.append((cx + x * math.cos(t) - y * math.sin(t), cy + x * math.sin(t) + y * math.cos(t)))
    return pts


def homography(src, dst):
    a, b = [], []
    for (x, y), (u, v) in zip(src, dst):
        a += [[x, y, 1, 0, 0, 0, -u * x, -u * y], [0, 0, 0, x, y, 1, -v * x, -v * y]]
        b += [u, v]
    return np.linalg.solve(np.array(a, float), np.array(b, float))


def table(kind, rng):
    yy, xx = np.mgrid[0:H, 0:W]
    if kind == "wood":
        grain = noise((H, W), 7, rng) * 0.25 + 0.3 * noise((H // 12 + 1, W), 50, rng).repeat(12, 0)[:H]
        base = np.array([150, 100, 62]) / 255
        planks = 1 - 0.35 * ((yy % 240) < 5)
        return base * (0.75 + grain)[..., None] * planks[..., None]
    if kind == "dark":
        return np.array([60, 58, 66]) / 255 * (0.85 + 0.3 * noise((H, W), 5, rng))[..., None]
    if kind == "light":
        return np.array([214, 208, 200]) / 255 * (0.96 + 0.05 * noise((H, W), 9, rng))[..., None]
    if kind == "cloth":
        check = ((xx // 80 + yy // 80) % 2)[..., None]
        return (np.array([200, 60, 60]) * check + np.array([235, 225, 220]) * (1 - check)) / 255
    raise ValueError(kind)


def shoot(sheet, corners, rng, top="wood", lamp=(1, 1, 1), slope=(0, 0), shadows=(), sigma=0.012, blur=0.8, light=1.0):
    """Lays the sheet on a table and takes the picture."""
    full = [(0, 0), (SW, 0), (SW, SH), (0, SH)]
    back = homography(corners, full)

    def warp(im):
        return im.transform((W, H), Image.PERSPECTIVE, tuple(back), Image.BICUBIC)

    rgb = np.asarray(warp(Image.fromarray((np.clip(sheet.rgb, 0, 1) * 255).astype("uint8"))), float) / 255
    on = warp(Image.new("L", (SW, SH), 255))
    paper = np.asarray(on, float)[..., None] / 255
    drop = Image.new("L", (W, H), 0)
    ImageDraw.Draw(drop).polygon([(x + 7, y + 9) for x, y in corners], fill=255)
    drop = np.asarray(drop.filter(ImageFilter.GaussianBlur(7)), float)[..., None] / 255
    scene = table(top, rng) * (1 - 0.45 * drop)
    scene = scene * (1 - paper) + rgb * paper
    yy, xx = np.mgrid[0:H, 0:W]
    shade = 1 + slope[0] * (xx / W - 0.5) + slope[1] * (yy / H - 0.5)
    for poly, depth, soft in shadows:
        s = Image.new("L", (W, H), 0)
        ImageDraw.Draw(s).polygon(poly, fill=255)
        shade = shade * (1 - depth * np.asarray(s.filter(ImageFilter.GaussianBlur(soft)), float) / 255)
    scene = scene * shade[..., None] * np.array(lamp) * light
    im = Image.fromarray((np.clip(scene, 0, 1) * 255).astype("uint8")).filter(ImageFilter.GaussianBlur(blur))
    grain = rng.normal(0, sigma, (H, W, 3)) * 0.6 + rng.normal(0, sigma, (H, W, 1)) * 0.8
    out = np.clip(np.asarray(im, float) / 255 + grain, 0, 1)
    truth = np.dstack([np.asarray(warp(sheet.ink)), np.asarray(warp(sheet.inside)), np.asarray(on)])
    return Image.fromarray((out * 255).astype("uint8")), Image.fromarray(truth)


FLAT = [(90, 70), (1190, 75), (1195, 880), (85, 885)]
OVERFULL = [(-30, -20), (1310, -25), (1305, 985), (-25, 980)]
ORANGE, BROWN, BLACK = (240, 140, 60), (120, 65, 30), (45, 42, 48)
RED, BLUE, GREEN = (215, 50, 55), (60, 105, 210), (60, 150, 75)
YELLOW, PALE, PINK, GREY = (250, 215, 60), (255, 240, 130), (240, 140, 180), (120, 118, 125)


def cat():
    """Thick lines, filled."""
    s = Sheet(1)
    head = oval(620, 380, 210, 170)
    body = oval(680, 700, 250, 190)
    ears = [[(450, 290), (430, 120), (570, 225)], [(680, 225), (810, 120), (795, 290)]]
    for p in [body, head, *ears]:
        s.scribble(p, ORANGE)
        s.line([*p, p[0]], BROWN, 20)
        s.body(p)
    s.line([(915, 690), (1060, 640), (1080, 500), (1020, 450)], BROWN, 22)
    s.line(oval(550, 360, 14, 18), BLACK, 18)
    s.line(oval(690, 360, 14, 18), BLACK, 18)
    s.line(oval(620, 430, 45, 30, 10, 170), RED, 14)
    for y in (420, 460):
        s.line([(520, y), (340, y + (y - 440) * 2)], BLUE, 9)
        s.line([(720, y), (900, y + (y - 440) * 2)], BLUE, 9)
    return shoot(s, FLAT, np.random.default_rng(1), "wood", slope=(0.12, -0.08))


def house():
    """Thin pencil."""
    s = Sheet(2, wax=0.35)
    wall = [(400, 450), (980, 450), (980, 850), (400, 850)]
    roof = [(340, 460), (690, 180), (1040, 460)]
    for p in (wall, roof):
        s.line([*p, p[0]], GREY, 5, 0.75)
        s.body(p)
    s.line([(620, 850), (620, 650), (750, 650), (750, 850)], GREY, 5, 0.75)
    for x in (470, 840):
        s.line([(x, 540), (x + 90, 540), (x + 90, 630), (x, 630), (x, 540)], GREY, 5, 0.75)
    s.line(oval(860, 200, 40, 22, 0, 700), GREY, 4, 0.7)
    s.line([(870, 330), (870, 240), (920, 240), (920, 370)], GREY, 5, 0.75)
    return shoot(s, FLAT, np.random.default_rng(2), "light", slope=(-0.15, 0.05))


def sun():
    """Pale yellow only."""
    s = Sheet(3)
    disc = oval(700, 500, 190, 185)
    s.scribble(disc, PALE, gap=26)
    s.line([*disc], PALE, 18)
    s.body(disc)
    for i in range(12):
        a = math.radians(i * 30 + 8)
        s.line(
            [(700 + 235 * math.cos(a), 500 + 235 * math.sin(a)), (700 + 370 * math.cos(a), 500 + 370 * math.sin(a))],
            PALE,
            16,
        )
    s.line(oval(700, 520, 80, 60, 20, 160), YELLOW, 12)
    return shoot(s, FLAT, np.random.default_rng(3), "wood", slope=(0.1, 0.12))


def fish():
    """An outline that does not close: gaps at the tail, the mouth and the fin."""
    s = Sheet(4)
    s.line(oval(620, 500, 330, 210, 14, 172), BLUE, 13)
    s.line(oval(620, 500, 330, 210, 188, 344), BLUE, 13)
    s.line([(950, 455), (1130, 330), (1105, 500), (1140, 660), (960, 560)], BLUE, 13)
    s.line(oval(430, 430, 24, 24), BLACK, 12)
    s.line(oval(640, 520, 70, 60, 300, 420), GREEN, 11)
    s.line([(560, 285), (640, 190), (740, 292)], BLUE, 13)
    s.body(oval(620, 500, 330, 210))
    s.body([(935, 500), (950, 455), (1130, 330), (1105, 500), (1140, 660), (960, 560)])
    return shoot(s, FLAT, np.random.default_rng(4), "dark", slope=(-0.1, -0.1))


def garden():
    """Several parts that do not touch."""
    s = Sheet(5)
    for cx, cy, c in ((330, 330, PINK), (330, 560, PINK), (560, 330, ORANGE), (560, 560, ORANGE)):
        w = oval(cx, cy, 105, 95)
        s.scribble(w, c, gap=24)
        s.line(w, RED, 13)
        s.body(w)
    s.line([(445, 220), (445, 680)], BLACK, 26)
    for cx, cy, r in ((900, 250, 70), (1130, 420, 60)):
        star = [
            (cx + (r if i % 2 == 0 else r * 0.42) * math.sin(i * math.pi / 5), cy - (r if i % 2 == 0 else r * 0.42) * math.cos(i * math.pi / 5))
            for i in range(11)
        ]
        s.line(star, YELLOW, 13)
        s.body(star)
    ball = oval(930, 700, 130, 130)
    s.line(ball, GREEN, 15)
    s.line(oval(930, 700, 50, 130), GREEN, 11)
    s.body(ball)
    return shoot(s, FLAT, np.random.default_rng(5), "cloth", slope=(0.05, -0.15))


def whale():
    """Coloured paper."""
    s = Sheet(6, paper=(246, 190, 205))
    b = [*oval(640, 560, 380, 220, 0, 180), *oval(640, 560, 380, 260, 180, 360)]
    s.scribble(b, BLUE, gap=30)
    s.line([*b, b[0]], (35, 60, 140), 17)
    s.body(b)
    s.line([(1010, 520), (1130, 400), (1190, 300), (1080, 330), (1040, 260), (1000, 420)], (35, 60, 140), 17)
    s.line(oval(420, 520, 16, 16), BLACK, 16)
    s.line([(600, 280), (590, 170), (520, 130)], BLUE, 13)
    s.line([(600, 280), (620, 170), (690, 130)], BLUE, 13)
    return shoot(s, FLAT, np.random.default_rng(6), "wood", slope=(0.1, 0.05))


def rocket():
    """The shadow of an arm and a phone across the sheet."""
    s = Sheet(7)
    hull = [(700, 120), (800, 280), (820, 680), (580, 680), (600, 280)]
    s.line([*hull, hull[0]], RED, 15)
    s.body(hull)
    for p in ([(580, 520), (450, 720), (585, 675)], [(820, 520), (950, 720), (815, 675)]):
        s.scribble(p, BLUE)
        s.line([*p, p[0]], BLUE, 13)
        s.body(p)
    w = oval(700, 380, 55, 55)
    s.line(w, BLACK, 12)
    for x, c in ((640, YELLOW), (700, ORANGE), (760, YELLOW)):
        s.line([(x, 720), (x - 10, 880)], c, 20)
    arm = [(1280, 960), (1280, 300), (760, 380), (430, 960)]
    phone = [(0, 0), (520, 0), (470, 230), (0, 300)]
    return shoot(
        s, FLAT, np.random.default_rng(7), "light", slope=(0.1, 0.1), shadows=((arm, 0.38, 22), (phone, 0.3, 14))
    )


def tree():
    """The sheet lies askew, seen at an angle, with much table around it."""
    s = Sheet(8)
    trunk = [(640, 520), (740, 520), (760, 860), (610, 860)]
    s.scribble(trunk, BROWN)
    s.line([*trunk, trunk[0]], BROWN, 14)
    s.body(trunk)
    crown = [(700 + (250 + 28 * math.sin(i * 0.9)) * math.cos(i / 40 * math.tau), 340 + (190 + 22 * math.sin(i * 0.9)) * math.sin(i / 40 * math.tau)) for i in range(41)]
    s.scribble(crown, GREEN, gap=28)
    s.line(crown, GREEN, 18)
    s.body(crown)
    for x, y in ((600, 300), (720, 420), (800, 290)):
        s.line(oval(x, y, 20, 20), RED, 20)
    corners = [(300, 110), (1130, 210), (1010, 850), (120, 700)]
    return shoot(s, corners, np.random.default_rng(8), "wood", slope=(-0.1, 0.15))


def robot():
    """A dark room: weak light and a lot of noise."""
    s = Sheet(9)
    parts = [
        [(520, 380), (880, 380), (880, 720), (520, 720)],
        [(580, 160), (820, 160), (820, 350), (580, 350)],
    ]
    for p in parts:
        s.line([*p, p[0]], BLACK, 13)
        s.body(p)
    s.line([(700, 350), (700, 380)], BLACK, 13)
    s.line([(700, 160), (700, 90)], BLACK, 9)
    for x in (650, 750):
        s.line(oval(x, 240, 18, 18), RED, 13)
    s.line([(650, 310), (750, 310)], BLACK, 9)
    s.line([(520, 440), (400, 560), (420, 640)], GREY, 15)
    s.line([(880, 440), (1000, 560), (980, 640)], GREY, 15)
    s.line([(600, 720), (600, 880), (540, 880)], GREY, 15)
    s.line([(800, 720), (800, 880), (860, 880)], GREY, 15)
    return shoot(
        s, FLAT, np.random.default_rng(9), "dark", slope=(0.3, 0.2), sigma=0.04, blur=1.3, light=0.55, lamp=(1, 0.93, 0.84)
    )


def snowman():
    """A yellow lamp, and a drawing that is white inside."""
    s = Sheet(10)
    for cy, r in ((700, 190), (420, 135), (220, 95)):
        c = oval(700, cy, r, r)
        s.line(c, BLUE, 12)
        s.body(c)
    hat = [(630, 140), (770, 140), (760, 50), (640, 50)]
    s.scribble(hat, BLACK, gap=14)
    s.line([*hat, hat[0]], BLACK, 11)
    s.body(hat)
    s.line([(700, 220), (780, 240), (700, 245)], ORANGE, 10)
    for x in (665, 735):
        s.line(oval(x, 195, 6, 6), BLACK, 10)
    for y in (370, 430, 490):
        s.line(oval(700, y, 7, 7), BLACK, 11)
    s.line([(570, 400), (400, 300)], BROWN, 9)
    s.line([(830, 400), (1000, 300)], BROWN, 9)
    return shoot(s, FLAT, np.random.default_rng(10), "wood", slope=(-0.35, 0.2), lamp=(1, 0.84, 0.55), sigma=0.016)


def meadow():
    """A drawing from edge to edge: grass and sky across the sheet, which fills the photo."""
    s = Sheet(11)
    grass = [(0, 800), (1400, 790), (1400, 1000), (0, 1000)]
    s.scribble(grass, GREEN, gap=22)
    s.line([(0, 800), (700, 780), (1400, 795)], GREEN, 18)
    s.body(grass)
    s.line([(700, 790), (700, 480)], GREEN, 18)
    for i in range(6):
        a = i * math.tau / 6
        p = oval(700 + 95 * math.cos(a), 400 + 95 * math.sin(a), 52, 52)
        s.scribble(p, PINK, gap=22)
        s.line(p, RED, 12)
        s.body(p)
    s.line([(0, 130), (350, 150), (800, 120), (1400, 140)], BLUE, 24)
    return shoot(s, OVERFULL, np.random.default_rng(11), slope=(0.1, 0.1))


def giant():
    """The head is higher than the photo and cuts the paper into a left and a right part."""
    s = Sheet(12)
    head = oval(700, 500, 330, 560)
    s.scribble(head, ORANGE, gap=26)
    s.line(head, BROWN, 20)
    s.body(head)
    for x in (580, 820):
        s.line(oval(x, 400, 26, 34), BLACK, 20)
    s.line(oval(700, 620, 130, 90, 10, 170), RED, 18)
    s.line([(1040, 500), (1230, 380)], BROWN, 18)
    s.line([(360, 500), (170, 380)], BROWN, 18)
    return shoot(s, OVERFULL, np.random.default_rng(12), slope=(-0.15, 0.1))


CASES = [cat, house, sun, fish, garden, whale, rocket, tree, robot, snowman, meadow, giant]


def main():
    out = Path(sys.argv[1])
    width = int(sys.argv[2]) if len(sys.argv) > 2 else 640
    out.mkdir(parents=True, exist_ok=True)
    size = (width, width * H // W)
    for case in CASES:
        photo, truth = case()
        photo.resize(size, Image.LANCZOS).save(out / f"{case.__name__}.jpg", quality=85)
        truth.resize(size, Image.BOX).point(lambda v: 255 if v > 127 else 0).save(
            out / f"{case.__name__}.png", optimize=True
        )
        print(case.__name__)


if __name__ == "__main__":
    main()
