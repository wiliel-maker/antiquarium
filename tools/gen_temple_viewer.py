"""Собирает data.js для веб-просмотрщика храмов из JSON-шаблонов (small/medium/large)."""
import json
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
STRUCT = os.path.join(ROOT, "src", "main", "resources", "data", "antiquarium", "structure")
OUT = os.path.join(ROOT, "web", "temple-viewer", "data.js")
TEXTURE_MAP_PATH = os.path.join(ROOT, "web", "temple-viewer", "texture_map.json")
TEXTURE_MAP = {}
if os.path.isfile(TEXTURE_MAP_PATH):
    with open(TEXTURE_MAP_PATH, encoding="utf-8") as _f:
        TEXTURE_MAP = json.load(_f)

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_temple_templates as temple_gen  # noqa: E402

KINDS = ["barrow", "sun", "tide", "jade", "frost", "ember", "void"]
VARIANTS = (("small", "", "Малая"), ("medium", "_medium", "Средняя"), ("large", "_large", "Большая"))

META = {
    "barrow": {
        "title": "Курган",
        "biome": "Верхний мир · равнины, леса, тайга",
        "idea": "Погребальный реликварий: сланцевое основание, костяной пол, угловые колонны, дубовые и железные ниши и ступенчатый свод с окулюсом над ядром.",
        "shape": ("ring", "Кольцо"),
    },
    "sun": {
        "title": "Солнечный храм",
        "biome": "Пустыни и бэдленды",
        "idea": "Песчаниковый зиккурат: красный песчаник в фундаменте, золотые солнечные диски на стенах и ступенчатая терракотовая крыша с золотой вершиной.",
        "shape": ("cross", "Крест"),
    },
    "tide": {
        "title": "Приливный храм",
        "biome": "Океан",
        "idea": "Призмариновая усыпальница с кварцевой отделкой, колоннадой, морскими фонарями, лазуритовыми вставками и волновым гребнем на крыше.",
        "shape": ("long", "Вытянутое 3×5"),
    },
    "jade": {
        "title": "Нефритовый алтарь",
        "biome": "Джунгли",
        "idea": "Замшелый каменный алтарь с окисленной медью, изумрудными акцентами, мшистыми карнизами и окулюсом в ступенчатой крыше.",
        "shape": ("roofed", "Кольцо с крышей"),
    },
    "frost": {
        "title": "Морозная гробница",
        "biome": "Снежные и ледяные биомы",
        "idea": "Сланцевое основание, костяные ниши, ледяные пилястры, синий лёд и снежный саркофаг-навершие над камерой.",
        "shape": ("diamond", "Ромб со шпилем"),
    },
    "ember": {
        "title": "Пепельный алтарь",
        "biome": "Нижний мир",
        "idea": "Базальтово-чернокаменный плинт с золочёными нишами, светокамнем, грибосветом и ступенчатой огненной короной-алтарём.",
        "shape": ("tiered", "Двухъярусное кольцо"),
    },
    "void": {
        "title": "Храм пустоты",
        "biome": "Край",
        "idea": "Энд-каменный реликварий с пурпуром, обсидианом, плачущим обсидианом и аметистовым «оком» в ступенчатой крыше.",
        "shape": ("pyramid", "Ступенчатая пирамида"),
    },
}

NAMES = {
    "stone_bricks": "Каменный кирпич",
    "mossy_stone_bricks": "Замшелый каменный кирпич",
    "cracked_stone_bricks": "Трещиноватый каменный кирпич",
    "chiseled_stone_bricks": "Резной каменный кирпич",
    "cobblestone": "Булыжник",
    "bone_block": "Костяной блок",
    "dark_oak_planks": "Доски тёмного дуба",
    "iron_block": "Железный блок",
    "deepslate_bricks": "Глубинносланцевый кирпич",
    "polished_deepslate": "Полированный глубинный сланец",
    "deepslate_tiles": "Глубинносланцевая плитка",
    "gravel": "Гравий",
    "sandstone": "Песчаник",
    "cut_sandstone": "Тёсаный песчаник",
    "chiseled_sandstone": "Резной песчаник",
    "smooth_sandstone": "Гладкий песчаник",
    "red_sandstone": "Красный песчаник",
    "chiseled_red_sandstone": "Резной красный песчаник",
    "orange_terracotta": "Оранжевая терракота",
    "yellow_terracotta": "Жёлтая терракота",
    "gold_block": "Золотой блок",
    "prismarine_bricks": "Призмариновый кирпич",
    "quartz_block": "Кварцевый блок",
    "prismarine": "Призмарин",
    "chiseled_quartz_block": "Резной кварцевый блок",
    "dark_prismarine": "Тёмный призмарин",
    "smooth_quartz": "Гладкий кварц",
    "sea_lantern": "Морской фонарь",
    "lapis_block": "Блок лазурита",
    "dead_tube_coral_block": "Мёртвый трубчатый коралл",
    "dead_brain_coral_block": "Мёртвый мозговой коралл",
    "light_blue_terracotta": "Голубая терракота",
    "cyan_terracotta": "Бирюзовая терракота",
    "mossy_cobblestone": "Замшелый булыжник",
    "moss_block": "Блок мха",
    "emerald_block": "Изумрудный блок",
    "oxidized_copper": "Окисленная медь",
    "oxidized_cut_copper": "Окисленная тёсаная медь",
    "blue_ice": "Синий лёд",
    "packed_ice": "Плотный лёд",
    "snow_block": "Снежный блок",
    "calcite": "Кальцит",
    "basalt": "Базальт",
    "blackstone": "Чернокамень",
    "polished_blackstone": "Полированный чернокамень",
    "polished_blackstone_bricks": "Кирпич из полированного чернокамня",
    "chiseled_polished_blackstone": "Резной полированный чернокамень",
    "cracked_polished_blackstone_bricks": "Трещиноватый кирпич из чернокамня",
    "gilded_blackstone": "Золочёный чернокамень",
    "nether_bricks": "Незерский кирпич",
    "red_nether_bricks": "Красный незерский кирпич",
    "shroomlight": "Грибосвет",
    "glowstone": "Светокамень",
    "end_stone_bricks": "Кирпич из энд-камня",
    "purpur_block": "Пурпуровый блок",
    "purpur_pillar": "Пурпуровая колонна",
    "obsidian": "Обсидиан",
    "crying_obsidian": "Плачущий обсидиан",
    "amethyst_block": "Блок аметиста",
}

COLORS = {
    "stone_bricks": [138, 138, 132], "mossy_stone_bricks": [123, 139, 98],
    "cracked_stone_bricks": [127, 127, 120], "chiseled_stone_bricks": [154, 149, 136],
    "cobblestone": [127, 127, 122], "bone_block": [230, 220, 192],
    "dark_oak_planks": [74, 51, 32], "iron_block": [216, 216, 216],
    "deepslate_bricks": [74, 78, 85], "polished_deepslate": [85, 90, 99],
    "deepslate_tiles": [63, 67, 73], "gravel": [138, 133, 128],
    "sandstone": [224, 210, 168], "cut_sandstone": [216, 200, 152],
    "chiseled_sandstone": [232, 216, 164], "smooth_sandstone": [234, 223, 191],
    "red_sandstone": [179, 100, 63], "chiseled_red_sandstone": [192, 114, 72],
    "orange_terracotta": [184, 90, 42], "yellow_terracotta": [201, 161, 58],
    "gold_block": [242, 201, 76], "prismarine_bricks": [95, 169, 153],
    "quartz_block": [236, 233, 222], "prismarine": [106, 168, 155],
    "chiseled_quartz_block": [228, 222, 207], "dark_prismarine": [47, 90, 82],
    "smooth_quartz": [239, 234, 222], "sea_lantern": [200, 240, 232],
    "lapis_block": [42, 79, 181], "dead_tube_coral_block": [168, 168, 154],
    "dead_brain_coral_block": [160, 150, 150], "light_blue_terracotta": [120, 160, 190],
    "cyan_terracotta": [86, 130, 140], "mossy_cobblestone": [111, 128, 96],
    "moss_block": [93, 138, 53], "emerald_block": [46, 204, 113],
    "oxidized_copper": [79, 154, 138], "oxidized_cut_copper": [87, 159, 144],
    "blue_ice": [116, 185, 255], "packed_ice": [167, 216, 245],
    "snow_block": [242, 247, 251], "calcite": [220, 220, 208],
    "basalt": [75, 75, 85], "blackstone": [43, 39, 48],
    "polished_blackstone": [57, 53, 64], "polished_blackstone_bricks": [53, 49, 60],
    "chiseled_polished_blackstone": [68, 64, 76],
    "cracked_polished_blackstone_bricks": [48, 44, 53],
    "gilded_blackstone": [79, 63, 42], "nether_bricks": [58, 27, 30],
    "red_nether_bricks": [110, 31, 34], "shroomlight": [242, 160, 61],
    "glowstone": [244, 207, 106], "end_stone_bricks": [216, 220, 160],
    "purpur_block": [169, 123, 184], "purpur_pillar": [181, 138, 196],
    "obsidian": [28, 20, 43], "crying_obsidian": [75, 42, 138],
    "amethyst_block": [139, 107, 196],
}


def ring3(y):
    return [[dx, y, dz] for dx in range(-1, 2) for dz in range(-1, 2) if dx or dz]


def shape_offsets(shape):
    if shape == "ring":
        return ring3(0) + [[0, 1, 0]]
    if shape == "cross":
        return ring3(0) + [[-2, 0, 0], [2, 0, 0], [0, 0, -2], [0, 0, 2], [0, 1, 0]]
    if shape == "long":
        pts = [[dx, 0, dz] for dx in range(-1, 2) for dz in range(-2, 3) if dx or dz]
        return pts + [[0, 1, -1], [0, 1, 0], [0, 1, 1]]
    if shape == "roofed":
        return ring3(0) + [[-1, 1, -1], [1, 1, -1], [-1, 1, 1], [1, 1, 1], [0, 1, 0]]
    if shape == "diamond":
        pts = [[dx, 0, dz] for dx in range(-2, 3) for dz in range(-2, 3)
               if abs(dx) + abs(dz) in (1, 2)]
        return pts + [[0, 1, 0], [0, 2, 0]]
    if shape == "tiered":
        return ring3(0) + ring3(1) + [[0, 2, 0]]
    if shape == "pyramid":
        pts = [[dx, 0, dz] for dx in range(-2, 3) for dz in range(-2, 3)
               if abs(dx) == 2 or abs(dz) == 2]
        return pts + ring3(1) + [[0, 2, 0]]
    raise ValueError(shape)


def main():
    kinds = []
    total_blocks = 0
    used_blocks = set()
    variant_count = 0
    textured = 0
    for index, kind in enumerate(KINDS, 1):
        meta = META[kind]
        shape_name, shape_title = meta["shape"]
        offsets = shape_offsets(shape_name)
        shape = {"name": shape_name, "title": shape_title, "offsets": offsets}
        variants = []
        for v_idx, (variant, suffix, label) in enumerate(VARIANTS):
            with open(os.path.join(STRUCT, kind + suffix + ".json"), encoding="utf-8") as f:
                data = json.load(f)
            palette = []
            total = 0
            for sym, block_id in data["palette"].items():
                short = block_id.split(":", 1)[1]
                count = sum(row.count(sym) for layer in data["layers"] for row in layer)
                total += count
                if count == 0:
                    continue
                used_blocks.add(short)
                entry = {
                    "sym": sym,
                    "id": block_id,
                    "short": short,
                    "name": NAMES.get(short, short),
                    "color": COLORS.get(short, [200, 200, 200]),
                    "textures": TEXTURE_MAP.get(short, {}).get("textures", {}),
                    "count": count,
                }
                if entry["textures"]:
                    textured += 1
                palette.append(entry)
            palette.sort(key=lambda item: (-item["count"], item["name"]))
            layer_counts = [sum(1 for row in layer for ch in row if ch in data["palette"])
                            for layer in data["layers"]]
            ruin = data.get("ruin", {"outer_chance": 0.24, "inner_chance": 0.08})
            classes = temple_gen.classify_damage(data["layers"], data["palette"], data["anchor"])
            ext = sum(1 for v in classes.values() if v == 1)
            inner = sum(1 for v in classes.values() if v == 2)
            expected = total - ext * ruin["outer_chance"] - inner * ruin["inner_chance"]
            variants.append({
                "id": variant,
                "label": label,
                "variantIndex": v_idx,
                "width": data["width"],
                "height": data["height"],
                "length": data["length"],
                "anchor": data["anchor"],
                "solid": total,
                "expectedPost": round(expected),
                "outerChance": ruin["outer_chance"],
                "innerChance": ruin["inner_chance"],
                "layers": data["layers"],
                "layerCounts": layer_counts,
                "palette": palette,
            })
            total_blocks += total
            variant_count += 1
        kinds.append({
            "id": kind,
            "index": f"{index:02d}",
            "title": meta["title"],
            "biome": meta["biome"],
            "idea": meta["idea"],
            "shape": shape,
            "activeVariant": 0,
            "variants": variants,
        })
    payload = {
        "meta": {
            "title": "Antiquarium · Схемотека храмов",
            "kindCount": len(kinds),
            "variantCount": variant_count,
            "totalBlocks": total_blocks,
            "uniqueBlocks": len(used_blocks),
        },
        "kinds": kinds,
    }
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with open(OUT, "w", encoding="utf-8", newline="\n") as f:
        f.write("// Сгенерировано tools/gen_temple_viewer.py из data/antiquarium/structure/*.json\n")
        f.write("window.ANTIQUARIUM_TEMPLATES = ")
        json.dump(payload, f, ensure_ascii=False, separators=(",", ":"))
        f.write(";\n")
    print("saved", OUT, "kinds", len(kinds), "variants", variant_count, "totalBlocks", total_blocks,
          "uniqueBlocks", len(used_blocks), "texturedPaletteEntries", textured)


if __name__ == "__main__":
    main()
