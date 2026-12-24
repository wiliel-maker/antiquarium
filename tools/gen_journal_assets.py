#!/usr/bin/env python3
"""Генератор страниц дневника исследователя (RU + EN), подсказок, штампов,
атласа цифр и покадровой анимации открытия (16 кадров ≈ 2 с).

Весь текст рисуется собственными штриховыми буквами (drawn_text.py), без
системных шрифтов. Текстовые страницы лежат в подпапках ru/ и en/, общие
элементы без текста (стрелки, цифры) — в корне gui/journal/.
"""

from __future__ import annotations

import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

sys.path.insert(0, os.path.dirname(__file__))
from drawn_text import draw_text, draw_glyph_atlas, fit_text, text_width  # noqa: E402

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "antiquarium")
TEX = os.path.join(ASSETS, "textures")
OUT = os.path.join(TEX, "gui", "journal")
PARCHMENT = os.path.join(ROOT, "tools", "ai", "parchment.png")
VANILLA = os.path.join(ROOT, "tools", "vanilla_icons")

W, H = 680, 440

INK = (66, 46, 30, 255)
INK_SOFT = (100, 74, 48, 255)
INK_GOLD = (148, 104, 44, 255)
INK_TITLE = (64, 38, 24, 255)

KINDS = ("barrow", "sun", "tide", "jade", "frost", "ember", "void")

KIND_INFO = {
    "barrow": {
        "core": "burial_core", "reward": "barrow_crown",
        "ru": {
            "title": "КУРГАН", "reward_name": "ВЕНЕЦ КУРГАНА",
            "desc": "ЗЕМЛЯНОЙ КУРГАН. ВНУТРИ ЖДЁТ ВЕНЕЦ КУРГАНА: ОН ЗАЩИЩАЕТ ОТ УДАРОВ, ДАЁТ СИЛЫ И УДАЧУ.",
            "hints": [
                "ГОВОРЯТ, ЭТО ЗЕМЛЯНОЙ КУРГАН, СЛОЖЕННЫЙ В ТОЛЩЕ КАМНЯ.",
                "ЕГО ЯДРО — КАМЕННЫЙ РЕЛИКВАРИЙ, А ВОКРУГ КОЛЬЦО ПЛАСТОВ И КРЫША.",
                "ВНУТРИ ЖДЁТ ВЕНЕЦ КУРГАНА: ОН ЗАЩИЩАЕТ ОТ УДАРОВ, ДАЁТ СИЛЫ И УДАЧУ.",
                "ИЩИ В ЛЮБОМ БИОМЕ ВЕРХНЕГО МИРА, В ГЛУБИНЕ КАМНЯ, ПОД ЗЕМЛЁЙ.",
            ],
        },
        "en": {
            "title": "BARROW", "reward_name": "BARROW CROWN",
            "desc": "AN EARTHEN MOUND. INSIDE LIES THE BARROW CROWN: IT TURNS BLOWS, GRANTS HEALTH AND LUCK.",
            "hints": [
                "THEY SAY IT IS AN EARTHEN MOUND RAISED DEEP WITHIN THE STONE.",
                "ITS CORE IS A STONE RELIQUARY, RINGED BY SEDIMENT BEDS AND A CAPSTONE.",
                "INSIDE WAITS THE BARROW CROWN: IT TURNS BLOWS AND BRINGS HEALTH AND LUCK.",
                "SEARCH ANY OVERWORLD BIOME, DEEP IN THE STONE, BENEATH THE EARTH.",
            ],
        },
    },
    "sun": {
        "core": "sun_core", "reward": "sun_scarab",
        "ru": {
            "title": "СОЛНЕЧНЫЙ ХРАМ", "reward_name": "СОЛНЕЧНЫЙ СКАРАБЕЙ",
            "desc": "ПЕСЧАНАЯ ГРОБНИЦА ПУСТЫНИ. ВНУТРИ СИЯЕТ СОЛНЕЧНЫЙ СКАРАБЕЙ, ДАРУЮЩИЙ СИЛУ УДАРУ.",
            "hints": [
                "ГОВОРЯТ, ЕГО СЛОЖИЛИ ИЗ ПЕСЧАНИКА В ЖАРКИХ ПУСТЫНЯХ И ПУСТОШАХ.",
                "ЯДРО ХРАМА — ЗОЛОТИСТЫЙ РЕЛИКВАРИЙ С ОГНЕННЫМ КАМНЕМ.",
                "ВНУТРИ ЖДЁТ СОЛНЕЧНЫЙ СКАРАБЕЙ: ОН ПРИБАВЛЯЕТ СИЛЫ УДАРУ.",
                "КОПАЙ НИЖЕ ПЕСКА, В ТОЛЩЕ КАМНЯ И ПЕСЧАНИКА, НА ГЛУБИНЕ 20-50 БЛОКОВ.",
            ],
        },
        "en": {
            "title": "SUN TEMPLE", "reward_name": "SUN SCARAB",
            "desc": "A SANDSTONE TOMB OF THE DESERT. THE SUN SCARAB BLAZES INSIDE AND STRENGTHENS EVERY BLOW.",
            "hints": [
                "THEY SAY IT WAS BUILT OF SANDSTONE IN HOT DESERTS AND BADLANDS.",
                "ITS CORE IS A GOLDEN RELIQUARY SET WITH A FIERY STONE.",
                "INSIDE WAITS THE SUN SCARAB: IT ADDS STRENGTH TO YOUR STRIKES.",
                "DIG BELOW THE SAND, DEEP IN STONE AND SANDSTONE, 20-50 BLOCKS DOWN.",
            ],
        },
    },
    "tide": {
        "core": "tide_core", "reward": "tide_pearl",
        "ru": {
            "title": "ПРИЛИВНЫЙ ХРАМ", "reward_name": "ЖЕМЧУЖИНА ПРИЛИВА",
            "desc": "ПРИЗМАРИНОВЫЙ ХРАМ НА ДНЕ ОКЕАНА. ЖЕМЧУЖИНА ПРИЛИВА ДАРИТ ЗАПАС ВОЗДУХА И СКОРОСТЬ.",
            "hints": [
                "ГОВОРЯТ, ОН ПОКОИТСЯ ПОД ВОДОЙ, В ОКЕАНСКОЙ ТОЛЩЕ, СРЕДИ ПЕСКА И ГРАВИЯ.",
                "ЕГО РУБАШКА — ПРИЗМАРИН, А ЯДРО — ЗЕЛЕНОВАТЫЙ РЕЛИКВАРИЙ С БИРЮЗОВЫМ КАМНЕМ.",
                "ВНУТРИ ЖДЁТ ЖЕМЧУЖИНА ПРИЛИВА: ОНА ДАЁТ ЗАПАС ВОЗДУХА И СКОРОСТЬ.",
                "ИЩИ НА ГЛУБИНЕ 25-55 БЛОКОВ В ЛЮБОМ ОКЕАНЕ.",
            ],
        },
        "en": {
            "title": "TIDE TEMPLE", "reward_name": "TIDE PEARL",
            "desc": "A PRISMARINE SHRINE ON THE OCEAN FLOOR. THE TIDE PEARL GRANTS EXTRA BREATH AND SWIFTNESS.",
            "hints": [
                "THEY SAY IT RESTS BENEATH THE WAVES, AMONG SAND AND GRAVEL ON THE OCEAN FLOOR.",
                "ITS SHELL IS PRISMARINE, ITS CORE A GREENISH RELIQUARY WITH A TURQUOISE GEM.",
                "INSIDE WAITS THE TIDE PEARL: IT GIVES EXTRA BREATH AND SPEED.",
                "SEARCH 25-55 BLOCKS DOWN IN ANY OCEAN.",
            ],
        },
    },
    "jade": {
        "core": "jade_core", "reward": "jade_mask",
        "ru": {
            "title": "НЕФРИТОВЫЙ АЛТАРЬ", "reward_name": "НЕФРИТОВАЯ МАСКА",
            "desc": "ЗАМШЕЛЫЙ АЛТАРЬ В ДЖУНГЛЯХ. НЕФРИТОВАЯ МАСКА ДАРИТ БРОНЮ И СТОЙКОСТЬ К УДАРАМ.",
            "hints": [
                "ГОВОРЯТ, ОН ЗАРОС МОХОМ В ГУСТЫХ ДЖУНГЛЯХ.",
                "РУБАШКА АЛТАРЯ — ЗАМШЕЛЫЙ БУЛЫЖНИК, ЯДРО — ЗЕЛЁНЫЙ РЕЛИКВАРИЙ.",
                "ВНУТРИ ЖДЁТ НЕФРИТОВАЯ МАСКА: ОНА ДАЁТ БРОНЮ И СТОЙКОСТЬ.",
                "ИЩИ В ТОЛЩЕ КАМНЯ ПОД ДЖУНГЛЯМИ, НА ГЛУБИНЕ 20-50 БЛОКОВ.",
            ],
        },
        "en": {
            "title": "JADE ALTAR", "reward_name": "JADE MASK",
            "desc": "A MOSS-COVERED ALTAR IN THE JUNGLE. THE JADE MASK GRANTS ARMOUR AND STEADFASTNESS.",
            "hints": [
                "THEY SAY IT IS OVERGROWN WITH MOSS IN THE DENSE JUNGLE.",
                "ITS SHELL IS MOSSY COBBLESTONE, ITS CORE A GREEN RELIQUARY.",
                "INSIDE WAITS THE JADE MASK: IT GRANTS ARMOUR AND STEADFASTNESS.",
                "SEARCH DEEP IN THE STONE BELOW THE JUNGLE, 20-50 BLOCKS DOWN.",
            ],
        },
    },
    "frost": {
        "core": "frost_core", "reward": "frost_tear",
        "ru": {
            "title": "МОРОЗНАЯ ГРОБНИЦА", "reward_name": "ЛЕДЯНАЯ СЛЕЗА",
            "desc": "ЛЕДЯНАЯ ГРОБНИЦА СНЕГОВ. ЛЕДЯНАЯ СЛЕЗА СМЯГЧАЕТ ПАДЕНИЕ И ДЕРЖИТ НА НОГАХ.",
            "hints": [
                "ГОВОРЯТ, ОНА ВМЁРЗЛА В СНЕЖНЫЕ ЗЕМЛИ И ГОРНЫЕ ВЕРШИНЫ.",
                "ЕЁ РУБАШКА — ПЛОТНЫЙ ЛЁД, А ЯДРО — СВЕТЛЫЙ РЕЛИКВАРИЙ С ГОЛУБЫМ КАМНЕМ.",
                "ВНУТРИ ЖДЁТ ЛЕДЯНАЯ СЛЕЗА: ОНА СМЯГЧАЕТ ПАДЕНИЕ И ДЕРЖИТ НА НОГАХ.",
                "ИЩИ ПОД СНЕГОМ И КАМНЕМ, НА ГЛУБИНЕ 20-50 БЛОКОВ.",
            ],
        },
        "en": {
            "title": "FROST TOMB", "reward_name": "FROST TEAR",
            "desc": "A TOMB OF ICE AND SNOW. THE FROST TEAR SOFTENS FALLS AND KEEPS YOU ON YOUR FEET.",
            "hints": [
                "THEY SAY IT IS FROZEN INTO SNOWY LANDS AND MOUNTAIN PEAKS.",
                "ITS SHELL IS PACKED ICE, ITS CORE A PALE RELIQUARY WITH A BLUE GEM.",
                "INSIDE WAITS THE FROST TEAR: IT SOFTENS FALLS AND STEADIES YOU.",
                "SEARCH BENEATH SNOW AND STONE, 20-50 BLOCKS DOWN.",
            ],
        },
    },
    "ember": {
        "core": "ember_core", "reward": "ember_sigil",
        "ru": {
            "title": "ПЕПЕЛЬНЫЙ АЛТАРЬ", "reward_name": "ПЕПЕЛЬНАЯ ПЕЧАТЬ",
            "desc": "ЧЕРНОКАМЕННЫЙ АЛТАРЬ НИЖНЕГО МИРА. ПЕПЕЛЬНАЯ ПЕЧАТЬ ПОЗВОЛЯЕТ ПОЧТИ НЕ ГОРЕТЬ В ОГНЕ.",
            "hints": [
                "ГОВОРЯТ, ОН ВЫРУБЛЕН В ЧЕРНОКАМНЕ И НЕТЕРРАКЕ НИЖНЕГО МИРА.",
                "РУБАШКА АЛТАРЯ — ЧЕРНОКАМЕНЬ, ЯДРО — ТЁМНЫЙ РЕЛИКВАРИЙ С ТЛЕЮЩИМ УГОЛЬКОМ.",
                "ВНУТРИ ЖДЁТ ПЕПЕЛЬНАЯ ПЕЧАТЬ: ОНА ПОЧТИ НЕ ДАЁТ ТЕБЕ ГОРЕТЬ.",
                "ИЩИ СРЕДИ ПЕЩЕР НИЖНЕГО МИРА, НА ВЫСОТЕ 10-60 БЛОКОВ.",
            ],
        },
        "en": {
            "title": "ASHEN ALTAR", "reward_name": "EMBER SIGIL",
            "desc": "A BLACKSTONE ALTAR OF THE NETHER. THE EMBER SIGIL LETS YOU BARELY BURN IN FIRE.",
            "hints": [
                "THEY SAY IT IS CARVED FROM BLACKSTONE AND NETHERRACK IN THE NETHER.",
                "ITS SHELL IS BLACKSTONE, ITS CORE A DARK RELIQUARY WITH A SMOLDERING EMBER.",
                "INSIDE WAITS THE EMBER SIGIL: IT KEEPS THE FLAMES FROM BURNING YOU.",
                "SEARCH THE CAVES OF THE NETHER, 10-60 BLOCKS UP.",
            ],
        },
    },
    "void": {
        "core": "void_core", "reward": "void_eye",
        "ru": {
            "title": "ХРАМ ПУСТОТЫ", "reward_name": "ОКО ПУСТОТЫ",
            "desc": "СВЯТИЛИЩЕ КРАЯ ИЗ ЭНД-КИРПИЧА. ОКО ПУСТОТЫ ДАРИТ ЗДОРОВЬЕ И УДАЧУ.",
            "hints": [
                "ГОВОРЯТ, ОН СЛОЖЕН В ТОЛЩЕ ЭНД-КАМНЯ В КРАЮ.",
                "ЕГО РУБАШКА — ЭНД-КИРПИЧ, А ЯДРО — ТЁМНЫЙ РЕЛИКВАРИЙ С ФИОЛЕТОВЫМ КАМНЕМ.",
                "ВНУТРИ ЖДЁТ ОКО ПУСТОТЫ: ОНО ДАЁТ ЗДОРОВЬЕ И УДАЧУ.",
                "ИЩИ ВНУТРИ ОСТРОВОВ КРАЯ, НА ВЫСОТЕ 20-55 БЛОКОВ.",
            ],
        },
        "en": {
            "title": "VOID SANCTUM", "reward_name": "VOID EYE",
            "desc": "A SANCTUM OF END STONE BRICKS. THE VOID EYE GRANTS HEALTH AND LUCK.",
            "hints": [
                "THEY SAY IT IS BUILT DEEP IN THE END STONE OF THE END.",
                "ITS SHELL IS END STONE BRICKS, ITS CORE A DARK RELIQUARY WITH A VIOLET GEM.",
                "INSIDE WAITS THE VOID EYE: IT GRANTS HEALTH AND LUCK.",
                "SEARCH WITHIN THE END ISLANDS, 20-55 BLOCKS UP.",
            ],
        },
    },
}

TOOL_PAGES = [
    {
        "file": "tool_field_probe.png", "item": "field_probe",
        "recipe": [[("amethyst_shard", "vanilla")], [("copper_ingot", "vanilla")], [("stick", "vanilla")]],
        "shapeless": False,
        "ru": {
            "title": "ПОЛЕВОЙ ЩУП",
            "story": "ОДИН ЧУДАК РЕШИЛ, ЧТО МЕДЬ ЧУЕТ ПУСТОТУ ЛУЧШЕ ГЛАЗА: НАСАДИЛ АМЕТИСТ НА МЕДНЫЙ ПРУТ, ПРИМОТАЛ К ПАЛКЕ — И ПОШЁЛ СЛУШАТЬ ЗЕМЛЮ. С ТЕХ ПОР ЩУП ШЕПЧЕТ ТАМ, ГДЕ ПОД ДЁРНОМ ПРЯЧЕТСЯ ДРЕВНОСТЬ.",
        },
        "en": {
            "title": "FIELD PROBE",
            "story": "ONE ECCENTRIC DECIDED COPPER SENSES HOLLOWS BETTER THAN THE EYE: HE SET AN AMETHYST ON A COPPER ROD, TIED IT TO A STICK, AND WENT TO LISTEN TO THE EARTH. EVER SINCE, THE PROBE WHISPERS WHERE ANTIQUITY HIDES BENEATH THE TURF.",
        },
    },
    {
        "file": "tool_trowel.png", "item": "trowel",
        "recipe": [[("iron_ingot", "vanilla")], [("stick", "vanilla")]],
        "shapeless": False,
        "ru": {
            "title": "АРХЕОЛОГИЧЕСКАЯ ЛОПАТКА",
            "story": "СНАЧАЛА КОПАЛИ РУКАМИ, ПОКА КТО-ТО НЕ ДОГАДАЛСЯ ПРИКЛЕПАТЬ К РУКОЯТИ УЗКОЕ ЛЕЗВИЕ. ИМ СНИМАЮТ ПЛАСТ ЗА ПЛАСТОМ, СЛОВНО ЧИТАЮТ СТРАНИЦЫ СТАРОЙ КНИГИ. ТОРОПИТЬСЯ НЕЛЬЗЯ — МОЖНО ПОРВАТЬ СТРАНИЦУ.",
        },
        "en": {
            "title": "ARCHAEOLOGIST'S TROWEL",
            "story": "AT FIRST THEY DUG WITH BARE HANDS, UNTIL SOMEONE THOUGHT TO RIVET A NARROW BLADE TO A HANDLE. WITH IT THEY LIFT BED AFTER BED, AS IF READING THE PAGES OF AN OLD BOOK. THERE IS NO HURRY: ONE CARELESS STROKE CAN TEAR THE PAGE.",
        },
    },
    {
        "file": "tool_brush.png", "item": "brush",
        "recipe": [[("feather", "vanilla"), ("copper_ingot", "vanilla")], [None, ("stick", "vanilla")]],
        "shapeless": False,
        "ru": {
            "title": "МЯГКАЯ КИСТЬ",
            "story": "НАХОДКУ НЕ ВЫРЫВАЮТ ИЗ ЗЕМЛИ: ЕЁ УГОВАРИВАЮТ МЯГКОЙ ЩЕТИНОЙ. ЧЕТЫРЕ ЛЁГКИХ МАЗКА — И ПЫЛЬ УХОДИТ, ОСТАВЛЯЯ ВЕЩЬ ЦЕЛОЙ. ГОВОРЯТ, ПЕРВУЮ КИСТЬ СОБРАЛИ ИЗ ПЕРА, МЕДИ И ТЕРПЕНИЯ.",
        },
        "en": {
            "title": "SOFT BRUSH",
            "story": "A FIND IS NOT RIPPED FROM THE EARTH: IT IS PERSUADED OUT WITH SOFT BRISTLES. FOUR LIGHT STROKES AND THE DUST IS GONE, LEAVING THE PIECE WHOLE. THEY SAY THE FIRST BRUSH WAS MADE OF A FEATHER, COPPER AND PATIENCE.",
        },
    },
    {
        "file": "tool_survey_goggles.png", "item": "survey_goggles",
        "recipe": [[("glass", "vanilla"), ("gold_ingot", "vanilla"), ("amethyst_shard", "vanilla")],
                   [("glass", "vanilla"), ("gold_ingot", "vanilla"), ("leather", "vanilla")]],
        "shapeless": True,
        "ru": {
            "title": "ОЧКИ РАЗВЕДЧИКА",
            "story": "ОДИН ЧУДАК РЕШИЛ ВСТАВИТЬ СТЁКЛА, ПРОМОЧЕННЫЕ В РАДУГЕ, В ЗОЛОТУЮ ОПРАВУ И НАДЕТЬ НА ГЛАЗА. СКВОЗЬ НИХ ЗЕМЛЯ СТАНОВИТСЯ ПРОЗРАЧНОЙ, НО ТОЛЬКО ДЛЯ ТЕХ ХРАМОВ, ЧТО УЖЕ ОДНАЖДЫ ПОКАЗАЛИСЬ ТЕБЕ САМИ.",
        },
        "en": {
            "title": "SURVEYOR'S GOGGLES",
            "story": "ONE ECCENTRIC DECIDED TO SET GLASSES RINSED IN A RAINBOW INTO A GOLDEN FRAME AND WEAR THEM. THROUGH THEM THE EARTH GROWS CLEAR, BUT ONLY FOR TEMPLES THAT HAVE ALREADY SHOWN THEMSELVES TO YOU.",
        },
    },
]

UI = {
    "ru": {
        "cover_title_1": "ДНЕВНИК", "cover_title_2": "ИССЛЕДОВАТЕЛЯ",
        "cover_sub": "ХРАМЫ · ПОДСКАЗКИ · ИНСТРУМЕНТЫ",
        "cover_hint": "ЛИСТАЙ СТРАНИЦЫ СТРЕЛКАМИ",
        "recipe": "РЕЦЕПТ", "shapeless": "БЕЗ ПОРЯДКА", "result": "ИТОГ",
        "locked_title": "ХРАМ НЕ НАЙДЕН",
        "locked_line": "СТАРЫЕ ЗАПИСИ О НЁМ МОЛЧАТ",
        "locked_hint_1": "ИЩИ СЛЕДЫ:",
        "locked_hint_2": "ЩУП · РАСКОПКИ · РАССПРОСЫ",
        "coords": "КООРДИНАТЫ ХРАМА ОТКРЫТЫ:",
        "coords_unknown": "КООРДИНАТЫ ПОКА НЕИЗВЕСТНЫ",
        "stamp_cleared": "РАСКОПКИ ЗАВЕРШЕНЫ",
        "stamp_opened": "ХРАМ ОТКРЫТ",
        "closed_title_1": "ДНЕВНИК", "closed_title_2": "ИССЛЕДОВАТЕЛЯ",
    },
    "en": {
        "cover_title_1": "EXPEDITION", "cover_title_2": "JOURNAL",
        "cover_sub": "TEMPLES · HINTS · TOOLS",
        "cover_hint": "TURN THE PAGES WITH THE ARROWS",
        "recipe": "RECIPE", "shapeless": "SHAPELESS", "result": "RESULT",
        "locked_title": "TEMPLE NOT FOUND",
        "locked_line": "OLD NOTES SAY NOTHING OF IT",
        "locked_hint_1": "SEARCH FOR TRACES:",
        "locked_hint_2": "PROBE · DIG · ASK AROUND",
        "coords": "TEMPLE COORDINATES REVEALED:",
        "coords_unknown": "COORDINATES STILL UNKNOWN",
        "stamp_cleared": "EXCAVATION COMPLETE",
        "stamp_opened": "TEMPLE OPENED",
        "closed_title_1": "EXPEDITION", "closed_title_2": "JOURNAL",
    },
}


def ensure() -> None:
    os.makedirs(OUT, exist_ok=True)
    for lang in ("ru", "en"):
        os.makedirs(os.path.join(OUT, lang), exist_ok=True)


def save(im: Image.Image, name: str, lang: str | None = None, name_override: str | None = None) -> None:
    folder = os.path.join(OUT, lang) if lang else OUT
    path = os.path.join(folder, name_override or name)
    im.save(path, optimize=True)


def save_page(im: Image.Image, name: str, lang: str) -> None:
    """Полная страница непрозрачна — храним RGB PNG (меньше размер)."""
    folder = os.path.join(OUT, lang)
    os.makedirs(folder, exist_ok=True)
    im.convert("RGB").save(os.path.join(folder, name), optimize=True)


def save_shared(im: Image.Image, name: str) -> None:
    im.save(os.path.join(OUT, name), optimize=True)


# Нечётные/чётные страницы: 0 — правая (титул), 1 — левая (щуп), 2 — правая (лопатка)...
PAGE_SIDE = {
    "cover.png": "right",
    "tool_field_probe.png": "left",
    "tool_trowel.png": "right",
    "tool_brush.png": "left",
    "tool_survey_goggles.png": "right",
    "barrow": "left",
    "sun": "right",
    "tide": "left",
    "jade": "right",
    "frost": "left",
    "ember": "right",
    "void": "left",
}


def page_paper(dim: bool = False, seed: int = 0, bright: float = 1.0, side: str = "right") -> Image.Image:
    """Лист пергамента: рамка и уголки только с внешнего края, край у корешка чистый."""
    if os.path.isfile(PARCHMENT):
        src = Image.open(PARCHMENT).convert("RGB")
        sw, sh = src.size
        crop_h = int(round(sw * H / W))
        top = max(0, (sh - crop_h) // 2 + (seed % 3 - 1) * 20)
        src = src.crop((0, top, sw, min(sh, top + crop_h)))
        base = src.resize((W, H), Image.LANCZOS).convert("RGBA")
    else:
        base = Image.new("RGBA", (W, H), (231, 211, 172, 255))
    arr = np.asarray(base).astype(np.float32)
    # Без виньетки/затемнения по краям страницы — пергамент ровный по всей площади.
    shade = bright
    if dim:
        shade = shade * 0.78
        arr[..., 0] *= shade * 0.88
        arr[..., 1] *= shade * 0.92
        arr[..., 2] *= shade * 1.0
    else:
        arr[..., 0] *= shade
        arr[..., 1] *= shade * 0.985
        arr[..., 2] *= shade * 0.94
    img = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGBA")
    d = ImageDraw.Draw(img, "RGBA")
    ext = -12 if side == "right" else W + 12
    def frame(inset: int, color, width: int) -> None:
        pts = [(ext, inset), (W - inset, inset), (W - inset, H - inset), (ext, H - inset)] if side == "right" else \
              [(ext, inset), (inset, inset), (inset, H - inset), (ext, H - inset)]
        d.line(pts, fill=color, width=width)
    frame(10, (64, 44, 28, 190), 4)
    frame(15, (176, 131, 68, 175), 2)
    frame(19, (112, 80, 46, 70), 1)
    if side == "right":
        corners = [(W - 23, 23, -1, 1), (W - 23, H - 23, -1, -1)]
        arcs = [(W - 32, 32), (W - 32, H - 32)]
    else:
        corners = [(23, 23, 1, 1), (23, H - 23, 1, -1)]
        arcs = [(32, 32), (32, H - 32)]
    for x, y, sx, sy in corners:
        d.line([(x, y), (x + sx * 26, y)], fill=(168, 124, 62, 220), width=2)
        d.line([(x, y), (x, y + sy * 26)], fill=(168, 124, 62, 220), width=2)
        d.polygon([(x, y - 4), (x + 4, y), (x, y + 4), (x - 4, y)], fill=(168, 124, 62, 220))
    for cx, cy in arcs:
        d.arc([cx - 14, cy - 14, cx + 14, cy + 14], 0, 360, fill=(168, 124, 62, 90), width=1)
    return img


def load_icon(name: str, kind: str = "item", size: int = 128) -> Image.Image:
    if kind == "vanilla":
        path = os.path.join(VANILLA, name + ".png")
    else:
        path = os.path.join(TEX, "item", name + ".png")
    im = Image.open(path).convert("RGBA")
    return im.resize((size, size), Image.NEAREST)


def paste_icon(dst: Image.Image, icon: Image.Image, cx: int, cy: int) -> None:
    x = cx - icon.width // 2
    y = cy - icon.height // 2
    dst.alpha_composite(icon, (x, y))


def frame_box(dst: Image.Image, box: tuple[int, int, int, int], fill=(48, 38, 28, 55), outline=(110, 82, 52, 190)) -> None:
    d = ImageDraw.Draw(dst, "RGBA")
    d.rectangle(box, fill=fill, outline=outline, width=2)
    x0, y0, x1, y1 = box
    d.line([(x0 + 3, y0 + 3), (x1 - 3, y0 + 3)], fill=(188, 150, 88, 90), width=1)


def slot(dst: Image.Image, x: int, y: int, size: int = 48) -> None:
    d = ImageDraw.Draw(dst, "RGBA")
    d.rectangle([x, y, x + size, y + size], fill=(58, 46, 34, 165), outline=(104, 80, 52, 230), width=2)
    d.line([(x + 3, y + size - 3), (x + size - 3, y + size - 3)], fill=(182, 146, 86, 80), width=1)


def draw_compass(d: ImageDraw.ImageDraw, cx: int, cy: int, unit: float, gold, gold_dim, gem) -> None:
    for radius, width, col in ((unit * 1.0, 3, gold), (unit * 0.89, 1, gold_dim), (unit * 0.65, 2, gold), (unit * 0.42, 1, gold_dim)):
        d.ellipse([cx - radius, cy - radius, cx + radius, cy + radius], outline=col, width=width)
    for i in range(16):
        ang = math.radians(i * 22.5)
        r1, r2 = (unit * 0.65, unit * 0.89) if i % 2 == 0 else (unit * 0.84, unit * 0.89)
        d.line([(cx + math.cos(ang) * r1, cy + math.sin(ang) * r1),
                (cx + math.cos(ang) * r2, cy + math.sin(ang) * r2)], fill=col if False else gold, width=2)
    for i in range(8):
        ang = math.radians(i * 45)
        long_r = unit * (0.58 if i % 2 == 0 else 0.35)
        tip = (cx + math.cos(ang) * long_r, cy + math.sin(ang) * long_r)
        left = (cx + math.cos(ang + math.pi / 2) * unit * 0.105, cy + math.sin(ang + math.pi / 2) * unit * 0.105)
        right = (cx + math.cos(ang - math.pi / 2) * unit * 0.105, cy + math.sin(ang - math.pi / 2) * unit * 0.105)
        d.polygon([tip, left, (cx, cy)], fill=(188, 146, 78, 210) if i % 2 == 0 else (110, 82, 44, 190), outline=gold_dim)
        d.polygon([tip, right, (cx, cy)], fill=(92, 68, 38, 190) if i % 2 == 0 else (134, 100, 52, 180), outline=gold_dim)
    r = unit * 0.125
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=gem, outline=gold, width=2)


def make_endpaper_left() -> Image.Image:
    """Форзац на левой стороне разворота (внутри передней обложки)."""
    im = page_paper(seed=6, bright=0.93, side="left")
    d = ImageDraw.Draw(im, "RGBA")
    gold = (150, 110, 58, 130)
    # лёгкий кожаный оттенок у корешка и крупный водяной знак-компас
    draw_compass(d, W // 2, H // 2, 128, gold, (130, 96, 52, 90), (92, 140, 160, 120))
    for y in (60, 380):
        d.line([(70, y), (W - 70, y)], fill=(140, 104, 58, 80), width=2)
    d.polygon([(W // 2, 360), (W // 2 + 8, 370), (W // 2, 380), (W // 2 - 8, 370)], fill=(150, 112, 60, 140))
    return im


def make_endpaper_right() -> Image.Image:
    """Форзац на правой стороне последнего разворота (чистые страницы для заметок)."""
    im = page_paper(seed=8, bright=1.0, side="right")
    d = ImageDraw.Draw(im, "RGBA")
    # тонкие линии для записей ниже компаса-эмблемы (линии не пересекают эмблему)
    for y in range(140, 404, 30):
        d.line([(58, y), (W - 58, y)], fill=(140, 108, 66, 70), width=1)
    draw_compass(d, W - 118, 88, 34, (150, 112, 60, 150), (130, 96, 52, 100), (88, 158, 188, 150))
    return im


def make_book_frame() -> Image.Image:
    """Кожаная обложка раскрытой книги (1400×480 = 2× логических 700×240) с пачкой страниц."""
    fw, fh = 1400, 480
    rng = np.random.default_rng(77)
    grain = rng.normal(0, 6, (fh, fw))
    yy, xx = np.mgrid[0:fh, 0:fw].astype(np.float32)
    nx = (xx / (fw - 1)) * 2 - 1
    ny = (yy / (fh - 1)) * 2 - 1
    edge = np.maximum(np.abs(nx) ** 3, np.abs(ny) ** 3)
    arr = np.zeros((fh, fw, 4), np.float32)
    arr[..., 0] = np.clip(74 - grain + 14 * edge, 0, 255)
    arr[..., 1] = np.clip(47 - grain * 0.7 + 10 * edge, 0, 255)
    arr[..., 2] = np.clip(30 - grain * 0.5 + 8 * edge, 0, 255)
    arr[..., 3] = 255
    leather = Image.fromarray(arr.astype(np.uint8), "RGBA")
    mask = Image.new("L", (fw, fh), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, fw - 1, fh - 1], radius=26, fill=255)
    leather.putalpha(mask)
    d = ImageDraw.Draw(leather, "RGBA")
    gold = (206, 164, 92, 255)
    gold_dim = (154, 116, 62, 255)
    d.rounded_rectangle([5, 5, fw - 6, fh - 6], radius=23, outline=gold, width=3)
    d.rounded_rectangle([11, 11, fw - 12, fh - 12], radius=18, outline=gold_dim, width=1)
    # пачка страниц (видна по краям под разворотом)
    for inset, col in ((14, (64, 44, 26, 255)), (15, (206, 188, 150, 255)), (16, (238, 226, 194, 255)),
                       (17, (214, 196, 158, 255)), (18, (242, 230, 200, 255)), (19, (190, 168, 130, 255))):
        d.rounded_rectangle([inset, inset, fw - 1 - inset, fh - 1 - inset], radius=7, fill=col)
    # тёмная подложка под самими страницами
    d.rectangle([20, 20, fw - 21, fh - 21], fill=(48, 34, 22, 255))
    # уголки-ромбы на коже
    for cx, cy in ((10, 10), (fw - 11, 10), (10, fh - 11), (fw - 11, fh - 11)):
        d.polygon([(cx, cy - 4), (cx + 4, cy), (cx, cy + 4), (cx - 4, cy)], fill=gold)
    return leather


def apply_gutter(im: Image.Image, spine_x: int, y0: int, y1: int, width: int = 46, strength: float = 0.44) -> None:
    """Тень и сгиб у корешка на уже вставленных страницах (in-place, RGB-массив)."""
    arr = np.asarray(im).astype(np.float32).copy()
    h, w = arr.shape[:2]
    for i in range(width):
        t = 1.0 - i / width
        a = strength * (t ** 1.8)
        xl = spine_x - width + i
        xr = spine_x + i
        if 0 <= xl < w:
            arr[y0:y1, xl, :3] *= (1.0 - a)
        if 0 <= xr < w:
            arr[y0:y1, xr, :3] *= (1.0 - a)
    # тёмная линия сгиба и мягкий блик рядом
    if 0 <= spine_x - 2 < w:
        arr[y0:y1, max(0, spine_x - 2):min(w, spine_x + 1), :3] *= 0.55
    if spine_x + 2 < w:
        arr[y0:y1, spine_x + 2:min(w, spine_x + 5), :3] = np.clip(arr[y0:y1, spine_x + 2:min(w, spine_x + 5), :3] * 1.06, 0, 255)
    res = np.clip(arr, 0, 255).astype(np.uint8)
    im.paste(Image.fromarray(res, "RGBA"), (0, 0))


def stamp_on_page(im: Image.Image, stamp: Image.Image) -> Image.Image:
    """Вклеивает готовый штамп по центру колонки описания (410..634), ниже текста: x=430, y=222."""
    st = stamp.resize((184, 60), Image.LANCZOS)
    im.alpha_composite(st, (430, 222))
    return im


def make_open_spread_frame(left_img: Image.Image, right_img: Image.Image, frame_img: Image.Image) -> Image.Image:
    """Финальный кадр раскрытой книги: обложка + два листа + закладка.
    Без затемнения у корешка: страницы стыкуются ровно, без тёмных полос."""
    out = frame_img.copy()
    out.paste(left_img.convert("RGB"), (20, 20))
    out.paste(right_img.convert("RGB"), (700, 20))
    # красная шёлковая закладка из корешка
    ribbon = Image.new("RGBA", out.size, (0, 0, 0, 0))
    rd = ImageDraw.Draw(ribbon, "RGBA")
    rd.polygon([(689, 440), (711, 440), (711, 478), (700, 468), (689, 478)], fill=(156, 44, 42, 255), outline=(82, 20, 20, 255))
    rd.line([(691, 442), (691, 472)], fill=(206, 92, 82, 150), width=2)
    out.alpha_composite(ribbon)
    return out


def make_title_page(lang: str) -> Image.Image:
    """Титульная страница (page 0, правая сторона разворота): пергамент с компасом."""
    ui = UI[lang]
    im = page_paper(seed=3, bright=1.03, side="right")
    d = ImageDraw.Draw(im, "RGBA")
    gold = (168, 124, 62, 220)
    gold_dim = (146, 108, 56, 160)
    glow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow, "RGBA")
    gd.ellipse([110, 60, W - 110, H - 60], fill=(255, 238, 198, 46))
    im.alpha_composite(glow.filter(ImageFilter.GaussianBlur(40)))
    fit_text(im, ui["cover_title_1"], 40, 34, W - 80, 58, 48, 30, INK_TITLE, "center", seed=11)
    fit_text(im, ui["cover_title_2"], 40, 96, W - 80, 44, 30, 20, (112, 74, 38, 255), "center", seed=12)
    # линия с ромбом не касается ни заголовка, ни верхушки компаса
    d.line([(210, 142), (W - 210, 142)], fill=gold, width=2)
    d.polygon([(W // 2, 137), (W // 2 + 6, 142), (W // 2, 147), (W // 2 - 6, 142)], fill=(168, 124, 62, 220))
    draw_compass(d, W // 2, 236, 88, (160, 116, 54, 230), gold_dim, (88, 158, 188, 255))
    # подпись без боковых линий: строки не должны пересекать текст
    fit_text(im, ui["cover_sub"], 60, 348, W - 120, 28, 19, 13, (138, 96, 42, 255), "center", seed=13)
    # тонкий орнамент внизу вместо текста
    d.line([(240, 392), (326, 392)], fill=(150, 112, 60, 150), width=1)
    d.line([(W - 326, 392), (W - 240, 392)], fill=(150, 112, 60, 150), width=1)
    d.polygon([(W // 2, 384), (W // 2 + 8, 392), (W // 2, 400), (W // 2 - 8, 392)], fill=(158, 118, 62, 180))
    return im


def make_closed_cover(lang: str) -> Image.Image:
    """Закрытая кожаная обложка для анимации открытия."""
    ui = UI[lang]
    rng = np.random.default_rng(77)
    grain = rng.normal(0, 6, (H, W))
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    nx = (xx / (W - 1)) * 2 - 1
    ny = (yy / (H - 1)) * 2 - 1
    edge = np.maximum(np.abs(nx) ** 3, np.abs(ny) ** 3)
    arr = np.zeros((H, W, 4), np.float32)
    arr[..., 0] = np.clip(72 - grain + 14 * edge, 0, 255)
    arr[..., 1] = np.clip(46 - grain * 0.7 + 10 * edge, 0, 255)
    arr[..., 2] = np.clip(30 - grain * 0.5 + 8 * edge, 0, 255)
    arr[..., 3] = 255
    im = Image.fromarray(arr.astype(np.uint8), "RGBA")
    d = ImageDraw.Draw(im, "RGBA")
    gold = (204, 160, 86, 255)
    gold_dim = (150, 112, 58, 255)
    # корешок слева
    d.rectangle([0, 0, 44, H], fill=(44, 28, 18, 255))
    d.line([(44, 0), (44, H)], fill=(24, 14, 9, 255), width=4)
    d.line([(46, 0), (46, H)], fill=(96, 66, 40, 140), width=2)
    for y in (58, 166, 274, 382):
        d.rectangle([0, y - 8, 42, y + 8], fill=(58, 38, 24, 255), outline=(120, 86, 48, 160))
        d.line([(2, y - 7), (40, y - 7)], fill=(148, 108, 62, 90), width=1)
    # рамка
    d.rectangle([72, 24, W - 26, H - 24], outline=gold, width=3)
    d.rectangle([82, 34, W - 36, H - 34], outline=gold_dim, width=1)
    for x, y, sx, sy in ((80, 32, 1, 1), (W - 34, 32, -1, 1), (80, H - 32, 1, -1), (W - 34, H - 32, -1, -1)):
        d.arc([x - 26, y - 26, x + 26, y + 26], 0, 360, fill=gold, width=2)
        d.line([(x, y), (x + sx * 44, y)], fill=gold, width=2)
        d.line([(x, y), (x, y + sy * 44)], fill=gold, width=2)
        d.polygon([(x + sx * 46, y), (x + sx * 52, y + 4), (x + sx * 46, y + 8), (x + sx * 40, y + 4)], fill=gold_dim)
    cx, cy = 360, 232
    draw_compass(d, cx, cy, 84, gold, gold_dim, (88, 160, 190, 255))
    fit_text(im, ui["closed_title_1"], 60, 48, W - 120, 52, 42 if lang == "ru" else 38, 26, (236, 208, 150, 255), "center", seed=111)
    fit_text(im, ui["closed_title_2"], 60, 104, W - 120, 40, 26 if lang == "ru" else 28, 18, (222, 186, 124, 255), "center", seed=112)
    # нижняя строка
    fit_text(im, "ANTIQUARIUM", 70, 344, W - 120, 24, 16, 11, (186, 150, 92, 230), "center", seed=113)
    # вертикальный блик у корешка
    hi = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    hd = ImageDraw.Draw(hi, "RGBA")
    hd.rectangle([48, 0, 74, H], fill=(255, 220, 150, 26))
    im.alpha_composite(hi)
    return im


# Геометрия раскрытой книги в текстуре 2×: canvas 1400×480, страницы 680×440,
# область страниц (20,20)-(1380,460), корешок x=700.
SPREAD_TW, SPREAD_TH = 1400, 480
PAGE_X0 = 20
PAGE_Y0 = 20
SPINE_FINAL = 700
SPINE_START = 360


def render_leaf_py(base: Image.Image, spine_x: int, y0: int, phi: float,
                   front_img: Image.Image, back_img: Image.Image, page_w: int = 680, page_h: int = 440) -> None:
    """Рисует вращающийся вокруг корешка лист (перед = правая страница, зад = левая) на base (RGBA)."""
    sinp = math.sin(phi)
    cosp = math.cos(phi)
    front_visible = phi < math.pi / 2
    if sinp < 0.02:
        if cosp >= 0:
            base.alpha_composite(front_img.convert("RGBA"), (int(spine_x), y0))
        else:
            base.alpha_composite(back_img.convert("RGBA"), (int(spine_x - page_w), y0))
        return
    img = front_img if front_visible else back_img
    img = img.convert("RGBA")
    strips = 40
    src_w = page_w // strips  # 17
    bend = 0.18 * sinp
    xs = [0.0] * (strips + 1)
    acc = 0.0
    for k in range(strips + 1):
        s = k / strips
        if k > 0:
            sm = (k - 0.5) / strips
            local = phi + bend * math.sin(math.pi * sm)
            acc += math.cos(local) * (page_w / strips)
        xs[k] = acc
    for k in range(strips):
        x1f = spine_x + xs[k]
        x2f = spine_x + xs[k + 1]
        x1 = int(round(min(x1f, x2f)))
        x2 = int(round(max(x1f, x2f)))
        dw = x2 - x1
        if dw <= 0:
            continue
        sm = (k + 0.5) / strips
        local = phi + bend * math.sin(math.pi * sm)
        if front_visible:
            base_b = 0.52 + 0.48 * max(-0.2, math.cos(local))
            u0 = k * src_w
        else:
            base_b = 0.52 + 0.48 * max(-0.2, -math.cos(local))
            u0 = page_w - (k + 1) * src_w
        spec = 0.24 * sinp * max(0.0, min(1.0, (sm - 0.68) / 0.32))
        spine_shade = 1.0 - 0.30 * sinp * (1.0 - max(0.0, min(1.0, sm / 0.40)))
        f = max(0.18, min(1.08, base_b * spine_shade + spec))
        strip = img.crop((u0, 0, u0 + src_w, page_h)).resize((dw, page_h), Image.BILINEAR)
        arr = np.asarray(strip).astype(np.float32)
        arr[..., :3] *= min(1.0, f) if f <= 1.0 else 1.0
        if f > 1.0:
            arr[..., :3] = np.clip(arr[..., :3] + (f - 1.0) * 90, 0, 255)
        strip = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGBA")
        dy = int(round(-12.0 * sinp * math.sin(math.pi * sm)))
        base.paste(strip, (x1, y0 + dy), strip)
    # тень у корешка и блик на кромке листа
    offset = Image.new("RGBA", base.size, (0, 0, 0, 0))
    od = ImageDraw.Draw(offset, "RGBA")
    shadow_w = 30
    for i in range(shadow_w):
        t = 1.0 - i / shadow_w
        a = int(130 * sinp * (t ** 1.6))
        if front_visible:
            x = int(spine_x + i)
        else:
            x = int(spine_x - 1 - i)
        if 0 <= x < base.width:
            od.line([(x, y0), (x, y0 + page_h - 1)], fill=(24, 14, 8, a))
    base.alpha_composite(offset)
    free_x = int(round(spine_x + xs[strips]))
    edge_alpha = int(min(190, 150 * sinp))
    ed = ImageDraw.Draw(base, "RGBA")
    if front_visible and free_x > 8:
        ed.rectangle([free_x - 3, y0 + 4, free_x - 1, y0 + page_h - 6], fill=(250, 228, 176, edge_alpha))
    elif not front_visible and free_x < base.width - 8:
        ed.rectangle([free_x + 1, y0 + 4, free_x + 3, y0 + page_h - 6], fill=(250, 228, 176, edge_alpha))


def shaded_page(img: Image.Image, brightness: float) -> Image.Image:
    arr = np.asarray(img.convert("RGB")).astype(np.float32) * brightness
    rgb = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGB")
    return rgb.convert("RGBA")


OPEN_FRAMES = 24
OPEN_COLS = 6
OPEN_ROWS = 4


def make_opening_frames(lang: str, title_page: Image.Image, endpaper_left: Image.Image, book_frame: Image.Image) -> None:
    """24 кадра раскрытия книги (сетка 6×4, кадр 1400×480 = 2× раскрытого разворота 700×240).
    24 кадра за 16 тиков (0.8 с) дают ~30 fps вместо прежних 16 кадров за 2 с (~8 fps)."""
    frames = OPEN_FRAMES
    cols, rows = OPEN_COLS, OPEN_ROWS
    sheet = Image.new("RGBA", (SPREAD_TW * cols, SPREAD_TH * rows), (0, 0, 0, 0))
    closed = make_closed_cover(lang)
    final = make_open_spread_frame(endpaper_left, title_page, book_frame)

    def smooth(t: float) -> float:
        t = max(0.0, min(1.0, t))
        return t * t * (3 - 2 * t)

    for f in range(frames):
        if f == frames - 1:
            frame = final
        else:
            p = f / (frames - 1)
            open_raw = max(0.0, min(1.0, (p - 0.03) / 0.68))
            e = smooth(open_raw)
            settle = smooth(max(0.0, min(1.0, (p - 0.72) / 0.28)))
            spine_x = int(round(SPINE_START + (SPINE_FINAL - SPINE_START) * e))
            phi = e * math.pi

            # мягкое тёплое свечение позади книги
            frame = Image.new("RGBA", (SPREAD_TW, SPREAD_TH), (0, 0, 0, 0))
            glow = Image.new("RGBA", (SPREAD_TW, SPREAD_TH), (0, 0, 0, 0))
            gd = ImageDraw.Draw(glow, "RGBA")
            gd.rounded_rectangle([150, 34, SPREAD_TW - 150, SPREAD_TH - 34], radius=40, fill=(255, 220, 150, int(34 + 50 * e)))
            frame.alpha_composite(glow.filter(ImageFilter.GaussianBlur(34)))

            base = Image.new("RGBA", (SPREAD_TW, SPREAD_TH), (0, 0, 0, 0))
            # страница под обложкой (титул справа), чуть темнее в начале
            bright = 0.80 + 0.20 * e
            title_under = shaded_page(title_page, bright)
            base.paste(title_under, (spine_x, PAGE_Y0))
            if open_raw <= 0.0001:
                base.alpha_composite(closed, (spine_x, PAGE_Y0))
            else:
                render_leaf_py(base, spine_x, PAGE_Y0, phi, closed, endpaper_left)
                # тень от листа на открытой странице справа/слева
                if phi < math.pi / 2:
                    sw = int(36 * math.sin(phi) + 6)
                    sh = Image.new("RGBA", (SPREAD_TW, SPREAD_TH), (0, 0, 0, 0))
                    sd = ImageDraw.Draw(sh, "RGBA")
                    for i in range(sw):
                        a = int(90 * math.sin(phi) * (1 - i / sw))
                        sd.line([(spine_x + i, PAGE_Y0), (spine_x + i, PAGE_Y0 + 440)], fill=(20, 12, 8, a))
                    base.alpha_composite(sh)
            if settle > 0.001:
                base = Image.blend(base, final, settle)
            frame.alpha_composite(base)

            # искры-пылинки во время раскрытия
            rng = np.random.default_rng(900 + f)
            spark_env = math.sin(math.pi * open_raw) if 0 < open_raw < 1 else 0.0
            fd = ImageDraw.Draw(frame, "RGBA")
            for _ in range(int(34 * spark_env)):
                sx = int(rng.uniform(90, SPREAD_TW - 90))
                sy = int(rng.uniform(40, SPREAD_TH - 40))
                r = int(rng.uniform(1, 4))
                a = int(rng.uniform(70, 190) * spark_env)
                fd.ellipse([sx - r, sy - r, sx + r, sy + r], fill=(255, 228, 168, a))
            wave = math.sin(math.pi * max(0.0, min(1.0, (p - 0.76) / 0.24)))
            if wave > 0.02:
                glow2 = Image.new("RGBA", (SPREAD_TW, SPREAD_TH), (0, 0, 0, 0))
                ImageDraw.Draw(glow2, "RGBA").rectangle([20, 20, SPREAD_TW - 20, SPREAD_TH - 20], fill=(255, 232, 180, int(46 * wave)))
                frame.alpha_composite(glow2)
        sheet.alpha_composite(frame, ((f % cols) * SPREAD_TW, (f // cols) * SPREAD_TH))
    save(sheet, "open.png", lang)


def _silhouette(im: Image.Image, color) -> Image.Image:
    alpha = im.getchannel("A").point(lambda a: 255 if a > 0 else 0)
    solid = Image.new("RGBA", im.size, color)
    solid.putalpha(alpha)
    return solid


def iso_cube(kind: str, size: int = 150, silhouette_color=None) -> Image.Image:
    info = KIND_INFO[kind]
    block = info["core"]
    side = Image.open(os.path.join(TEX, "block", block + "_ready_side.png")).convert("RGBA").resize((128, 128), Image.NEAREST)
    top = Image.open(os.path.join(TEX, "block", block + "_ready_top.png")).convert("RGBA").resize((128, 128), Image.NEAREST)
    if silhouette_color is not None:
        base = silhouette_color[:3]
        a = silhouette_color[3] if len(silhouette_color) > 3 else 255
        top = _silhouette(top, (min(255, base[0] + 34), min(255, base[1] + 38), min(255, base[2] + 44), a))
        side_left = _silhouette(side, (base[0], base[1], base[2], a))
        side_right = _silhouette(side, (max(0, base[0] - 16), max(0, base[1] - 16), max(0, base[2] - 14), a))
    else:
        side_left = side_right = side
    out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    cx, cy = size / 2, size / 2
    dx = size * 0.46
    dy = size * 0.23
    h = size * 0.52
    top_quad = [(cx, cy - h * 0.5 - dy), (cx + dx, cy - h * 0.5), (cx, cy - h * 0.5 + dy), (cx - dx, cy - h * 0.5)]
    left_quad = [(cx - dx, cy - h * 0.5), (cx, cy - h * 0.5 + dy), (cx, cy - h * 0.5 + dy + h), (cx - dx, cy - h * 0.5 + h)]
    right_quad = [(cx, cy - h * 0.5 + dy), (cx + dx, cy - h * 0.5), (cx + dx, cy - h * 0.5 + h), (cx, cy - h * 0.5 + dy + h)]
    out.alpha_composite(warp_face(top, out.size, top_quad))
    out.alpha_composite(warp_face(side_left, out.size, left_quad))
    out.alpha_composite(warp_face(side_right, out.size, right_quad))
    return out


def _perspective_coeffs(dst_quad, src_quad):
    a = []
    b = []
    for (x, y), (u, v) in zip(dst_quad, src_quad):
        a.append([x, y, 1, 0, 0, 0, -u * x, -u * y])
        b.append(u)
        a.append([0, 0, 0, x, y, 1, -v * x, -v * y])
        b.append(v)
    coeffs = np.linalg.solve(np.array(a, dtype=np.float64), np.array(b, dtype=np.float64))
    return tuple(coeffs.tolist())


def warp_face(tex: Image.Image, out_size: tuple[int, int], quad) -> Image.Image:
    tw, th = tex.size
    src_quad = [(0, 0), (tw, 0), (tw, th), (0, th)]
    dst = [quad[0], quad[1], quad[2], quad[3]]
    coeffs = _perspective_coeffs(dst, src_quad)
    warped = tex.transform(out_size, Image.PERSPECTIVE, coeffs, Image.BICUBIC)
    mask = Image.new("L", out_size, 0)
    ImageDraw.Draw(mask).polygon(dst, fill=255)
    warped.putalpha(Image.composite(warped.getchannel("A"), Image.new("L", out_size, 0), mask))
    return warped


def make_tool_page(tool: dict, lang: str, side: str) -> Image.Image:
    ui = UI[lang]
    text = tool[lang]
    im = page_paper(seed=abs(hash(tool["file"])) % 5, side=side)
    fit_text(im, text["title"], 60, 24, W - 120, 44, 32, 20, INK_TITLE, "center", seed=21)
    d = ImageDraw.Draw(im, "RGBA")
    d.line([(60, 78), (W - 60, 78)], fill=(140, 104, 58, 150), width=2)

    # иллюстрация слева
    frame_box(im, (120, 88, 284, 246))
    paste_icon(im, load_icon(tool["item"], "item", 112), 202, 167)

    # рецепт справа
    recipe = tool["recipe"]
    cols = max(len(row) for row in recipe)
    rows = len(recipe)
    cell, gap = 38, 4
    rx, ry = 330, 116
    grid_w = cols * (cell + gap) - gap
    grid_h = rows * (cell + gap) - gap
    label = ui["shapeless"] if tool["shapeless"] else ui["recipe"]
    draw_text(im, label, rx, 84, 17, INK_GOLD, seed=51)
    for r, row in enumerate(recipe):
        for c, cell_item in enumerate(row):
            sx = rx + c * (cell + gap)
            sy = ry + r * (cell + gap)
            slot(im, sx, sy, cell)
            if cell_item is not None:
                name, kind = cell_item
                paste_icon(im, load_icon(name, kind, 28), sx + cell // 2, sy + cell // 2)
    ax = rx + grid_w + 10
    ay = ry + grid_h // 2
    d.line([(ax, ay), (ax + 18, ay)], fill=INK_GOLD, width=3)
    d.polygon([(ax + 18, ay - 6), (ax + 28, ay), (ax + 18, ay + 6)], fill=INK_GOLD)
    result_x = rx + grid_w + 48
    result_y = ry + (grid_h - cell) // 2
    slot(im, result_x, result_y, cell)
    paste_icon(im, load_icon(tool["item"], "item", 28), result_x + cell // 2, result_y + cell // 2)
    draw_text(im, ui["result"], result_x - 8, result_y + cell + 8, 15, INK_GOLD, max_width=cell + 16, align="center", seed=53)

    # история
    d.line([(48, 254), (W - 48, 254)], fill=(140, 104, 58, 110), width=1)
    fit_text(im, text["story"], 48, 266, W - 96, 138, 16.5, 11.5, INK, "left", 1.3, seed=31)
    return im


def make_temple_page(kind: str, locked: bool, lang: str, stamp_kind: str | None = None) -> Image.Image:
    info = KIND_INFO[kind]
    text = info[lang]
    ui = UI[lang]
    im = page_paper(dim=locked, seed=hash(kind) % 5, side=PAGE_SIDE[kind])
    d = ImageDraw.Draw(im, "RGBA")
    if locked:
        fit_text(im, ui["locked_title"], 40, 26, W - 80, 46, 34, 22, (60, 64, 82, 235), "center", seed=22)
        d.line([(60, 80), (W - 60, 80)], fill=(96, 100, 122, 140), width=2)
        cube = iso_cube(kind, 178, silhouette_color=(52, 58, 80, 215))
        paste_icon(im, cube, 170, 190)
        draw_text(im, "?", 386, 82, 82, (86, 100, 122, 200), seed=71)
        fit_text(im, ui["locked_line"], 304, 184, 336, 58, 20, 13, (64, 68, 88, 235), "center", 1.22, seed=23)
        fit_text(im, ui["locked_hint_1"], 304, 252, 336, 18, 13.5, 10, (96, 102, 120, 220), "center", seed=24)
        fit_text(im, ui["locked_hint_2"], 304, 271, 336, 19, 16.5, 10, (82, 86, 106, 230), "center", seed=25)
        return im

    fit_text(im, text["title"], 40, 24, W - 80, 46, 32, 20, INK_TITLE, "center", seed=25)
    d.line([(60, 78), (W - 60, 78)], fill=(140, 104, 58, 150), width=2)
    # слева ядро
    frame_box(im, (36, 88, 236, 282))
    paste_icon(im, iso_cube(kind, 158), 136, 185)
    # посередине награда
    frame_box(im, (248, 88, 396, 282))
    paste_icon(im, load_icon(info["reward"], "item", 104), 322, 158)
    fit_text(im, text["reward_name"], 254, 216, 136, 58, 15, 10, INK_GOLD, "center", 1.2, seed=26)
    # справа описание; запас по высоте оставляет зазор до штампа (он вклеивается с y=222)
    fit_text(im, text["desc"], 410, 92, 224, 118, 18, 12, INK, "left", 1.28, seed=27)
    d.line([(54, 294), (W - 54, 294)], fill=(140, 104, 58, 110), width=1)
    if stamp_kind in ("cleared", "opened"):
        color = (132, 42, 36, 232) if stamp_kind == "cleared" else (142, 100, 36, 242)
        stamp_on_page(im, make_stamp(ui["stamp_" + stamp_kind], color))
    return im


def make_hint_strip(kind: str, level: int, lang: str) -> Image.Image:
    w, h = 604, 66
    strip = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(strip, "RGBA")
    pts = [(6, 8), (w - 12, 5), (w - 4, 22), (w - 14, 38), (w - 6, 58), (w - 22, 62), (w - 36, 56),
           (18, 62), (4, 48), (12, 30), (2, 18)]
    d.polygon(pts, fill=(240, 225, 192, 238), outline=(112, 82, 48, 225))
    d.line(pts + [pts[0]], fill=(112, 82, 48, 225), width=2)
    d.polygon([(22, h // 2 - 13), (35, h // 2), (22, h // 2 + 13), (9, h // 2)], fill=(64, 148, 170, 235))
    text = KIND_INFO[kind][lang]["hints"][level - 1] if level <= 4 else UI[lang]["coords"]
    fit_text(strip, text, 58, 8, w - 94, 48, 18.5, 11.5, (52, 44, 40, 255), "left", 1.24, seed=81 + level, valign="center")
    return strip


def make_stamp(text: str, color) -> Image.Image:
    """Штамп фиксированного размера 280×62 (после поворота — одна и та же картинка по габаритам)."""
    w, h = 280, 62
    im = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(im, "RGBA")
    d.rounded_rectangle([4, 4, w - 5, h - 5], radius=6, outline=color, width=3)
    d.rounded_rectangle([10, 10, w - 11, h - 11], radius=3, outline=color, width=1)
    # одна строка: кегль 17 гарантированно вмещает «РАСКОПКИ ЗАВЕРШЕНЫ» и «EXCAVATION COMPLETE» в 240 px
    fit_text(im, text, 20, 12, w - 40, 38, 17, 11, color, "center", 1.1, seed=91, valign="center")
    rot = im.rotate(-6, expand=True, resample=Image.BICUBIC)
    return rot


def make_nav(direction: str) -> Image.Image:
    im = Image.new("RGBA", (54, 44), (0, 0, 0, 0))
    d = ImageDraw.Draw(im, "RGBA")
    d.rounded_rectangle([2, 4, 51, 39], radius=9, fill=(62, 42, 26, 235), outline=(196, 150, 82, 245), width=2)
    d.rounded_rectangle([5, 7, 48, 36], radius=6, outline=(120, 90, 52, 120), width=1)
    if direction == "left":
        pts = [(34, 10), (16, 22), (34, 34), (34, 28), (24, 22), (34, 16)]
    else:
        pts = [(20, 10), (38, 22), (20, 34), (20, 28), (30, 22), (20, 16)]
    d.polygon(pts, fill=(236, 206, 140, 255))
    return im


def make_hint_unknown(lang: str) -> Image.Image:
    unknown = Image.new("RGBA", (604, 66), (0, 0, 0, 0))
    d = ImageDraw.Draw(unknown, "RGBA")
    d.rounded_rectangle([4, 6, 599, 60], radius=9, fill=(56, 58, 76, 224), outline=(124, 136, 160, 240), width=2)
    d.polygon([(22, 33 - 13), (35, 33), (22, 33 + 13), (9, 33)], fill=(104, 116, 140, 240))
    fit_text(unknown, UI[lang]["coords_unknown"], 58, 9, 514, 46, 20, 12, (214, 222, 240, 255), "left", 1.2, seed=131, valign="center")
    return unknown


def main() -> None:
    ensure()
    for lang in ("ru", "en"):
        folder = os.path.join(OUT, lang)
        os.makedirs(folder, exist_ok=True)
        for old in os.listdir(folder):
            if old.endswith(".png"):
                os.remove(os.path.join(folder, old))
    endpaper_left = make_endpaper_left()
    endpaper_right = make_endpaper_right()
    book_frame = make_book_frame()
    for lang in ("ru", "en"):
        # общие для языков форзацы и обложка книги
        save_page(endpaper_left, "endpaper_left.png", lang)
        save_page(endpaper_right, "endpaper_right.png", lang)
        title_page = make_title_page(lang)
        save_page(title_page, "cover.png", lang)
        make_opening_frames(lang, title_page, endpaper_left, book_frame)
        for tool in TOOL_PAGES:
            save_page(make_tool_page(tool, lang, PAGE_SIDE[tool["file"]]), tool["file"], lang)
        for kind in KINDS:
            save_page(make_temple_page(kind, True, lang), f"temple_{kind}_locked.png", lang)
            save_page(make_temple_page(kind, False, lang), f"temple_{kind}.png", lang)
            save_page(make_temple_page(kind, False, lang, "cleared"), f"temple_{kind}_cleared.png", lang)
            save_page(make_temple_page(kind, False, lang, "opened"), f"temple_{kind}_opened.png", lang)
            for level in range(1, 6):
                save(make_hint_strip(kind, level, lang), f"hint_{kind}_{level}.png", lang)
        save(make_hint_unknown(lang), "hint_unknown.png", lang)
    save_shared(book_frame, "book_frame.png")
    save_shared(make_nav("left"), "nav_left.png")
    save_shared(make_nav("right"), "nav_right.png")
    draw_glyph_atlas(os.path.join(OUT, "digits.png"))
    print("journal assets regenerated (ru + en, spread pages + endpapers + book_frame), digits atlas saved")


if __name__ == "__main__":
    main()
