#!/usr/bin/env python3
"""Word-pill timing in a screen recording of Giggle Hollow (task 1396): iPad simulator or Android emulator video.

Cuts the video into 10 frames a second, turns portrait frames upright (the landscape app is drawn sideways in a
portrait framebuffer), finds the day word pill (#FFE08A) on the cream story card, and lists each move of the pill to
a new word. With a manifest line, each move is matched to the clip's word starts; the alignment (which word the first
seen pill is on: the card may still be sliding in when the first word is spoken) is the one with the smallest residuals.
usage: pill_timing.py VIDEO OUTDIR [MANIFEST "spoken line"]
"""
import glob
import json
import os
import statistics
import subprocess
import sys

from PIL import Image


def frames(video, outdir, fps=10):
    os.makedirs(outdir, exist_ok=True)
    for f in glob.glob(outdir + "/*.png"):
        os.remove(f)
    subprocess.run(["ffmpeg", "-loglevel", "error", "-i", video, "-vf", f"fps={fps},scale=iw/2:ih/2",
                    outdir + "/%04d.png"], check=True)
    return sorted(glob.glob(outdir + "/*.png"))


def upright(im):
    return im.rotate(-90, expand=True) if im.height > im.width else im


def card_visible(im):
    """The day card is cream; True when most of its band is cream."""
    w, h = im.size
    px = im.load()
    n = tot = 0
    for y in range(int(h * 0.83), int(h * 0.92), 6):
        for x in range(int(w * 0.15), int(w * 0.85), 6):
            r, g, b = px[x, y][:3]
            tot += 1
            n += r > 238 and g > 228 and 195 < b < 245
    return n / max(tot, 1) > 0.30


def pill(im):
    w, h = im.size
    px = im.load()
    sx = sy = n = 0
    for y in range(int(h * 0.78), int(h * 0.95), 2):
        for x in range(int(w * 0.12), int(w * 0.89), 2):
            r, g, b = px[x, y][:3]
            if r > 228 and 200 <= g <= 240 and 100 <= b <= 175 and r - b > 65:
                sx, sy, n = sx + x, sy + y, n + 1
    return (sx // n, sy // n) if n > 25 else None


def moves(files):
    out = []
    for k, f in enumerate(files):
        im = upright(Image.open(f).convert("RGB"))
        if not card_visible(im):
            continue
        c = pill(im)
        if c and (not out or abs(c[0] - out[-1][1][0]) > 10 or abs(c[1] - out[-1][1][1]) > 10):
            out.append((k / 10, c))
    return out


def timing(mv, starts):
    """Which word the first seen pill is on: the alignment whose worst residual is smallest (a median can pick a
    one-word shift that fits half the line). Returns (first word, residuals of the later moves)."""
    best = None
    for first in range(min(4, len(starts))):
        res = [min(abs((t - mv[0][0]) + starts[first] - s) for s in starts) for t, _ in mv[1:]]
        if res and (best is None or max(res) < max(best[1])):
            best = (first, res)
    return best


if __name__ == "__main__":
    video, outdir = sys.argv[1], sys.argv[2]
    mv = moves(frames(video, outdir))
    print("pill moves (t s, x, y):", [(t, c[0], c[1]) for t, c in mv])
    if len(sys.argv) > 4 and mv:
        clip = json.load(open(sys.argv[3]))["clips"].get(" ".join(sys.argv[4].split()))
        if clip:
            first, res = timing(mv, [s for s, _ in clip["words"]])
            print(f"{len(mv)} moves for {len(clip['words'])} words; first seen pill on word {first}; residuals (s):",
                  [round(r, 2) for r in res], f"median {statistics.median(res):.2f} worst {max(res):.2f}")
        else:
            print("no clip for this line in the manifest")
