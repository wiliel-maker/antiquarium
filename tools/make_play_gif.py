#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Собирает короткий GIF-слайдшоу из живых скриншотов модели-игрока (run/play_evidence)."""
from __future__ import annotations

import glob
import os
import sys

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
EVID = os.path.join(ROOT, "run", "play_evidence")
OUT = os.path.join(ROOT, "docs", "media", "gifs", "model_playthrough.gif")
W, H = 640, 360


def main(names: list[str]) -> None:
    frames = []
    for name in names:
        path = os.path.join(EVID, name if name.endswith(".png") else name + ".png")
        if not os.path.isfile(path):
            print("skip missing", path)
            continue
        im = Image.open(path).convert("RGB")
        # обрезаем панель задач снизу (≈48 px из 1440) и масштабируем
        im = im.crop((0, 0, im.width, im.height - 48)).resize((W, H), Image.LANCZOS)
        frames.append(im)
    if not frames:
        print("no frames")
        return
    q = [f.quantize(colors=160, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.FLOYDSTEINBERG) for f in frames]
    durations = [1400] * len(q)
    q[0].save(OUT, save_all=True, append_images=q[1:], duration=durations, loop=0, disposal=2, optimize=True)
    print("saved", os.path.relpath(OUT, ROOT), "frames", len(q), "bytes", os.path.getsize(OUT))


if __name__ == "__main__":
    names = sys.argv[1:]
    if not names:
        names = sorted(os.path.basename(p) for p in glob.glob(os.path.join(EVID, "*.png")) if not p.endswith("_view.png"))
        # только основные шаги, без служебных
        names = [n for n in names if n[:2].isdigit() and n[:2] in {"03", "04", "05", "06", "08", "09", "10", "11", "12", "15", "16", "17", "18", "19"}]
    main(names)
