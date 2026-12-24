"""Генератор JSON-шаблонов храмов Antiquarium (data/antiquarium/structure/*.json).

Структуры спроектированы SubQ Savant 1.4 Free (7 отдельных задач по биомам),
затем проверены скриптом на логику и сочетания блоков и при необходимости
поправлены (см. tools/subq_structure_report.md):
  * размер 9x7x9, якорь ядра (4,2,4);
  * центральная камера 5x3x5 (ядро и пласты раскопок) свободна;
  * не менее 200 твёрдых блоков;
  * все твёрдые блоки соединены с нижним слоем (нет парящих блоков);
  * только ванильные полные кубы, допустимые сочетания для биома;
  * зарезервированные символы '.' (воздух) и 'R' в палитре не используются
    (в солнечном храме красный песчаник R переименован в A).
Логические правки после проверки дизайнов SubQ:
  * TIDE: blue_ice → lapis_block (синие вставки в морском храме, без льда в океане);
  * EMBER: magma_block → nether_bricks (магма в полу камеры жгла бы игрока,
    незерский кирпич сохраняет огненный оттенок и безопасен).
"""
import json
import os
from collections import deque

OUT_DIR = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "data", "antiquarium", "structure")
REPORT = os.path.join(os.path.dirname(__file__), "temple_templates_report.txt")

FORBIDDEN_PARTS = (
    "water", "lava", "fire", "torch", "door", "bed", "chest", "barrel",
    "sign", "rail", "button", "lever", "pressure_plate", "sapling", "flower", "tulip",
    "grass", "fern", "vine", "coral_fan", "coral_wall", "tripwire", "redstone",
    "comparator", "repeater", "piston", "dispenser", "dropper", "hopper", "bell",
    "banner", "carpet", "candle", "cake", "ladder", "scaffolding", "fence", "wall",
)

BIOME_FORBIDDEN = {
    "barrow": ("ice", "snow", "lava", "magma", "quartz", "prismarine", "purpur", "end_stone"),
    "sun": ("ice", "snow", "lava", "magma", "prismarine", "purpur", "end_stone", "moss", "deepslate"),
    "tide": ("water", "lava", "magma", "snow", "ice", "end_stone", "purpur", "nether"),
    "jade": ("ice", "snow", "lava", "magma", "prismarine", "purpur", "end_stone", "nether"),
    "frost": ("lava", "magma", "prismarine", "purpur", "end_stone", "nether", "sandstone"),
    "ember": ("water", "ice", "snow", "magma", "sand", "sandstone", "prismarine", "purpur", "end_stone", "grass", "oak"),
    "void": ("ice", "snow", "lava", "magma", "prismarine", "sand", "sandstone", "netherrack", "shroomlight", "glowstone"),
}


def rows(text):
    """Строки сетки: убирает пробелы (SubQ иногда пишет символы через пробел)."""
    out = ["".join(line.split()) for line in text.strip().splitlines() if line.strip()]
    return out


def clean_layers(layers):
    res = [rows(layer) for layer in layers]
    for layer in res:
        assert len(layer) == 9, f"expected 9 rows, got {len(layer)}: {layer}"
        for row in layer:
            assert len(row) == 9, f"expected 9 chars, got {len(row)}: {row!r}"
    assert len(res) == 7, f"expected 7 layers, got {len(res)}"
    return res


DESIGNS = {}

# ---------------- BARROW ----------------
DESIGNS["barrow"] = {
    "title": "Курган (BARROW), Верхний мир: равнины/леса/тайга",
    "palette": {
        "S": "minecraft:stone_bricks",
        "M": "minecraft:mossy_stone_bricks",
        "C": "minecraft:cracked_stone_bricks",
        "H": "minecraft:chiseled_stone_bricks",
        "O": "minecraft:cobblestone",
        "B": "minecraft:bone_block",
        "P": "minecraft:dark_oak_planks",
        "I": "minecraft:iron_block",
        "D": "minecraft:deepslate_bricks",
        "E": "minecraft:polished_deepslate",
        "K": "minecraft:deepslate_tiles",
        "G": "minecraft:gravel",
    },
    "layers": [
        """
        D D D D D D D D D
        D E E E E E E E D
        D E K K K K K E D
        D E K G G G K E D
        D E K G D G K E D
        D E K G G G K E D
        D E K K K K K E D
        D E E E E E E E D
        D D D D D D D D D
        """,
        """
        S M S M S M S M S
        M S M S M S M S M
        S M B B B B B M S
        M S B H B H B S M
        S M B B I B B M S
        M S B H B H B S M
        S M B B B B B M S
        M S M S M S M S M
        S M S M S M S M S
        """,
        """
        O S C S S S C S O
        S H S S C S S H S
        C S . . . . . S C
        S M . . . . . S S
        S B . . . . . B S
        S M . . . . . S S
        C S . . . . . S C
        S H S C S S S H S
        O S C S S S C S O
        """,
        """
        M S S S S S S S M
        S P S S S S S P S
        S S . . . . . S S
        M I . . . . . I M
        S B . . . . . B S
        M I . . . . . I M
        S S . . . . . S S
        S P S S S S S P S
        M S S S S S S S M
        """,
        """
        S C S S S S S C S
        S H S S S S S H S
        S S . . . . . S S
        S M . . . . . S S
        S P . . . . . P S
        S M . . . . . S S
        S S . . . . . S S
        S H S S S S S H S
        S C S S S S S C S
        """,
        """
        S S S S S S S S S
        S M M M M M M M S
        S M H H H H H M S
        S M H . . . H M S
        S M H . . . H M S
        S M H . . . H M S
        S M H H H H H M S
        S M M M M M M M S
        S S S S S S S S S
        """,
        """
        S S S S S S S S S
        S M M M M M M M S
        S M B B B B B M S
        S M B H H H B M S
        S M B H . H B M S
        S M B H H H B M S
        S M B B B B B M S
        S M M M M M M M S
        S S S S S S S S S
        """,
    ],
}

# ---------------- SUN ----------------
DESIGNS["sun"] = {
    "title": "Солнечный храм (SUN), пустыни/бэдленды",
    "palette": {
        "S": "minecraft:sandstone",
        "C": "minecraft:cut_sandstone",
        "H": "minecraft:chiseled_sandstone",
        "M": "minecraft:smooth_sandstone",
        "A": "minecraft:red_sandstone",
        "K": "minecraft:chiseled_red_sandstone",
        "O": "minecraft:orange_terracotta",
        "Y": "minecraft:yellow_terracotta",
        "G": "minecraft:gold_block",
    },
    "layers": [
        "RRRRRRRRR\n" * 9,  # SubQ обозначил красный песчаник как R; в шаблоне это A (R зарезервирован)
        """
        SSSSSSSSS
        SCCCCCCCS
        SCCCHCCCS
        SCCCCCCCS
        SCHCGCHCS
        SCCCCCCCS
        SCCCHCCCS
        SCCCCCCCS
        SSSSSSSSS
        """,
        """
        SSSSSSSSS
        SKCCCCCKS
        SC.....CS
        SC.....CS
        SC.....CS
        SC.....CS
        SC.....CS
        SKCCCCCKS
        SSSSSSSSS
        """,
        """
        SSSSSSSSS
        SHOOGOOHS
        SH.....HS
        SH.....HS
        SG.....GS
        SH.....HS
        SH.....HS
        SHOOGOOHS
        SSSSSSSSS
        """,
        """
        SSSSSSSSS
        SMYYYYYMS
        SM.....MS
        SM.....MS
        SY.....YS
        SM.....MS
        SM.....MS
        SMYYYYYMS
        SSSSSSSSS
        """,
        """
        .........
        .OOOOOOO.
        .OHHHHHO.
        .OHMMMHO.
        .OHMGMHO.
        .OHMMMHO.
        .OHHHHHO.
        .OOOOOOO.
        .........
        """,
        """
        .........
        .........
        ..OOOOO..
        ..OHHHO..
        ..OHGHO..
        ..OHHHO..
        ..OOOOO..
        .........
        .........
        """,
    ],
}

# ---------------- TIDE ----------------
DESIGNS["tide"] = {
    "title": "Приливный храм (TIDE), океан",
    "palette": {
        "B": "minecraft:prismarine_bricks",
        "Q": "minecraft:quartz_block",
        "P": "minecraft:prismarine",
        "C": "minecraft:chiseled_quartz_block",
        "D": "minecraft:dark_prismarine",
        "S": "minecraft:smooth_quartz",
        "L": "minecraft:sea_lantern",
        "I": "minecraft:lapis_block",
        "K": "minecraft:dead_tube_coral_block",
        "T": "minecraft:light_blue_terracotta",
        "N": "minecraft:dead_brain_coral_block",
        "Y": "minecraft:cyan_terracotta",
    },
    "layers": [
        """
        DDDDDDDDD
        DPPPPPPPD
        DPKKKKKPD
        DPKBBBKPD
        DPKBNBKPD
        DPKBBBKPD
        DPKKKKKPD
        DPPPPPPPD
        DDDDDDDDD
        """,
        """
        DDDDDDDDD
        DBBBLBBBD
        DBLBBBLBD
        DBBQQQBBD
        DLBQLQBLD
        DBBQQQBBD
        DBLBBBLBD
        DBBBLBBBD
        DDDDDDDDD
        """,
        """
        DPDLDLDPD
        PCQQLQQCP
        DQ.....QD
        LQ.....QL
        DL.....LD
        LQ.....QL
        DQ.....QD
        PCQQLQQCP
        DPDLDLDPD
        """,
        """
        DDDLDLDDD
        DC.....CD
        .Q.....Q.
        L.......L
        DL.....LD
        L.......L
        .Q.....Q.
        DC.....CD
        DDDLDLDDD
        """,
        """
        DDLIIILDD
        DQTTTTTQD
        IY.....YI
        LT.....TL
        IT.....TI
        LT.....TL
        IY.....YI
        DQTTTTTQD
        DDLIIILDD
        """,
        """
        DDDDDDDDD
        DBBBBBBBD
        DBPPPPPBD
        DBPQQQPBD
        DBPSLSPBD
        DBPQQQPBD
        DBPPPPPBD
        DBBBBBBBD
        DDDDDDDDD
        """,
        """
        .........
        .........
        .........
        ...CLC...
        ...LIL...
        ...CLC...
        .........
        .........
        .........
        """,
    ],
}

# ---------------- JADE ----------------
DESIGNS["jade"] = {
    "title": "Нефритовый алтарь (JADE), джунгли",
    "palette": {
        "A": "minecraft:stone_bricks",
        "B": "minecraft:mossy_stone_bricks",
        "C": "minecraft:mossy_cobblestone",
        "D": "minecraft:moss_block",
        "E": "minecraft:chiseled_stone_bricks",
        "G": "minecraft:emerald_block",
        "H": "minecraft:oxidized_copper",
        "I": "minecraft:oxidized_cut_copper",
        "N": "minecraft:deepslate_tiles",
    },
    "layers": [
        """
        CCCCCCCCC
        CNNNNNNNC
        CNANANANC
        CNNNNNNNC
        CNANANANC
        CNNNNNNNC
        CNANANANC
        CNNNNNNNC
        CCCCCCCCC
        """,
        """
        CCCCCCCCC
        CAAAAAAAC
        CAGGGGGAC
        CAGAAAGAC
        CAGAGAGAC
        CAGAAAGAC
        CAGGGGGAC
        CAAAAAAAC
        CCCCCCCCC
        """,
        """
        BBBBBBBBB
        BC..C..CB
        BB.....BB
        B.......B
        BC.....CB
        B.......B
        BB.....BB
        BC..C..CB
        BBBBBBBBB
        """,
        """
        BHHHHHHHB
        BG..G..GB
        BI.....IB
        H.......H
        BG.....GB
        H.......H
        BI.....IB
        BG..G..GB
        BHHHHHHHB
        """,
        """
        BEEEEEEEB
        BE.....EB
        BE.....EB
        H.......H
        BG.....GB
        H.......H
        BE.....EB
        BE.....EB
        BEEEEEEEB
        """,
        """
        BHHHHHHHB
        HBBDBBBBH
        HBBBBBBBH
        HBB...BBH
        BGG...GGB
        HBB...BBH
        HBBBBBBBH
        HBBDBBBBH
        BHHHHHHHB
        """,
        """
        .........
        .........
        ..GGGGG..
        ..B...B..
        ..G...G..
        ..B...B..
        ..GGGGG..
        .........
        .........
        """,
    ],
}

# ---------------- FROST ----------------
DESIGNS["frost"] = {
    "title": "Морозная гробница (FROST), снежные/ледяные биомы",
    "palette": {
        "B": "minecraft:blue_ice",
        "P": "minecraft:packed_ice",
        "S": "minecraft:snow_block",
        "T": "minecraft:stone_bricks",
        "C": "minecraft:cracked_stone_bricks",
        "D": "minecraft:deepslate_tiles",
        "E": "minecraft:deepslate_bricks",
        "O": "minecraft:polished_deepslate",
        "N": "minecraft:bone_block",
        "A": "minecraft:calcite",
    },
    "layers": [
        """
        DDDDDDDDD
        DEEEEEEED
        DEOOOOOED
        DEONNNOED
        DEONNNOED
        DEONNNOED
        DEOOOOOED
        DEEEEEEED
        DDDDDDDDD
        """,
        """
        OOOOOOOOO
        OEEEEEEEO
        OEPSSSPEO
        OEPBBBPEO
        OEPBBBPEO
        OEPBBBPEO
        OEPSSSPEO
        OEEEEEEEO
        OOOOOOOOO
        """,
        """
        BTTTTTTTB
        TO.....OT
        T.......T
        T.......T
        T.......T
        T.......T
        T.......T
        TO.....OT
        BTTTTTTTB
        """,
        """
        BEEENEEEB
        EO.....OE
        E.......E
        E.......E
        N.......N
        E.......E
        E.......E
        EO.....OE
        BEEENEEEB
        """,
        """
        BCCCPCCCB
        CO.....OC
        C.......C
        C.......C
        A.......A
        C.......C
        C.......C
        CO.....OC
        BCCCPCCCB
        """,
        """
        EEEEEEEEE
        EDDDDDDDE
        EDPPPPPDE
        EDPBBBPDE
        EDPBSBPDE
        EDPBBBPDE
        EDPPPPPDE
        EDDDDDDDE
        EEEEEEEEE
        """,
        """
        .........
        .BBBBBBB.
        .BPPPPPB.
        .BPSSSPB.
        .BPSSSPB.
        .BPSSSPB.
        .BPPPPPB.
        .BBBBBBB.
        .........
        """,
    ],
}

# ---------------- EMBER ----------------
DESIGNS["ember"] = {
    "title": "Пепельный/угольный алтарь (EMBER), Нижний мир",
    "palette": {
        "A": "minecraft:basalt",
        "B": "minecraft:blackstone",
        "P": "minecraft:polished_blackstone",
        "K": "minecraft:polished_blackstone_bricks",
        "C": "minecraft:chiseled_polished_blackstone",
        "X": "minecraft:cracked_polished_blackstone_bricks",
        "G": "minecraft:gilded_blackstone",
        "M": "minecraft:nether_bricks",
        "D": "minecraft:red_nether_bricks",
        "H": "minecraft:shroomlight",
        "L": "minecraft:glowstone",
    },
    "layers": [
        """
        AAAAAAAAA
        ABBBBBBBA
        ABBBBBBBA
        ABBBBBBBA
        ABBBBBBBA
        ABBBBBBBA
        ABBBBBBBA
        ABBBBBBBA
        AAAAAAAAA
        """,
        """
        PPPPPPPPP
        PKKKKKKKP
        PKCCCCCKP
        PKCMGMCKP
        PKCMLMCKP
        PKCMGMCKP
        PKCCCCCKP
        PKKKKKKKP
        PPPPPPPPP
        """,
        """
        .BBCGCBB.
        BKKCGCKKB
        BK.....KB
        BC.....CB
        BG.....GB
        BC.....CB
        BX.....XB
        BKKCGCKKB
        .BBCGCBB.
        """,
        """
        .KCHGHCK.
        .KCCCCCK.
        .K.....K.
        .C.....C.
        .G.....G.
        .C.....C.
        .X.....X.
        .KCCCCCK.
        .KCHGHCK.
        """,
        """
        .PCPCPCP.
        .P.....P.
        .C.....C.
        .G.....G.
        .L.....L.
        .G.....G.
        .C.....C.
        .P.....P.
        .PCPCPCP.
        """,
        """
        ..KDLDK..
        .M.....M.
        .G.....G.
        .H.....H.
        .L.....L.
        .H.....H.
        .G.....G.
        .M.....M.
        ..KDLDK..
        """,
        """
        ...GLG...
        .........
        .........
        .........
        .H.....H.
        .........
        .........
        .........
        ...GLG...
        """,
    ],
}

# ---------------- VOID ----------------
DESIGNS["void"] = {
    "title": "Храм пустоты (VOID), Край",
    "palette": {
        "B": "minecraft:end_stone_bricks",
        "P": "minecraft:purpur_block",
        "I": "minecraft:purpur_pillar",
        "O": "minecraft:obsidian",
        "C": "minecraft:crying_obsidian",
        "K": "minecraft:blackstone",
        "S": "minecraft:polished_blackstone_bricks",
        "H": "minecraft:chiseled_polished_blackstone",
        "A": "minecraft:amethyst_block",
    },
    "layers": [
        """
        O S S S S S S S O
        S K K K K K K K S
        S K K K K K K K S
        S K K K K K K K S
        S K K K A K K K S
        S K K K K K K K S
        S K K K K K K K S
        S K K K K K K K S
        O S S S S S S S O
        """,
        """
        B B B B B B B B B
        B P P P P P P P B
        B P I I I I I P B
        B P I C C C I P B
        B P I C A C I P B
        B P I C C C I P B
        B P I I I I I P B
        B P P P P P P P B
        B B B B B B B B B
        """,
        """
        O B B B I B B B O
        B H . . . . . H B
        B . . . . . . . B
        B . . . . . . . B
        I . . . . . . . I
        B . . . . . . . B
        B . . . . . . . B
        B H . . . . . H B
        O B B B I B B B O
        """,
        """
        O B B B P B B B O
        B C . . . . . C B
        B . . . . . . . B
        B . . . . . . . B
        P . . . . . . . P
        B . . . . . . . B
        B . . . . . . . B
        B C . . . . . C B
        O B B B P B B B O
        """,
        """
        I S S S C S S S I
        S I . . . . . I S
        S . . . . . . . S
        S . . . . . . . S
        C . . . . . . . C
        S . . . . . . . S
        S . . . . . . . S
        S I . . . . . I S
        I S S S C S S S I
        """,
        """
        B B B B B B B B B
        B P P P P P P P B
        B P O O O O O P B
        B P O C C C O P B
        B P O C A C O P B
        B P O C C C O P B
        B P O O O O O P B
        B P P P P P P P B
        B B B B B B B B B
        """,
        """
        . . . . . . . . .
        . . . . . . . . .
        . . H H H H H . .
        . . H C C C H . .
        . . H C A C H . .
        . . H C C C H . .
        . . H H H H H . .
        . . . . . . . . .
        . . . . . . . . .
        """,
    ],
}


ROLES = {
    "barrow": {
        "base": "D", "base2": "E", "base3": "K",
        "floor": "B", "floor2": "H", "floor_edge": "S",
        "wall": "S", "wall2": "M", "wall_trim": "C", "wall_band": "H",
        "pillar": "P", "pillar2": "I", "accent": "B", "light": "I",
        "roof": "S", "roof2": "M", "roof_edge": "H", "roof_accent": "C",
        "crown": "B", "crown2": "I",
    },
    "sun": {
        "base": "A", "base2": "S", "base3": "C",
        "floor": "S", "floor2": "M", "floor_edge": "C",
        "wall": "S", "wall2": "C", "wall_trim": "H", "wall_band": "K",
        "pillar": "O", "pillar2": "K", "accent": "G", "light": "G",
        "roof": "O", "roof2": "H", "roof_edge": "Y", "roof_accent": "C",
        "crown": "G", "crown2": "Y",
    },
    "tide": {
        "base": "D", "base2": "P", "base3": "B",
        "floor": "Q", "floor2": "B", "floor_edge": "C",
        "wall": "P", "wall2": "B", "wall_trim": "C", "wall_band": "D",
        "pillar": "Q", "pillar2": "D", "accent": "I", "light": "L",
        "roof": "P", "roof2": "B", "roof_edge": "D", "roof_accent": "C",
        "crown": "L", "crown2": "I",
    },
    "jade": {
        "base": "N", "base2": "C", "base3": "A",
        "floor": "A", "floor2": "E", "floor_edge": "C",
        "wall": "B", "wall2": "A", "wall_trim": "C", "wall_band": "E",
        "pillar": "I", "pillar2": "C", "accent": "H", "light": "G",
        "roof": "H", "roof2": "B", "roof_edge": "I", "roof_accent": "E",
        "crown": "G", "crown2": "I",
    },
    "frost": {
        "base": "D", "base2": "E", "base3": "O",
        "floor": "O", "floor2": "E", "floor_edge": "T",
        "wall": "T", "wall2": "E", "wall_trim": "C", "wall_band": "O",
        "pillar": "P", "pillar2": "O", "accent": "B", "light": "A",
        "roof": "P", "roof2": "B", "roof_edge": "D", "roof_accent": "C",
        "crown": "S", "crown2": "B",
    },
    "ember": {
        "base": "A", "base2": "B", "base3": "P",
        "floor": "P", "floor2": "K", "floor_edge": "B",
        "wall": "K", "wall2": "P", "wall_trim": "C", "wall_band": "X",
        "pillar": "P", "pillar2": "B", "accent": "G", "light": "H",
        "roof": "M", "roof2": "D", "roof_edge": "K", "roof_accent": "C",
        "crown": "L", "crown2": "H",
    },
    "void": {
        "base": "K", "base2": "S", "base3": "B",
        "floor": "B", "floor2": "P", "floor_edge": "S",
        "wall": "B", "wall2": "S", "wall_trim": "H", "wall_band": "I",
        "pillar": "I", "pillar2": "P", "accent": "A", "light": "A",
        "roof": "P", "roof2": "B", "roof_edge": "C", "roof_accent": "A",
        "crown": "A", "crown2": "I",
    },
}

SIZES = {
    "small": {
        "suffix": "", "width": 9, "height": 7, "length": 9, "anchor": [4, 2, 4],
        "min_solid": 200, "min_expected": 200, "max_expected": None,
        "outer": 0.24, "inner": 0.08,
    },
    "medium": {
        "suffix": "_medium", "width": 15, "height": 9, "length": 15, "anchor": [7, 3, 7],
        "min_solid": 1100, "min_expected": 1100, "max_expected": 1400,
        "outer": 0.22, "inner": 0.06,
    },
    "large": {
        "suffix": "_large", "width": 25, "height": 11, "length": 25, "anchor": [12, 3, 12],
        "min_solid": 5000, "min_expected": 5000, "max_expected": None,
        "outer": 0.20, "inner": 0.05,
    },
}


def in_oct(dx, dz, r, notch):
    return abs(dx) <= r and abs(dz) <= r and abs(dx) + abs(dz) <= 2 * r - notch


def oct_edge(dx, dz, r, notch):
    if not in_oct(dx, dz, r, notch):
        return False
    for ox in (-1, 0, 1):
        for oz in (-1, 0, 1):
            if not in_oct(dx + ox, dz + oz, r, notch):
                return False
    return True


def make_grid(width, height, length):
    return [[["." for _ in range(width)] for _ in range(length)] for _ in range(height)]


def grid_to_layers(grid):
    return [["".join(row) for row in layer] for layer in grid]


def wall_relief(kind, dx, dz, wl, R):
    """Рельеф внутренней стены амбулатории (кольцо max(|dx|,|dz|)==R), y=3..5."""
    adx, adz = abs(dx), abs(dz)
    s = adx + adz
    if kind == "barrow":
        if wl == 0:
            if (adx, adz) in ((R, 3), (3, R)):
                return "I"
            return "S" if s % 2 == 0 else "M"
        if wl == 1:
            if dx == 0 or dz == 0 or adx == adz:
                return "B"
            return "H" if s % 2 == 0 else "M"
        return "I" if (adx == R and adz == R) else "C"
    if kind == "sun":
        if wl == 0:
            return "K" if (dx == 0 or dz == 0 or adx == adz) else "S"
        if wl == 1:
            if (adx == R and adz % 3 == 0) or (adz == R and adx % 3 == 0):
                return "G"
            return "Y" if s % 2 == 0 else "O"
        return "H" if (dx == 0 or dz == 0 or adx == adz) else "C"
    if kind == "tide":
        if wl == 0:
            if (adx == R and adz == 4) or (adz == R and adx == 4):
                return "K" if dx * dz > 0 else "N"
            return "B" if s % 2 == 0 else "D"
        if wl == 1:
            if (adx == R and adz == 2) or (adz == R and adx == 2):
                return "L"
            if dx == 0 or dz == 0 or adx == adz:
                return "C"
            return "P" if s % 2 == 0 else "B"
        return "D" if s % 2 == 0 else "B"
    if kind == "jade":
        if wl == 0:
            return "D" if s % 3 == 0 else ("B" if s % 2 == 0 else "C")
        if wl == 1:
            if (adx == R and adz % 3 == 0) or (adz == R and adx % 3 == 0):
                return "I"
            return "E" if s % 2 == 0 else "B"
        return "D" if s % 2 == 0 else "A"
    if kind == "frost":
        if wl == 0:
            return "T" if s % 2 == 0 else "C"
        if wl == 1:
            if (adx == R and adz == 3) or (adz == R and adx == 3):
                return "A"
            return "P" if s % 2 == 0 else "E"
        return "B" if s % 2 == 0 else "P"
    if kind == "ember":
        if wl == 0:
            return "X" if s % 3 == 0 else ("K" if s % 2 == 0 else "B")
        if wl == 1:
            if (adx == R and adz == 3) or (adz == R and adx == 3):
                return "G"
            return "D" if s % 2 == 0 else "M"
        return "C" if (dx == 0 or dz == 0 or adx == adz) else "P"
    # void
    if wl == 0:
        if (adx == R and adz == 3) or (adz == R and adx == 3):
            return "O"
        return "B" if s % 2 == 0 else "S"
    if wl == 1:
        return "I" if s % 2 == 0 else "C"
    return "H" if (dx == 0 or dz == 0 or adx == adz) else "O"


def build_medium(kind, roles, palette):
    """Средний храм 15×9×15 (якорь 7,3,7): ступенчатый реликварий с амбулаторией и 8 колоннами."""
    W = L = 15
    H = 9
    C = 7
    grid = make_grid(W, H, L)

    def put(x, y, z, ch):
        assert ch in palette, f"{kind}: medium role symbol {ch!r} not in palette"
        grid[y][z][x] = ch

    r = 7
    notch = 2
    # 0..2: фундамент и полы
    for y in range(3):
        for z in range(L):
            for x in range(W):
                dx, dz = x - C, z - C
                if not in_oct(dx, dz, r, notch):
                    continue
                d = max(abs(dx), abs(dz))
                s = abs(dx) + abs(dz)
                if y == 0:
                    if oct_edge(dx, dz, r, notch):
                        ch = roles["base2"]
                    elif s in (4, 5, 9, 10):
                        ch = roles["base3"]
                    else:
                        ch = roles["base"]
                elif y == 1:
                    if oct_edge(dx, dz, r, notch):
                        ch = roles["floor_edge"]
                    elif d >= 5:
                        ch = roles["floor2"]
                    elif s in (3, 7):
                        ch = roles["floor2"]
                    else:
                        ch = roles["floor"]
                else:
                    if oct_edge(dx, dz, r, notch):
                        ch = roles["floor_edge"]
                    elif d <= 2:
                        ch = roles["accent"] if (dx == 0 and dz == 0) else roles["floor2"]
                    elif d == 3:
                        ch = roles["floor2"] if (dx == 0 or dz == 0) else roles["floor"]
                    elif d == 4:
                        ch = roles["wall_trim"] if (abs(dx) == 4 and abs(dz) == 4) else roles["floor2"]
                    else:
                        ch = roles["floor"]
                put(x, y, z, ch)
    # 3..5 (y_rel 0..2): стены, внутренний алтарь и амбулатория с колоннами
    for wl, y in enumerate((3, 4, 5)):
        for z in range(L):
            for x in range(W):
                dx, dz = x - C, z - C
                if not in_oct(dx, dz, r, notch):
                    continue
                d = max(abs(dx), abs(dz))
                if d <= 2:
                    continue
                if d == 3:
                    if abs(dx) == 3 and abs(dz) == 3:
                        ch = roles["pillar"] if wl < 2 else roles["pillar2"]
                    elif dx == 0 or dz == 0:
                        ch = roles["wall_band"] if wl == 1 else roles["wall_trim"]
                    else:
                        ch = roles["wall2"] if wl == 0 else roles["wall"]
                    if wl == 2:
                        ch = roles["pillar2"] if (abs(dx) == 3 and abs(dz) == 3) else roles["wall_trim"]
                    put(x, y, z, ch)
                    continue
                if d <= 5:
                    pillar_here = (
                        (abs(dx) == 5 and abs(dz) == 5)
                        or (dx == 0 and abs(dz) == 5)
                        or (dz == 0 and abs(dx) == 5)
                    )
                    if pillar_here:
                        put(x, y, z, roles["pillar"] if wl < 2 else roles["pillar2"])
                    continue
                # внешняя стена (d=6..7)
                if oct_edge(dx, dz, r, notch):
                    ch = roles["wall2"] if wl < 2 else roles["wall_trim"]
                else:
                    ch = roles["wall"]
                if dx == 0 or dz == 0:
                    ch = roles["wall_band"] if wl == 1 else roles["wall_trim"]
                put(x, y, z, ch)
    # 6 (y=3): крыша-терраса
    for z in range(L):
        for x in range(W):
            dx, dz = x - C, z - C
            if not in_oct(dx, dz, r, notch):
                continue
            d = max(abs(dx), abs(dz))
            if oct_edge(dx, dz, r, notch):
                ch = roles["roof_edge"]
            elif d >= 5:
                ch = roles["roof"]
            elif d >= 3:
                ch = roles["roof2"]
            elif dx == 0 and dz == 0:
                ch = roles["light"]
            elif dx == 0 or dz == 0:
                ch = roles["roof_accent"]
            else:
                ch = roles["roof2"]
            put(x, 6, z, ch)
    # 7 (y=4): вторая ступень
    r2, n2 = 5, 2
    for z in range(L):
        for x in range(W):
            dx, dz = x - C, z - C
            if not in_oct(dx, dz, r2, n2):
                continue
            d = max(abs(dx), abs(dz))
            if oct_edge(dx, dz, r2, n2):
                ch = roles["roof_edge"]
            elif d >= 3:
                ch = roles["roof"]
            elif dx == 0 and dz == 0:
                ch = roles["light"]
            elif dx == 0 or dz == 0:
                ch = roles["roof_accent"]
            else:
                ch = roles["roof2"]
            put(x, 7, z, ch)
    # 8 (y=5): венец
    r3, n3 = 3, 1
    for z in range(L):
        for x in range(W):
            dx, dz = x - C, z - C
            if not in_oct(dx, dz, r3, n3):
                continue
            if oct_edge(dx, dz, r3, n3):
                ch = roles["roof_edge"]
            elif dx == 0 and dz == 0:
                ch = roles["light"]
            elif dx == 0 or dz == 0:
                ch = roles["crown2"]
            else:
                ch = roles["crown"]
            put(x, 8, z, ch)
    decorate_medium(kind, grid, C, put)
    return W, H, L, [C, 3, C], grid_to_layers(grid)


def build_large(kind, roles, palette):
    """Большой храм 25×11×25 (якорь 12,3,12): массивная ступенчатая усыпальница."""
    W = L = 25
    H = 11
    C = 12
    grid = make_grid(W, H, L)

    def put(x, y, z, ch):
        assert ch in palette, f"{kind}: large role symbol {ch!r} not in palette"
        grid[y][z][x] = ch

    r12, n12 = 12, 4
    # 0..2: фундамент и полы
    for y in range(3):
        for z in range(L):
            for x in range(W):
                dx, dz = x - C, z - C
                if not in_oct(dx, dz, r12, n12):
                    continue
                d = max(abs(dx), abs(dz))
                s = abs(dx) + abs(dz)
                if y == 0:
                    if oct_edge(dx, dz, r12, n12):
                        ch = roles["base2"]
                    elif s % 9 in (4, 5):
                        ch = roles["base3"]
                    elif d == 8:
                        ch = roles["base2"]
                    else:
                        ch = roles["base"]
                elif y == 1:
                    if oct_edge(dx, dz, r12, n12):
                        ch = roles["floor_edge"]
                    elif d == 9:
                        ch = roles["floor2"]
                    elif s % 8 in (3, 4):
                        ch = roles["floor2"]
                    else:
                        ch = roles["floor"]
                else:
                    if oct_edge(dx, dz, r12, n12):
                        ch = roles["floor_edge"]
                    elif d <= 2:
                        ch = roles["accent"] if (dx == 0 and dz == 0) else roles["floor2"]
                    elif d == 3:
                        ch = roles["floor2"] if (dx == 0 or dz == 0) else roles["floor"]
                    elif d == 4:
                        ch = roles["floor"]
                    elif d <= 6:
                        ch = roles["floor2"] if (dx == 0 or dz == 0 or abs(dx) == 6 or abs(dz) == 6) else roles["floor"]
                    elif d == 7:
                        ch = roles["wall_trim"] if (dx == 0 or dz == 0) else roles["floor_edge"]
                    else:
                        ch = roles["floor"]
                put(x, y, z, ch)
    # 3..5 (y_rel 0..2): стены, внутренний алтарь, амбулатория с 8 колоннами
    for wl, y in enumerate((3, 4, 5)):
        for z in range(L):
            for x in range(W):
                dx, dz = x - C, z - C
                if not in_oct(dx, dz, r12, n12):
                    continue
                d = max(abs(dx), abs(dz))
                if d <= 2:
                    continue
                if d == 3:
                    if abs(dx) == 3 and abs(dz) == 3:
                        ch = roles["pillar"] if wl < 2 else roles["pillar2"]
                    elif dx == 0 or dz == 0:
                        ch = roles["wall_band"] if wl == 1 else roles["wall_trim"]
                    else:
                        ch = roles["wall2"] if wl == 0 else roles["wall"]
                    if wl == 2:
                        ch = roles["pillar2"] if (abs(dx) == 3 and abs(dz) == 3) else roles["wall_trim"]
                    put(x, y, z, ch)
                    continue
                if d <= 6:
                    pillar_here = (
                        (abs(dx) == 6 and abs(dz) == 6)
                        or (dx == 0 and abs(dz) == 6)
                        or (dz == 0 and abs(dx) == 6)
                    )
                    if pillar_here:
                        put(x, y, z, roles["pillar"] if wl < 2 else roles["pillar2"])
                    continue
                # внешняя стена (d=7..12)
                if oct_edge(dx, dz, r12, n12):
                    ch = roles["wall2"] if wl < 2 else roles["wall_trim"]
                else:
                    ch = roles["wall"]
                if dx == 0 or dz == 0:
                    ch = roles["wall_band"] if wl == 1 else roles["wall_trim"]
                elif abs(dx) == abs(dz):
                    ch = roles["wall2"] if wl == 0 else roles["wall"]
                put(x, y, z, ch)
    # 6..7 (y=3..4): две полные крыши-террасы
    for y in (6, 7):
        for z in range(L):
            for x in range(W):
                dx, dz = x - C, z - C
                if not in_oct(dx, dz, r12, n12):
                    continue
                d = max(abs(dx), abs(dz))
                if oct_edge(dx, dz, r12, n12):
                    ch = roles["roof_edge"]
                elif y == 6:
                    if d <= 2:
                        if dx == 0 and dz == 0:
                            ch = roles["light"]
                        elif dx == 0 or dz == 0:
                            ch = roles["roof_accent"]
                        else:
                            ch = roles["roof2"]
                    elif d <= 4:
                        ch = roles["roof2"] if (dx == 0 or dz == 0) else roles["roof"]
                    elif d == 9:
                        ch = roles["roof2"]
                    else:
                        ch = roles["roof"]
                else:
                    if d <= 2:
                        ch = roles["accent"] if (dx == 0 and dz == 0) else roles["roof2"]
                    elif d == 3 or d == 4:
                        ch = roles["roof2"] if (dx == 0 or dz == 0) else roles["roof"]
                    elif d == 8:
                        ch = roles["roof2"]
                    else:
                        ch = roles["roof"]
                put(x, y, z, ch)
    # 8..10 (y=5..7): ступени крыши-зиккурата
    for (y, rr, notch) in ((8, 11, 4), (9, 10, 4), (10, 9, 4)):
        for z in range(L):
            for x in range(W):
                dx, dz = x - C, z - C
                if not in_oct(dx, dz, rr, notch):
                    continue
                d = max(abs(dx), abs(dz))
                if oct_edge(dx, dz, rr, notch):
                    ch = roles["roof_edge"]
                elif d == rr - 1:
                    ch = roles["roof2"] if (dx == 0 or dz == 0) else roles["roof"]
                elif y == 10:
                    if dx == 0 and dz == 0:
                        ch = roles["light"]
                    elif dx == 0 or dz == 0:
                        ch = roles["crown2"]
                    elif d <= 4:
                        ch = roles["crown"]
                    elif d == 6:
                        ch = roles["roof2"]
                    else:
                        ch = roles["roof"]
                else:
                    if dx == 0 and dz == 0:
                        ch = roles["light"]
                    elif dx == 0 or dz == 0:
                        ch = roles["roof_accent"]
                    elif d == rr - 2:
                        ch = roles["roof2"]
                    else:
                        ch = roles["roof"]
                put(x, y, z, ch)
    decorate_large(kind, grid, C, put)
    return W, H, L, [C, 3, C], grid_to_layers(grid)


# ---------------------------------------------------------------------------
# Интерьеры средних и больших храмов: у каждого биома свой рельеф стен,
# полы, ниши/часовни и алтари. Центральная камера 5×3×5 остаётся свободной.
# ---------------------------------------------------------------------------

CORNER_FEATURE = {
    "barrow": ("P", "B", "I"),
    "sun": ("O", "C", "G"),
    "tide": ("D", "B", "L"),
    "jade": ("D", "I", "G"),
    "frost": ("S", "B", "A"),
    "ember": ("B", "G", "L"),
    "void": ("K", "O", "A"),
}
FLOOR_PAD = {
    "barrow": "P", "sun": "Y", "tide": "I", "jade": "D",
    "frost": "P", "ember": "D", "void": "C",
}
FLOOR_PATH = {
    "barrow": "H", "sun": "Y", "tide": "I", "jade": "D",
    "frost": "P", "ember": "D", "void": "P",
}
CHAPEL_FLOOR = {
    "barrow": ("K", "B"), "sun": ("O", "Y"), "tide": ("D", "I"),
    "jade": ("C", "D"), "frost": ("E", "P"), "ember": ("K", "D"),
    "void": ("S", "C"),
}
CHAPEL_URN = {
    "barrow": ("P", "I"), "sun": ("Y", "G"), "tide": ("P", "L"),
    "jade": ("C", "D"), "frost": ("S", "P"), "ember": ("K", "H"),
    "void": ("B", "A"),
}
NICHE_POSITIONS = ((6, 2), (6, -2), (-6, 2), (-6, -2), (2, 6), (-2, 6), (2, -6), (-2, -6))
CHAPEL_AXES = ((1, 0), (-1, 0), (0, 1), (0, -1))


def chapel_wall_ch(kind, u, v, wl, is_back):
    """Материал стен часовни в стене большого храма (u — наружу, v — поперёк)."""
    av = abs(v)
    if kind == "barrow":
        if is_back and av == 0:
            return "B" if wl == 1 else ("H" if wl == 0 else "C")
        if is_back and av == 2 and wl == 0:
            return "I"
        if not is_back and wl == 1:
            return "H"
        return "M" if (u + av) % 2 == 0 else "S"
    if kind == "sun":
        if is_back and av == 0:
            return "G" if wl == 1 else ("Y" if wl == 0 else "O")
        if is_back and av == 1 and wl == 1:
            return "C"
        if not is_back and wl == 1:
            return "K"
        return "O" if (u + av) % 2 == 0 else "C"
    if kind == "tide":
        if is_back and av == 0 and wl == 1:
            return "L"
        if is_back:
            return "C" if (av + wl) % 2 == 0 else "B"
        return "Q" if wl == 1 else ("D" if (u + av) % 2 == 0 else "P")
    if kind == "jade":
        if is_back and av == 0 and wl == 1:
            return "G"
        if (is_back and (av == 0 or wl == 1)) or (not is_back and u == 9):
            return "I"
        return "D" if (u + av + wl) % 2 == 0 else "B"
    if kind == "frost":
        if is_back and av == 0 and wl == 1:
            return "A"
        if not is_back and wl == 1:
            return "P"
        if is_back and av == 1 and wl == 0:
            return "B"
        return "E" if (u + av) % 2 == 0 else "T"
    if kind == "ember":
        if is_back and av == 0 and wl == 1:
            return "G"
        if is_back and (av + wl) % 2 == 0:
            return "D"
        if not is_back and wl == 1:
            return "X"
        return "P" if (u + av) % 2 == 0 else "K"
    # void
    if is_back and av == 0 and wl == 1:
        return "A"
    if is_back and av == 1 and wl == 1:
        return "C"
    if not is_back and wl == 1:
        return "I"
    return "O" if (u + av + wl) % 3 == 0 else ("B" if (u + av) % 2 == 0 else "S")


def decorate_medium(kind, grid, C, put_abs):
    """Средний храм: арки в камеру, рельеф стен, ниши/угловые святилища по биому."""
    def setb(dx, y, dz, ch):
        put_abs(C + dx, y, C + dz, ch)

    def carve(dx, y, dz):
        grid[y][C + dz][C + dx] = "."

    # Арки из амбулатории в центральную камеру (y=3..4, перемычка y=5 остаётся)
    for dx, dz in ((3, 0), (-3, 0), (0, 3), (0, -3)):
        carve(dx, 3, dz)
        carve(dx, 4, dz)

    # Рельеф внутренней стены (кольцо d==6) по биому
    for y in (3, 4, 5):
        wl = y - 3
        for dz in range(-6, 7):
            for dx in range(-6, 7):
                if max(abs(dx), abs(dz)) != 6:
                    continue
                setb(dx, y, dz, wall_relief(kind, dx, dz, wl, 6))

    # Ниши в стене у 4 «нишевых» биомов
    if kind in ("barrow", "frost", "ember", "void"):
        for idx, (dx, dz) in enumerate(NICHE_POSITIONS):
            carve(dx, 3, dz)
            carve(dx, 4, dz)
            if kind == "barrow":
                setb(dx, 3, dz, "B")
            elif kind == "frost":
                setb(dx, 3, dz, "P")
                setb(dx, 4, dz, "B")
            elif kind == "ember":
                setb(dx, 3, dz, "B")
                setb(dx, 4, dz, "H" if idx % 2 == 0 else "L")
            else:  # void
                setb(dx, 3, dz, "O")
                setb(dx, 4, dz, "A")

    # Угловые святилища и акцентные плиты пола вокруг них
    pad = FLOOR_PAD[kind]
    feature = CORNER_FEATURE[kind]
    for sx in (-1, 1):
        for sz in (-1, 1):
            for ox, oz in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
                dx, dz = sx * 4 + ox, sz * 4 + oz
                if 3 < max(abs(dx), abs(dz)) <= 5 and in_oct(dx, dz, 7, 2):
                    grid[2][C + dz][C + dx] = pad
            for h, ch in enumerate(feature):
                setb(sx * 4, 3 + h, sz * 4, ch)


def decorate_large(kind, grid, C, put_abs):
    """Большой храм: арки, ковровая дорожка, рельеф, 4 боковые часовни в стене."""
    def setb(dx, y, dz, ch):
        put_abs(C + dx, y, C + dz, ch)

    def carve(dx, y, dz):
        grid[y][C + dz][C + dx] = "."

    # Арки из амбулатории в центральную камеру
    for dx, dz in ((3, 0), (-3, 0), (0, 3), (0, -3)):
        carve(dx, 3, dz)
        carve(dx, 4, dz)

    # Дорожка по осям в амбулатории (d=4..6) и плиты вокруг угловых святилищ
    path = FLOOR_PATH[kind]
    for d in range(4, 7):
        for dx, dz in ((0, d), (0, -d), (d, 0), (-d, 0)):
            grid[2][C + dz][C + dx] = path
    pad = FLOOR_PAD[kind]
    for sx in (-1, 1):
        for sz in (-1, 1):
            for ox, oz in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
                dx, dz = sx * 5 + ox, sz * 5 + oz
                grid[2][C + dz][C + dx] = pad

    # Рельеф внутренней стены (кольцо d==7, до вырубания часовен)
    for y in (3, 4, 5):
        wl = y - 3
        for dz in range(-7, 8):
            for dx in range(-7, 8):
                if max(abs(dx), abs(dz)) != 7:
                    continue
                setb(dx, y, dz, wall_relief(kind, dx, dz, wl, 7))

    # 4 осевые часовни в толще стены (u=7..10, v=-2..2, вход 3 широкий)
    border_floor, inner_floor = CHAPEL_FLOOR[kind]
    for ax, az in CHAPEL_AXES:
        px, pz = -az, ax  # перпендикуляр

        def cpos(u, v):
            return ax * u + px * v, az * u + pz * v

        for u in range(7, 11):
            for v in range(-2, 3):
                if u == 7 and abs(v) == 2:
                    continue
                dx, dz = cpos(u, v)
                for y in (3, 4, 5):
                    carve(dx, y, dz)
                ch = inner_floor if (abs(v) <= 1 and u >= 8) else border_floor
                setb(dx, 2, dz, ch)

        # Облицовка задней и боковых стен часовни
        for v in range(-2, 3):
            dx, dz = cpos(11, v)
            for y in (3, 4, 5):
                setb(dx, y, dz, chapel_wall_ch(kind, 11, v, y - 3, True))
        for u in (8, 9, 10):
            for v in (-3, 3):
                dx, dz = cpos(u, v)
                for y in (3, 4, 5):
                    setb(dx, y, dz, chapel_wall_ch(kind, u, v, y - 3, False))

        def cput(u, y, v, ch):
            dx, dz = cpos(u, v)
            setb(dx, y, dz, ch)

        # Порог-ступень перед алтарём и парные подставки-урны у входа в часовню
        for v in (-1, 0, 1):
            cput(9, 3, v, border_floor)
        urn_base, urn_top = CHAPEL_URN[kind]
        for v in (-2, 2):
            cput(8, 3, v, urn_base)
            cput(8, 4, v, urn_top)

        if kind == "barrow":
            for v in (-2, 2):
                for u in (9, 10):
                    cput(u, 3, v, "P")
                    cput(u, 4, v, "B")
            cput(10, 3, 0, "H")
            cput(10, 4, 0, "B")
            cput(10, 5, 0, "I")
        elif kind == "sun":
            cput(10, 3, 0, "C")
            cput(10, 4, 0, "O")
            cput(10, 5, 0, "G")
            for v in (-2, 2):
                cput(9, 3, v, "O")
                cput(9, 4, v, "G")
        elif kind == "tide":
            cput(10, 3, 0, "B")
            cput(10, 4, 0, "Q")
            cput(10, 5, 0, "L")
            for v in (-2, 2):
                cput(9, 3, v, "D")
                cput(9, 4, v, "K" if v > 0 else "N")
        elif kind == "jade":
            cput(10, 3, 0, "A")
            cput(10, 4, 0, "I")
            cput(10, 5, 0, "G")
            for v in (-2, 2):
                cput(9, 3, v, "C")
                cput(9, 4, v, "D")
        elif kind == "frost":
            for v in (-2, 2):
                for u in (9, 10):
                    cput(u, 3, v, "P")
                    cput(u, 4, v, "B")
            cput(10, 3, 0, "S")
            cput(10, 4, 0, "B")
            cput(10, 5, 0, "A")
        elif kind == "ember":
            cput(10, 3, 0, "B")
            cput(10, 4, 0, "G")
            cput(10, 5, 0, "L")
            for v in (-2, 2):
                cput(9, 3, v, "K")
                cput(9, 4, v, "H" if v > 0 else "L")
        else:  # void
            cput(10, 3, 0, "K")
            cput(10, 4, 0, "O")
            cput(10, 5, 0, "A")
            for v in (-2, 2):
                cput(9, 3, v, "O")
                cput(9, 4, v, "A")

    # Угловые святилища амбулатории: центральный шпиль и две боковые колонны
    feature = CORNER_FEATURE[kind]
    for sx in (-1, 1):
        for sz in (-1, 1):
            for h, ch in enumerate(feature):
                setb(sx * 5, 3 + h, sz * 5, ch)
            for ox, oz in ((1, 0), (0, 1)):
                dx, dz = sx * 5 - sx * ox, sz * 5 - sz * oz
                setb(dx, 3, dz, feature[0])
                setb(dx, 4, dz, feature[1])


def classify_damage(layers, palette, anchor):
    """Классификация твёрдых клеток: 1 — внешняя оболочка, 2 — внутренние стены/пол/потолок, 3 — глубокий массив."""
    H = len(layers)
    L = len(layers[0])
    W = len(layers[0][0])
    ax, ay, az = anchor
    outside = [[[False] * W for _ in range(L)] for _ in range(H)]

    def is_solid(x, y, z):
        return 0 <= x < W and 0 <= z < L and 0 <= y < H and layers[y][z][x] in palette

    for y in range(H):
        layer = layers[y]
        q = deque()
        for x in range(W):
            for z in (0, L - 1):
                if layer[z][x] not in palette and not outside[y][z][x]:
                    outside[y][z][x] = True
                    q.append((x, z))
        for z in range(L):
            for x in (0, W - 1):
                if layer[z][x] not in palette and not outside[y][z][x]:
                    outside[y][z][x] = True
                    q.append((x, z))
        while q:
            x, z = q.popleft()
            for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nx, nz = x + dx, z + dz
                if 0 <= nx < W and 0 <= nz < L and not outside[y][nz][nx] and layer[nz][nx] not in palette:
                    outside[y][nz][nx] = True
                    q.append((nx, nz))

    classes = {}
    for y in range(H):
        for z in range(L):
            for x in range(W):
                if layers[y][z][x] not in palette:
                    continue
                ext = False
                if x == 0 or x == W - 1 or z == 0 or z == L - 1:
                    ext = True
                if not ext:
                    for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                        nx, nz = x + dx, z + dz
                        if 0 <= nx < W and 0 <= nz < L and layers[y][nz][nx] not in palette and outside[y][nz][nx]:
                            ext = True
                            break
                if not ext:
                    if y == H - 1:
                        ext = True
                    elif layers[y + 1][z][x] not in palette and outside[y + 1][z][x]:
                        ext = True
                if ext:
                    classes[(x, y, z)] = 1
                    continue
                interior = False
                for dx, dy, dz in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
                    nx, ny, nz = x + dx, y + dy, z + dz
                    if 0 <= nx < W and 0 <= ny < H and 0 <= nz < L and layers[ny][nz][nx] not in palette:
                        interior = True
                        break
                classes[(x, y, z)] = 2 if interior else 3
    return classes


def validate_and_write(kind, variant, design_or_built, palette=None, title=None):
    cfg = SIZES[variant]
    if variant == "small":
        palette = design_or_built["palette"]
        width, height, length = cfg["width"], cfg["height"], cfg["length"]
        anchor = list(cfg["anchor"])
        title = design_or_built["title"]
        layers = clean_layers(design_or_built["layers"])
        if kind == "sun":
            layers = [[row.replace("R", "A") for row in layer] for layer in layers]
    else:
        width, height, length, anchor, layers = design_or_built
        title = f"{DESIGNS[kind]['title']} — {variant} {width}×{height}×{length}"
    ax, ay, az = anchor
    # палитра
    for sym, block_id in palette.items():
        assert len(sym) == 1 and sym not in ".R", f"{kind}: bad palette symbol {sym!r}"
        assert block_id.startswith("minecraft:"), f"{kind}: non-vanilla block {block_id}"
        low = block_id.lower()
        for bad in FORBIDDEN_PARTS:
            if bad in low:
                raise AssertionError(f"{kind}: forbidden block type {block_id}")
        for bad in BIOME_FORBIDDEN[kind]:
            if bad in low:
                raise AssertionError(f"{kind}: block {block_id} doesn't fit biome theme ({bad})")
    # размеры и символы
    assert len(layers) == height, f"{kind}/{variant}: layers count"
    solid = 0
    counts = {}
    solid_cells = set()
    for y in range(height):
        assert len(layers[y]) == length, f"{kind}/{variant}: rows in layer {y}"
        for z in range(length):
            row = layers[y][z]
            assert len(row) == width, f"{kind}/{variant}: row width layer {y} row {z}"
            for x in range(width):
                c = row[x]
                assert c == "." or c in palette, f"{kind}/{variant}: unknown symbol {c!r} at {x},{y},{z}"
                if c in palette:
                    counts[c] = counts.get(c, 0) + 1
                    solid += 1
                    solid_cells.add((x, y, z))
    assert solid >= cfg["min_solid"], f"{kind}/{variant}: only {solid} solid blocks (<{cfg['min_solid']})"
    # центральная камера 5×3×5 свободна
    for dy in range(3):
        for dz in range(-2, 3):
            for dx in range(-2, 3):
                c = layers[ay + dy][az + dz][ax + dx]
                assert c == ".", f"{kind}/{variant}: central chamber blocked at {dx},{dy},{dz}"
    # связность/опора
    seen = set()
    q = deque()
    for (x, y, z) in solid_cells:
        if y == 0:
            seen.add((x, y, z))
            q.append((x, y, z))
    while q:
        x, y, z = q.popleft()
        for dx, dy, dz in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
            n = (x + dx, y + dy, z + dz)
            if n in solid_cells and n not in seen:
                seen.add(n)
                q.append(n)
    floating = solid_cells - seen
    assert not floating, f"{kind}/{variant}: floating blocks: {sorted(floating)[:10]}"
    # руины: классы повреждения и матожидание
    outer = cfg["outer"]
    inner = cfg["inner"]
    assert 1.0 > outer > inner > 0.0
    classes = classify_damage(layers, palette, anchor)
    ext_count = sum(1 for v in classes.values() if v == 1)
    int_count = sum(1 for v in classes.values() if v == 2)
    deep_count = sum(1 for v in classes.values() if v == 3)
    assert ext_count > 0 and int_count > 0, f"{kind}/{variant}: no exterior/interior cells"
    expected_post = solid - ext_count * outer - int_count * inner
    assert expected_post >= cfg["min_expected"], (
        f"{kind}/{variant}: expected post-damage {expected_post:.0f} < {cfg['min_expected']}")
    if cfg["max_expected"] is not None:
        assert expected_post <= cfg["max_expected"], (
            f"{kind}/{variant}: expected post-damage {expected_post:.0f} > {cfg['max_expected']}")
    data = {
        "kind": kind,
        "variant": variant,
        "width": width,
        "height": height,
        "length": length,
        "anchor": anchor,
        "ruin": {"outer_chance": outer, "inner_chance": inner},
        "palette": palette,
        "layers": layers,
    }
    os.makedirs(OUT_DIR, exist_ok=True)
    filename = kind + cfg["suffix"] + ".json"
    path = os.path.join(OUT_DIR, filename)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, ensure_ascii=False, indent=2)
        f.write("\n")
    lines = [
        f"{kind}/{variant}: {title}",
        f"  solid={solid}, damage classes: outer={ext_count} (p={outer}), inner={int_count} (p={inner}), deep={deep_count}",
        f"  expected post-ruin={expected_post:.0f}; connected/supported OK; central 5x3x5 free OK; palette={len(palette)}",
        "  counts: " + ", ".join(f"{k}={counts.get(k, 0)}" for k in sorted(palette)),
        "",
    ]
    return "\n".join(lines), solid, expected_post


def main():
    report = ["Temple structure templates validation (generated by tools/gen_temple_templates.py)", ""]
    total = 0
    for kind, design in DESIGNS.items():
        palette = design["palette"]
        roles = ROLES[kind]
        text, _, _ = validate_and_write(kind, "small", design)
        report.append(text)
        total += 1
        built = build_medium(kind, roles, palette)
        text, _, _ = validate_and_write(kind, "medium", built, palette)
        report.append(text)
        total += 1
        built = build_large(kind, roles, palette)
        text, _, _ = validate_and_write(kind, "large", built, palette)
        report.append(text)
        total += 1
    report.append(f"TOTAL templates: {total} (7 kinds × small/medium/large); all checks passed.")
    with open(REPORT, "w", encoding="utf-8") as f:
        f.write("\n".join(report) + "\n")
    print("\n".join(report))


if __name__ == "__main__":
    main()
