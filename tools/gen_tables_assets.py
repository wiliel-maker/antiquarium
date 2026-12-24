#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Текстуры столов Antiquarium: «Стол хранителя» (curator_desk) и «Реставрационный стол»
(restoration_table). Пиксель-арт 32×32/8×32 в палитре дерева, латуни и зелёного сукна."""
from __future__ import annotations

import os
import random

from PIL import Image, ImageDraw

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
OUT = os.path.join(ROOT, "src", "main", "resources", "assets", "antiquarium", "textures", "block")
os.makedirs(OUT, exist_ok=True)


def clamp(c: int) -> int:
    return max(0, min(255, c))


def shade(col, delta: int):
    return tuple(clamp(v + delta) for v in col[:3]) + ((col[3],) if len(col) > 3 else (255,))


def save(im: Image.Image, name: str) -> None:
    im.save(os.path.join(OUT, name), optimize=True)


def rect(d: ImageDraw.ImageDraw, box, col, outline=None) -> None:
    d.rectangle(box, fill=col, outline=outline)


def bevel_frame(d: ImageDraw.ImageDraw, w: int, h: int, base, light, dark, width: int = 3) -> None:
    d.rectangle([0, 0, w - 1, h - 1], fill=base)
    d.rectangle([0, 0, w - 1, 0], fill=light)
    d.line([(0, 0), (0, h - 1)], fill=light)
    d.line([(w - 1, 0), (w - 1, h - 1)], fill=dark)
    d.line([(0, h - 1), (w - 1, h - 1)], fill=dark)
    if width >= 3:
        d.rectangle([width - 1, width - 1, w - width, h - width], outline=dark)


def grain(d: ImageDraw.ImageDraw, box, rng: random.Random, colors, horizontal: bool = True, density: float = 0.18) -> None:
    x0, y0, x1, y1 = box
    for y in range(y0, y1):
        for x in range(x0, x1):
            if rng.random() < density:
                col = rng.choice(colors)
                d.point((x, y), fill=col)
    for _ in range(max(3, (x1 - x0) * (y1 - y0) // 90)):
        x = rng.randint(x0, max(x0, x1 - 4))
        y = rng.randint(y0, max(y0, y1 - 1))
        length = rng.randint(2, 5)
        col = rng.choice(colors)
        if horizontal:
            d.line([(x, y), (min(x1 - 1, x + length), y)], fill=col)
        else:
            d.line([(x, y), (x, min(y1 - 1, y + length))], fill=col)


def corner_rivets(d: ImageDraw.ImageDraw, w: int, h: int, pad: int, cols) -> None:
    for cx, cy in ((pad, pad), (w - 1 - pad, pad), (pad, h - 1 - pad), (w - 1 - pad, h - 1 - pad)):
        d.rectangle([cx - 1, cy - 1, cx + 1, cy + 1], fill=cols[0])
        d.point((cx, cy), fill=cols[1])
        d.point((cx + 1, cy + 1), fill=cols[2])


def make_edge(name: str, wood, light, dark, hi, rng: random.Random, accents=None) -> None:
    w, h = 32, 8
    im = Image.new("RGBA", (w, h), wood + (255,))
    d = ImageDraw.Draw(im, "RGBA")
    d.rectangle([0, 0, w - 1, h - 1], fill=wood)
    d.rectangle([0, 0, w - 1, 1], fill=light)
    d.line([(0, 0), (w - 1, 0)], fill=hi)
    d.rectangle([0, h - 1, w - 1, h - 1], fill=dark)
    d.rectangle([0, h - 2, w - 1, h - 2], fill=shade(wood, -14))
    grain(d, (0, 2, w, h - 2), rng, [shade(wood, -18), shade(wood, 14), shade(light, 6)], True, 0.2)
    for x in (10, 21):
        d.line([(x, 2), (x, h - 3)], fill=dark)
        d.line([(x + 1, 2), (x + 1, h - 3)], fill=light)
    if accents:
        brass, brass_hi, brass_dark = accents
        for x in (3, 28):
            d.rectangle([x - 1, 2, x + 1, 4], fill=brass_dark)
            d.rectangle([x, 2, x + 1, 3], fill=brass)
            d.point((x, 2), fill=brass_hi)
    save(im, name)


def make_leg(name: str, wood, light, dark, hi, brass, brass_hi, brass_dark, rng: random.Random) -> None:
    w, h = 8, 32
    im = Image.new("RGBA", (w, h), wood + (255,))
    d = ImageDraw.Draw(im, "RGBA")
    d.rectangle([0, 0, w - 1, h - 1], fill=wood)
    d.rectangle([0, 0, 1, h - 1], fill=light)
    d.line([(0, 0), (0, h - 1)], fill=hi)
    d.rectangle([w - 2, 0, w - 1, h - 1], fill=dark)
    # вертикальная текстура
    for _ in range(12):
        x = rng.randint(2, w - 3)
        y = rng.randint(1, 20)
        ln = rng.randint(3, 7)
        d.line([(x, y), (x, min(23, y + ln))], fill=rng.choice([shade(wood, -16), shade(wood, 12), shade(light, 4)]))
    # резной поясок сверху
    d.rectangle([0, 1, w - 1, 2], fill=shade(wood, 18))
    d.rectangle([0, 3, w - 1, 3], fill=shade(wood, -22))
    # латунная оправа-башмак снизу
    d.rectangle([0, 23, w - 1, h - 1], fill=brass_dark)
    d.rectangle([0, 24, w - 1, h - 2], fill=brass)
    d.rectangle([0, 24, 1, h - 3], fill=brass_hi)
    d.line([(0, 27), (w - 1, 27)], fill=brass_dark)
    d.rectangle([0, h - 1, w - 1, h - 1], fill=shade(brass_dark, -25))
    d.point((2, 25), fill=brass_hi)
    save(im, name)


def make_panel_front(name: str, wood, light, dark, hi, brass, brass_hi, brass_dark, rng: random.Random, drawers: int = 1) -> None:
    w, h = 32, 8
    im = Image.new("RGBA", (w, h), wood + (255,))
    d = ImageDraw.Draw(im, "RGBA")
    d.rectangle([0, 0, w - 1, h - 1], fill=dark)
    d.rectangle([0, 1, w - 1, h - 2], fill=wood)
    d.line([(0, 1), (w - 1, 1)], fill=light)
    grain(d, (1, 2, w - 1, h - 3), rng, [shade(wood, -14), shade(wood, 12)], True, 0.15)
    if drawers == 1:
        boxes = [(2, 1, 29, 6)]
    else:
        boxes = [(2, 1, 13, 6), (18, 1, 29, 6)]
    for x0, y0, x1, y1 in boxes:
        d.rectangle([x0, y0, x1, y1], fill=shade(wood, 10), outline=shade(wood, -28))
        d.line([(x0 + 1, y0 + 1), (x1 - 1, y0 + 1)], fill=shade(light, 6))
        d.line([(x0 + 1, y1 - 1), (x1 - 1, y1 - 1)], fill=shade(wood, -18))
        cx = (x0 + x1) // 2
        cy = (y0 + y1) // 2
        d.rectangle([cx - 3, cy, cx + 2, cy + 1], fill=brass_dark)
        d.rectangle([cx - 3, cy - 1, cx + 2, cy], fill=brass)
        d.line([(cx - 2, cy - 1), (cx + 1, cy - 1)], fill=brass_hi)
        d.point((cx, cy + 1), fill=shade(brass_dark, -20))
    save(im, name)


def make_panel_side(name: str, wood, light, dark, hi, brass, brass_hi, brass_dark, rng: random.Random) -> None:
    w, h = 32, 8
    im = Image.new("RGBA", (w, h), wood + (255,))
    d = ImageDraw.Draw(im, "RGBA")
    d.rectangle([0, 0, w - 1, h - 1], fill=dark)
    d.rectangle([0, 1, w - 1, h - 2], fill=wood)
    d.line([(0, 1), (w - 1, 1)], fill=light)
    d.rectangle([3, 2, w - 4, h - 3], outline=shade(wood, -26))
    d.line([(4, 3), (w - 5, 3)], fill=shade(light, 4))
    grain(d, (4, 3, w - 4, h - 3), rng, [shade(wood, -12), shade(wood, 10)], True, 0.12)
    for x in (4, w - 5):
        d.point((x, 4), fill=brass_hi)
        d.point((x, 3), fill=brass_dark)
    save(im, name)


def make_shelf(name: str, wood, light, dark, hi, rng: random.Random, tint=None) -> None:
    w, h = 32, 32
    im = Image.new("RGBA", (w, h), wood + (255,))
    d = ImageDraw.Draw(im, "RGBA")
    d.rectangle([0, 0, w - 1, h - 1], fill=wood)
    # доски
    for y in (8, 16, 24):
        d.line([(0, y), (w - 1, y)], fill=dark)
        d.line([(0, y + 1), (w - 1, y + 1)], fill=light)
    for y0, y1, off in ((0, 8, 0), (9, 16, 10), (17, 24, 4), (25, 31, 14)):
        vx = (18 + off) % 28 + 2
        d.line([(vx, y0), (vx, y1)], fill=dark)
        grain(d, (1, y0 + 1, w - 1, y1), rng, [shade(wood, -14), shade(wood, 10), shade(light, 2)], True, 0.15)
    if tint:
        for _ in range(26):
            x, y = rng.randint(3, w - 4), rng.randint(3, h - 4)
            d.point((x, y), fill=tint)
    # тень по краям
    d.rectangle([0, 0, w - 1, 0], fill=shade(light, 8))
    d.line([(0, 0), (0, h - 1)], fill=shade(light, 4))
    d.line([(w - 1, 0), (w - 1, h - 1)], fill=shade(dark, 10))
    d.line([(0, h - 1), (w - 1, h - 1)], fill=shade(dark, 10))
    save(im, name)


def make_shelf_edge(name: str, wood, light, dark, hi, rng: random.Random) -> None:
    w, h = 32, 6
    im = Image.new("RGBA", (w, h), wood + (255,))
    d = ImageDraw.Draw(im, "RGBA")
    d.rectangle([0, 0, w - 1, h - 1], fill=wood)
    d.line([(0, 0), (w - 1, 0)], fill=hi)
    d.line([(0, 1), (w - 1, 1)], fill=light)
    d.line([(0, h - 1), (w - 1, h - 1)], fill=dark)
    grain(d, (0, 2, w, h - 1), rng, [shade(wood, -14), shade(wood, 10)], True, 0.18)
    for x in (11, 23):
        d.line([(x, 1), (x, h - 2)], fill=dark)
    save(im, name)


def make_bottom(name: str, wood, light, dark, rng: random.Random) -> None:
    w, h = 32, 32
    im = Image.new("RGBA", (w, h), shade(wood, -10))
    d = ImageDraw.Draw(im, "RGBA")
    d.rectangle([0, 0, w - 1, h - 1], fill=shade(wood, -12))
    for y in range(0, h, 8):
        d.line([(0, y), (w - 1, y)], fill=dark)
    grain(d, (0, 0, w, h), rng, [shade(wood, -22), shade(wood, -4)], True, 0.14)
    d.rectangle([0, 0, w - 1, h - 1], outline=shade(dark, 10))
    save(im, name)


# ------------------------- Стол хранителя -------------------------

CUR = {
    "wood": (76, 47, 27),
    "light": (102, 66, 38),
    "dark": (46, 28, 16),
    "hi": (128, 86, 52),
    "brass": (201, 161, 74),
    "brass_hi": (240, 210, 132),
    "brass_dark": (118, 86, 36),
    "baize": (42, 84, 70),
    "baize_dark": (27, 58, 49),
    "baize_hi": (60, 108, 90),
    "parch": (238, 222, 184),
    "parch_sh": (196, 176, 134),
    "ink": (52, 40, 30),
    "leather": (94, 57, 32),
    "purple": (128, 94, 178),
    "purple_hi": (166, 134, 214),
    "purple_dark": (84, 58, 122),
}


def curator_top(rng: random.Random) -> Image.Image:
    w = h = 32
    im = Image.new("RGBA", (w, h), CUR["wood"] + (255,))
    d = ImageDraw.Draw(im, "RGBA")
    bevel_frame(d, w, h, CUR["wood"], CUR["light"], CUR["dark"], 3)
    grain(d, (3, 3, w - 3, h - 3), rng, [shade(CUR["wood"], 10), shade(CUR["dark"], 8)], True, 0.14)
    # внутреннее зелёное сукно
    d.rectangle([3, 3, 28, 28], fill=CUR["baize_dark"])
    d.rectangle([4, 4, 27, 27], fill=CUR["baize"])
    for y in range(4, 28):
        for x in range(4, 28):
            if (x + y) % 5 == 0 and rng.random() < 0.5:
                d.point((x, y), fill=CUR["baize_hi"])
    d.rectangle([4, 4, 27, 27], outline=CUR["baize_dark"])
    # латунные уголки
    for cx, cy in ((1, 1), (30, 1), (1, 30), (30, 30)):
        d.rectangle([cx - 1, cy - 1, cx + 1, cy + 1], fill=CUR["brass_dark"])
        d.rectangle([cx, cy, cx + 1, cy + 1], fill=CUR["brass"])
        d.point((cx, cy), fill=CUR["brass_hi"])
    # раскрытая книга
    d.rectangle([6, 10, 21, 27], fill=CUR["leather"], outline=CUR["dark"])
    d.rectangle([7, 11, 20, 26], fill=CUR["parch"])
    d.line([(13, 11), (13, 26)], fill=CUR["parch_sh"])
    d.line([(14, 11), (14, 26)], fill=CUR["dark"])
    for i, y in enumerate(range(13, 25, 2)):
        end = 12 if i % 3 != 2 else 11
        d.line([(8, y), (end, y)], fill=CUR["ink"])
        d.line([(15, y), (15 + (5 if i % 2 else 4), y)], fill=CUR["ink"])
    d.line([(7, 11), (20, 11)], fill=shade(CUR["parch"], 10))
    d.line([(7, 26), (20, 26)], fill=CUR["parch_sh"])
    # фиолетовое перо
    d.line([(25, 6), (20, 19)], fill=CUR["ink"])
    for i, (x, y) in enumerate(((24, 6), (25, 7), (26, 8), (25, 9), (24, 8), (23, 10), (24, 11), (22, 12), (23, 13), (21, 14))):
        d.point((x, y), fill=CUR["purple_hi"] if i % 2 == 0 else CUR["purple"])
    d.line([(24, 7), (22, 13)], fill=CUR["purple_dark"])
    d.point((20, 19), fill=CUR["brass_hi"])
    # чернильница
    d.rectangle([24, 23, 28, 27], fill=CUR["dark"], outline=CUR["brass_dark"])
    d.rectangle([25, 24, 27, 25], fill=CUR["ink"])
    d.line([(25, 23), (27, 23)], fill=CUR["brass_hi"])
    save(im, "curator_desk_top.png")


def restoration_top(rng: random.Random) -> Image.Image:
    w = h = 32
    oak = (104, 70, 40)
    oak_l = (138, 96, 58)
    oak_d = (64, 42, 24)
    oak_hi = (164, 120, 74)
    mat = (44, 92, 92)
    mat_d = (29, 66, 68)
    mat_hi = (62, 116, 114)
    im = Image.new("RGBA", (w, h), oak + (255,))
    d = ImageDraw.Draw(im, "RGBA")
    bevel_frame(d, w, h, oak, oak_l, oak_d, 3)
    grain(d, (3, 3, w - 3, h - 3), rng, [shade(oak, 10), shade(oak_d, 6)], True, 0.14)
    # рабочий коврик
    d.rectangle([3, 3, 28, 28], fill=mat_d)
    d.rectangle([4, 4, 27, 27], fill=mat)
    for i in range(4, 28):
        if i % 4 == 0:
            d.point((i, 5), fill=mat_hi)
            d.point((i, 26), fill=mat_hi)
    d.rectangle([4, 4, 27, 27], outline=mat_d)
    # латунные зажимы по углам
    for cx, cy in ((1, 1), (30, 1), (1, 30), (30, 30)):
        d.rectangle([cx - 1, cy - 1, cx + 1, cy + 1], fill=CUR["brass_dark"])
        d.rectangle([cx, cy, cx + 1, cy + 1], fill=CUR["brass"])
        d.point((cx, cy), fill=CUR["brass_hi"])
    # черепок керамики (слева сверху)
    clay, clay_hi, clay_d = (198, 126, 86), (228, 164, 118), (140, 84, 56)
    d.polygon([(6, 8), (10, 6), (12, 8), (11, 12), (7, 13), (5, 11)], fill=clay_d)
    d.polygon([(6, 8), (10, 7), (11, 9), (9, 12), (6, 12), (5, 10)], fill=clay)
    d.line([(7, 8), (9, 8)], fill=clay_hi)
    # кость (справа сверху)
    bone, bone_d = (228, 214, 182), (178, 160, 126)
    d.line([(18, 8), (23, 6)], fill=bone_d, width=3)
    d.line([(18, 7), (23, 5)], fill=bone, width=2)
    d.point((17, 8), fill=bone)
    d.point((24, 5), fill=bone_d)
    # осколок металла (слева снизу)
    met, met_hi, met_d = (148, 162, 176), (204, 216, 228), (90, 102, 116)
    d.polygon([(5, 22), (9, 20), (12, 23), (10, 27), (6, 26)], fill=met_d)
    d.polygon([(6, 22), (9, 21), (11, 23), (9, 26), (7, 25)], fill=met)
    d.line([(7, 22), (9, 23)], fill=met_hi)
    # осколок стекла (справа снизу)
    gl, gl_hi, gl_d = (108, 212, 232), (200, 246, 252), (62, 148, 170)
    d.polygon([(20, 19), (24, 16), (26, 20), (23, 26), (19, 24)], fill=gl_d)
    d.polygon([(20, 20), (23, 18), (25, 21), (22, 25), (20, 23)], fill=gl)
    d.line([(21, 20), (23, 20)], fill=gl_hi)
    # кисточка (сверху по центру/справа)
    d.line([(14, 6), (17, 10)], fill=(112, 68, 38))
    d.line([(17, 10), (18, 12)], fill=(222, 202, 158))
    d.point((15, 6), fill=(160, 104, 60))
    # пинцет
    d.line([(13, 20), (16, 25)], fill=met_hi)
    d.line([(14, 19), (17, 24)], fill=met)
    # баночка клея
    d.rectangle([14, 14, 17, 17], fill=(88, 74, 54), outline=oak_d)
    d.point((15, 14), fill=CUR["brass_hi"])
    save(im, "restoration_table_top.png")


def main() -> None:
    rng = random.Random(20261223)
    curator_top(rng)
    restoration_top(rng)
    for prefix, pal, accents in (
        ("curator", CUR, (CUR["brass"], CUR["brass_hi"], CUR["brass_dark"])),
        ("restoration", {
            "wood": (104, 70, 40), "light": (138, 96, 58), "dark": (64, 42, 24), "hi": (164, 120, 74),
            "brass": CUR["brass"], "brass_hi": CUR["brass_hi"], "brass_dark": CUR["brass_dark"],
            "mat": (44, 92, 92),
        }, (CUR["brass"], CUR["brass_hi"], CUR["brass_dark"])),
    ):
        w = pal["wood"]
        l = pal["light"]
        dk = pal["dark"]
        hi = pal["hi"]
        make_edge(f"{prefix}_desk_edge.png" if prefix == "curator" else f"{prefix}_table_edge.png",
                  w, l, dk, hi, rng, accents)
        make_leg(f"{prefix}_desk_leg.png" if prefix == "curator" else f"{prefix}_table_leg.png",
                 w, l, dk, hi, CUR["brass"], CUR["brass_hi"], CUR["brass_dark"], rng)
        make_panel_front(f"{prefix}_desk_front.png" if prefix == "curator" else f"{prefix}_table_front.png",
                         w, l, dk, hi, CUR["brass"], CUR["brass_hi"], CUR["brass_dark"], rng,
                         drawers=1 if prefix == "curator" else 2)
        make_panel_side(f"{prefix}_desk_side.png" if prefix == "curator" else f"{prefix}_table_side.png",
                        w, l, dk, hi, CUR["brass"], CUR["brass_hi"], CUR["brass_dark"], rng)
        tint = None
        make_shelf(f"{prefix}_desk_shelf.png" if prefix == "curator" else f"{prefix}_table_shelf.png",
                   w, l, dk, hi, rng, tint)
        make_shelf_edge(f"{prefix}_desk_shelf_edge.png" if prefix == "curator" else f"{prefix}_table_shelf_edge.png",
                        w, l, dk, hi, rng)
        make_bottom(f"{prefix}_desk_bottom.png" if prefix == "curator" else f"{prefix}_table_bottom.png",
                    w, l, dk, rng)
    print("table textures generated")


if __name__ == "__main__":
    main()
