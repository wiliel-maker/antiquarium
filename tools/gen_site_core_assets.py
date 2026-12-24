#!/usr/bin/env python3
"""Текстуры, модели, blockstates и item-определения для реликвариев всех 7 типов храмов."""

from __future__ import annotations

import json
import math
import os
import random

from PIL import Image, ImageDraw

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
RES = os.path.join(ROOT, "src", "main", "resources")
ASSETS = os.path.join(RES, "assets", "antiquarium")
BLOCK = os.path.join(ASSETS, "textures", "block")
SIZE = 32

KINDS = {
    "barrow": {
        "block": "burial_core",
        "base": (80, 74, 66), "accent": (166, 128, 68), "accent_ready": (255, 226, 150),
        "gem": (70, 122, 118), "gem_ready": (150, 246, 240), "bright": (255, 248, 224),
        "seed": 11,
    },
    "sun": {
        "block": "sun_core",
        "base": (150, 130, 94), "accent": (168, 112, 50), "accent_ready": (255, 208, 110),
        "gem": (120, 70, 30), "gem_ready": (255, 190, 80), "bright": (255, 248, 214),
        "seed": 21,
    },
    "tide": {
        "block": "tide_core",
        "base": (70, 108, 104), "accent": (70, 138, 128), "accent_ready": (150, 235, 220),
        "gem": (45, 100, 112), "gem_ready": (120, 246, 242), "bright": (228, 255, 252),
        "seed": 31,
    },
    "jade": {
        "block": "jade_core",
        "base": (64, 80, 58), "accent": (76, 116, 66), "accent_ready": (148, 232, 148),
        "gem": (45, 95, 55), "gem_ready": (140, 255, 170), "bright": (232, 255, 230),
        "seed": 41,
    },
    "frost": {
        "block": "frost_core",
        "base": (108, 136, 154), "accent": (88, 124, 154), "accent_ready": (198, 238, 255),
        "gem": (110, 170, 200), "gem_ready": (226, 252, 255), "bright": (244, 254, 255),
        "seed": 51,
    },
    "ember": {
        "block": "ember_core",
        "base": (46, 40, 40), "accent": (136, 66, 38), "accent_ready": (255, 130, 58),
        "gem": (120, 45, 18), "gem_ready": (255, 172, 80), "bright": (255, 238, 208),
        "seed": 61,
    },
    "void": {
        "block": "void_core",
        "base": (30, 28, 42), "accent": (84, 66, 128), "accent_ready": (192, 150, 255),
        "gem": (76, 38, 124), "gem_ready": (224, 172, 255), "bright": (248, 232, 255),
        "seed": 71,
    },
}


def stone_base(seed: int, base: tuple[int, int, int]) -> Image.Image:
    rng = random.Random(seed)
    image = Image.new("RGBA", (SIZE, SIZE))
    pixels = image.load()
    br, bg, bb = base
    for y in range(SIZE):
        for x in range(SIZE):
            n = rng.randint(-12, 12)
            shade = 0.84 + 0.16 * (1.0 - y / SIZE)
            pixels[x, y] = (
                max(0, min(255, int((br + n) * shade))),
                max(0, min(255, int((bg + n) * shade))),
                max(0, min(255, int((bb + n * 0.8) * shade))),
                255,
            )
    for _ in range(24):
        x, y = rng.randrange(SIZE), rng.randrange(SIZE)
        r, g, b, a = pixels[x, y]
        pixels[x, y] = (max(0, r - 22), max(0, g - 22), max(0, b - 20), 255)
    for _ in range(16):
        x, y = rng.randrange(SIZE), rng.randrange(SIZE)
        r, g, b, a = pixels[x, y]
        pixels[x, y] = (min(255, r + 24), min(255, g + 22), min(255, b + 18), 255)
    return image


def frame(draw: ImageDraw.ImageDraw, dark=(36, 32, 28, 255), light=(130, 118, 102, 255)) -> None:
    draw.rectangle([0, 0, SIZE - 1, SIZE - 1], outline=dark, width=2)
    draw.rectangle([2, 2, SIZE - 3, SIZE - 3], outline=light, width=1)
    draw.line([3, 3, SIZE - 4, 3], fill=tuple(min(255, c + 30) for c in light[:3]) + (255,), width=1)


def alpha(color: tuple[int, int, int], a: int = 255) -> tuple[int, int, int, int]:
    return (color[0], color[1], color[2], a)


def draw_side(spec: dict, ready: bool) -> Image.Image:
    image = stone_base(spec["seed"] + (1000 if ready else 0), spec["base"])
    draw = ImageDraw.Draw(image)
    frame(draw, dark=tuple(max(0, c - 28) for c in spec["base"]) + (255,),
          light=tuple(min(255, c + 40) for c in spec["base"]) + (255,))
    gold = spec["accent_ready"] if ready else spec["accent"]
    gold_dim = tuple(int(c * 0.7) for c in gold)
    gem = spec["gem_ready"] if ready else spec["gem"]
    bright = spec["bright"]

    for x in (4, SIZE - 5):
        draw.line([x, 5, x, SIZE - 6], fill=tuple(max(0, c - 26) for c in spec["base"]) + (255,), width=1)
        draw.line([x + 1, 5, x + 1, SIZE - 6], fill=alpha(gold_dim), width=1)
    draw.rectangle([5, 4, SIZE - 6, 5], fill=alpha(gold_dim, 190))
    draw.line([6, 6, SIZE - 7, 6], fill=alpha(gold_dim), width=1)
    draw.rectangle([5, SIZE - 6, SIZE - 6, SIZE - 5], fill=alpha(gold_dim, 190))
    draw.line([6, SIZE - 7, SIZE - 7, SIZE - 7], fill=alpha(gold_dim), width=1)

    cx, cy = SIZE // 2, SIZE // 2
    pts = [(cx, cy - 8), (cx + 6, cy), (cx, cy + 8), (cx - 6, cy)]
    draw.polygon(pts, fill=tuple(max(0, c - 34) for c in spec["base"]) + (255,), outline=alpha(gold))
    draw.line(pts + [pts[0]], fill=alpha(gold), width=1)
    inner = [(cx, cy - 5), (cx + 4, cy), (cx, cy + 5), (cx - 4, cy)]
    draw.polygon(inner, fill=alpha(gem) if ready else alpha(gem, 170), outline=alpha(gold_dim))
    draw.line([cx, cy - 8, cx, cy - 12], fill=alpha(gold_dim), width=1)
    draw.line([cx, cy + 8, cx, cy + 12], fill=alpha(gold_dim), width=1)
    draw.line([cx - 12, cy, cx - 7, cy], fill=alpha(gold_dim), width=1)
    draw.line([cx + 7, cy, cx + 12, cy], fill=alpha(gold_dim), width=1)
    draw.polygon([(cx, cy - 2), (cx + 2, cy), (cx, cy + 2), (cx - 2, cy)],
                 fill=alpha(bright) if ready else alpha(gold_dim))
    for px, py in ((6, 8), (SIZE - 7, 8), (6, SIZE - 9), (SIZE - 7, SIZE - 9)):
        draw.point((px, py), fill=alpha(gold))
    if ready:
        for x, y in ((cx - 1, cy - 1), (cx + 1, cy - 1), (cx - 1, cy + 1), (cx + 1, cy + 1)):
            draw.point((x, y), fill=alpha(bright))
    return image


def draw_top(spec: dict, ready: bool) -> Image.Image:
    image = stone_base(spec["seed"] + 1 + (1000 if ready else 0), spec["base"])
    draw = ImageDraw.Draw(image)
    frame(draw, dark=tuple(max(0, c - 28) for c in spec["base"]) + (255,),
          light=tuple(min(255, c + 40) for c in spec["base"]) + (255,))
    gold = spec["accent_ready"] if ready else spec["accent"]
    gold_dim = tuple(int(c * 0.7) for c in gold)
    gem = spec["gem_ready"] if ready else spec["gem"]
    bright = spec["bright"]
    cx = cy = SIZE // 2

    def circle(radius: int, color, width: int = 1) -> None:
        draw.ellipse([cx - radius, cy - radius, cx + radius, cy + radius], outline=color, width=width)

    circle(12, alpha(gold))
    circle(9, alpha(gold_dim))
    for i in range(8):
        angle = i * math.pi / 4.0
        x1 = cx + round(math.cos(angle) * 9)
        y1 = cy + round(math.sin(angle) * 9)
        x2 = cx + round(math.cos(angle) * 12)
        y2 = cy + round(math.sin(angle) * 12)
        draw.line([x1, y1, x2, y2], fill=alpha(gold_dim), width=1)
    diamond = [(cx, cy - 5), (cx + 5, cy), (cx, cy + 5), (cx - 5, cy)]
    draw.polygon(diamond, fill=tuple(max(0, c - 34) for c in spec["base"]) + (255,), outline=alpha(gold))
    inner = [(cx, cy - 3), (cx + 3, cy), (cx, cy + 3), (cx - 3, cy)]
    draw.polygon(inner, fill=alpha(gem))
    draw.point((cx, cy), fill=alpha(bright) if ready else alpha(gold_dim))
    for deg in (0, 90, 180, 270):
        angle = math.radians(deg)
        x = cx + round(math.cos(angle) * 12)
        y = cy + round(math.sin(angle) * 12)
        draw.point((x, y), fill=alpha(gold))
    return image


def draw_bottom(spec: dict, ready: bool) -> Image.Image:
    image = stone_base(spec["seed"] + 2 + (1000 if ready else 0), spec["base"])
    draw = ImageDraw.Draw(image)
    frame(draw, dark=tuple(max(0, c - 30) for c in spec["base"]) + (255,),
          light=tuple(min(255, c + 26) for c in spec["base"]) + (255,))
    cx = cy = SIZE // 2
    dark = tuple(max(0, c - 22) for c in spec["base"]) + (255,)
    light = tuple(min(255, c + 30) for c in spec["base"]) + (255,)
    draw.ellipse([cx - 9, cy - 9, cx + 9, cy + 9], outline=dark, width=1)
    draw.ellipse([cx - 5, cy - 5, cx + 5, cy + 5], outline=light, width=1)
    draw.point((cx, cy), fill=alpha(spec["accent_ready"] if ready else spec["accent"]))
    return image


def dump_json(path: str, data: object) -> None:
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as handle:
        json.dump(data, handle, ensure_ascii=False, indent=2)
        handle.write("\n")


def main() -> None:
    os.makedirs(BLOCK, exist_ok=True)
    preview_files = []
    for kind, spec in KINDS.items():
        block = spec["block"]
        textures = {
            f"{block}_side.png": draw_side(spec, False),
            f"{block}_top.png": draw_top(spec, False),
            f"{block}_bottom.png": draw_bottom(spec, False),
            f"{block}_ready_side.png": draw_side(spec, True),
            f"{block}_ready_top.png": draw_top(spec, True),
            f"{block}_ready_bottom.png": draw_bottom(spec, True),
        }
        for name, image in textures.items():
            image.save(os.path.join(BLOCK, name))
        preview_files.append((kind, textures[f"{block}_ready_side.png"], textures[f"{block}_ready_top.png"]))

        for suffix in ("", "_ready"):
            model_name = block + suffix
            dump_json(os.path.join(ASSETS, "models", "block", model_name + ".json"), {
                "parent": "minecraft:block/cube_bottom_top",
                "textures": {
                    "side": f"antiquarium:block/{block}{suffix}_side",
                    "top": f"antiquarium:block/{block}{suffix}_top",
                    "bottom": f"antiquarium:block/{block}{suffix}_bottom",
                },
            })
        dump_json(os.path.join(ASSETS, "blockstates", block + ".json"), {
            "variants": {
                "ready=false": {"model": f"antiquarium:block/{block}"},
                "ready=true": {"model": f"antiquarium:block/{block}_ready"},
            }
        })
        dump_json(os.path.join(ASSETS, "items", block + ".json"), {
            "model": {"type": "minecraft:model", "model": f"antiquarium:block/{block}"}
        })
        print("generated", kind, block)

    sheet = Image.new("RGBA", (len(preview_files) * 150, 310), (30, 28, 26, 255))
    for i, (kind, side, top) in enumerate(preview_files):
        sheet.paste(side.resize((128, 128), Image.NEAREST), (i * 150 + 11, 15))
        sheet.paste(top.resize((128, 128), Image.NEAREST), (i * 150 + 11, 155))
    sheet.save(os.path.join(ROOT, "tools", "site_cores_preview.png"))


if __name__ == "__main__":
    main()
