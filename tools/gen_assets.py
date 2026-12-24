#!/usr/bin/env python3
"""Детерминированный генератор пиксель-арта и простых ресурсных JSON для Antiquarium.

Каждая иконка задана вручную маской и палитрой, шейдинг считается алгоритмически:
свет сверху-слева, тень снизу-справа, тёмный контур по краю. Это даёт чистый
пиксель-арт без «мыла» нейросети, а блоковые текстуры - процедурный шум с
фиксированными сидами, поэтому результат воспроизводим.
"""

from __future__ import annotations

import json
import math
import os
import random
import sys

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
RES = os.path.join(ROOT, "src", "main", "resources")
ASSETS = os.path.join(RES, "assets", "antiquarium")

TRANSPARENT = (0, 0, 0, 0)
OUTLINE = (26, 20, 16, 255)


# --------------------------------------------------------------------------
# базовые помощники
# --------------------------------------------------------------------------

def hexrgba(value: str, alpha: int = 255) -> tuple[int, int, int, int]:
    value = value.lstrip("#")
    return (int(value[0:2], 16), int(value[2:4], 16), int(value[4:6], 16), alpha)


def shade(colors: dict[str, object], base: str) -> tuple[tuple[int, int, int], ...]:
    """(base, light, dark) из одной строки цвета."""
    b = hexrgba(base)[:3]
    light = tuple(min(255, c + 34) for c in b)
    dark = tuple(max(0, c - 38) for c in b)
    return (b, light, dark)


def render(rows: list[str], palette: dict[str, object], outline: tuple[int, int, int, int] | None = OUTLINE) -> Image.Image:
    height = len(rows)
    width = max(len(row) for row in rows)
    filled: dict[tuple[int, int], str] = {}
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != ".":
                filled[(x, y)] = ch

    image = Image.new("RGBA", (width, height), TRANSPARENT)
    pixels = image.load()
    for (x, y), ch in filled.items():
        spec = palette[ch]
        if isinstance(spec[0], tuple):
            base, light, dark = spec  # type: ignore[misc]
        else:
            base = light = dark = spec  # type: ignore[assignment]
        is_light = (x - 1, y - 1) not in filled or (x, y - 1) not in filled or (x - 1, y) not in filled
        is_dark = (x + 1, y + 1) not in filled or (x, y + 1) not in filled or (x + 1, y) not in filled
        color = light if is_light else (dark if is_dark else base)
        pixels[x, y] = (*color, 255) if len(color) == 3 else color

    if outline is not None:
        for y in range(height):
            for x in range(width):
                if (x, y) in filled:
                    continue
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    if (x + dx, y + dy) in filled:
                        pixels[x, y] = outline
                        break
    return image


def save(image: Image.Image, relative: str) -> None:
    path = os.path.join(ASSETS, relative)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    image.save(path)


def save_animated(frames: list[Image.Image], relative: str, frametime: int = 4) -> None:
    width, height = frames[0].size
    strip = Image.new("RGBA", (width, height * len(frames)), TRANSPARENT)
    for index, frame in enumerate(frames):
        strip.paste(frame, (0, index * height))
    save(strip, relative)
    meta = {"animation": {"frametime": frametime, "interpolate": True}}
    path = os.path.join(ASSETS, relative + ".mcmeta")
    with open(path, "w", encoding="utf-8") as handle:
        json.dump(meta, handle, ensure_ascii=False, indent=2)


def write_json(relative: str, data: object) -> None:
    path = os.path.join(ASSETS, relative)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as handle:
        json.dump(data, handle, ensure_ascii=False, indent=2)
        handle.write("\n")


def value_noise(x: int, y: int, seed: int) -> float:
    n = (x * 374761393 + y * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    n = (n ^ (n >> 13)) * 1274126177 & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFFFFFF) / 0xFFFFFFFF


def clamp(value: float) -> int:
    return max(0, min(255, int(value)))


# --------------------------------------------------------------------------
# предметы: маски 16x16 и палитры
# --------------------------------------------------------------------------

WOOD = shade({}, "#8A5A33")
STEEL = shade({}, "#9AA3AD")
BRASS = shade({}, "#C08A3E")
BONE = shade({}, "#D9CBA8")
TERRACOTTA = shade({}, "#A85A38")
GLASS = shade({}, "#7FC8C8")
GOLD = shade({}, "#E8B23A")

SPRITES: dict[str, tuple[list[str], dict[str, object]]] = {}

SPRITES["field_probe"] = (
    [
        "................",
        ".......aa.......",
        "......a##a......",
        "......a##a......",
        ".......aa.......",
        "......####......",
        "......#bb#......",
        "....##bbbb##....",
        "....#a#bb#a#....",
        "....##bbbb##....",
        "......#bb#......",
        "......#bb#......",
        "......#bb#......",
        "......#bb#......",
        "......####......",
        "................",
    ],
    {"#": BRASS, "b": WOOD, "a": hexrgba("#8FE3D9")},
)

SPRITES["trowel"] = (
    [
        "................",
        "................",
        "......####......",
        ".....#aaaa#.....",
        ".....#aaaa#.....",
        ".....#aaaa#.....",
        "......#aa#......",
        ".......##.......",
        ".......##.......",
        "......#bb#......",
        "......#bb#......",
        "......#bb#......",
        "......#bb#......",
        "......#bb#......",
        "......####......",
        "................",
    ],
    {"#": STEEL, "a": shade({}, "#C7D0D8"), "b": WOOD},
)

SPRITES["brush"] = (
    [
        "................",
        ".....xxxx.......",
        "....xxxxxx......",
        "....xxxxxx......",
        "....xxxxxx......",
        ".....xxxx.......",
        "......##........",
        "......##........",
        "......bb........",
        "......bb........",
        "......bb........",
        "......bb........",
        "......bb........",
        "......bb........",
        "......bb........",
        "................",
    ],
    {"x": shade({}, "#E6D9B8"), "#": BRASS, "b": WOOD},
)

SPRITES["pottery_shard"] = (
    [
        "................",
        "................",
        ".........##.....",
        "........#aa#....",
        ".......#aaab#...",
        "......#aaaaa#...",
        ".....#aaabaa#...",
        "....#aaaaaaa#...",
        "....#aabaa#.....",
        "....#aaaa#......",
        "....#aa#........",
        ".....##.........",
        "................",
        "................",
        "................",
        "................",
    ],
    {"#": TERRACOTTA, "a": shade({}, "#C97A50"), "b": hexrgba("#E3C48F")},
)

SPRITES["bone_fragment"] = (
    [
        "................",
        "................",
        "................",
        ".....####.......",
        "....#bbbb#......",
        "...##bbbb##.....",
        "...#bbbbbb#.....",
        "....#bbbb#......",
        ".....#bb#.......",
        "....#bbbb#......",
        "...##bbbb##.....",
        "...##bbbb##.....",
        "....########....",
        "................",
        "................",
        "................",
    ],
    {"#": shade({}, "#B8A47E"), "b": BONE},
)

SPRITES["metal_fragment"] = (
    [
        "................",
        "................",
        "................",
        "........##......",
        ".......#aa#.....",
        "......#aaaa#....",
        ".....#aaaaaa#...",
        "....#aaaaaa#....",
        "....#aaaa#......",
        "....#aa#........",
        ".....###........",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
    {"#": shade({}, "#6E5A3A"), "a": shade({}, "#B0894C")},
)

SPRITES["glass_shard"] = (
    [
        "................",
        "........#.......",
        ".......#a#......",
        "......#aaa#.....",
        ".....#aaaaa#....",
        "....#aaaaaa#....",
        "....#aaaaa#.....",
        "....#aaaa#......",
        ".....#aa#.......",
        "......##........",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
    {"#": shade({}, "#3E7F86"), "a": GLASS},
)

SPRITES["clay_idol"] = (
    [
        "................",
        "................",
        "......####......",
        "......#aa#......",
        "......####......",
        "......####......",
        ".....######.....",
        "....##....##....",
        "....##....##....",
        "....##....##....",
        ".....##..##.....",
        "......####......",
        "................",
        "................",
        "................",
        "................",
    ],
    {"#": shade({}, "#B07A55"), "a": hexrgba("#3A2418")},
)

SPRITES["bronze_crow"] = (
    [
        "................",
        "................",
        ".......#........",
        "......##........",
        "......#a#.......",
        ".....#aaa#......",
        ".....#aaa#......",
        "....#aaa#.......",
        "....#aaa#.......",
        "...#aaa#........",
        "...#aaa#........",
        "..#aaa#.........",
        "..#aa#..........",
        "..#a#...........",
        "..##............",
        "................",
    ],
    {"#": shade({}, "#5C4A2E"), "a": shade({}, "#A8813F")},
)

SPRITES["bone_harp"] = (
    [
        "................",
        "................",
        ".....######.....",
        "....#bbbbbb#....",
        "...#bb#..#bb#...",
        "...#b#.a..#b#...",
        "...#b#.a..#b#...",
        "...#b#.a..#b#...",
        "...#b#.a..#b#...",
        "...#bb#..#bb#...",
        "....#bbbbbb#....",
        ".....######.....",
        "................",
        "................",
        "................",
        "................",
    ],
    {"#": shade({}, "#9C8A66"), "b": BONE, "a": hexrgba("#E8DCC0")},
)

SPRITES["glass_prism"] = (
    [
        "................",
        "................",
        ".......##.......",
        "......#aa#......",
        ".....#aaaa#.....",
        "....#aaaaaa#....",
        "....#aaaaaa#....",
        ".....#aaaa#.....",
        "......#aa#......",
        ".......##.......",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
    {"#": shade({}, "#3E7F86"), "a": GLASS},
)

SPRITES["astrolabe"] = (
    [
        "................",
        "................",
        ".....######.....",
        "....#aaaaaa#....",
        "...#aa#aa#aa#...",
        "...#a#aaaa#a#...",
        "...#aa#aa#aa#...",
        "...#a#aaaa#a#...",
        "...#aa#aa#aa#...",
        "....#aaaaaa#....",
        ".....######.....",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
    {"#": BRASS, "a": shade({}, "#D8B36A")},
)

SPRITES["shaman_mask"] = (
    [
        "................",
        "..##........##..",
        "..#..........#..",
        "...#........#...",
        "....#bbbbbb#....",
        "....#b#bb#b#....",
        "....#bbbbbb#....",
        "....#b####b#....",
        ".....#bbbb#.....",
        "......#bb#......",
        ".......##.......",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
    {"#": shade({}, "#4A3423"), "b": BONE},
)

SPRITES["obsidian_tear"] = (
    [
        "................",
        ".......#........",
        "......#a#.......",
        "......#a#.......",
        ".....#aaa#......",
        ".....#aaa#......",
        "....#aaaaa#.....",
        "....#aaaaa#.....",
        "....#aaaaa#.....",
        ".....#aaa#......",
        "......###.......",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
    {"#": shade({}, "#241A33"), "a": shade({}, "#5B3E86")},
)

SPRITES["golden_egg"] = (
    [
        "................",
        "................",
        ".......##.......",
        "......#aa#......",
        ".....#aaaa#.....",
        "....#aaaaaa#....",
        "....#aaaaaa#....",
        "....#aaaaaa#....",
        "....#aaaaaa#....",
        ".....#aaaa#.....",
        "......####......",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
    {"#": shade({}, "#8A5F1A"), "a": GOLD},
)

# дополнительная искра на золотом яйце и обсидиановой слезе
EXTRA_PIXELS = {
    "golden_egg": [((5, 5), hexrgba("#FFF2B8")), ((6, 6), hexrgba("#FFF2B8"))],
    "obsidian_tear": [((6, 6), hexrgba("#B9A0E8")), ((9, 8), hexrgba("#8E76C2"))],
}


def build_items() -> None:
    for name, (rows, palette) in SPRITES.items():
        image = render(rows, palette)
        for (x, y), color in EXTRA_PIXELS.get(name, []):
            image.putpixel((x, y), color)
        save(image, f"textures/item/{name}.png")


# --------------------------------------------------------------------------
# блоки: осадочный пласт, витрина
# --------------------------------------------------------------------------

SEDIMENT = ["#6B5540", "#5E4A37", "#4F3D2D", "#3E2F23"]
SHARD_COLORS = ["#A85A38", "#7FC8C8", "#D9CBA8", "#B0894C"]


def sediment_frame(seed: int, stage: int, frame: int = 0) -> Image.Image:
    """Один кадр текстуры пласта. stage 3 = нетронутый, 0 = находка почти открыта."""
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 255))
    pixels = image.load()
    base = hexrgba(SEDIMENT[stage])[:3]
    rnd = random.Random(seed + stage * 97)

    for y in range(16):
        for x in range(16):
            noise = value_noise(x, y, seed + stage) * 20 - 10
            band = 5 if (y // 4 + x // 9) % 2 == 0 else 0
            pixels[x, y] = (
                clamp(base[0] + noise + band),
                clamp(base[1] + noise + band * 0.6),
                clamp(base[2] + noise + band * 0.3),
                255,
            )

    # мелкие камешки
    for _ in range(10):
        x, y = rnd.randrange(16), rnd.randrange(16)
        tone = -24 if rnd.random() < 0.5 else 18
        pixels[x, y] = (clamp(base[0] + tone), clamp(base[1] + tone), clamp(base[2] + tone), 255)

    # осколки: чем ниже слой, тем чаще
    shards = (3 - stage) * 2 + 1
    for index in range(shards):
        color = hexrgba(SHARD_COLORS[(seed + index) % len(SHARD_COLORS)])[:3]
        x, y = rnd.randrange(2, 12), rnd.randrange(2, 13)
        for dx, dy in ((0, 0), (1, 0), (0, 1), (1, 1)):
            if rnd.random() < 0.8:
                pixels[x + dx, y + dy] = (*color, 255)

    if stage == 0:
        # силуэт находки проступает сквозь грунт
        for y in range(5, 12):
            for x in range(5, 11):
                if ((x - 8) / 3.2) ** 2 + ((y - 8.5) / 3.4) ** 2 <= 1:
                    pulse = 0.55 + 0.45 * math.sin((frame + y) * 0.9)
                    pixels[x, y] = (clamp(120 + 90 * pulse), clamp(80 + 50 * pulse), 30, 255)
    return image


def sealed_frame(seed: int, brush: int, frame: int = 0) -> Image.Image:
    """Комок находки: brush 0..3 - насколько она расчищена."""
    image = sediment_frame(seed, max(0, 2 - brush), frame)
    pixels = image.load()
    rnd = random.Random(seed * 31 + brush)
    cx, cy = 8, 8
    radius = 4.4 - brush * 0.45
    for y in range(16):
        for x in range(16):
            distance = math.hypot(x - cx, y - cy)
            if distance <= radius:
                gleam = 0.75 + 0.25 * math.sin((frame * 0.7) + x * 0.6 + y * 0.4)
                tone = int(26 * gleam)
                pixels[x, y] = (clamp(96 + tone), clamp(76 + tone * 0.8), clamp(48 + tone * 0.5), 255)
            elif distance <= radius + 1:
                pixels[x, y] = (52, 40, 28, 255)
    for _ in range(1 + brush):
        x, y = rnd.randrange(5, 11), rnd.randrange(5, 11)
        pixels[x, y] = (222, 202, 158, 255)
    for _ in range(2 + brush):
        x, y = rnd.randrange(4, 12), rnd.randrange(4, 12)
        pixels[x, y] = (60, 46, 30, 255)
    return image


def case_wood() -> Image.Image:
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 255))
    pixels = image.load()
    base = hexrgba("#5A3A22")[:3]
    for y in range(16):
        for x in range(16):
            noise = value_noise(x, y, 42) * 14 - 7
            grain = 8 if y % 5 == 0 else 0
            pixels[x, y] = (clamp(base[0] + noise + grain), clamp(base[1] + noise * 0.7 + grain * 0.6), clamp(base[2] + noise * 0.4), 255)
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        pixels[x, y] = hexrgba("#C08A3E")
    return image


def case_glass_frame(frame: int) -> Image.Image:
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    pixels = image.load()
    for y in range(16):
        for x in range(16):
            edge = x in (0, 15) or y in (0, 15)
            rim = x in (1, 14) or y in (1, 14)
            sheen = (x + y + frame * 2) % 16
            if edge:
                pixels[x, y] = hexrgba("#7FA8A2", 210)
            elif rim:
                pixels[x, y] = hexrgba("#A8D0CA", 120)
            elif sheen in (0, 1):
                pixels[x, y] = hexrgba("#D8F5EE", 60)
            else:
                pixels[x, y] = hexrgba("#8FC4BE", 26)
    return image


def aura_texture() -> Image.Image:
    """Рунная печать под парящим трофеем: два кольца, спицы и звёзды."""
    size = 64
    image = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    pixels = image.load()
    center = (size - 1) / 2

    for y in range(size):
        for x in range(size):
            dx, dy = x - center, y - center
            radius = math.hypot(dx, dy)
            angle = math.atan2(dy, dx)
            alpha = 0
            if 28 <= radius <= 30:
                if int((angle + math.pi) * 16 / (2 * math.pi)) % 2 == 0:
                    alpha = 230
            elif 26 <= radius <= 27:
                alpha = 110
            elif 17 <= radius <= 18:
                alpha = 180
            elif 8 <= radius <= 17 and abs(((math.degrees(angle)) % 45) - 0) < 1.1:
                alpha = 90
            elif radius <= 3:
                alpha = 170
            if alpha:
                color = (232, 190, 110) if radius < 25 else (140, 220, 210)
                pixels[x, y] = (*color, alpha)

    for index in range(8):
        angle = index * math.pi / 4
        sx = int(center + math.cos(angle) * 23)
        sy = int(center + math.sin(angle) * 23)
        for ox, oy in ((0, 0), (1, 0), (0, 1), (-1, 0), (0, -1)):
            if 0 <= sx + ox < size and 0 <= sy + oy < size:
                pixels[sx + ox, sy + oy] = (255, 240, 200, 220)
    return image


def build_blocks() -> None:
    seed = 20261220
    for layer in range(4):
        save(sediment_frame(seed, layer), f"textures/block/dig_site_{layer}.png")
    for brush in range(4):
        frames = [sealed_frame(seed, brush, frame) for frame in range(8)]
        save_animated(frames, f"textures/block/dig_site_sealed_{brush}.png", frametime=5)
    save(case_wood(), "textures/block/case_wood.png")
    frames = [case_glass_frame(frame) for frame in range(8)]
    save_animated(frames, "textures/block/case_glass.png", frametime=6)
    save(aura_texture(), "textures/particle/aura.png")


# --------------------------------------------------------------------------
# GUI и иконка
# --------------------------------------------------------------------------

def build_gui() -> None:
    width, height = 232, 176
    ai_paper = os.path.join(os.path.dirname(__file__), "ai", "parchment.png")
    if os.path.exists(ai_paper):
        image = Image.open(ai_paper).convert("RGBA").resize((width, height), Image.LANCZOS)
    else:
        image = Image.new("RGBA", (width, height), (0, 0, 0, 255))
        pixels = image.load()
        paper = hexrgba("#E8DCC0")[:3]
        for y in range(height):
            for x in range(width):
                noise = value_noise(x, y, 7) * 14 - 7
                vignette = -18 * (abs(x - width / 2) / (width / 2) + abs(y - height / 2) / (height / 2)) ** 3
                pixels[x, y] = (clamp(paper[0] + noise + vignette), clamp(paper[1] + noise + vignette), clamp(paper[2] + noise * 0.7 + vignette), 255)
    pixels = image.load()

    def rect(x0: int, y0: int, x1: int, y1: int, color: tuple[int, int, int, int]) -> None:
        for y in range(y0, y1):
            for x in range(x0, x1):
                if 0 <= x < width and 0 <= y < height:
                    pixels[x, y] = color

    border = hexrgba("#7A5F3E")
    inner = hexrgba("#C9B68C")
    rect(0, 0, width, 2, border)
    rect(0, height - 2, width, height, border)
    rect(0, 0, 2, height, border)
    rect(width - 2, 0, width, height, border)
    rect(3, 3, width - 3, 4, inner)
    rect(3, height - 4, width - 3, height - 3, inner)
    rect(3, 3, 4, height - 3, inner)
    rect(width - 4, 3, width - 3, height - 3, inner)

    rule = hexrgba("#B59A6E")
    rect(10, 28, width - 10, 29, rule)
    rect(10, 154, width - 10, 155, rule)
    for y in range(32, 150, 4):
        rect(146, y, 148, y + 2, rule)

    ornament = hexrgba("#8A6A42")
    for cx, cy in ((7, 7), (width - 7, 7), (7, height - 7), (width - 7, height - 7)):
        rect(cx - 2, cy, cx + 3, cy + 1, ornament)
        rect(cx, cy - 2, cx + 1, cy + 3, ornament)
    save(image, "textures/gui/field_journal.png")


def build_icon() -> None:
    scene = Image.new("RGBA", (16, 16), (0, 0, 0, 255))
    pixels = scene.load()
    for y in range(16):
        for x in range(16):
            shade_value = 30 + int(value_noise(x, y, 11) * 10) + (6 if y < 6 else 0)
            pixels[x, y] = (shade_value, shade_value - 6, shade_value - 14, 255)
    frame = hexrgba("#3A2A1C")
    for i in range(16):
        pixels[i, 0] = frame
        pixels[i, 15] = frame
        pixels[0, i] = frame
        pixels[15, i] = frame
    case = case_wood().load()
    for y in range(8, 15):
        for x in range(3, 13):
            pixels[x, y] = case[x % 16, y % 16]
    for y in range(8, 15):
        for x in range(3, 13):
            if x in (3, 12) or y == 8:
                pixels[x, y] = hexrgba("#8A6A42")
    egg = SPRITES["golden_egg"][0]
    egg_image = render(egg, SPRITES["golden_egg"][1])
    egg_pixels = egg_image.load()
    for y in range(16):
        for x in range(16):
            if egg_pixels[x, y][3] > 0 and 4 <= x <= 11 and 1 <= y <= 8:
                pixels[x, y - 1] = egg_pixels[x, y]
    save(scene.resize((128, 128), Image.NEAREST), "icon.png")


# --------------------------------------------------------------------------
# JSON ресурсов
# --------------------------------------------------------------------------

def build_json() -> None:
    item_textures = sorted(
        name[:-4]
        for name in os.listdir(os.path.join(ASSETS, "textures", "item"))
        if name.endswith(".png")
    )
    handheld = {"field_probe", "trowel", "brush"}
    for name in item_textures:
        write_json(f"items/{name}.json", {"model": {"type": "minecraft:model", "model": f"antiquarium:item/{name}"}})
        parent = "minecraft:item/handheld" if name in handheld else "minecraft:item/generated"
        write_json(f"models/item/{name}.json", {"parent": parent, "textures": {"layer0": f"antiquarium:item/{name}"}})

    variants: dict[str, dict[str, str]] = {}
    for layer in range(4):
        for sealed in ("false", "true"):
            for brush in range(4):
                if sealed == "false":
                    model = f"antiquarium:block/dig_site_{layer}"
                else:
                    model = f"antiquarium:block/dig_site_sealed_{brush}"
                variants[f"brush={brush},layer={layer},sealed={sealed}"] = {"model": model}
    write_json("blockstates/dig_site.json", {"variants": variants})

    for layer in range(4):
        write_json(f"models/block/dig_site_{layer}.json", {
            "parent": "minecraft:block/cube_all",
            "textures": {"all": f"antiquarium:block/dig_site_{layer}"},
        })
        if layer == 3:
            write_json("models/block/dig_site.json", {
                "parent": "minecraft:block/cube_all",
                "textures": {"all": "antiquarium:block/dig_site_3"},
            })
    for brush in range(4):
        write_json(f"models/block/dig_site_sealed_{brush}.json", {
            "parent": "minecraft:block/cube_all",
            "textures": {"all": f"antiquarium:block/dig_site_sealed_{brush}"},
        })

    write_json("blockstates/display_case.json", {
        "variants": {"occupied=false": {"model": "antiquarium:block/display_case"},
                     "occupied=true": {"model": "antiquarium:block/display_case"}},
    })

    def faces(texture: str) -> dict[str, dict[str, str]]:
        return {side: {"texture": texture} for side in ("down", "up", "north", "south", "east", "west")}

    write_json("models/block/display_case.json", {
        "textures": {
            "particle": "antiquarium:block/case_wood",
            "wood": "antiquarium:block/case_wood",
            "glass": "antiquarium:block/case_glass",
        },
        "elements": [
            {"from": [0, 0, 0], "to": [16, 4, 16], "faces": faces("#wood")},
            {"from": [6, 4, 6], "to": [10, 7, 10], "faces": faces("#wood")},
            {"from": [1, 4, 1], "to": [15, 14, 15], "faces": faces("#glass")},
            {"from": [0, 14, 0], "to": [16, 15, 16], "faces": faces("#wood")},
        ],
    })

    for block in ("dig_site", "display_case"):
        write_json(f"items/{block}.json", {"model": {"type": "minecraft:model", "model": f"antiquarium:block/{block}"}})


def main() -> None:
    # Иконки предметов теперь генерируются нейросетью (tools/cloudflare_gen.py +
    # tools/import_concept.py). Кодовый вариант остался только как резерв:
    # запускать явно с флагом --items.
    if "--items" in sys.argv:
        build_items()
    build_blocks()
    build_gui()
    build_icon()
    build_json()
    print("Ассеты Antiquarium сгенерированы.")


if __name__ == "__main__":
    main()
