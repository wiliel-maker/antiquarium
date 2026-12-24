#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Генерирует Java-класс AtlasFont из штриховых глифов drawn_text.py,
чтобы все кастомные экраны мода рисовали текст тем же «атласным» шрифтом."""
from __future__ import annotations

import os
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
sys.path.insert(0, os.path.dirname(__file__))
from drawn_text import GLYPHS  # noqa: E402

OUT = os.path.join(ROOT, "src", "main", "java", "com", "wiliel", "antiquarium", "client", "AtlasFont.java")

lines = []
for ch in sorted(GLYPHS.keys()):
    strokes = GLYPHS[ch]
    encoded_strokes = []
    for stroke in strokes:
        pts = " ".join(f"{x:.3f},{y:.3f}" for x, y in stroke)
        encoded_strokes.append(pts)
    lines.append(f"{ch}=>{'|'.join(encoded_strokes)}")
glyph_block = "\n".join(lines)

JAVA = '''package com.wiliel.antiquarium.client;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * «Атласный» штриховой шрифт (порт tools/drawn_text.py) для всех кастомных экранов мода:
 * буквы рисуются короткими штрихами, без системных и стандартных шрифтов Minecraft.
 * Чтобы интерфейсы не лагали, каждая строка один раз растрируется в маленькую
 * динамическую текстуру и кэшируется; при отрисовке — один blit на строку вместо
 * десятков тысяч вызовов fill() каждый кадр.
 * Данные глифов сгенерированы tools/gen_atlas_font.py.
 */
public final class AtlasFont {
	private static final float SPACE_W = 0.42f;
	private static final float ADVANCE_W = 0.76f;
	private static final float NARROW_W = 0.42f;
	private static final String NARROW = ".,:;!|'\\"()";
	private static final String LATIN_ALIASES = "ABCEHKMOPT";
	private static final int CACHE_LIMIT = 320;

	private static final Map<Character, float[][]> GLYPHS = new HashMap<>();
	private static final Map<LineKey, CachedLine> LINE_CACHE = new LinkedHashMap<>(128, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<LineKey, CachedLine> eldest) {
			if (size() > CACHE_LIMIT) {
				Minecraft mc = Minecraft.getInstance();
				if (mc != null) {
					mc.getTextureManager().release(eldest.getValue().id());
				}
				return true;
			}
			return false;
		}
	};
	private static int nextTextureId;

	private record LineKey(String text, float size) {
	}

	private record CachedLine(Identifier id, int width, int height) {
	}

	static {
		String data = """
%s
				""";
		for (String line : data.split("\\\\R")) {
			if (line.length() < 3) {
				continue;
			}
			int split = line.indexOf("=>");
			if (split <= 0) {
				continue;
			}
			char ch = line.charAt(0);
			String body = line.substring(split + 2);
			String[] strokesRaw = body.split("\\\\|");
			float[][] strokes = new float[strokesRaw.length][];
			for (int s = 0; s < strokesRaw.length; s++) {
				String[] pts = strokesRaw[s].split(" ");
				float[] flat = new float[pts.length * 2];
				for (int i = 0; i < pts.length; i++) {
					String[] xy = pts[i].split(",");
					flat[i * 2] = Float.parseFloat(xy[0]);
					flat[i * 2 + 1] = Float.parseFloat(xy[1]);
				}
				strokes[s] = flat;
			}
			GLYPHS.put(ch, strokes);
		}
	}

	private AtlasFont() {
	}

	private static String normalize(String text) {
		if (text == null) {
			return "";
		}
		String upper = text.toUpperCase(Locale.ROOT).replace('Ё', 'Ё').replace('’', '\\'').replace('`', '\\'');
		upper = upper.replace("–", "-").replace("−", "-").replace("…", "...").replace("→", ">").replace("←", "<");
		return upper;
	}

	@SuppressWarnings("unchecked")
	private static float[][] glyph(char ch) {
		float[][] direct = GLYPHS.get(ch);
		if (direct != null) {
			return direct;
		}
		// латинские A B C E H K M O P T совпадают по форме с кириллическими
		int idx = LATIN_ALIASES.indexOf(ch);
		if (idx >= 0) {
			char cyr = "АВСЕНКМОРТ".charAt(idx);
			return GLYPHS.get(cyr);
		}
		return null;
	}

	public static float charWidth(char ch) {
		if (ch == ' ') {
			return SPACE_W;
		}
		return NARROW.indexOf(ch) >= 0 ? NARROW_W : ADVANCE_W;
	}

	public static float width(String text, float size) {
		float max = 0f;
		for (String line : normalize(text).split("\\n", -1)) {
			float w = 0f;
			for (int i = 0; i < line.length(); i++) {
				w += charWidth(line.charAt(i)) * size;
			}
			max = Math.max(max, w);
		}
		return max;
	}

	public static List<String> wrap(String text, float size, float maxWidth) {
		List<String> lines = new ArrayList<>();
		for (String paragraph : normalize(text).split("\\n", -1)) {
			if (paragraph.isBlank()) {
				lines.add("");
				continue;
			}
			if (maxWidth <= 0f) {
				lines.add(paragraph);
				continue;
			}
			String current = "";
			for (String word : paragraph.split(" ")) {
				String candidate = current.isEmpty() ? word : current + " " + word;
				if (current.isEmpty() || lineWidth(candidate, size) <= maxWidth) {
					current = candidate;
				} else {
					lines.add(current);
					current = word;
				}
			}
			if (!current.isEmpty()) {
				lines.add(current);
			}
		}
		return lines;
	}

	private static float lineWidth(String line, float size) {
		float w = 0f;
		for (int i = 0; i < line.length(); i++) {
			w += charWidth(line.charAt(i)) * size;
		}
		return w;
	}

	public static float blockHeight(String text, float size, float maxWidth, float lineSpacing) {
		List<String> lines = wrap(text, size, maxWidth);
		if (lines.isEmpty()) {
			return 0f;
		}
		return (lines.size() - 1) * size * lineSpacing + size * 1.16f;
	}

	/** Подбирает кегль под рамку и рисует многострочный текст; возвращает высоту блока. */
	public static float drawFit(GuiGraphicsExtractor g, String text, float x, float y, float maxWidth, float maxHeight,
			float startSize, float minSize, int color, String align, float lineSpacing) {
		float size = startSize;
		while (size > minSize && blockHeight(text, size, maxWidth, lineSpacing) > maxHeight) {
			size -= 0.5f;
		}
		return drawWrapped(g, text, x, y, maxWidth, size, color, align, lineSpacing);
	}

	/** Многострочный текст с переносом по словам. */
	public static float drawWrapped(GuiGraphicsExtractor g, String text, float x, float y, float maxWidth,
			float size, int color, String align, float lineSpacing) {
		List<String> lines = wrap(text, size, maxWidth);
		float lineH = size * lineSpacing;
		float cursorY = y;
		for (String line : lines) {
			float lw = lineWidth(line, size);
			float sx = x;
			if ("center".equals(align)) {
				sx = x + (maxWidth - lw) / 2f;
			} else if ("right".equals(align)) {
				sx = x + maxWidth - lw;
			}
			drawLine(g, line, sx, cursorY, size, color);
			cursorY += lineH;
		}
		return cursorY - y;
	}

	/** Одна строка слева от x; возвращает ширину. */
	public static float draw(GuiGraphicsExtractor g, String text, float x, float y, float size, int color) {
		float w = 0f;
		for (String line : normalize(text).split("\\n", -1)) {
			drawLine(g, line, x, y, size, color);
			w = Math.max(w, lineWidth(line, size));
			y += size * 1.3f;
		}
		return w;
	}

	/** Одна строка с центром в cx. */
	public static float drawCentered(GuiGraphicsExtractor g, String text, float cx, float y, float size, int color) {
		String norm = normalize(text);
		float w = width(norm, size);
		draw(g, norm, cx - w / 2f, y, size, color);
		return w;
	}

	/** Одна строка, выровненная по правому краю rightX. */
	public static float drawRight(GuiGraphicsExtractor g, String text, float rightX, float y, float size, int color) {
		String norm = normalize(text);
		float w = width(norm, size);
		draw(g, norm, rightX - w, y, size, color);
		return w;
	}

	/** Подгоняет одну строку по ширине (не уменьшает меньше minSize) и рисует по центру/слева. */
	public static float drawFittedLine(GuiGraphicsExtractor g, String text, float x, float y, float maxWidth,
			float startSize, float minSize, int color, String align) {
		String norm = normalize(text);
		float size = startSize;
		while (size > minSize && width(norm, size) > maxWidth) {
			size -= 0.5f;
		}
		float w = width(norm, size);
		float sx = x;
		if ("center".equals(align)) {
			sx = x + (maxWidth - w) / 2f;
		} else if ("right".equals(align)) {
			sx = x + maxWidth - w;
		}
		draw(g, norm, sx, y, size, color);
		return size;
	}

	private static void drawLine(GuiGraphicsExtractor g, String line, float x, float y, float size, int color) {
		if (line.isEmpty() || (color >>> 24) == 0) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc == null) {
			return;
		}
		CachedLine tex = lineTexture(line, size);
		g.blit(RenderPipelines.GUI_TEXTURED, tex.id(), Math.round(x), Math.round(y), 0f, 0f,
			tex.width(), tex.height(), tex.width(), tex.height(), tex.width(), tex.height(), color);
	}

	/** Возвращает (и при необходимости создаёт) текстуру строки: белые штрихи на прозрачном фоне. */
	private static CachedLine lineTexture(String line, float size) {
		LineKey key = new LineKey(line, size);
		CachedLine cached = LINE_CACHE.get(key);
		if (cached != null) {
			return cached;
		}
		float advance = lineWidth(line, size);
		int width = Math.max(1, (int) Math.ceil(advance) + 2);
		int height = Math.max(1, (int) Math.ceil(1.24f * size) + 2);
		NativeImage image = new NativeImage(width, height, true);
		rasterize(image, line, size);
		Identifier id = Identifier.fromNamespaceAndPath("antiquarium", "dynamic/font_" + (nextTextureId++));
		Minecraft mc = Minecraft.getInstance();
		if (mc != null) {
			mc.getTextureManager().register(id, new DynamicTexture(() -> "antiquarium font line", image));
		}
		cached = new CachedLine(id, width, height);
		LINE_CACHE.put(key, cached);
		return cached;
	}

	private static void rasterize(NativeImage image, String line, float size) {
		int imageW = image.getWidth();
		int imageH = image.getHeight();
		float cursor = 0f;
		float baseY = 0.16f * size;
		float stroke = Math.max(1f, size * 0.07f);
		for (int i = 0; i < line.length(); i++) {
			char ch = line.charAt(i);
			if (ch == ' ') {
				cursor += SPACE_W * size;
				continue;
			}
			float[][] strokes = glyph(ch);
			if (strokes != null) {
				for (float[] strokePts : strokes) {
					if (strokePts.length == 2) {
						dab(image, imageW, imageH, cursor + strokePts[0] * size, baseY + strokePts[1] * size, stroke);
						continue;
					}
					for (int p = 0; p + 3 < strokePts.length; p += 2) {
						float ax = cursor + strokePts[p] * size;
						float ay = baseY + strokePts[p + 1] * size;
						float bx = cursor + strokePts[p + 2] * size;
						float by = baseY + strokePts[p + 3] * size;
						float dx = bx - ax;
						float dy = by - ay;
						int steps = Math.max(1, (int) Math.ceil(Math.sqrt(dx * dx + dy * dy) / 0.55f));
						for (int s = 0; s <= steps; s++) {
							float t = (float) s / steps;
							dab(image, imageW, imageH, ax + dx * t, ay + dy * t, stroke);
						}
					}
				}
			}
			cursor += charWidth(ch) * size;
		}
	}

	private static void dab(NativeImage image, int imageW, int imageH, float px, float py, float stroke) {
		int side = Math.max(1, Math.round(stroke));
		int x0 = Math.round(px - side * 0.5f);
		int y0 = Math.round(py - side * 0.5f);
		int x1 = Math.min(imageW, x0 + side);
		int y1 = Math.min(imageH, y0 + side);
		for (int yy = Math.max(0, y0); yy < y1; yy++) {
			for (int xx = Math.max(0, x0); xx < x1; xx++) {
				image.setPixel(xx, yy, 0xFFFFFFFF);
			}
		}
	}
}
''' % glyph_block

os.makedirs(os.path.dirname(OUT), exist_ok=True)
with open(OUT, "w", encoding="utf-8") as f:
    f.write(JAVA)
print("AtlasFont.java written, glyphs:", len(GLYPHS))
