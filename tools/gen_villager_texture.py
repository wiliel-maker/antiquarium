#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Текстура профессии жителя-археолога (antiquarium:archaeologist).
Curios-слои профессии рисуются поверх базового жителя; берём раскладку 64×64
ванильного библиотекаря (шляпа + фартук) и перекрашиваем в палитру исследователя:
коричневая кожаная шляпа с латунной лентой, хаки-жилет, бирюзовые линзы-заклёпки."""
from __future__ import annotations

import os
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
SRC = os.path.join(ROOT, "tools", "van_librarian.png")
OUT_DIR = os.path.join(ROOT, "src", "main", "resources", "assets", "antiquarium", "textures", "entity", "villager", "profession")
os.makedirs(OUT_DIR, exist_ok=True)

# исходный цвет (RGB) -> новый цвет
COLOR_MAP = {
    # красная шляпа -> кожаная коричневая
    (154, 35, 35): (112, 70, 38),
    (126, 26, 26): (88, 54, 29),
    (94, 16, 16): (64, 39, 21),
    (182, 10, 10): (138, 90, 50),
    # золотая лента -> латунь
    (230, 213, 120): (236, 200, 116),
    (177, 134, 72): (168, 126, 62),
    (239, 216, 168): (244, 222, 166),
    # бело-серая одежда -> хаки/оливковый жилет
    (232, 230, 221): (212, 198, 164),
    (199, 198, 191): (184, 168, 134),
    (171, 171, 160): (152, 138, 106),
    (139, 139, 127): (122, 110, 82),
    (119, 119, 109): (102, 92, 68),
    (194, 185, 166): (172, 156, 120),
    # кожаный ремень
    (115, 68, 33): (94, 60, 34),
    (77, 49, 28): (62, 40, 22),
    # бирюзовые вставки
    (191, 236, 251): (120, 224, 240),
}


def main() -> None:
    base = Image.open(SRC).convert("RGBA")
    px = base.load()
    out = Image.new("RGBA", base.size, (0, 0, 0, 0))
    opx = out.load()
    for y in range(base.height):
        for x in range(base.width):
            r, g, b, a = px[x, y]
            if a == 0:
                continue
            nr, ng, nb = COLOR_MAP.get((r, g, b), (r, g, b))
            opx[x, y] = (nr, ng, nb, a)
    out.save(os.path.join(OUT_DIR, "archaeologist.png"), optimize=True)
    with open(os.path.join(OUT_DIR, "archaeologist.png.mcmeta"), "w", encoding="utf-8", newline="\n") as fh:
        fh.write('{\n  "villager": {\n    "hat": "full"\n  }\n}\n')
    # увеличенное превью для проверки
    out.resize((out.width * 4, out.height * 4), Image.NEAREST).save(os.path.join(ROOT, "tools", "preview_villager_archaeologist.png"))
    print("villager texture generated")


if __name__ == "__main__":
    main()
