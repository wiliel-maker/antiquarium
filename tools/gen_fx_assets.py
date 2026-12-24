#!/usr/bin/env python3
"""Генератор высокодетальных VFX- и UI-текстур Antiquarium.

Ауры, искры, луч и журнал рисуются детерминированно (PIL + numpy) с
суперсэмплингом, чтобы в игре выглядели чётко на любом GUI-масштабе.
Основа пергамента - tools/ai/parchment.png (локальная FLUX-генерация).
"""

from __future__ import annotations

import math
import os
import random

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "antiquarium")
TEX = os.path.join(ASSETS, "textures")
AI_PARCHMENT = os.path.join(ROOT, "tools", "ai", "parchment.png")

SS = 3  # суперсэмплинг для векторных текстур

GOLD = (255, 226, 160)
GOLD_HOT = (255, 246, 216)
GOLD_DEEP = (190, 136, 66)
CYAN = (158, 236, 238)
CYAN_DEEP = (86, 174, 184)
SEPIA = (74, 52, 34)


def ensure(path: str) -> None:
    os.makedirs(os.path.dirname(path), exist_ok=True)


def save(image: Image.Image, relative: str) -> None:
    path = os.path.join(TEX, relative)
    ensure(path)
    image.save(path)
    print("saved", os.path.relpath(path, ROOT), image.size, image.mode)


def scale_alpha(image: Image.Image, factor: float) -> Image.Image:
    data = np.asarray(image.convert("RGBA")).astype(np.float32)
    data[..., 3] = np.clip(data[..., 3] * factor, 0, 255)
    return Image.fromarray(data.astype(np.uint8), "RGBA")


def glow_under(layer: Image.Image, radius: float, boost: float = 0.85) -> Image.Image:
    """Мягкое свечение под резким слоем."""
    glow = layer.filter(ImageFilter.GaussianBlur(radius))
    glow = scale_alpha(glow, boost)
    out = Image.new("RGBA", layer.size, (0, 0, 0, 0))
    out = Image.alpha_composite(out, glow)
    out = Image.alpha_composite(out, layer)
    return out


def polar(cx: float, cy: float, r: float, deg: float) -> tuple[float, float]:
    rad = math.radians(deg)
    return cx + math.cos(rad) * r, cy + math.sin(rad) * r


def diamond(draw: ImageDraw.ImageDraw, x: float, y: float, r: float, fill=None, outline=None) -> None:
    points = [(x, y - r), (x + r, y), (x, y + r), (x - r, y)]
    draw.polygon(points, fill=fill, outline=outline)


def star4(draw: ImageDraw.ImageDraw, x: float, y: float, long: float, short: float,
          fill, angle: float = 0.0) -> None:
    points = []
    for i in range(8):
        radius = long if i % 2 == 0 else short
        deg = angle + i * 45.0
        points.append(polar(x, y, radius, deg))
    draw.polygon(points, fill=fill)


# ---------------------------------------------------------------------------
# рунные круги
# ---------------------------------------------------------------------------

RUNES = [
    [(-0.35, -0.9, -0.35, 0.9), (-0.35, -0.35, 0.45, -0.75), (-0.35, 0.1, 0.45, -0.3)],
    [(-0.35, -0.9, -0.35, 0.9), (-0.35, -0.5, 0.45, 0.0), (0.45, 0.0, 0.45, 0.9)],
    [(-0.4, -0.9, -0.4, 0.9), (-0.4, -0.85, 0.45, 0.0), (-0.4, 0.85, 0.45, 0.0)],
    [(-0.35, -0.9, 0.35, 0.0), (0.35, 0.0, -0.35, 0.9), (-0.45, 0.0, 0.45, 0.0)],
    [(0.0, -0.9, 0.0, 0.9), (-0.4, -0.5, 0.4, -0.9), (0.4, -0.2, -0.4, 0.35)],
    [(-0.4, -0.9, -0.4, 0.9), (-0.4, -0.9, 0.4, -0.35), (0.4, -0.35, -0.4, 0.25), (-0.4, 0.25, 0.4, 0.9)],
    [(-0.35, -0.9, 0.35, -0.2), (0.35, -0.2, -0.35, 0.4), (-0.35, 0.4, 0.35, 0.9), (0.35, -0.2, 0.35, 0.9)],
    [(0.0, -0.9, 0.0, 0.9), (-0.4, -0.9, 0.0, -0.35), (0.0, -0.35, 0.4, -0.9), (-0.35, 0.35, 0.35, 0.7)],
]


def draw_rune(draw: ImageDraw.ImageDraw, cx: float, cy: float, angle_deg: float,
              size: float, color, width: int, index: int) -> None:
    rad = math.radians(angle_deg)
    ca, sa = math.cos(rad), math.sin(rad)
    for x1, y1, x2, y2 in RUNES[index % len(RUNES)]:
        # локальные координаты: y - радиально наружу, x - по касательной
        def tf(x: float, y: float) -> tuple[float, float]:
            lx, ly = x * size, y * size
            return cx + lx * sa + ly * ca, cy - lx * ca + ly * sa
        draw.line([tf(x1, y1), tf(x2, y2)], fill=color, width=width)


def make_rune_ring(size: int, variant: str) -> Image.Image:
    s = size * SS
    layer = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    draw = ImageDraw.Draw(layer)
    c = s / 2.0
    k = s / 256.0
    w = max(1, int(round(1.7 * k)))
    w_thin = max(1, int(round(1.0 * k)))
    rng = random.Random(2612 if variant == "outer" else 7319)

    def circle(radius: float, color, width: int = w) -> None:
        draw.ellipse([c - radius * k, c - radius * k, c + radius * k, c + radius * k],
                     outline=color, width=width)

    def arc(radius: float, start: float, end: float, color, width: int = w) -> None:
        box = [c - radius * k, c - radius * k, c + radius * k, c + radius * k]
        draw.arc(box, start=start, end=end, fill=color, width=width)

    def line(a: tuple[float, float], b: tuple[float, float], color, width: int = w) -> None:
        draw.line([a, b], fill=color, width=width)

    def p(r: float, deg: float) -> tuple[float, float]:
        return polar(c, c, r * k, deg)

    if variant == "outer":
        # внешние обручи
        circle(119, (*GOLD, 150), w_thin)
        circle(112, (*GOLD, 230), w)
        circle(104, (*CYAN, 150), w_thin)
        circle(92, (*GOLD, 210), w)
        circle(70, (*GOLD, 170), w_thin)
        circle(48, (*CYAN, 170), w_thin)

        # частые деления
        for i in range(72):
            deg = i * 5.0
            long_tick = (i % 3 == 0)
            r1 = 104 if not long_tick else 97
            r2 = 112
            color = (*GOLD, 235) if i % 3 == 0 else (*GOLD, 130)
            line(p(r1, deg), p(r2, deg), color, w if long_tick else w_thin)
        for i in range(24):
            deg = i * 15.0
            diamond(draw, *p(108.2, deg), r=2.6 * k, fill=(*GOLD_HOT, 240))

        # два наложенных восьмиконечника
        for offset, color in ((0.0, (*GOLD, 150)), (22.5, (*CYAN, 125))):
            pts = [p(92, offset + i * 45.0) for i in range(8)]
            for i in range(8):
                line(pts[i], pts[(i + 3) % 8], color, w_thin)
                line(pts[i], pts[(i + 5) % 8], color, w_thin)

        # 12 рун между кольцами
        for i in range(12):
            deg = i * 30.0 + 15.0
            x, y = p(81, deg)
            draw_rune(draw, x, y, deg, size=6.2 * k,
                      color=(*GOLD_HOT, 235) if i % 2 == 0 else (*CYAN, 220),
                      width=max(1, int(round(1.5 * k))), index=i)
            draw.ellipse([x - 1.6 * k, y - 1.6 * k, x + 1.6 * k, y + 1.6 * k],
                         fill=(*GOLD_HOT, 200))

        # мелкие звёзды в узких секторах
        for i in range(8):
            deg = i * 45.0 + 22.5
            x, y = p(57, deg)
            star4(draw, x, y, long=5.2 * k, short=1.4 * k, fill=(*CYAN, 200), angle=deg)

        # центральный ромб и центр
        diamond(draw, c, c, 15 * k, outline=(*GOLD, 230))
        diamond(draw, c, c, 9 * k, fill=(*GOLD_HOT, 190))
        circle(4, (*GOLD_HOT, 230), w_thin)
    else:
        circle(112, (*CYAN, 150), w_thin)
        circle(102, (*GOLD, 210), w)
        circle(88, (*CYAN, 190), w)
        circle(74, (*GOLD, 150), w_thin)
        circle(40, (*GOLD, 190), w)

        for i in range(36):
            deg = i * 10.0
            line(p(102, deg), p(107 if i % 3 else 112, deg),
                 (*CYAN, 200) if i % 3 else (*GOLD, 220), w_thin)
        for i in range(12):
            deg = i * 30.0
            diamond(draw, *p(102.5, deg), r=2.2 * k, fill=(*GOLD_HOT, 230))

        # гексаграмма и лучи
        for offset in (0.0, 60.0):
            pts = [p(88, offset + i * 60.0) for i in range(6)]
            for i in range(6):
                line(pts[i], pts[(i + 2) % 6], (*GOLD, 190), w)
        for i in range(12):
            deg = i * 30.0 + 15.0
            line(p(74, deg), p(88, deg), (*CYAN, 150), w_thin)
            if i % 2 == 0:
                x, y = p(61, deg)
                draw_rune(draw, x, y, deg, size=5.6 * k,
                          color=(*CYAN, 225), width=max(1, int(round(1.4 * k))), index=i + 3)
        for i in range(6):
            deg = i * 60.0 + 30.0
            x, y = p(88, deg)
            star4(draw, x, y, long=6.2 * k, short=1.6 * k, fill=(*GOLD_HOT, 235), angle=deg)
        circle(16, (*CYAN, 210), w)
        diamond(draw, c, c, 7 * k, fill=(*GOLD_HOT, 235))

    layer = glow_under(layer, radius=4.2 * k, boost=0.7)
    return layer.resize((size, size), Image.LANCZOS)


# ---------------------------------------------------------------------------
# свечение, искра, кольцо удара, луч
# ---------------------------------------------------------------------------

def make_halo(size: int = 128) -> Image.Image:
    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    x = (xx + 0.5) / size * 2 - 1
    y = (yy + 0.5) / size * 2 - 1
    r = np.sqrt(x * x + y * y)
    core = np.exp(-((r / 0.33) ** 2))
    wide = np.exp(-((r / 0.72) ** 2)) * 0.45
    rays = (np.exp(-((x / 0.06) ** 2)) + np.exp(-((y / 0.06) ** 2))) * np.exp(-((r / 0.9) ** 2)) * 0.22
    alpha = np.clip((core + wide + rays) * 0.95, 0, 1) * np.clip((1.0 - r) * 6.0, 0, 1)
    rgba = np.zeros((size, size, 4), np.float32)
    rgba[..., 0] = 255
    rgba[..., 1] = 236
    rgba[..., 2] = 196
    rgba[..., 3] = alpha * 255
    return Image.fromarray(rgba.astype(np.uint8), "RGBA")


def make_spark(size: int = 64) -> Image.Image:
    s = size * 4
    layer = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    draw = ImageDraw.Draw(layer)
    c = s / 2
    # лучи: длинные вертикаль/горизонталь и короткие диагонали (потолще, чтобы не исчезали в игре)
    draw.polygon([(c, c - s * 0.47), (c + s * 0.125, c), (c, c + s * 0.47), (c - s * 0.125, c)],
                 fill=(255, 246, 220, 255))
    draw.polygon([(c - s * 0.47, c), (c, c - s * 0.125), (c + s * 0.47, c), (c, c + s * 0.125)],
                 fill=(255, 246, 220, 255))
    for deg in (45, 135):
        rad = math.radians(deg)
        dx, dy = math.cos(rad), math.sin(rad)
        draw.polygon([
            (c + dx * s * 0.28, c + dy * s * 0.28),
            (c - dy * s * 0.06, c + dx * s * 0.06),
            (c - dx * s * 0.28, c - dy * s * 0.28),
            (c + dy * s * 0.06, c - dx * s * 0.06),
        ], fill=(255, 224, 160, 235))
    draw.ellipse([c - s * 0.14, c - s * 0.14, c + s * 0.14, c + s * 0.14], fill=(255, 252, 240, 255))
    layer = glow_under(layer, radius=s * 0.05, boost=1.0)
    return layer.resize((size, size), Image.LANCZOS)


def make_shock_ring(size: int = 256) -> Image.Image:
    s = size * SS
    layer = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    draw = ImageDraw.Draw(layer)
    c = s / 2
    k = s / 256.0

    def circle(radius: float, color, width: int) -> None:
        draw.ellipse([c - radius * k, c - radius * k, c + radius * k, c + radius * k],
                     outline=color, width=width)

    circle(104, (255, 240, 205, 90), max(1, int(2 * k)))
    circle(100, (255, 250, 235, 255), max(1, int(3.2 * k)))
    circle(94, (158, 236, 238, 160), max(1, int(1.2 * k)))
    for i in range(24):
        deg = i * 15.0
        r1, r2 = 108, 114 if i % 3 == 0 else 111
        draw.line([polar(c, c, r1 * k, deg), polar(c, c, r2 * k, deg)],
                  fill=(255, 232, 170, 230), width=max(1, int(1.5 * k)))
    for i in range(8):
        x, y = polar(c, c, 106 * k, i * 45.0 + 22.5)
        diamond(draw, x, y, 2.4 * k, fill=(255, 246, 216, 240))
    layer = glow_under(layer, radius=5 * k, boost=0.9)
    return layer.resize((size, size), Image.LANCZOS)


def make_light_beam(w: int = 64, h: int = 256) -> Image.Image:
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    x = (xx + 0.5) / w * 2 - 1
    y = (yy + 0.5) / h  # 0 сверху, 1 снизу
    falloff = np.exp(-((x / 0.36) ** 2)) * 0.80 + np.exp(-((x / 0.68) ** 2)) * 0.20
    # профиль: от нижнего края плавно набирает яркость, максимум в средней части
    # (на высоте парящего трофея), к верху растворяется
    t = 1.0 - y  # 0 снизу, 1 сверху
    profile = np.sin(np.pi * np.clip(0.10 + 0.86 * t, 0.0, 1.0)) ** 0.9
    fade_top = np.clip((1.0 - t) / 0.30, 0.0, 1.0)
    fade_bottom = np.clip((t + 0.02) / 0.14, 0.0, 1.0)
    vertical = profile * fade_top * fade_bottom
    streak = 0.82 + 0.18 * np.sin(x * 19.0 + 0.7) * np.sin(x * 7.0 + 0.3)
    alpha = falloff * vertical * streak * np.clip((1 - np.abs(x)) * 5, 0, 1)
    rgba = np.zeros((h, w, 4), np.float32)
    rgba[..., 0] = 255
    rgba[..., 1] = 238
    rgba[..., 2] = 206
    rgba[..., 3] = np.clip(alpha * 255 * 0.92, 0, 255)
    return Image.fromarray(rgba.astype(np.uint8), "RGBA")


def make_mote(size: int = 16) -> Image.Image:
    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    x = (xx + 0.5) / size * 2 - 1
    y = (yy + 0.5) / size * 2 - 1
    r = np.sqrt(x * x + y * y)
    alpha = np.clip(np.exp(-((r / 0.45) ** 2)) - 0.08, 0, 1)
    rgba = np.zeros((size, size, 4), np.float32)
    rgba[..., 0] = 255
    rgba[..., 1] = 238
    rgba[..., 2] = 200
    rgba[..., 3] = alpha * 255
    return Image.fromarray(rgba.astype(np.uint8), "RGBA")


# ---------------------------------------------------------------------------
# компас и стрелка для журнала
# ---------------------------------------------------------------------------

def make_compass(size: int = 160) -> Image.Image:
    s = size * SS
    layer = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    draw = ImageDraw.Draw(layer)
    c = s / 2
    k = s / 160.0

    def circle(radius: float, color, width: int) -> None:
        draw.ellipse([c - radius * k, c - radius * k, c + radius * k, c + radius * k],
                     outline=color, width=width)

    def p(r: float, deg: float) -> tuple[float, float]:
        return polar(c, c, r * k, deg)

    ink = (*SEPIA, 185)
    ink_soft = (*SEPIA, 105)
    gold = (168, 125, 61, 220)
    teal = (*CYAN_DEEP, 220)

    circle(74, ink, max(1, int(1.8 * k)))
    circle(66, ink_soft, max(1, int(1.0 * k)))
    circle(58, ink_soft, max(1, int(0.8 * k)))
    for i in range(72):
        deg = i * 5.0
        if i % 3 == 0:
            draw.line([p(59, deg), p(73, deg)], fill=ink, width=max(1, int(1.2 * k)))
        else:
            draw.line([p(66, deg), p(71, deg)], fill=ink_soft, width=max(1, int(0.7 * k)))

    # восьмиконечная роза ветров: длинные и короткие лучи, половины в тени
    for i in range(8):
        deg = i * 45.0 - 90.0
        long_r = 58 if i % 2 == 0 else 34
        tip = p(long_r, deg)
        left = p(10, deg - 90)
        right = p(10, deg + 90)
        draw.polygon([tip, left, p(0, deg)], fill=(*GOLD_HOT, 150) if i % 2 == 0 else (*GOLD, 110),
                     outline=ink)
        draw.polygon([tip, right, p(0, deg)], fill=(96, 72, 46, 135) if i % 2 == 0 else (120, 94, 62, 105),
                     outline=ink)
        if i % 2 == 0:
            dot = p(44, deg)
            draw.ellipse([dot[0] - 2.2 * k, dot[1] - 2.2 * k, dot[0] + 2.2 * k, dot[1] + 2.2 * k],
                         fill=gold)
    for i in range(8):
        deg = i * 45.0 + 22.5 - 90.0
        tip = p(28, deg)
        draw.line([p(0, deg), tip], fill=ink_soft, width=max(1, int(1.0 * k)))

    circle(10.5, ink, max(1, int(1.5 * k)))
    circle(5.2, teal, max(1, int(1.0 * k)))
    draw.ellipse([c - 2.1 * k, c - 2.1 * k, c + 2.1 * k, c + 2.1 * k], fill=(*GOLD_HOT, 240))
    for deg in (0, 90, 180, 270):
        x, y = p(74, deg)
        diamond(draw, x, y, 2.6 * k, fill=(*GOLD, 235), outline=ink)
    return layer.resize((size, size), Image.LANCZOS)


def make_needle(size: int = 64) -> Image.Image:
    s = size * 4
    layer = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    draw = ImageDraw.Draw(layer)
    c = s / 2
    # верх - острие, низ - короткий хвост
    tip = (c, s * 0.08)
    left = (c - s * 0.085, c + s * 0.06)
    right = (c + s * 0.085, c + s * 0.06)
    draw.polygon([tip, left, right], fill=(255, 236, 186, 235))
    draw.polygon([(c, s * 0.92), left, right], fill=(150, 108, 54, 200))
    draw.line([(c, s * 0.08), (c, s * 0.92)], fill=(255, 248, 226, 200), width=max(1, int(s * 0.018)))
    draw.ellipse([c - s * 0.075, c - s * 0.075, c + s * 0.075, c + s * 0.075],
                 fill=(255, 230, 170, 240), outline=(90, 64, 38, 220), width=max(1, int(s * 0.012)))
    layer = glow_under(layer, radius=s * 0.035, boost=0.65)
    return layer.resize((size, size), Image.LANCZOS)


def make_journal_halo(size: int = 64) -> Image.Image:
    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    x = (xx + 0.5) / size * 2 - 1
    y = (yy + 0.5) / size * 2 - 1
    r = np.sqrt(x * x + y * y)
    core = np.exp(-((r / 0.36) ** 2))
    ring = np.exp(-(((r - 0.64) / 0.12) ** 2)) * 0.55
    alpha = np.clip(core + ring, 0, 1) * np.clip((1 - r) * 7, 0, 1)
    rgba = np.zeros((size, size, 4), np.float32)
    rgba[..., 0] = 255
    rgba[..., 1] = 222
    rgba[..., 2] = 152
    rgba[..., 3] = alpha * 255
    return Image.fromarray(rgba.astype(np.uint8), "RGBA")


# ---------------------------------------------------------------------------
# фон журнала: AI-пергамент + орнаменты
# ---------------------------------------------------------------------------

def make_journal_bg(w: int = 568, h: int = 384) -> Image.Image:
    """Фон 568x384 (2x от панели 284x192). Внутри рисуем в координатах GUI,
    на холсте 4x, затем уменьшаем в 2 раза до 568x384."""
    gui_w, gui_h = 284, 192
    big_w, big_h = gui_w * 4, gui_h * 4
    if os.path.isfile(AI_PARCHMENT):
        src = Image.open(AI_PARCHMENT).convert("RGB")
        sw, sh = src.size
        target_ratio = gui_w / gui_h
        crop_h = int(round(sw / target_ratio))
        top = max(0, (sh - crop_h) // 2)
        src = src.crop((0, top, sw, min(sh, top + crop_h)))
        paper = src.resize((big_w, big_h), Image.LANCZOS).convert("RGBA")
    else:
        paper = Image.new("RGBA", (big_w, big_h), (231, 211, 172, 255))

    # виньетка и тёплый тон по краям
    yy, xx = np.mgrid[0:big_h, 0:big_w].astype(np.float32)
    nx = (xx / (big_w - 1)) * 2 - 1
    ny = (yy / (big_h - 1)) * 2 - 1
    edge = np.maximum(np.abs(nx) ** 3.0, np.abs(ny) ** 3.0)
    arr = np.asarray(paper).astype(np.float32)
    shade = 1.0 - 0.22 * edge
    arr[..., 0] *= shade
    arr[..., 1] *= shade * (1.0 - 0.03 * edge)
    arr[..., 2] *= shade * (1.0 - 0.08 * edge)
    paper = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGBA")

    draw = ImageDraw.Draw(paper, "RGBA")

    def u(v: float) -> float:
        """GUI-единицы -> пиксели большого холста (4x)."""
        return v * 4.0

    # тонкая внутренняя рамка
    draw.rectangle([u(5), u(5), u(gui_w - 5), u(gui_h - 5)],
                   outline=(72, 50, 31, 175), width=5)
    draw.rectangle([u(8.5), u(8.5), u(gui_w - 8.5), u(gui_h - 8.5)],
                   outline=(176, 131, 68, 170), width=3)
    draw.rectangle([u(11), u(11), u(gui_w - 11), u(gui_h - 11)],
                   outline=(112, 80, 46, 70), width=2)

    # угловые завитки
    def corner(x: float, y: float, sx: int, sy: int) -> None:
        px, py = u(x), u(y)
        col_gold = (172, 126, 62, 215)
        col_dark = (86, 60, 36, 205)
        for radius, a0, a1, col, width in (
            (4.6, 0, 90, col_gold, 3),
            (7.0, 0, 90, col_dark, 2),
            (9.8, 20, 70, col_gold, 2),
        ):
            # четверть окружности, уходящая внутрь от угла
            if sx > 0 and sy > 0:
                box = [px - u(radius), py - u(radius), px + u(radius), py + u(radius)]
                ang0, ang1 = a0, a1
            elif sx < 0 and sy > 0:
                box = [px - u(radius), py - u(radius), px + u(radius), py + u(radius)]
                ang0, ang1 = 90, 90 + (a1 - a0)
            elif sx < 0 and sy < 0:
                box = [px - u(radius), py - u(radius), px + u(radius), py + u(radius)]
                ang0, ang1 = 180, 180 + (a1 - a0)
            else:
                box = [px - u(radius), py - u(radius), px + u(radius), py + u(radius)]
                ang0, ang1 = 270, 270 + (a1 - a0)
            draw.arc(box, start=ang0, end=ang1, fill=col, width=width)
        diamond(draw, px + sx * u(12), py + sy * u(3), u(1.4), fill=col_gold)
        diamond(draw, px + sx * u(3), py + sy * u(12), u(1.4), fill=col_gold)
        draw.line([px + sx * u(11), py + sy * u(8), px + sx * u(17), py + sy * u(17)],
                  fill=col_dark, width=2)

    corner(11.5, 11.5, 1, 1)
    corner(gui_w - 11.5, 11.5, -1, 1)
    corner(11.5, gui_h - 11.5, 1, -1)
    corner(gui_w - 11.5, gui_h - 11.5, -1, -1)

    # верхний разделитель под заголовком (y=34 GUI)
    y_rule = u(34)
    draw.line([u(20), y_rule, u(gui_w - 20), y_rule], fill=(96, 70, 42, 165), width=3)
    draw.line([u(20), y_rule + 5, u(gui_w - 20), y_rule + 5],
              fill=(182, 138, 74, 110), width=2)
    diamond(draw, u(gui_w / 2), y_rule, u(2.8), fill=(169, 124, 60, 235), outline=(86, 60, 36, 225))
    diamond(draw, u(gui_w / 2 - 8), y_rule, u(1.2), fill=(169, 124, 60, 215))
    diamond(draw, u(gui_w / 2 + 8), y_rule, u(1.2), fill=(169, 124, 60, 215))

    # вертикальный разделитель x=178 GUI
    x_div = u(178)
    draw.line([x_div, u(40), x_div, u(167)], fill=(96, 70, 42, 125), width=3)
    for yy_gui in range(43, 167, 8):
        radial = abs(yy_gui - 104)
        col = (176, 131, 68, 150 if radial > 28 else 205)
        diamond(draw, x_div, u(yy_gui), u(1.0), fill=col)
    for y_term in (39.5, 168.5):
        diamond(draw, x_div, u(y_term), u(2.8), fill=(169, 124, 60, 235), outline=(86, 60, 36, 225))

    # нижняя линия над подсказкой
    draw.line([u(20), u(167), u(gui_w - 20), u(167)], fill=(96, 70, 42, 95), width=2)

    # астролябия-водяной знак в правой колонке (центр 236,110 GUI)
    cx, cy = u(236), u(110)
    for radius, alpha in ((33, 42), (27, 34), (18, 26)):
        r = u(radius)
        draw.ellipse([cx - r, cy - r, cx + r, cy + r], outline=(102, 72, 42, alpha), width=3)
    for i in range(12):
        deg = i * 30.0
        x1, y1 = polar(cx, cy, u(27), deg)
        x2, y2 = polar(cx, cy, u(33), deg)
        draw.line([x1, y1, x2, y2], fill=(102, 72, 42, 55), width=2)
    for i in range(8):
        x, y = polar(cx, cy, u(18), i * 45.0 + 22.5)
        draw.ellipse([x - u(0.9), y - u(0.9), x + u(0.9), y + u(0.9)], fill=(102, 72, 42, 70))

    return paper.resize((w, h), Image.LANCZOS)


def main() -> None:
    save(make_rune_ring(256, "outer"), "particle/rune_ring_outer.png")
    save(make_rune_ring(256, "inner"), "particle/rune_ring_inner.png")
    save(make_halo(128), "particle/halo.png")
    save(make_spark(64), "particle/spark.png")
    save(make_shock_ring(256), "particle/shock_ring.png")
    save(make_light_beam(64, 256), "particle/light_beam.png")
    save(make_mote(16), "particle/mote.png")
    save(make_compass(160), "gui/journal_compass.png")
    save(make_needle(64), "gui/journal_needle.png")
    save(make_journal_halo(64), "gui/journal_halo.png")
    save(make_journal_bg(568, 384), "gui/field_journal_hd.png")


if __name__ == "__main__":
    main()
