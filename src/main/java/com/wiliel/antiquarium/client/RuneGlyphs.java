package com.wiliel.antiquarium.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Пиксельные руны 7×7 для мини-игр реставрации: «пары рун» маски шамана и
 * «зеркальное отражение» обсидиановой слезы. Хранятся как 7 строк по 7 бит
 * (старший бит — левый столбец).
 */
final class RuneGlyphs {
	static final String[][] PATTERNS = {
		{ // 0: стрела
			"...#...",
			"..###..",
			".#.#.#.",
			"#..#..#",
			"...#...",
			"...#...",
			"...#..."
		},
		{ // 1: ромб
			"...#...",
			"..###..",
			".#...#.",
			"#..#..#",
			".#...#.",
			"..###..",
			"...#..."
		},
		{ // 2: крест
			"...#...",
			"...#...",
			"...#...",
			"#######",
			"...#...",
			"...#...",
			"...#..."
		},
		{ // 3: песочные часы
			"#######",
			".#...#.",
			"..###..",
			"...#...",
			"..###..",
			".#...#.",
			"#######"
		},
		{ // 4: арка
			"#######",
			"#.....#",
			".#...#.",
			"..#.#..",
			"...#...",
			"...#...",
			"...#..."
		},
		{ // 5: зигзаг (асимметричная)
			"##.....",
			"..#....",
			"..###..",
			".....#.",
			".....##",
			"...#...",
			"...###."
		},
		{ // 6: ключ (асимметричная)
			"..####.",
			"..#....",
			"..#....",
			"..#....",
			"..#....",
			".###...",
			"..#...."
		},
		{ // 7: крыло (асимметричная)
			"..#....",
			"..##...",
			"..###..",
			".###.#.",
			"..#..#.",
			".##....",
			"#......"
		},
		{ // 8: топор (асимметричная)
			"..###..",
			"..#.#..",
			"..#.#..",
			"..#.#..",
			"..####.",
			"..#....",
			"..#...."
		},
		{ // 9: комета (асимметричная)
			"...#...",
			"..##...",
			".#.##..",
			"#...#..",
			".#.....",
			"..##...",
			"...#..."
		}
	};

	/** Индексы рун, у которых оригинал, отражения и повороты попарно различны. */
	static final int[] ASYMMETRIC = {5, 6, 7, 8, 9};

	static final int[][] RUNES = new int[PATTERNS.length][];

	static {
		for (int i = 0; i < PATTERNS.length; i++) {
			RUNES[i] = parse(PATTERNS[i]);
		}
	}

	private RuneGlyphs() {
	}

	private static int[] parse(String[] rows) {
		int[] glyph = new int[7];
		for (int r = 0; r < 7; r++) {
			int bits = 0;
			for (int c = 0; c < 7; c++) {
				if (rows[r].charAt(c) == '#') {
					bits |= 1 << (6 - c);
				}
			}
			glyph[r] = bits;
		}
		return glyph;
	}

	private static int reverse7(int row) {
		int out = 0;
		for (int c = 0; c < 7; c++) {
			if ((row & (1 << (6 - c))) != 0) {
				out |= 1 << c;
			}
		}
		return out;
	}

	/** Отражение слева направо — как в зеркале. */
	static int[] flipH(int[] glyph) {
		int[] out = new int[7];
		for (int r = 0; r < 7; r++) {
			out[r] = reverse7(glyph[r]);
		}
		return out;
	}

	/** Отражение сверху вниз. */
	static int[] flipV(int[] glyph) {
		int[] out = new int[7];
		for (int r = 0; r < 7; r++) {
			out[r] = glyph[6 - r];
		}
		return out;
	}

	static int[] rotate180(int[] glyph) {
		return flipH(flipV(glyph));
	}

	static void draw(GuiGraphicsExtractor graphics, int[] glyph, int x0, int y0, int cell, int color) {
		for (int r = 0; r < 7; r++) {
			int row = glyph[r];
			for (int c = 0; c < 7; c++) {
				if ((row & (1 << (6 - c))) != 0) {
					int px = x0 + c * cell;
					int py = y0 + r * cell;
					graphics.fill(px, py, px + cell, py + cell, color);
				}
			}
		}
	}
}
