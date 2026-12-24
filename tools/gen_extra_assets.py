#!/usr/bin/env python3
"""Дополнительные ассеты Antiquarium 0.7: иконки новых предметов, текстуры
реставрационного стола и фоны экранов музея/реставрации, а также JSON-модели
и blockstate для них. Всё рисуется процедурно (PIL), без внешних сервисов."""

from __future__ import annotations

import json
import math
import os
import random

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "antiquarium")
TEX = os.path.join(ASSETS, "textures")
PARCHMENT = os.path.join(ROOT, "tools", "ai", "parchment.png")


def dump(path: str, data: object) -> None:
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, indent=2)
        f.write("\n")


def save_tex(im: Image.Image, relative: str) -> None:
    path = os.path.join(TEX, *relative.split("/"))
    os.makedirs(os.path.dirname(path), exist_ok=True)
    im.save(path)


def add_outline(im: Image.Image, color=(28, 20, 14, 255)) -> Image.Image:
    """Тёмный контур по альфе (для читаемости пиксель-арта на любом фоне)."""
    alpha = im.getchannel("A")
    edge = Image.new("L", im.size, 0)
    src = np.asarray(alpha) > 20
    padded = np.pad(src, 1, constant_values=False)
    neigh = (padded[:-2, 1:-1] | padded[2:, 1:-1] | padded[1:-1, :-2] | padded[1:-1, 2:])
    edge_mask = (~src) & neigh
    edge = Image.fromarray((edge_mask * 255).astype(np.uint8), "L")
    out = Image.new("RGBA", im.size, (0, 0, 0, 0))
    out.paste(Image.new("RGBA", im.size, color), (0, 0), edge)
    out.alpha_composite(im)
    return out


def noise_overlay(im: Image.Image, strength: float, seed: int) -> Image.Image:
    rng = np.random.default_rng(seed)
    arr = np.asarray(im).astype(np.float32)
    noise = rng.normal(0, strength, arr.shape[:2])[..., None]
    arr[..., :3] = np.clip(arr[..., :3] + noise, 0, 255)
    return Image.fromarray(arr.astype(np.uint8), im.mode)


# --- Иконки предметов 32×32 ---

def icon_bronze_trowel() -> Image.Image:
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    # рукоять
    d.line([(5, 27), (14, 18)], fill=(54, 34, 20, 255), width=5)
    d.line([(6, 26), (14, 18)], fill=(120, 76, 42, 255), width=3)
    d.line([(7, 25), (13, 19)], fill=(168, 112, 62, 255), width=1)
    # обойма
    d.polygon([(12, 17), (16, 13), (19, 16), (15, 20)], fill=(96, 64, 32, 255), outline=(40, 24, 12, 255))
    # бронзовое лезвие
    blade = [(14, 18), (22, 7), (28, 4), (25, 11), (17, 21)]
    d.polygon(blade, fill=(196, 124, 66, 255), outline=(70, 40, 18, 255))
    d.polygon([(15, 18), (22, 8), (25, 6), (23, 10), (17, 19)], fill=(238, 176, 104, 255))
    d.line([(17, 18), (23, 9)], fill=(255, 224, 168, 255), width=1)
    d.line([(23, 6), (27, 5)], fill=(255, 238, 196, 255), width=1)
    return add_outline(im)


def icon_diamond_brush() -> Image.Image:
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.line([(5, 27), (16, 16)], fill=(54, 34, 20, 255), width=5)
    d.line([(6, 26), (16, 16)], fill=(126, 82, 46, 255), width=3)
    d.line([(7, 25), (15, 17)], fill=(176, 120, 68, 255), width=1)
    d.polygon([(14, 14), (18, 10), (22, 14), (18, 18)], fill=(198, 152, 84, 255), outline=(70, 46, 24, 255))
    # щетина
    d.polygon([(19, 13), (25, 4), (29, 6), (27, 12), (22, 18)], fill=(236, 224, 196, 255), outline=(96, 78, 52, 255))
    d.line([(21, 13), (26, 6)], fill=(255, 248, 228, 255), width=1)
    d.line([(23, 15), (28, 8)], fill=(212, 196, 160, 255), width=1)
    # алмазная искра на кончике
    d.polygon([(26, 4), (28, 7), (26, 10), (24, 7)], fill=(150, 228, 244, 255), outline=(60, 140, 168, 255))
    d.point((26, 7), fill=(255, 255, 255, 255))
    return add_outline(im)


def icon_steel_probe() -> Image.Image:
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.line([(5, 27), (19, 12)], fill=(44, 48, 54, 255), width=5)
    d.line([(6, 26), (18, 13)], fill=(126, 134, 144, 255), width=3)
    d.line([(7, 25), (17, 14)], fill=(206, 214, 224, 255), width=1)
    for t in (0.25, 0.45, 0.65):
        cx = 5 + (19 - 5) * t
        cy = 27 + (12 - 27) * t
        d.line([(cx - 2, cy - 1), (cx + 2, cy + 1)], fill=(198, 128, 70, 255), width=2)
    # стальной наконечник-кольцо с голубым камнем
    d.ellipse([18, 5, 28, 15], fill=(156, 166, 178, 255), outline=(48, 54, 62, 255))
    d.ellipse([20, 7, 26, 13], fill=(112, 216, 238, 255), outline=(42, 110, 132, 255))
    d.point((22, 9), fill=(255, 255, 255, 255))
    d.point((23, 9), fill=(255, 255, 255, 255))
    return add_outline(im)


def icon_georadar() -> Image.Image:
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    # рукоять
    d.rectangle([12, 22, 18, 29], fill=(78, 52, 32, 255), outline=(40, 26, 14, 255))
    d.line([(14, 23), (14, 28)], fill=(132, 90, 52, 255))
    # корпус
    d.rounded_rectangle([5, 6, 26, 23], radius=3, fill=(46, 58, 72, 255), outline=(22, 28, 38, 255), width=2)
    d.line([(7, 8), (24, 8)], fill=(92, 110, 130, 255))
    # экран с кольцами
    d.rectangle([8, 10, 19, 20], fill=(16, 44, 50, 255), outline=(86, 120, 132, 255))
    for r, col in ((4, (70, 170, 186, 255)), (2, (128, 226, 240, 255))):
        d.arc([12 - r, 15 - r, 12 + r, 15 + r], 0, 360, fill=col)
    d.point((12, 15), fill=(230, 255, 255, 255))
    # кнопка и антенна
    d.rectangle([21, 11, 24, 14], fill=(232, 168, 72, 255), outline=(90, 58, 22, 255))
    d.line([(24, 8), (29, 3)], fill=(176, 186, 198, 255), width=2)
    d.ellipse([27, 1, 31, 5], fill=(238, 176, 104, 255), outline=(70, 40, 18, 255))
    return add_outline(im)


def icon_dig_map() -> Image.Image:
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    sheet = [(5, 8), (23, 5), (27, 11), (25, 27), (7, 27), (4, 18)]
    d.polygon(sheet, fill=(232, 214, 176, 255), outline=(82, 60, 38, 255))
    d.line(sheet + [sheet[0]], fill=(82, 60, 38, 255), width=2)
    # сложенные сгибы
    d.line([(11, 7), (10, 26)], fill=(190, 168, 128, 255))
    d.line([(18, 6), (18, 26)], fill=(190, 168, 128, 255))
    # пунктирный маршрут
    for x, y in ((7, 20), (10, 18), (13, 19), (15, 16), (18, 15), (20, 13)):
        d.point((x, y), fill=(54, 140, 164, 255))
        d.point((x + 1, y), fill=(54, 140, 164, 255))
    # красный крестик
    d.line([(20, 20), (25, 24)], fill=(176, 52, 42, 255), width=2)
    d.line([(25, 20), (20, 24)], fill=(176, 52, 42, 255), width=2)
    # горы
    d.line([(7, 12), (10, 9), (13, 12)], fill=(120, 96, 64, 255))
    return add_outline(im)


def icon_museum_catalogue() -> Image.Image:
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    # страницы и обложка
    d.rectangle([6, 4, 27, 28], fill=(236, 226, 200, 255), outline=(60, 44, 28, 255))
    d.rounded_rectangle([4, 3, 25, 27], radius=2, fill=(46, 88, 70, 255), outline=(20, 38, 30, 255), width=2)
    d.rectangle([4, 3, 8, 27], fill=(32, 64, 50, 255))
    d.line([(9, 5), (9, 25)], fill=(86, 132, 110, 255))
    # золотая рамка и эмблема-колонна
    d.rectangle([11, 6, 23, 24], outline=(214, 174, 98, 255))
    d.polygon([(17, 9), (21, 12), (13, 12)], fill=(224, 184, 106, 255), outline=(110, 78, 34, 255))
    d.rectangle([14, 12, 20, 13], fill=(224, 184, 106, 255), outline=(110, 78, 34, 255))
    for x in (14, 16, 18, 20):
        d.line([(x, 13), (x, 20)], fill=(224, 184, 106, 255))
    d.rectangle([12, 20, 22, 21], fill=(224, 184, 106, 255), outline=(110, 78, 34, 255))
    # закладка
    d.polygon([(21, 26), (25, 26), (25, 31), (23, 29), (21, 31)], fill=(176, 62, 54, 255), outline=(82, 26, 22, 255))
    return add_outline(im)


# --- Текстуры блока реставрационного стола ---

def wood_base(seed: int, base=(96, 66, 42), grain_axis: str = "x") -> Image.Image:
    rng = np.random.default_rng(seed)
    arr = np.zeros((32, 32, 4), np.float32)
    noise = rng.normal(0, 6, (32, 32))
    yy, xx = np.mgrid[0:32, 0:32]
    grain = (np.sin((xx if grain_axis == "x" else yy) * 0.7 + np.sin((yy if grain_axis == "x" else xx) * 0.35) * 1.5) * 8).astype(np.float32)
    for c, offset in enumerate((0, -6, -12)):
        arr[..., c] = np.clip(base[c] + noise + grain * (1 if c == 0 else 0.7) + offset * 0.2, 0, 255)
    arr[..., 3] = 255
    return Image.fromarray(arr.astype(np.uint8), "RGBA")


def restoration_side() -> Image.Image:
    im = wood_base(201, (92, 62, 38))
    d = ImageDraw.Draw(im, "RGBA")
    d.rectangle([0, 0, 31, 31], outline=(36, 22, 12, 255), width=2)
    d.rectangle([0, 0, 31, 6], fill=(64, 42, 26, 255))
    d.line([(0, 6), (31, 6)], fill=(146, 102, 60, 255), width=1)
    # два ящика
    for x0 in (3, 17):
        d.rectangle([x0, 10, x0 + 11, 26], fill=(80, 52, 30, 255), outline=(38, 24, 14, 255))
        d.line([(x0 + 1, 11), (x0 + 10, 11)], fill=(132, 90, 54, 255))
        d.ellipse([x0 + 4, 17, x0 + 7, 20], fill=(214, 168, 84, 255), outline=(70, 46, 24, 255))
    # бирка-инструмент сбоку
    d.line([(13, 8), (13, 12)], fill=(176, 130, 70, 255))
    d.polygon([(34, 33), (26, 33), (30, 29)], fill=(231, 211, 172, 255)) if False else None
    return im


def restoration_top() -> Image.Image:
    im = wood_base(207, (108, 74, 44))
    d = ImageDraw.Draw(im, "RGBA")
    d.rectangle([0, 0, 31, 31], outline=(36, 22, 12, 255), width=2)
    # рабочий коврик
    d.rectangle([4, 4, 27, 27], fill=(56, 84, 74, 255), outline=(28, 46, 40, 255))
    d.rectangle([5, 5, 26, 26], outline=(84, 122, 108, 255))
    # осколки на коврике
    d.polygon([(8, 10), (13, 8), (14, 13), (10, 15)], fill=(226, 206, 168, 255), outline=(96, 72, 44, 255))
    d.polygon([(15, 16), (21, 14), (23, 19), (17, 21)], fill=(214, 198, 164, 255), outline=(96, 72, 44, 255))
    d.polygon([(9, 19), (12, 17), (14, 22), (10, 23)], fill=(142, 216, 230, 255), outline=(52, 112, 128, 255))
    d.line([(7, 22), (11, 23)], fill=(214, 168, 84, 255), width=1)
    d.line([(22, 9), (25, 14)], fill=(214, 168, 84, 255), width=1)
    d.ellipse([22, 8, 25, 11], outline=(232, 196, 128, 255))
    return im


def restoration_bottom() -> Image.Image:
    im = wood_base(211, (82, 56, 34))
    d = ImageDraw.Draw(im, "RGBA")
    d.rectangle([0, 0, 31, 31], outline=(36, 22, 12, 255), width=2)
    d.rectangle([4, 4, 27, 27], outline=(54, 36, 22, 255))
    for x, y in ((8, 8), (23, 8), (8, 23), (23, 23)):
        d.point((x, y), fill=(214, 168, 84, 255))
    return im


# --- Фоны экранов (HD 2×) ---

def parchment_panel(w: int, h: int, seed: int, border_color=(54, 38, 26), gold=(186, 146, 82), inner_dark=True) -> Image.Image:
    src = Image.open(PARCHMENT).convert("RGB")
    sw, sh = src.size
    crop_h = int(round(sw * h / w))
    top = max(0, (sh - crop_h) // 2 + (seed - 1) * 12)
    src = src.crop((0, top, sw, min(sh, top + crop_h))).resize((w, h), Image.LANCZOS).convert("RGBA")
    arr = np.asarray(src).astype(np.float32)
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    nx = (xx / (w - 1)) * 2 - 1
    ny = (yy / (h - 1)) * 2 - 1
    edge = np.maximum(np.abs(nx) ** 3.2, np.abs(ny) ** 3.2)
    shade = 1.0 - 0.16 * edge
    arr[..., 0] *= shade
    arr[..., 1] *= shade * 0.985
    arr[..., 2] *= shade * 0.95
    im = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGBA")
    d = ImageDraw.Draw(im, "RGBA")
    # тёмная кожаная окантовка
    bw = 18
    d.rectangle([0, 0, w - 1, h - 1], outline=border_color + (255,), width=bw)
    d.rectangle([bw, bw, w - bw - 1, h - bw - 1], outline=(28, 18, 12, 255), width=3)
    d.rectangle([bw + 3, bw + 3, w - bw - 4, h - bw - 4], outline=gold + (230,), width=4)
    d.rectangle([bw + 11, bw + 11, w - bw - 12, h - bw - 12], outline=(112, 80, 46, 120), width=1)
    # уголки с завитками
    for cx, cy, sx, sy in ((bw + 18, bw + 18, 1, 1), (w - bw - 18, bw + 18, -1, 1),
                            (bw + 18, h - bw - 18, 1, -1), (w - bw - 18, h - bw - 18, -1, -1)):
        d.arc([cx - 16, cy - 16, cx + 16, cy + 16], 0, 360, fill=gold + (190,), width=2)
        d.line([(cx, cy), (cx + sx * 36, cy)], fill=gold + (200,), width=2)
        d.line([(cx, cy), (cx, cy + sy * 36)], fill=gold + (200,), width=2)
        d.polygon([(cx + sx * 40, cy), (cx + sx * 46, cy + 4), (cx + sx * 40, cy + 8), (cx + sx * 34, cy + 4)], fill=gold + (220,))
    # лёгкая фактура кожи на рамке
    rng = np.random.default_rng(seed + 50)
    for _ in range(int((w + h) * 0.5)):
        side = rng.integers(0, 4)
        if side == 0:
            x, y = rng.integers(0, w), rng.integers(0, bw)
        elif side == 1:
            x, y = rng.integers(0, w), rng.integers(h - bw, h)
        elif side == 2:
            x, y = rng.integers(0, bw), rng.integers(0, h)
        else:
            x, y = rng.integers(w - bw, w), rng.integers(0, h)
        v = int(rng.integers(-14, 16))
        d.point((int(x), int(y)), fill=(max(0, border_color[0] + v), max(0, border_color[1] + v), max(0, border_color[2] + v), 255))
    return im


def soft_layer(im: Image.Image, draws) -> Image.Image:
    """Рисует полупрозрачные элементы на отдельном слое и смешивает с фоном (альфа остаётся 255)."""
    overlay = Image.new("RGBA", im.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(overlay, "RGBA")
    draws(d)
    base = Image.alpha_composite(im, overlay)
    arr = np.asarray(base).astype(np.uint8).copy()
    arr[..., 3] = 255
    return Image.fromarray(arr, "RGBA")


def museum_background() -> Image.Image:
    w, h = 760, 460
    im = parchment_panel(w, h, seed=2, border_color=(48, 38, 30), gold=(182, 146, 86))
    # Карточка выбранного трофея: ниже сетки (8 строк по 12 = 96, до y=155),
    # высокая и без внутренних линий, чтобы 4 строки текста не пересекали рамку.
    def soft(d):
        d.rectangle([24, 24, w - 24, 110], fill=(255, 240, 204, 62))
        d.rounded_rectangle([36, 318, w - 36, 424], radius=12, fill=(78, 56, 34, 46))
    im = soft_layer(im, soft)
    d = ImageDraw.Draw(im, "RGBA")
    d.line([(44, 116), (w - 44, 116)], fill=(120, 88, 52, 150), width=2)
    d.line([(w // 2, 124), (w // 2, 314)], fill=(120, 88, 52, 90), width=1)
    d.rounded_rectangle([36, 318, w - 36, 424], radius=12, outline=(128, 96, 58, 150), width=2)
    return im


def restoration_background() -> Image.Image:
    w, h = 720, 440
    im = parchment_panel(w, h, seed=1, border_color=(64, 44, 28), gold=(178, 138, 76))
    im = soft_layer(im, lambda d: d.rectangle([24, 24, w - 24, 96], fill=(255, 240, 204, 58)))
    d = ImageDraw.Draw(im, "RGBA")
    d.line([(44, 102), (w - 44, 102)], fill=(120, 88, 52, 150), width=2)
    return im


def main() -> None:
    icons = {
        "bronze_trowel": icon_bronze_trowel(),
        "diamond_brush": icon_diamond_brush(),
        "steel_probe": icon_steel_probe(),
        "georadar": icon_georadar(),
        "dig_map": icon_dig_map(),
        "museum_catalogue": icon_museum_catalogue(),
    }
    for name, im in icons.items():
        save_tex(im, f"item/{name}.png")
        dump(os.path.join(ASSETS, "items", name + ".json"), {
            "model": {"type": "minecraft:model", "model": f"antiquarium:item/{name}"}
        })
        handheld = name in ("bronze_trowel", "diamond_brush", "steel_probe", "georadar", "dig_map")
        dump(os.path.join(ASSETS, "models", "item", name + ".json"), {
            "parent": "minecraft:item/handheld" if handheld else "minecraft:item/generated",
            "textures": {"layer0": f"antiquarium:item/{name}"}
        })

    # Реставрационный стол
    save_tex(restoration_side(), "block/restoration_table_side.png")
    save_tex(restoration_top(), "block/restoration_table_top.png")
    save_tex(restoration_bottom(), "block/restoration_table_bottom.png")
    dump(os.path.join(ASSETS, "blockstates", "restoration_table.json"), {
        "variants": {"": {"model": "antiquarium:block/restoration_table"}}
    })
    dump(os.path.join(ASSETS, "items", "restoration_table.json"), {
        "model": {"type": "minecraft:model", "model": "antiquarium:block/restoration_table"}
    })
    dump(os.path.join(ASSETS, "models", "block", "restoration_table.json"), {
        "parent": "minecraft:block/cube_bottom_top",
        "textures": {
            "side": "antiquarium:block/restoration_table_side",
            "top": "antiquarium:block/restoration_table_top",
            "bottom": "antiquarium:block/restoration_table_bottom"
        }
    })

    save_tex(museum_background(), "gui/museum_catalogue_hd.png")
    save_tex(restoration_background(), "gui/restoration_table_hd.png")
    print("extra assets generated: 6 icons, restoration table, 2 gui backgrounds")


if __name__ == "__main__":
    main()
