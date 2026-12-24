#!/usr/bin/env python3
"""Подписанные каталоги предметов Antiquarium: инструменты/материалы и трофеи/блоки."""

import os
import textwrap

from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
ITEM_DIR = os.path.join(ROOT, "src", "main", "resources", "assets", "antiquarium", "textures", "item")
BLOCK_DIR = os.path.join(ROOT, "src", "main", "resources", "assets", "antiquarium", "textures", "block")

FONT_BOLD = "C:/Windows/Fonts/segoeuib.ttf"
FONT_REGULAR = "C:/Windows/Fonts/segoeui.ttf"

TOOLS = [
    ("field_probe", "item", "Полевой щуп", "ПКМ по земле открывает полевой журнал: срез грунта, мерцающая аномалия, направление и глубина. В руке подсвечивает погребённые пласты."),
    ("trowel", "item", "Археологическая лопатка", "Снимает слои осадочного пласта. Тратит прочность, 160 использований."),
    ("brush", "item", "Мягкая кисть", "Расчищает хрупкую находку за 4 мазка. Тратит прочность, 96 использований."),
    ("pottery_shard", "item", "Осколок керамики", "Материал реставрации. Нужен для глиняного идола."),
    ("bone_fragment", "item", "Обломок кости", "Материал реставрации. Нужен для костяной арфы и маски шамана."),
    ("metal_fragment", "item", "Обломок металла", "Материал реставрации. Нужен для пера ворона, астролябии и золотого яйца."),
    ("glass_shard", "item", "Осколок стекла", "Материал реставрации. Нужен для стеклянной призмы и обсидиановой слезы."),
]

TROPHIES = [
    ("clay_idol", "item", "Глиняный идол", "Трофей, редкость обычная. Ценность музея 12."),
    ("bronze_crow", "item", "Бронзовое перо ворона", "Трофей, редкость обычная. Ценность музея 14."),
    ("bone_harp", "item", "Костяная арфа", "Трофей, редкость необычная. Ценность музея 28."),
    ("glass_prism", "item", "Стеклянная призма", "Трофей, редкость необычная. Ценность музея 32."),
    ("astrolabe", "item", "Астролябия капитана", "Трофей, редкость редкая. Ценность музея 60."),
    ("shaman_mask", "item", "Маска шамана", "Трофей, редкость редкая. Ценность музея 64."),
    ("obsidian_tear", "item", "Обсидиановая слеза", "Трофей, редкость эпическая. Ценность музея 120."),
    ("golden_egg", "item", "Золотое яйцо", "Самый редкий трофей. Ценность музея 180."),
    ("dig_site_3", "block", "Осадочный пласт", "Блок раскопок. 4 слоя снимаются лопаткой, затем находка расчищается кистью."),
    ("dig_site_sealed_0", "block", "Пласт с находкой", "После снятия слоёв: комок находки. 4 стадии расчистки кистью."),
    ("case_wood", "block", "Витрина: дерево", "Основание и каркас витрины."),
    ("case_glass", "block", "Витрина: стекло", "Стеклянный колпак витрины с анимированным бликом."),
]

COLUMNS = 4
CELL_W = 250
CELL_H = 196
ICON = 72
PAD = 16


def load_font(path: str, size: int) -> ImageFont.FreeTypeFont:
    return ImageFont.truetype(path, size)


def icon_for(name: str, folder: str) -> Image.Image:
    base = ITEM_DIR if folder == "item" else BLOCK_DIR
    image = Image.open(os.path.join(base, name + ".png")).convert("RGBA")
    if folder == "block" and image.height > 16:
        image = image.crop((0, 0, 16, 16))
    scale = max(1, ICON // max(image.width, image.height))
    return image.resize((image.width * scale, image.height * scale), Image.NEAREST)


def draw_page(entries: list, title: str, out_name: str) -> str:
    title_font = load_font(FONT_BOLD, 15)
    body_font = load_font(FONT_REGULAR, 12)
    header_font = load_font(FONT_BOLD, 20)

    rows = (len(entries) + COLUMNS - 1) // COLUMNS
    width = COLUMNS * CELL_W + PAD * 2
    height = rows * CELL_H + PAD * 2 + 36
    sheet = Image.new("RGBA", (width, height), (34, 30, 26, 255))
    draw = ImageDraw.Draw(sheet)
    draw.text((PAD, PAD), title, font=header_font, fill=(235, 223, 196, 255))

    for index, (name, folder, label, purpose) in enumerate(entries):
        column, row = index % COLUMNS, index // COLUMNS
        x = PAD + column * CELL_W
        y = PAD + 36 + row * CELL_H

        draw.rounded_rectangle((x + 2, y + 2, x + CELL_W - 10, y + CELL_H - 10), radius=8,
            fill=(45, 40, 34, 255), outline=(78, 66, 52, 255), width=1)

        icon = icon_for(name, folder)
        sheet.paste(icon, (x + (CELL_W - 10 - icon.width) // 2, y + 12), icon)

        title_y = y + 12 + ICON + 8
        draw.text((x + (CELL_W - 10 - draw.textlength(label, font=title_font)) / 2, title_y),
            label, font=title_font, fill=(236, 214, 160, 255))

        wrapped = textwrap.wrap(purpose, width=38)
        line_y = title_y + 22
        for chunk in wrapped[:5]:
            draw.text((x + 12, line_y), chunk, font=body_font, fill=(216, 206, 186, 255))
            line_y += 16

    out = os.path.join(os.path.dirname(__file__), out_name)
    sheet.save(out)
    return out


def main() -> None:
    print(draw_page(TOOLS, "Antiquarium - инструменты и материалы", "catalog_tools.png"))
    print(draw_page(TROPHIES, "Antiquarium - трофеи и блоки", "catalog_trophies.png"))


if __name__ == "__main__":
    main()
