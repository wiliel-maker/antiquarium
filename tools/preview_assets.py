#!/usr/bin/env python3
"""Собирает контактный лист сгенерированных текстур для визуальной проверки."""

import os

from PIL import Image, ImageDraw

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "antiquarium")
SCALE = 6
CELL = 16 * SCALE
PAD = 10
LABEL_H = 12
COLUMNS = 6


def first_frame(path: str) -> Image.Image:
    image = Image.open(path).convert("RGBA")
    # анимированные текстуры - вертикальная лента кадров 16x16
    if image.width == 16 and image.height > 16:
        return image.crop((0, 0, 16, 16))
    return image


def main() -> None:
    entries = []
    for sub in ("item", "block"):
        folder = os.path.join(ASSETS, "textures", sub)
        if not os.path.isdir(folder):
            continue
        for name in sorted(os.listdir(folder)):
            if name.endswith(".png"):
                entries.append((f"{sub}/{name[:-4]}", first_frame(os.path.join(folder, name))))

    rows = (len(entries) + COLUMNS - 1) // COLUMNS
    sheet = Image.new("RGBA", (COLUMNS * (CELL + PAD) + PAD, rows * (CELL + PAD + LABEL_H) + PAD), (40, 36, 32, 255))
    draw = ImageDraw.Draw(sheet)
    for index, (label, image) in enumerate(entries):
        column, row = index % COLUMNS, index // COLUMNS
        x = PAD + column * (CELL + PAD)
        y = PAD + row * (CELL + PAD + LABEL_H)
        sheet.paste(image.resize((CELL, CELL), Image.NEAREST), (x, y))
        draw.text((x, y + CELL + 2), label, fill=(235, 225, 200, 255))

    out = os.path.join(os.path.dirname(__file__), "preview.png")
    sheet.save(out)
    print(out)


if __name__ == "__main__":
    main()
