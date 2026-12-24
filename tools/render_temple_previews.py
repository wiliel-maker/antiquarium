"""Изометрические превью 21 варианта храмов: 7 храмов × 3 размера (docs/media/temple_structures.png)."""
import json
import os
from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
STRUCT = os.path.join(ROOT, "src", "main", "resources", "data", "antiquarium", "structure")
OUT = os.path.join(ROOT, "docs", "media", "temple_structures.png")
REPORT = os.path.join(ROOT, "tools", "temple_structures_preview.txt")

COLORS = {
    "stone_bricks": (138, 138, 132), "mossy_stone_bricks": (123, 139, 98),
    "cracked_stone_bricks": (127, 127, 120), "chiseled_stone_bricks": (154, 149, 136),
    "cobblestone": (127, 127, 122), "bone_block": (230, 220, 192),
    "dark_oak_planks": (74, 51, 32), "iron_block": (216, 216, 216),
    "deepslate_bricks": (74, 78, 85), "polished_deepslate": (85, 90, 99),
    "deepslate_tiles": (63, 67, 73), "gravel": (138, 133, 128),
    "sandstone": (224, 210, 168), "cut_sandstone": (216, 200, 152),
    "chiseled_sandstone": (232, 216, 164), "smooth_sandstone": (234, 223, 191),
    "red_sandstone": (179, 100, 63), "chiseled_red_sandstone": (192, 114, 72),
    "orange_terracotta": (184, 90, 42), "yellow_terracotta": (201, 161, 58),
    "gold_block": (242, 201, 76), "prismarine_bricks": (95, 169, 153),
    "quartz_block": (236, 233, 222), "prismarine": (106, 168, 155),
    "chiseled_quartz_block": (228, 222, 207), "dark_prismarine": (47, 90, 82),
    "smooth_quartz": (239, 234, 222), "sea_lantern": (200, 240, 232),
    "lapis_block": (42, 79, 181), "dead_tube_coral_block": (168, 168, 154),
    "dead_brain_coral_block": (160, 150, 150), "light_blue_terracotta": (120, 160, 190),
    "cyan_terracotta": (86, 130, 140), "mossy_cobblestone": (111, 128, 96),
    "moss_block": (93, 138, 53), "emerald_block": (46, 204, 113),
    "oxidized_copper": (79, 154, 138), "oxidized_cut_copper": (87, 159, 144),
    "blue_ice": (116, 185, 255), "packed_ice": (167, 216, 245),
    "snow_block": (242, 247, 251), "calcite": (220, 220, 208),
    "basalt": (75, 75, 85), "blackstone": (43, 39, 48),
    "polished_blackstone": (57, 53, 64), "polished_blackstone_bricks": (53, 49, 60),
    "chiseled_polished_blackstone": (68, 64, 76), "cracked_polished_blackstone_bricks": (48, 44, 53),
    "gilded_blackstone": (79, 63, 42), "nether_bricks": (58, 27, 30),
    "red_nether_bricks": (110, 31, 34), "shroomlight": (242, 160, 61),
    "glowstone": (244, 207, 106), "end_stone_bricks": (216, 220, 160),
    "purpur_block": (169, 123, 184), "purpur_pillar": (181, 138, 196),
    "obsidian": (28, 20, 43), "crying_obsidian": (75, 42, 138),
    "amethyst_block": (139, 107, 196),
}


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c)


def render(kind, data):
    w, h, l = data["width"], data["height"], data["length"]
    ax, ay, az = data["anchor"]
    layers = data["layers"]
    pal = data["palette"]
    blocks = []
    for y in range(h):
        for z in range(l):
            for x in range(w):
                ch = layers[y][z][x]
                if ch in pal:
                    name = pal[ch].split(":")[1]
                    blocks.append((x, y, z, COLORS.get(name, (200, 200, 200))))
    # изометрическая проекция: камера сверху-спереди (+x,+z)
    W, H = 300, 250
    img = Image.new("RGB", (W, H), (24, 20, 16))
    d = ImageDraw.Draw(img)
    u = 12.0 * 9.0 / max(w, l)
    ox, oy = W / 2, H * 0.57
    cx0, cz0 = (w - 1) / 2.0, (l - 1) / 2.0
    cy0 = (h - 1) / 2.0 - ay
    for x, y, z, col in sorted(blocks, key=lambda b: (b[0] + b[2] + (b[1] - cy0) * 0.01, b[1])):
        dx, dz, dy = x - cx0, z - cz0, y - cy0
        px = ox + (dx - dz) * u
        py = oy + (dx + dz) * u * 0.5 - dy * u
        top = [(px, py - u * 0.5), (px + u * 0.5, py), (px, py + u * 0.5), (px - u * 0.5, py)]
        left = [(px - u * 0.5, py), (px, py + u * 0.5), (px, py + u * 1.5), (px - u * 0.5, py + u)]
        right = [(px, py + u * 0.5), (px + u * 0.5, py), (px + u * 0.5, py + u), (px, py + u * 1.5)]
        d.polygon(left, fill=shade(col, 0.62))
        d.polygon(right, fill=shade(col, 0.78))
        d.polygon(top, fill=shade(col, 1.0))
    return img


def main():
    kinds = ["barrow", "sun", "tide", "jade", "frost", "ember", "void"]
    variants = (("", "S"), ("_medium", "M"), ("_large", "L"))
    sheet = Image.new("RGB", (300 * 7, 280 * 3), (24, 20, 16))
    lines = []
    d = ImageDraw.Draw(sheet)
    for row, (suffix, label) in enumerate(variants):
        for col, kind in enumerate(kinds):
            with open(os.path.join(STRUCT, kind + suffix + ".json"), encoding="utf-8") as f:
                data = json.load(f)
            img = render(kind, data)
            x0 = col * 300
            y0 = row * 280
            sheet.paste(img, (x0, y0))
            d.text((x0 + 8, y0 + 255), f"{kind.upper()} · {label}", fill=(240, 220, 170))
            solid = sum(1 for y in data["layers"] for row in y for ch in row if ch in data["palette"])
            lines.append(f"{kind}{suffix}: {solid} solid blocks, palette {len(data['palette'])}")
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    sheet.save(OUT)
    with open(REPORT, "w", encoding="utf-8") as f:
        f.write("\n".join(lines) + "\n")
    print("saved", OUT, sheet.size)


if __name__ == "__main__":
    main()
