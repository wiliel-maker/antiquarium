#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Собирает GIF-анимации раскрытой книги-дневника Antiquarium (разворот на два листа):
открытие (open.png), трёхмерное перелистывание листа вокруг корешка и тур по разворотам.
Использует те же функции, что и генератор страниц (gen_journal_assets.py)."""
from __future__ import annotations

import math
import os
import sys

from PIL import Image, ImageDraw

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
sys.path.insert(0, os.path.dirname(__file__))
import gen_journal_assets as g  # noqa: E402

JOURNAL = g.OUT
OUT = os.path.join(ROOT, "docs", "media", "gifs")
os.makedirs(OUT, exist_ok=True)

SPREAD_W, SPREAD_H = g.SPREAD_TW, g.SPREAD_TH  # 1400×480 (2× от 700×240)
BG = (24, 20, 16)
SPINE_X = g.SPINE_FINAL  # 700
PAGE_Y = g.PAGE_Y0  # 20

# 6 листов + два форзаца: нечётные страницы слева (обратная сторона листа),
# чётные справа (лицевая сторона листа).
LEFT = ["endpaper_left.png", "tool_field_probe.png", "tool_brush.png", "temple_barrow.png",
        "temple_tide.png", "temple_frost.png", "temple_void.png"]
RIGHT = ["cover.png", "tool_trowel.png", "tool_survey_goggles.png", "temple_sun.png",
         "temple_jade.png", "temple_ember.png", "endpaper_right.png"]
SPREADS = list(zip(LEFT, RIGHT))
FRAME = Image.open(os.path.join(JOURNAL, "book_frame.png")).convert("RGBA")


def load_page(name: str) -> Image.Image:
    return Image.open(os.path.join(JOURNAL, "ru", name)).convert("RGB")


def flatten(img: Image.Image) -> Image.Image:
    bg = Image.new("RGBA", img.size, BG + (255,))
    bg.alpha_composite(img.convert("RGBA"))
    return bg.convert("RGB")


def quantize(img: Image.Image, colors: int = 256) -> Image.Image:
    return img.convert("RGB").quantize(colors=colors, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.FLOYDSTEINBERG)


def save_gif(frames: list[Image.Image], path: str, durations: list[int] | int, size: tuple[int, int] | None = None,
             colors: int = 256) -> None:
    if size is not None:
        frames = [f.resize(size, Image.LANCZOS) for f in frames]
    qframes = [quantize(f, colors) for f in frames]
    if isinstance(durations, int):
        durations = [durations] * len(frames)
    qframes[0].save(path, save_all=True, append_images=qframes[1:], duration=durations, loop=0,
                    disposal=2, optimize=True)
    print("saved", os.path.relpath(path, ROOT), "frames", len(frames), "bytes", os.path.getsize(path))


def draw_ribbon(img: Image.Image) -> None:
    """Красная шёлковая закладка из корешка (как в make_open_spread_frame)."""
    ribbon = Image.new("RGBA", img.size, (0, 0, 0, 0))
    rd = ImageDraw.Draw(ribbon, "RGBA")
    rd.polygon([(689, 440), (711, 440), (711, 478), (700, 468), (689, 478)],
               fill=(156, 44, 42, 255), outline=(82, 20, 20, 255))
    rd.line([(691, 442), (691, 472)], fill=(206, 92, 82, 150), width=2)
    img.alpha_composite(ribbon)


def spread_frame(index: int) -> Image.Image:
    left = load_page(SPREADS[index][0])
    right = load_page(SPREADS[index][1])
    return flatten(g.make_open_spread_frame(left, right, FRAME.copy()))


def turn_frame(under_left: str, under_right: str, front: str, back: str, phi: float) -> Image.Image:
    """Кадр объёмного переворота листа вокруг корешка (phi=0 справа лицом, phi=π слева тылом)."""
    base = FRAME.copy()
    base.paste(load_page(under_left), (g.PAGE_X0, PAGE_Y))
    base.paste(load_page(under_right), (SPINE_X, PAGE_Y))
    sinp = math.sin(phi)
    if sinp > 0.02:
        # доп. тень от поднятого листа на открытой странице под ним
        sh = Image.new("RGBA", base.size, (0, 0, 0, 0))
        sd = ImageDraw.Draw(sh, "RGBA")
        if math.cos(phi) >= 0:
            for i in range(68):
                a = int(70 * sinp * (1 - i / 68))
                sd.line([(SPINE_X + i, PAGE_Y), (SPINE_X + i, PAGE_Y + g.H - 1)], fill=(20, 12, 8, a))
        else:
            for i in range(68):
                a = int(70 * sinp * (1 - i / 68))
                sd.line([(SPINE_X - 1 - i, PAGE_Y), (SPINE_X - 1 - i, PAGE_Y + g.H - 1)], fill=(20, 12, 8, a))
        base.alpha_composite(sh)
    g.render_leaf_py(base, SPINE_X, PAGE_Y, phi, load_page(front), load_page(back))
    draw_ribbon(base)
    return flatten(base)


def make_opening_gif() -> None:
    sheet = Image.open(os.path.join(JOURNAL, "ru", "open.png")).convert("RGBA")
    cols, rows, total = g.OPEN_COLS, g.OPEN_ROWS, g.OPEN_FRAMES
    frames = []
    for f in range(total):
        x = (f % cols) * SPREAD_W
        y = (f // cols) * SPREAD_H
        frames.append(flatten(sheet.crop((x, y, x + SPREAD_W, y + SPREAD_H))))
    # 24 кадра за ~0.8 с (как в игре) + пауза на финальном развороте
    durations = [30] * (total - 1) + [650]
    save_gif(frames, os.path.join(OUT, "journal_opening.gif"), durations, size=(560, 192), colors=128)


def make_flip_gif() -> None:
    frames: list[Image.Image] = []
    durations: list[int] = []
    # разворот 1: щуп | лопатка
    s1 = spread_frame(1)
    s2 = spread_frame(2)
    for _ in range(8):
        frames.append(s1); durations.append(60)
    # вперёд: лист «лопатка/кисть» поворачивается вокруг корешка, 1 -> 2
    n = 14
    for i in range(n):
        p = i / n
        eased = 0.5 - 0.5 * math.cos(math.pi * p)
        frames.append(turn_frame(LEFT[1], RIGHT[2], RIGHT[1], LEFT[2], eased * math.pi))
        durations.append(55)
    for _ in range(8):
        frames.append(s2); durations.append(70)
    # назад: тот же лист возвращается от корешка, 2 -> 1
    for i in range(n):
        p = i / n
        eased = 0.5 - 0.5 * math.cos(math.pi * p)
        frames.append(turn_frame(LEFT[1], RIGHT[2], RIGHT[1], LEFT[2], (1.0 - eased) * math.pi))
        durations.append(55)
    for _ in range(6):
        frames.append(s1); durations.append(60)
    save_gif(frames, os.path.join(OUT, "journal_page_turn.gif"), durations, size=(560, 192), colors=128)


def make_tour_gif() -> None:
    statics = [spread_frame(i) for i in range(len(SPREADS))]
    frames: list[Image.Image] = []
    durations: list[int] = []
    for idx in range(len(SPREADS)):
        frames.append(statics[idx]); durations.append(420)
        if idx + 1 < len(SPREADS):
            # вперёд idx -> idx+1: лицевая сторона — правая страница idx, обратная — левая idx+1
            for i in range(6):
                p = i / 6
                eased = 0.5 - 0.5 * math.cos(math.pi * p)
                frames.append(turn_frame(LEFT[idx], RIGHT[idx + 1], RIGHT[idx], LEFT[idx + 1], eased * math.pi))
                durations.append(60)
    save_gif(frames, os.path.join(OUT, "journal_pages_tour.gif"), durations, size=(560, 192), colors=128)


def main() -> None:
    make_opening_gif()
    make_flip_gif()
    make_tour_gif()


if __name__ == "__main__":
    main()
