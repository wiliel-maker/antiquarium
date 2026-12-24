#!/usr/bin/env python3
"""Иконки дневника/обрывка страницы и текстуры стола хранителя (32×32)."""

from __future__ import annotations

import json
import os
import random

from PIL import Image, ImageDraw

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "antiquarium")
TEX = os.path.join(ASSETS, "textures")


def dump(path: str, data: object) -> None:
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, indent=2)
        f.write("\n")


def journal_icon() -> Image.Image:
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    # обложка
    d.rounded_rectangle([5, 3, 27, 29], radius=2, fill=(92, 54, 32, 255), outline=(32, 20, 12, 255), width=2)
    d.rectangle([8, 4, 10, 28], fill=(64, 36, 22, 255))
    d.line([12, 5, 12, 27], fill=(122, 78, 44, 255), width=1)
    # золотые уголки
    for x, y, sx, sy in ((6, 4, 1, 1), (26, 4, -1, 1), (6, 28, 1, -1), (26, 28, -1, -1)):
        d.line([x, y, x + sx * 4, y], fill=(214, 168, 84, 255), width=1)
        d.line([x, y, x, y + sy * 4], fill=(214, 168, 84, 255), width=1)
    # эмблема-компас
    cx, cy = 19, 16
    d.ellipse([cx - 6, cy - 6, cx + 6, cy + 6], outline=(214, 168, 84, 255), width=1)
    d.polygon([(cx, cy - 5), (cx + 2, cy), (cx, cy + 5), (cx - 2, cy)], fill=(122, 208, 232, 255),
              outline=(236, 214, 150, 255))
    d.point((cx, cy), fill=(255, 248, 220, 255))
    # закладка
    d.polygon([(14, 28), (17, 30), (20, 28), (20, 33), (14, 33)], fill=(170, 62, 62, 255))
    return im


def hint_fragment_icon() -> Image.Image:
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    # рваный лист пергамента
    pts = [(6, 5), (24, 3), (27, 9), (25, 14), (28, 22), (20, 27), (14, 25), (8, 29), (5, 20), (8, 13)]
    d.polygon(pts, fill=(231, 211, 172, 255), outline=(76, 54, 36, 255))
    d.line(pts + [pts[0]], fill=(76, 54, 36, 255), width=1)
    for y, x1, x2 in ((9, 9, 22), (12, 8, 23), (15, 10, 21), (18, 9, 19), (21, 11, 22)):
        d.line([(x1, y), (x2, y)], fill=(92, 70, 46, 255), width=1)
    # бирюзовая печать-уголок
    d.polygon([(20, 19), (24, 23), (20, 25), (17, 22)], fill=(122, 208, 232, 255))
    d.point((20, 22), fill=(255, 250, 230, 255))
    return im


def wood_base(seed: int, base=(92, 62, 38)) -> Image.Image:
    rng = random.Random(seed)
    im = Image.new("RGBA", (32, 32))
    px = im.load()
    for y in range(32):
        for x in range(32):
            n = rng.randint(-9, 9)
            grain = 6 if (x + y // 3) % 5 == 0 else 0
            px[x, y] = (max(0, min(255, base[0] + n + grain)), max(0, min(255, base[1] + n)), max(0, min(255, base[2] + n)), 255)
    return im


def desk_side() -> Image.Image:
    im = wood_base(31)
    d = ImageDraw.Draw(im)
    d.rectangle([0, 0, 31, 31], outline=(38, 24, 14, 255), width=2)
    # столешница
    d.rectangle([0, 0, 31, 5], fill=(58, 38, 24, 255))
    d.line([0, 5, 31, 5], fill=(138, 94, 54, 255), width=1)
    # ящики
    for x0 in (3, 17):
        d.rectangle([x0, 9, x0 + 11, 27], fill=(74, 48, 28, 255), outline=(36, 22, 12, 255))
        d.line([x0 + 1, 10, x0 + 10, 10], fill=(118, 80, 46, 255), width=1)
        d.ellipse([x0 + 4, 16, x0 + 7, 19], fill=(214, 168, 84, 255), outline=(70, 46, 24, 255))
    # угольные вставки
    for x, y in ((2, 2), (29, 2), (2, 29), (29, 29)):
        d.point((x, y), fill=(214, 168, 84, 255))
    return im


def desk_top() -> Image.Image:
    im = wood_base(37, (106, 72, 42))
    d = ImageDraw.Draw(im)
    d.rectangle([0, 0, 31, 31], outline=(38, 24, 14, 255), width=2)
    d.rectangle([3, 3, 28, 28], outline=(58, 38, 24, 255), width=1)
    # зелёное сукно
    d.rectangle([6, 6, 25, 25], fill=(38, 74, 58, 255), outline=(22, 48, 36, 255))
    d.rectangle([7, 7, 24, 24], outline=(66, 112, 86, 255), width=1)
    # раскрытая книга
    d.polygon([(10, 13), (16, 11), (16, 22), (10, 23)], fill=(231, 211, 172, 255), outline=(76, 54, 36, 255))
    d.polygon([(16, 11), (22, 13), (22, 23), (16, 22)], fill=(220, 198, 156, 255), outline=(76, 54, 36, 255))
    d.line([(16, 11), (16, 22)], fill=(76, 54, 36, 255), width=1)
    for y in (14, 16, 18):
        d.line([(11, y), (15, y - 1)], fill=(120, 96, 68, 255))
        d.line([(17, y - 1), (21, y)], fill=(120, 96, 68, 255))
    # аметист-пресс и лупа
    d.polygon([(22, 8), (25, 11), (22, 14), (19, 11)], fill=(142, 104, 214, 255), outline=(58, 38, 94, 255))
    d.ellipse([5, 8, 10, 13], outline=(214, 168, 84, 255), width=1)
    d.line([(9, 12), (12, 15)], fill=(214, 168, 84, 255), width=1)
    return im


def desk_bottom() -> Image.Image:
    im = wood_base(41)
    d = ImageDraw.Draw(im)
    d.rectangle([0, 0, 31, 31], outline=(38, 24, 14, 255), width=2)
    d.rectangle([4, 4, 27, 27], outline=(58, 38, 24, 255), width=1)
    for x, y in ((8, 8), (23, 8), (8, 23), (23, 23)):
        d.point((x, y), fill=(214, 168, 84, 255))
    return im


def main() -> None:
    item_dir = os.path.join(TEX, "item")
    block_dir = os.path.join(TEX, "block")
    os.makedirs(item_dir, exist_ok=True)
    os.makedirs(block_dir, exist_ok=True)
    journal_icon().save(os.path.join(item_dir, "expedition_journal.png"))
    hint_fragment_icon().save(os.path.join(item_dir, "hint_fragment.png"))
    desk_side().save(os.path.join(block_dir, "curator_desk_side.png"))
    desk_top().save(os.path.join(block_dir, "curator_desk_top.png"))
    desk_bottom().save(os.path.join(block_dir, "curator_desk_bottom.png"))

    for name in ("expedition_journal", "hint_fragment"):
        dump(os.path.join(ASSETS, "items", name + ".json"),
             {"model": {"type": "minecraft:model", "model": f"antiquarium:item/{name}"}})
        dump(os.path.join(ASSETS, "models", "item", name + ".json"),
             {"parent": "minecraft:item/generated", "textures": {"layer0": f"antiquarium:item/{name}"}})
    dump(os.path.join(ASSETS, "models", "block", "curator_desk.json"),
         {"parent": "minecraft:block/cube_bottom_top",
          "textures": {"side": "antiquarium:block/curator_desk_side", "top": "antiquarium:block/curator_desk_top",
                       "bottom": "antiquarium:block/curator_desk_bottom"}})
    dump(os.path.join(ASSETS, "blockstates", "curator_desk.json"),
         {"variants": {"": {"model": "antiquarium:block/curator_desk"}}})
    dump(os.path.join(ASSETS, "items", "curator_desk.json"),
         {"model": {"type": "minecraft:model", "model": "antiquarium:block/curator_desk"}})
    # контактный лист
    sheet = Image.new("RGBA", (5 * 140, 150), (32, 28, 24, 255))
    for i, name in enumerate(("item/expedition_journal", "item/hint_fragment", "block/curator_desk_top",
                              "block/curator_desk_side", "block/curator_desk_bottom")):
        im = Image.open(os.path.join(TEX, name + ".png")).convert("RGBA").resize((128, 128), Image.NEAREST)
        sheet.paste(im, (i * 140 + 6, 11), im)
    sheet.save(os.path.join(ROOT, "tools", "journal_items_preview.png"))
    print("journal/hint/journal desk assets written")


if __name__ == "__main__":
    main()
