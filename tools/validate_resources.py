#!/usr/bin/env python3
"""Статическая проверка ресурсов Antiquarium: ссылки, модели, blockstate, языки, рецепты.

Запуск: python tools/validate_resources.py
Выход 1, если найдены ошибки.
"""

from __future__ import annotations

import json
import os
import re
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
MAIN = os.path.join(ROOT, "src", "main")
RES = os.path.join(MAIN, "resources")
ASSETS = os.path.join(RES, "assets", "antiquarium")
JAVA = os.path.join(MAIN, "java", "com", "wiliel", "antiquarium")
NS = "antiquarium"

errors: list[str] = []
checked = 0


def fail(message: str) -> None:
    errors.append(message)


def load_json(path: str):
    global checked
    checked += 1
    try:
        with open(path, encoding="utf-8") as handle:
            return json.load(handle)
    except json.JSONDecodeError as error:
        fail(f"битый JSON {os.path.relpath(path, ROOT)}: {error}")
        return None


def walk_json(folder: str):
    for base, _, files in os.walk(folder):
        for name in files:
            if name.endswith(".json"):
                yield os.path.join(base, name)


def java_sources() -> str:
    chunks = []
    for base, _, files in os.walk(JAVA):
        for name in files:
            if name.endswith(".java"):
                with open(os.path.join(base, name), encoding="utf-8") as handle:
                    chunks.append(handle.read())
    return "\n".join(chunks)


def java_file(relative: str) -> str:
    with open(os.path.join(JAVA, *relative.split("/")), encoding="utf-8") as handle:
        return handle.read()


def parse_registered() -> tuple[set[str], set[str]]:
    items_source = java_file("ModItems.java")
    blocks_source = java_file("ModBlocks.java")
    items = set(re.findall(r'register\("([a-z0-9_]+)"', items_source))
    items |= set(re.findall(r'ITEMS\.register\("([a-z0-9_]+)"', items_source))
    items |= set(re.findall(r'registerSimpleBlockItem\("([a-z0-9_]+)"', items_source))
    items |= {match[0] for match in artifact_constants(java_sources())}
    blocks = set(re.findall(r'registerBlock\("([a-z0-9_]+)"', blocks_source))
    # Ядра храмов регистрируются через registerCore(SiteKind...) — берём id из SiteKind.java.
    site_source = java_file("worldgen/SiteKind.java")
    cores = set(re.findall(r'"([a-z0-9_]+_core)"', site_source))
    blocks |= cores
    items |= cores
    return items, blocks


ARTIFACT_PATTERN = r'[A-Z_]+\(\s*"([a-z0-9_]+)"\s*,\s*\d+\s*,\s*\d+\s*,\s*\d+\s*,\s*"([a-z]+)"'


def artifact_constants(source: str) -> list[tuple[str, str]]:
    return re.findall(ARTIFACT_PATTERN, source)


def texture_exists(reference: str) -> bool:
    if reference.startswith("#"):
        return True
    namespace, _, path = reference.partition(":")
    if namespace != NS:
        return True
    return os.path.isfile(os.path.join(ASSETS, "textures", path + ".png"))


def check_models(items: set[str], blocks: set[str]) -> None:
    for item in items:
        definition = os.path.join(ASSETS, "items", item + ".json")
        if not os.path.isfile(definition):
            fail(f"нет item definition: items/{item}.json")
            continue
        data = load_json(definition)
        if not data:
            continue
        model = data.get("model", {}).get("model", "")
        if model.startswith(NS + ":"):
            target = os.path.join(ASSETS, "models", model.split(":", 1)[1] + ".json")
            if not os.path.isfile(target):
                fail(f"{item}: модель {model} не найдена")
    for block in blocks:
        if not os.path.isfile(os.path.join(ASSETS, "blockstates", block + ".json")):
            fail(f"нет blockstate: {block}")

    for path in walk_json(os.path.join(ASSETS, "models")):
        data = load_json(path)
        if not isinstance(data, dict):
            continue
        textures = data.get("textures", {})
        for value in textures.values():
            reference = value if isinstance(value, str) else value.get("sprite", "")
            if reference and not texture_exists(reference):
                fail(f"{os.path.relpath(path, ROOT)}: нет текстуры {reference}")


def check_blockstates() -> None:
    expected = {
        "dig_site": [{"layer": str(l), "sealed": s, "brush": str(b)}
                     for l in range(4) for s in ("false", "true") for b in range(4)],
        "display_case": [{"occupied": "false"}, {"occupied": "true"}],
        "curator_desk": [{}],
        "restoration_table": [{}],
    }
    for core in ("burial_core", "sun_core", "tide_core", "jade_core", "frost_core", "ember_core", "void_core"):
        expected[core] = [{"ready": "false"}, {"ready": "true"}]
    for block, combos in expected.items():
        path = os.path.join(ASSETS, "blockstates", block + ".json")
        data = load_json(path)
        if not data:
            continue
        variants = data.get("variants", {})
        present = set()
        for key in variants:
            present.add(frozenset(tuple(part.split("=")) for part in key.split(",") if part))
        for combo in combos:
            if frozenset(combo.items()) not in present:
                fail(f"blockstates/{block}: нет варианта {combo}")


def check_lang(items: set[str], blocks: set[str]) -> None:
    en = load_json(os.path.join(ASSETS, "lang", "en_us.json"))
    ru = load_json(os.path.join(ASSETS, "lang", "ru_ru.json"))
    if not en or not ru:
        return
    required = {"itemGroup.antiquarium.main"}
    required |= {f"item.{NS}.{i}" for i in items - blocks}
    required |= {f"block.{NS}.{b}" for b in blocks}
    for artifact_id, era in artifact_constants(java_sources()):
        required.add(f"tooltip.{NS}.lore.{artifact_id}")
        required.add(f"tooltip.{NS}.era.{era}")
    source = java_sources()
    for key in re.findall(r'"(screen\.antiquarium\.[a-z_.]+)"', source):
        if key.endswith("."):
            for suffix in ("east", "south_east", "south", "south_west", "west", "north_west", "north", "north_east"):
                required.add(key + suffix)
        else:
            required.add(key)
    required |= set(re.findall(r'"(message\.antiquarium\.[a-z_]+)"', source))
    for key in sorted(required):
        if key not in en:
            fail(f"en_us.json: нет ключа {key}")
        if key not in ru:
            fail(f"ru_ru.json: нет ключа {key}")


def check_recipes(items: set[str]) -> None:
    folder = os.path.join(RES, "data", NS, "recipe")
    for path in walk_json(folder):
        data = load_json(path)
        if not data:
            continue
        name = os.path.basename(path)[:-5]
        ids = [data.get("result", {}).get("id", "")]
        if "ingredients" in data:
            ids += [i if isinstance(i, str) else i.get("item", "") for i in data["ingredients"]]
        for key in data.get("key", {}):
            value = data["key"][key]
            ids.append(value if isinstance(value, str) else value.get("item", ""))
        for value in ids:
            if value.startswith(NS + ":") and value.split(":", 1)[1] not in items:
                fail(f"рецепт {name}: неизвестный предмет {value}")


def check_worldgen() -> None:
    feature = os.path.join(RES, "data", NS, "worldgen", "feature", "dig_site.json")
    placed = os.path.join(RES, "data", NS, "worldgen", "placed_feature", "dig_site.json")
    if not os.path.isfile(feature) or not os.path.isfile(placed):
        fail("worldgen: нет feature или placed_feature dig_site")
    if os.path.isfile(placed):
        data = load_json(placed)
        if data and data.get("feature") != f"{NS}:dig_site":
            fail("worldgen: placed_feature ссылается не на antiquarium:dig_site")
    modifier = os.path.join(RES, "data", NS, "neoforge", "biome_modifier", "dig_site.json")
    if os.path.isfile(modifier):
        data = load_json(modifier)
        if data and data.get("features") != f"{NS}:dig_site":
            fail("biome_modifier ссылается не на antiquarium:dig_site")

    sites = ("burial_mound", "sun_temple", "tide_shrine", "jade_altar", "frost_tomb", "ember_altar", "void_sanctum")
    for site in sites:
        mound_feature = os.path.join(RES, "data", NS, "worldgen", "feature", site + ".json")
        mound_placed = os.path.join(RES, "data", NS, "worldgen", "placed_feature", site + ".json")
        mound_modifier = os.path.join(RES, "data", NS, "neoforge", "biome_modifier", site + ".json")
        if not os.path.isfile(mound_feature) or not os.path.isfile(mound_placed) or not os.path.isfile(mound_modifier):
            fail(f"worldgen: нет feature/placed_feature/biome_modifier для {site}")
            continue
        data = load_json(mound_feature)
        if data and data.get("type") != f"{NS}:relic_site":
            fail(f"worldgen: feature {site} имеет неверный type")
        data = load_json(mound_placed)
        if data and data.get("feature") != f"{NS}:{site}":
            fail(f"worldgen: placed_feature {site} ссылается не на antiquarium:{site}")
        data = load_json(mound_modifier)
        if data and data.get("features") != f"{NS}:{site}":
            fail(f"biome_modifier {site} ссылается не на antiquarium:{site}")


def check_journal_assets() -> None:
    """Полные наборы страниц-разворотов для ru и en (72 файла) + общие book_frame/nav/digits."""
    base = os.path.join(ASSETS, "textures", "gui", "journal")
    kinds = ("barrow", "sun", "tide", "jade", "frost", "ember", "void")
    expected = {"cover.png", "open.png", "hint_unknown.png", "endpaper_left.png", "endpaper_right.png",
                "tool_field_probe.png", "tool_trowel.png", "tool_brush.png", "tool_survey_goggles.png"}
    for kind in kinds:
        expected.add(f"temple_{kind}.png")
        expected.add(f"temple_{kind}_locked.png")
        expected.add(f"temple_{kind}_cleared.png")
        expected.add(f"temple_{kind}_opened.png")
        for level in range(1, 6):
            expected.add(f"hint_{kind}_{level}.png")
    if len(expected) != 72:
        fail(f"дневник: ожидалось 72 файла на язык, в списке {len(expected)}")
    for lang in ("ru", "en"):
        folder = os.path.join(base, lang)
        for name in sorted(expected):
            if not os.path.isfile(os.path.join(folder, name)):
                fail(f"дневник: нет текстуры {lang}/{name}")
            else:
                globals()["checked"] += 1
    for shared in ("book_frame.png", "nav_left.png", "nav_right.png", "digits.png"):
        if not os.path.isfile(os.path.join(base, shared)):
            fail(f"дневник: нет общей текстуры {shared}")


def check_trades() -> None:
    trade_dir = os.path.join(RES, "data", NS, "villager_trade", "archaeologist")
    tag_dir = os.path.join(RES, "data", NS, "tags", "villager_trade", "archaeologist")
    referenced = set()
    for path in walk_json(tag_dir):
        data = load_json(path)
        if not data:
            continue
        for value in data.get("values", []):
            if value.startswith(NS + ":"):
                path = value.split(":", 1)[1]
                if path.startswith("archaeologist/"):
                    path = path[len("archaeologist/"):]
                referenced.add(path + ".json")
    for name in sorted(referenced):
        if not os.path.isfile(os.path.join(trade_dir, name)):
            fail(f"торговля жителя: нет файла villager_trade/archaeologist/{name}")
    for path in walk_json(trade_dir):
        base = os.path.basename(path)
        if base not in referenced:
            fail(f"торговля жителя: {base} не указана в тегах торгов")


def check_advancements() -> None:
    folder = os.path.join(RES, "data", NS, "advancement")
    expected = ["root", "clear_site", "collect_all", "coop_help"] + [f"open_{k}" for k in
        ("barrow", "sun", "tide", "jade", "frost", "ember", "void")]
    for name in expected:
        if not os.path.isfile(os.path.join(folder, name + ".json")):
            fail(f"ачивка: нет advancement/{name}.json")


def check_gui_backgrounds() -> None:
    for rel in ("gui/museum_catalogue_hd.png", "gui/restoration_table_hd.png"):
        if not os.path.isfile(os.path.join(ASSETS, "textures", *rel.split("/"))):
            fail(f"нет фона интерфейса: textures/{rel}")


def check_curios_player_slots() -> None:
    """Curios 17 не выдаёт слоты по умолчанию: мод сам назначает игроку head/necklace/charm."""
    path = os.path.join(RES, "data", NS, "curios", "entities", "player_relics.json")
    if not os.path.isfile(path):
        fail("curios: нет data/antiquarium/curios/entities/player_relics.json (слоты игрока)")
        return
    data = load_json(path)
    if not isinstance(data, dict):
        return
    entities = data.get("entities", [])
    slots = data.get("slots", [])
    if "minecraft:player" not in entities and "#curios:player_like" not in entities:
        fail("curios: player_relics.json не назначает слоты игроку")
    for needed in ("head", "necklace", "charm"):
        if needed not in slots:
            fail(f"curios: player_relics.json не содержит слот {needed}")
    for rel in ("charm", "necklace", "head"):
        tag = os.path.join(RES, "data", "curios", "tags", "item", rel + ".json")
        if not os.path.isfile(tag):
            fail(f"curios: нет тега data/curios/tags/item/{rel}.json")


def check_tables_and_villager() -> None:
    """Столы-модели (curator_desk, restoration_table) и текстура профессии жителя-археолога."""
    block_tex = os.path.join(ASSETS, "textures", "block")
    for prefix, parts in (("curator_desk", ("top", "edge", "front", "side", "leg", "shelf", "shelf_edge", "bottom")),
                          ("restoration_table", ("top", "edge", "front", "side", "leg", "shelf", "shelf_edge", "bottom"))):
        for part in parts:
            if not os.path.isfile(os.path.join(block_tex, f"{prefix}_{part}.png")):
                fail(f"стол: нет текстуры {prefix}_{part}.png")
    for rel in ("textures/entity/villager/profession/archaeologist.png",
                "textures/entity/villager/profession/archaeologist.png.mcmeta"):
        if not os.path.isfile(os.path.join(ASSETS, *rel.split("/"))):
            fail(f"житель-археолог: нет {rel}")
    for model in ("curator_desk", "restoration_table"):
        path = os.path.join(ASSETS, "models", "block", model + ".json")
        data = load_json(path)
        if not isinstance(data, dict) or len(data.get("elements", [])) < 5:
            fail(f"стол: модель {model}.json должна содержать элементы стола, а не куб")


TEMPLE_KINDS = ("barrow", "sun", "tide", "jade", "frost", "ember", "void")
TEMPLE_VARIANTS = (
    ("small", "", (9, 7, 9), (4, 2, 4), 200, 200, None),
    ("medium", "_medium", (15, 9, 15), (7, 3, 7), 1100, 1100, 1400),
    ("large", "_large", (25, 11, 25), (12, 3, 12), 5000, 5000, None),
)
TEMPLE_FORBIDDEN_BLOCKS = (
    "water", "lava", "fire", "torch", "door", "bed", "chest", "barrel", "sign",
    "rail", "button", "lever", "pressure_plate", "sapling", "flower", "tulip",
    "grass", "fern", "vine", "coral_fan", "coral_wall", "tripwire", "redstone",
    "comparator", "repeater", "piston", "dispenser", "dropper", "hopper", "bell",
    "banner", "carpet", "candle", "cake", "ladder", "scaffolding", "fence", "wall",
)


def classify_temple_damage(rows, palette, width, height, length):
    """Классы руин: 1 — внешняя оболочка, 2 — внутренние стены, 3 — глубокий массив."""
    outside = [[[False] * width for _ in range(length)] for _ in range(height)]

    def solid(x, y, z):
        return rows[y][z][x] in palette

    for y in range(height):
        queue = []
        for x in range(width):
            for z in (0, length - 1):
                if not solid(x, y, z) and not outside[y][z][x]:
                    outside[y][z][x] = True
                    queue.append((x, z))
        for z in range(length):
            for x in (0, width - 1):
                if not solid(x, y, z) and not outside[y][z][x]:
                    outside[y][z][x] = True
                    queue.append((x, z))
        head = 0
        while head < len(queue):
            x, z = queue[head]
            head += 1
            for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nx, nz = x + dx, z + dz
                if 0 <= nx < width and 0 <= nz < length and not outside[y][nz][nx] and not solid(nx, y, nz):
                    outside[y][nz][nx] = True
                    queue.append((nx, nz))
    classes = {}
    for y in range(height):
        for z in range(length):
            for x in range(width):
                if not solid(x, y, z):
                    continue
                ext = x == 0 or x == width - 1 or z == 0 or z == length - 1
                if not ext:
                    for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                        nx, nz = x + dx, z + dz
                        if 0 <= nx < width and 0 <= nz < length and not solid(nx, y, nz) and outside[y][nz][nx]:
                            ext = True
                            break
                if not ext:
                    if y == height - 1:
                        ext = True
                    elif not solid(x, y + 1, z) and outside[y + 1][z][x]:
                        ext = True
                if ext:
                    classes[(x, y, z)] = 1
                    continue
                interior = False
                for dx, dy, dz in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
                    nx, ny, nz = x + dx, y + dy, z + dz
                    if 0 <= nx < width and 0 <= ny < height and 0 <= nz < length and rows[ny][nz][nx] not in palette:
                        interior = True
                        break
                classes[(x, y, z)] = 2 if interior else 3
    return classes


def check_temple_structures() -> None:
    """Шаблоны храмов (small/medium/large): блоки, камера, опора, руины и шансы."""
    folder = os.path.join(RES, "data", NS, "structure")
    for kind in TEMPLE_KINDS:
        for variant, suffix, dims, anchor_expected, min_solid, min_expected, max_expected in TEMPLE_VARIANTS:
            name = f"{kind}/{variant}"
            path = os.path.join(folder, kind + suffix + ".json")
            if not os.path.isfile(path):
                fail(f"структуры: нет data/antiquarium/structure/{kind}{suffix}.json")
                continue
            data = load_json(path)
            if not isinstance(data, dict):
                continue
            width, height, length = data.get("width"), data.get("height"), data.get("length")
            anchor = data.get("anchor")
            palette = data.get("palette")
            layers = data.get("layers")
            ruin = data.get("ruin")
            if (width, height, length) != dims:
                fail(f"структуры {name}: размеры {(width, height, length)} != {dims}")
                continue
            if data.get("variant") != variant:
                fail(f"структуры {name}: поле variant != {variant}")
            if not (isinstance(anchor, list) and tuple(anchor) == anchor_expected):
                fail(f"структуры {name}: anchor {anchor} != {anchor_expected}")
                continue
            if not (isinstance(ruin, dict) and isinstance(ruin.get("outer_chance"), (int, float))
                    and isinstance(ruin.get("inner_chance"), (int, float))):
                fail(f"структуры {name}: нет ruin.outer_chance / ruin.inner_chance")
                continue
            outer_chance = float(ruin["outer_chance"])
            inner_chance = float(ruin["inner_chance"])
            if not (0 < inner_chance < outer_chance < 1):
                fail(f"структуры {name}: шансы руин должны удовлетворять 0 < inner < outer < 1")
            if not isinstance(palette, dict) or not palette:
                fail(f"структуры {name}: нет палитры")
                continue
            palette_bad = False
            for sym, block_id in palette.items():
                if len(sym) != 1 or sym in ".R":
                    fail(f"структуры {name}: недопустимый символ палитры {sym!r}")
                    palette_bad = True
                if not (isinstance(block_id, str) and re.fullmatch(r"minecraft:[a-z0-9_]+", block_id)):
                    fail(f"структуры {name}: блок {block_id!r} не ванильный id")
                    palette_bad = True
                elif any(part in block_id for part in TEMPLE_FORBIDDEN_BLOCKS):
                    fail(f"структуры {name}: недопустимый тип блока {block_id}")
                    palette_bad = True
            if palette_bad:
                continue
            if not (isinstance(layers, list) and len(layers) == height):
                fail(f"структуры {name}: layers != {height}")
                continue
            rows: list[list[str]] = []
            ok = True
            for y, layer in enumerate(layers):
                if not (isinstance(layer, list) and len(layer) == length):
                    fail(f"структуры {name}: в слое {y} строк != {length}")
                    ok = False
                    break
                parsed_rows = []
                for z, row in enumerate(layer):
                    if not (isinstance(row, str) and len(row) == width):
                        fail(f"структуры {name}: слой {y}, строка {z} != {width} символов")
                        ok = False
                        break
                    for ch in row:
                        if ch not in palette and ch not in ".R":
                            fail(f"структуры {name}: неизвестный символ {ch!r} в слое {y}")
                            ok = False
                    parsed_rows.append(row)
                if not ok:
                    break
                rows.append(parsed_rows)
            if not ok:
                continue
            ax, ay, az = anchor
            # Центральная камера 5×3×5 (ядро и пласты) должна быть свободна.
            for dy in range(3):
                ly = ay + dy
                for dz in range(-2, 3):
                    for dx in range(-2, 3):
                        x, z = ax + dx, az + dz
                        if rows[ly][z][x] not in ".R":
                            fail(f"структуры {name}: центральная камера занята в ({dx},{dy},{dz})")
                            ok = False
                            break
                    if not ok:
                        break
                if not ok:
                    break
            if not ok:
                continue
            solid = {(x, y, z) for y in range(height) for z in range(length) for x in range(width)
                     if rows[y][z][x] in palette}
            if len(solid) < min_solid:
                fail(f"структуры {name}: только {len(solid)} твёрдых блоков (нужно >= {min_solid})")
            # Опора/связность: все твёрдые блоки должны быть связаны с нижним слоем.
            seen = {cell for cell in solid if cell[1] == 0}
            stack = list(seen)
            while stack:
                x, y, z = stack.pop()
                for nx, ny, nz in ((x + 1, y, z), (x - 1, y, z), (x, y + 1, z), (x, y - 1, z),
                                   (x, y, z + 1), (x, y, z - 1)):
                    cell = (nx, ny, nz)
                    if cell in solid and cell not in seen:
                        seen.add(cell)
                        stack.append(cell)
            floating = solid - seen
            if floating:
                fail(f"структуры {name}: парящие/несвязанные блоки: {sorted(floating)[:5]}")
            classes = classify_temple_damage(rows, palette, width, height, length)
            ext = sum(1 for v in classes.values() if v == 1)
            inner = sum(1 for v in classes.values() if v == 2)
            if ext == 0 or inner == 0:
                fail(f"структуры {name}: нет внешних/внутренних клеток для руин")
            expected = len(solid) - ext * outer_chance - inner * inner_chance
            if expected < min_expected or (max_expected is not None and expected > max_expected):
                fail(f"структуры {name}: ожидаемое число блоков после руин {expected:.0f} вне диапазона"
                     f" [{min_expected}, {max_expected}]")


def main() -> int:
    items, blocks = parse_registered()
    check_models(items, blocks)
    check_blockstates()
    check_lang(items, blocks)
    check_recipes(items)
    check_worldgen()
    check_journal_assets()
    check_trades()
    check_advancements()
    check_gui_backgrounds()
    check_curios_player_slots()
    check_tables_and_villager()
    check_temple_structures()
    print(f"проверено JSON: {checked}; предметов: {len(items)}; блоков: {len(blocks)}")
    if errors:
        print(f"ОШИБОК: {len(errors)}")
        for message in errors:
            print(" -", message)
        return 1
    print("все проверки пройдены")
    return 0


if __name__ == "__main__":
    sys.exit(main())
