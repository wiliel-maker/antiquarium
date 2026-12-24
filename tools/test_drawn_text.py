import sys, os
sys.path.insert(0, os.path.dirname(__file__))
from PIL import Image
from drawn_text import draw_text, GLYPHS

im = Image.new("RGBA", (680, 360), (231, 211, 172, 255))
y = 20
y += draw_text(im, "ДНЕВНИК ИССЛЕДОВАТЕЛЯ", 30, y, 40, (74, 52, 34, 255), 620, "center", seed=1) + 14
y += draw_text(im, "ОДИН ЧУДАК РЕШИЛ ВСТАВИТЬ СТЁКЛА, ПРОМОЧЕННЫЕ В РАДУГЕ, В МЕДНУЮ ОПРАВУ И НАДЕТЬ НА ГЛАЗА. СКВОЗЬ НИХ ЗЕМЛЯ СТАНОВИТСЯ ПРОЗРАЧНОЙ, НО ТОЛЬКО ДЛЯ ТЕХ ХРАМОВ, ЧТО УЖЕ ОДНАЖДЫ ПОКАЗАЛИСЬ ТЕБЕ САМИ.", 30, y, 21, (64, 46, 30, 255), 620, "left", seed=2) + 10
y += draw_text(im, "ХРАМ ОЧИЩЕН БОЛЬШЕ ЧЕМ НА 80%: 8 ИЗ 9 ПЛАСТОВ. КООРДИНАТЫ: X: 123 Y: -45 Z: 6789", 30, y, 19, (96, 66, 38, 255), 620, "left", seed=3)
im.save(os.path.join(os.path.dirname(__file__), "drawn_text_preview.png"))
print("glyphs:", len(GLYPHS), "has А:", "А" in GLYPHS)
