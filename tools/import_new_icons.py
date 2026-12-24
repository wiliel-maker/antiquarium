#!/usr/bin/env python3
"""Пост-процессинг новых иконок (очки разведчика, венец кургана) в стиле мода:
вырез магентового фона, обрезка, общая палитра с существующими иконками, 32×32 + контур."""

from __future__ import annotations

import os

from PIL import Image, ImageFilter

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
AI = os.path.join(ROOT, "tools", "ai")
ITEMS = os.path.join(ROOT, "src", "main", "resources", "assets", "antiquarium", "textures", "item")
PALETTE_SIZE = 32

SOURCES = {
    "survey_goggles": os.path.join(AI, "survey_goggles_concept.png"),
    "barrow_crown": os.path.join(AI, "barrow_crown_concept.png"),
    "sun_scarab": os.path.join(AI, "sun_scarab_concept.png"),
    "tide_pearl": os.path.join(AI, "tide_pearl_concept.png"),
    "jade_mask": os.path.join(AI, "jade_mask_concept.png"),
    "frost_tear": os.path.join(AI, "frost_tear_concept.png"),
    "ember_sigil": os.path.join(AI, "ember_sigil_concept.png"),
    "void_eye": os.path.join(AI, "void_eye_concept.png"),
}


def score(color: tuple[int, int, int]) -> int:
    return min(color[0], color[2]) - color[1]


def remove_background(image: Image.Image) -> Image.Image:
    image = image.convert("RGBA")
    pixels = image.load()
    width, height = image.size
    if score(pixels[0, 0][:3]) < 25:
        return image
    background = set()
    queue = [(x, y) for x in range(width) for y in (0, height - 1)]
    queue += [(x, y) for y in range(height) for x in (0, width - 1)]
    while queue:
        x, y = queue.pop()
        if (x, y) in background or not (0 <= x < width and 0 <= y < height):
            continue
        if score(pixels[x, y][:3]) <= 4:
            continue
        background.add((x, y))
        queue.extend(((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)))
    for y in range(height):
        for x in range(width):
            r, g, b, a = pixels[x, y]
            s = score((r, g, b))
            if (x, y) in background:
                pixels[x, y] = (r, g, b, 0)
            elif s > 15:
                keep = max(0.0, 1.0 - s / 55.0)
                r2 = int(g + (r - g) * keep)
                b2 = int(g + (b - g) * keep)
                a2 = int(a * min(1.0, 1.0 - s / 70.0))
                pixels[x, y] = (r2, g, b2, a2)
    return image


def square(image: Image.Image) -> Image.Image:
    bbox = image.getbbox()
    if bbox:
        image = image.crop(bbox)
    side = max(image.width, image.height)
    canvas = Image.new("RGBA", (side, side), (0, 0, 0, 0))
    canvas.paste(image, ((side - image.width) // 2, (side - image.height) // 2))
    return canvas


def pixels_of(image: Image.Image):
    if hasattr(image, "get_flattened_data"):
        return image.get_flattened_data()
    return image.getdata()


def shared_palette(images: list[Image.Image]) -> Image.Image:
    samples = []
    for image in images:
        for r, g, b, a in pixels_of(image):
            if a > 128:
                samples.append((r, g, b))
    strip = Image.new("RGB", (len(samples), 1))
    strip.putdata(samples)
    return strip.quantize(colors=PALETTE_SIZE, method=Image.Quantize.MEDIANCUT)


def apply_palette(image: Image.Image, palette: Image.Image) -> Image.Image:
    rgb = image.convert("RGB").quantize(palette=palette, dither=Image.Dither.NONE).convert("RGB")
    alpha = image.getchannel("A").point(lambda v: 255 if v > 110 else 0)
    result = rgb.convert("RGBA")
    result.putalpha(alpha)
    return result


def outline(image: Image.Image) -> Image.Image:
    alpha = image.getchannel("A")
    grown = alpha.filter(ImageFilter.MaxFilter(3))
    contour = Image.new("RGBA", image.size, (26, 20, 16, 0))
    contour.putalpha(grown.point(lambda v: 190 if v > 0 else 0))
    contour.alpha_composite(image)
    contour.paste(image, (0, 0), image)
    return contour


def main() -> None:
    prepared = {}
    for name, path in SOURCES.items():
        cut = square(remove_background(Image.open(path)))
        prepared[name] = cut

    existing = []
    for fn in sorted(os.listdir(ITEMS)):
        if fn.endswith(".png"):
            im = Image.open(os.path.join(ITEMS, fn)).convert("RGBA")
            existing.append(im.resize((512, 512), Image.NEAREST))
    palette = shared_palette(existing + [im.resize((512, 512), Image.LANCZOS) for im in prepared.values()])

    for name, image in prepared.items():
        small = apply_palette(image.resize((32, 32), Image.LANCZOS), palette)
        small = outline(small)
        small.save(os.path.join(ITEMS, name + ".png"))
        preview = small.resize((256, 256), Image.NEAREST)
        preview.save(os.path.join(AI, name + "_preview32.png"))
        print("saved", name + ".png", small.size)


if __name__ == "__main__":
    main()
