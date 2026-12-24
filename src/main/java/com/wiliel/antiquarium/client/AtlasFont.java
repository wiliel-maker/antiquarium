package com.wiliel.antiquarium.client;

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
	private static final String NARROW = ".,:;!|'\"()";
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
!=>0.310,0.020 0.290,0.680|0.300,0.920 0.320,0.960
"=>0.220,0.040 0.200,0.280|0.420,0.040 0.400,0.280
%=>0.260,0.220 0.254,0.278 0.237,0.329 0.210,0.367 0.177,0.387 0.143,0.387 0.110,0.367 0.083,0.329 0.066,0.278 0.060,0.220 0.066,0.162 0.083,0.111 0.110,0.073 0.143,0.053 0.177,0.053 0.210,0.073 0.237,0.111 0.254,0.162 0.260,0.220|0.560,0.780 0.554,0.838 0.537,0.889 0.510,0.927 0.477,0.947 0.443,0.947 0.410,0.927 0.383,0.889 0.366,0.838 0.360,0.780 0.366,0.722 0.383,0.671 0.410,0.633 0.443,0.613 0.477,0.613 0.510,0.633 0.537,0.671 0.554,0.722 0.560,0.780|0.520,0.040 0.100,0.980
'=>0.300,0.040 0.270,0.280
(=>0.460,0.000 0.280,0.240 0.220,0.500 0.280,0.780 0.460,1.000
)=>0.140,0.000 0.320,0.240 0.380,0.500 0.320,0.780 0.140,1.000
+=>0.080,0.520 0.540,0.520|0.310,0.260 0.310,0.780
,=>0.320,0.860 0.270,1.080
-=>0.120,0.550 0.500,0.550
.=>0.270,0.940 0.300,0.970
/=>0.520,0.020 0.080,1.000
0=>0.560,0.500 0.545,0.664 0.502,0.809 0.435,0.916 0.353,0.973 0.267,0.973 0.185,0.916 0.118,0.809 0.075,0.664 0.060,0.500 0.075,0.336 0.118,0.191 0.185,0.084 0.267,0.027 0.353,0.027 0.435,0.084 0.502,0.191 0.545,0.336 0.560,0.500
1=>0.100,0.220 0.310,0.020 0.310,1.000|0.120,1.000 0.500,1.000
2=>0.080,0.200 0.220,0.040 0.420,0.030 0.550,0.170 0.520,0.380 0.300,0.660 0.080,0.980 0.580,0.980
3=>0.090,0.140 0.250,0.030 0.450,0.040 0.540,0.180 0.440,0.420 0.260,0.490 0.460,0.550 0.570,0.740 0.460,0.950 0.260,1.000 0.080,0.880
4=>0.440,1.000 0.440,0.020 0.050,0.680 0.600,0.680
5=>0.540,0.040 0.160,0.040 0.130,0.440 0.380,0.420 0.550,0.560 0.550,0.820 0.400,0.980 0.200,0.990 0.080,0.860
6=>0.520,0.100 0.350,0.020 0.170,0.160 0.080,0.480 0.100,0.780 0.260,0.980 0.440,0.970 0.570,0.800 0.560,0.560 0.420,0.440 0.220,0.470 0.090,0.620
7=>0.050,0.040 0.580,0.040 0.270,1.000
8=>0.510,0.270 0.498,0.356 0.463,0.431 0.410,0.487 0.345,0.516 0.275,0.516 0.210,0.487 0.157,0.431 0.122,0.356 0.110,0.270 0.122,0.184 0.157,0.109 0.210,0.053 0.275,0.024 0.345,0.024 0.410,0.053 0.463,0.109 0.498,0.184 0.510,0.270|0.560,0.730 0.545,0.822 0.502,0.904 0.435,0.964 0.353,0.996 0.267,0.996 0.185,0.964 0.118,0.904 0.075,0.822 0.060,0.730 0.075,0.638 0.118,0.556 0.185,0.496 0.267,0.464 0.353,0.464 0.435,0.496 0.502,0.556 0.545,0.638 0.560,0.730
9=>0.100,0.900 0.270,0.980 0.450,0.840 0.540,0.520 0.520,0.220 0.360,0.020 0.180,0.030 0.050,0.200 0.060,0.440 0.200,0.560 0.400,0.530 0.530,0.380
:=>0.290,0.340 0.320,0.370|0.290,0.820 0.320,0.850
<=>0.520,0.200 0.100,0.520 0.520,0.840
==>0.080,0.400 0.540,0.400|0.080,0.640 0.540,0.640
>=>0.100,0.200 0.520,0.520 0.100,0.840
?=>0.080,0.200 0.220,0.040 0.420,0.030 0.550,0.170 0.520,0.380 0.310,0.560 0.300,0.680|0.300,0.920 0.320,0.960
D=>0.120,0.020 0.120,1.000 0.350,1.000 0.550,0.820 0.580,0.500 0.550,0.180 0.350,0.020 0.120,0.020
F=>0.550,0.030 0.140,0.030 0.140,1.000|0.140,0.490 0.480,0.490
G=>0.550,0.180 0.410,0.040 0.240,0.030 0.100,0.180 0.060,0.500 0.100,0.820 0.240,0.970 0.420,0.970 0.560,0.820 0.560,0.560 0.340,0.560
I=>0.310,0.020 0.310,1.000|0.160,0.030 0.460,0.030|0.160,1.000 0.460,1.000
J=>0.460,0.030 0.460,0.780 0.360,0.960 0.200,0.980 0.080,0.840
L=>0.140,0.020 0.140,1.000 0.540,1.000
N=>0.120,1.000 0.120,0.020 0.500,1.000 0.500,0.020
Q=>0.570,0.500 0.554,0.664 0.509,0.809 0.440,0.916 0.355,0.973 0.265,0.973 0.180,0.916 0.111,0.809 0.066,0.664 0.050,0.500 0.066,0.336 0.111,0.191 0.180,0.084 0.265,0.027 0.355,0.027 0.440,0.084 0.509,0.191 0.554,0.336 0.570,0.500|0.380,0.780 0.580,1.040
R=>0.140,0.020 0.140,1.000|0.140,0.030 0.400,0.030 0.550,0.160 0.550,0.420 0.400,0.540 0.140,0.540|0.340,0.540 0.580,1.000
S=>0.550,0.150 0.420,0.030 0.220,0.030 0.100,0.160 0.100,0.360 0.240,0.480 0.420,0.540 0.560,0.680 0.560,0.840 0.420,0.970 0.200,0.970 0.070,0.850
U=>0.120,0.020 0.120,0.740 0.220,0.930 0.340,1.000 0.440,0.930 0.560,0.740 0.560,0.020
V=>0.060,0.020 0.310,1.000 0.560,0.020
W=>0.020,0.020 0.160,1.000 0.310,0.420 0.460,1.000 0.600,0.020
X=>0.080,0.030 0.540,1.000|0.540,0.030 0.080,1.000
Y=>0.060,0.030 0.310,0.520 0.560,0.030|0.310,0.520 0.310,1.000
Z=>0.080,0.030 0.550,0.030 0.080,1.000 0.560,1.000
«=>0.360,0.260 0.120,0.520 0.360,0.780|0.620,0.260 0.380,0.520 0.620,0.780
·=>0.290,0.520 0.320,0.550
»=>0.000,0.260 0.240,0.520 0.000,0.780|0.260,0.260 0.500,0.520 0.260,0.780
Ё=>0.550,0.030 0.140,0.030 0.140,1.000 0.570,1.000|0.140,0.490 0.460,0.490|0.240,-0.160 0.270,-0.160|0.420,-0.160 0.450,-0.160
А=>0.040,1.000 0.310,0.000 0.580,1.000|0.150,0.640 0.480,0.640
Б=>0.540,0.030 0.140,0.030 0.140,1.000|0.140,0.500 0.400,0.500 0.550,0.620 0.550,0.860 0.420,1.000 0.140,1.000
В=>0.140,0.030 0.140,1.000|0.140,0.030 0.420,0.030 0.540,0.140 0.540,0.360 0.430,0.470 0.140,0.470|0.140,0.470 0.450,0.470 0.570,0.600 0.570,0.850 0.450,1.000 0.140,1.000
Г=>0.550,0.030 0.140,0.030 0.140,1.000
Д=>0.070,1.000 0.170,0.720 0.470,0.720 0.550,1.000|0.170,0.720 0.210,0.020 0.490,0.020 0.470,0.720|0.000,1.000 0.630,1.000
Е=>0.550,0.030 0.140,0.030 0.140,1.000 0.570,1.000|0.140,0.490 0.460,0.490
Ж=>0.310,0.020 0.310,1.000|0.030,0.080 0.310,0.520 0.030,0.940|0.600,0.080 0.310,0.520 0.600,0.940
З=>0.110,0.130 0.260,0.030 0.440,0.040 0.540,0.180 0.470,0.400 0.290,0.490 0.470,0.560 0.570,0.730 0.480,0.940 0.280,1.000 0.100,0.890
И=>0.140,0.020 0.140,1.000|0.480,0.020 0.480,1.000|0.140,0.920 0.480,0.100
Й=>0.140,0.020 0.140,1.000|0.480,0.020 0.480,1.000|0.140,0.920 0.480,0.100|0.180,-0.140 0.310,-0.060 0.440,-0.140
К=>0.140,0.020 0.140,1.000|0.540,0.050 0.140,0.530|0.250,0.400 0.570,1.000
Л=>0.550,1.000 0.530,0.060 0.290,0.040 0.160,0.450 0.040,1.000
М=>0.060,1.000 0.110,0.020 0.310,0.560 0.510,0.020 0.560,1.000
Н=>0.130,0.020 0.130,1.000|0.500,0.020 0.500,1.000|0.130,0.500 0.500,0.500
О=>0.580,0.500 0.564,0.664 0.517,0.809 0.445,0.916 0.357,0.973 0.263,0.973 0.175,0.916 0.103,0.809 0.056,0.664 0.040,0.500 0.056,0.336 0.103,0.191 0.175,0.084 0.263,0.027 0.357,0.027 0.445,0.084 0.517,0.191 0.564,0.336 0.580,0.500
П=>0.130,1.000 0.130,0.040 0.500,0.040 0.500,1.000
Р=>0.140,0.020 0.140,1.000|0.140,0.030 0.400,0.030 0.550,0.160 0.550,0.420 0.400,0.540 0.140,0.540
С=>0.550,0.170 0.410,0.040 0.240,0.030 0.100,0.170 0.060,0.420 0.100,0.770 0.240,0.970 0.410,0.970 0.560,0.830
Т=>0.020,0.030 0.600,0.030|0.310,0.030 0.310,1.000
У=>0.080,0.050 0.310,0.520|0.560,0.040 0.290,0.600 0.150,1.000 0.040,0.940
Ф=>0.310,0.000 0.310,1.000|0.560,0.520 0.545,0.609 0.502,0.687 0.435,0.745 0.353,0.776 0.267,0.776 0.185,0.745 0.118,0.687 0.075,0.609 0.060,0.520 0.075,0.431 0.118,0.353 0.185,0.295 0.267,0.264 0.353,0.264 0.435,0.295 0.502,0.353 0.545,0.431 0.560,0.520
Х=>0.060,0.030 0.570,1.000|0.570,0.030 0.060,1.000
Ц=>0.120,0.020 0.120,0.960 0.500,0.960 0.500,0.020|0.500,0.920 0.600,1.080
Ч=>0.140,0.020 0.140,0.420 0.260,0.510 0.500,0.510|0.500,0.020 0.500,1.000
Ш=>0.070,0.020 0.070,1.000 0.560,1.000 0.560,0.020|0.310,0.020 0.310,1.000
Щ=>0.060,0.020 0.060,1.000 0.540,1.000 0.540,0.020|0.300,0.020 0.300,1.000|0.540,1.000 0.630,1.070
Ъ=>0.030,0.030 0.230,0.030|0.120,0.030 0.120,1.000|0.120,0.500 0.400,0.500 0.560,0.630 0.560,0.860 0.420,1.000 0.120,1.000
Ы=>0.100,0.020 0.100,1.000 0.330,1.000 0.460,0.880 0.460,0.620 0.330,0.500 0.100,0.500|0.570,0.020 0.570,1.000
Ь=>0.140,0.020 0.140,1.000 0.410,1.000 0.550,0.860 0.550,0.610 0.410,0.500 0.140,0.500
Э=>0.080,0.170 0.220,0.040 0.400,0.030 0.540,0.170 0.580,0.420 0.540,0.770 0.400,0.970 0.220,0.970 0.080,0.830|0.220,0.500 0.460,0.500
Ю=>0.050,0.020 0.050,1.000|0.050,0.500 0.270,0.500|0.660,0.500 0.648,0.664 0.613,0.809 0.560,0.916 0.495,0.973 0.425,0.973 0.360,0.916 0.307,0.809 0.272,0.664 0.260,0.500 0.272,0.336 0.307,0.191 0.360,0.084 0.425,0.027 0.495,0.027 0.560,0.084 0.613,0.191 0.648,0.336 0.660,0.500
Я=>0.560,1.000 0.560,0.020 0.280,0.020 0.130,0.160 0.130,0.410 0.280,0.530 0.560,0.530|0.340,0.530 0.120,1.000
—=>0.000,0.550 0.620,0.550
				""";
		for (String line : data.split("\\R")) {
			if (line.length() < 3) {
				continue;
			}
			int split = line.indexOf("=>");
			if (split <= 0) {
				continue;
			}
			char ch = line.charAt(0);
			String body = line.substring(split + 2);
			String[] strokesRaw = body.split("\\|");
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
		String upper = text.toUpperCase(Locale.ROOT).replace('Ё', 'Ё').replace('’', '\'').replace('`', '\'');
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
		for (String line : normalize(text).split("\n", -1)) {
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
		for (String paragraph : normalize(text).split("\n", -1)) {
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
		for (String line : normalize(text).split("\n", -1)) {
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
