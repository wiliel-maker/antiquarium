package com.wiliel.antiquarium.worldgen;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Шаблоны подземных храмов (data/antiquarium/structure/<kind>[_medium|_large].json).
 *
 * Формат: layers — слои снизу вверх (y = -anchorY .. height-anchorY-1), каждый слой —
 * length строк по width символов; '.' — воздух, символы палитры — блоки. anchor — клетка
 * ядра (core) в сетке; центральная область 5×3×5 (dx,dz ∈ [-2..2], dy ∈ [0..2]) остаётся
 * пустой и потом заполняется ядром и пластами раскопа согласно профилю храма.
 *
 * Варианты: small (9×7×9, ~400 блоков), medium (15×9×15, ~1200), large (25×11×25,
 * от 5000 блоков). Руины: часть блоков внешней оболочки (класс 1) и внутренних стен
 * (класс 2) при постановке не ставится — остаётся исходная порода окружения; шансы
 * заданы в JSON ("ruin": outer_chance / inner_chance), у внутренних стен меньше.
 * Глубокий массив (класс 3) не повреждается. Сломанные клетки не становятся пластами
 * раскопа/ядром и не попадают в голограмму очков.
 *
 * Шаблоны small спроектированы SubQ Savant 1.4 Free, medium/large построены
 * процедурно на их основе; всё проверяется tools/gen_temple_templates.py и SelfTest.
 */
public final class TempleStructures {
	public enum Variant {
		SMALL("small", "", 0.60f),
		MEDIUM("medium", "_medium", 0.30f),
		LARGE("large", "_large", 0.10f);

		private final String id;
		private final String suffix;
		private final float weight;

		Variant(String id, String suffix, float weight) {
			this.id = id;
			this.suffix = suffix;
			this.weight = weight;
		}

		public String id() {
			return id;
		}

		public String suffix() {
			return suffix;
		}

		public float weight() {
			return weight;
		}

		/** Случайный размер: small 60%, medium 30%, large 10%. */
		public static Variant roll(RandomSource random) {
			float r = random.nextFloat();
			if (r < LARGE.weight) {
				return LARGE;
			}
			if (r < LARGE.weight + MEDIUM.weight) {
				return MEDIUM;
			}
			return SMALL;
		}
	}

	public record Template(
		SiteKind kind,
		Variant variant,
		int width,
		int height,
		int length,
		int anchorX,
		int anchorY,
		int anchorZ,
		float outerChance,
		float innerChance,
		Map<Character, String> palette,
		Map<Character, BlockState> states,
		String[][] layers,
		int solidBlocks,
		int exteriorCells,
		int interiorCells,
		int deepCells,
		float expectedPostRuin,
		byte[][][] damageClass) {

		public char cell(int x, int y, int z) {
			return layers[y][z].charAt(x);
		}

		public BlockState stateAt(int x, int y, int z) {
			char c = cell(x, y, z);
			if (c == '.' || c == 'R') {
				return Blocks.AIR.defaultBlockState();
			}
			BlockState state = states.get(c);
			if (state == null) {
				throw new IllegalStateException("Unknown palette symbol '" + c + "' in structure " + kind.id());
			}
			return state;
		}

		/** 0 — воздух, 1 — внешняя оболочка, 2 — внутренние стены, 3 — глубокий массив. */
		public byte damageClassAt(int x, int y, int z) {
			return damageClass[y][z][x];
		}
	}

	private static final Map<SiteKind, EnumMap<Variant, Template>> CACHE = new EnumMap<>(SiteKind.class);

	private TempleStructures() {
	}

	public static synchronized Template get(SiteKind kind) {
		return get(kind, Variant.SMALL);
	}

	public static synchronized Template get(SiteKind kind, Variant variant) {
		EnumMap<Variant, Template> byVariant = CACHE.computeIfAbsent(kind, k -> new EnumMap<>(Variant.class));
		Template template = byVariant.get(variant);
		if (template == null) {
			template = load(kind, variant);
			byVariant.put(variant, template);
		}
		return template;
	}

	public static synchronized void reload() {
		CACHE.clear();
	}

	private static Template load(SiteKind kind, Variant variant) {
		String path = "/data/antiquarium/structure/" + kind.id() + variant.suffix() + ".json";
		InputStream stream = TempleStructures.class.getResourceAsStream(path);
		if (stream == null) {
			throw new IllegalStateException("Missing structure template " + path);
		}
		try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
			JsonElement parsed = JsonParser.parseReader(reader);
			if (!parsed.isJsonObject()) {
				throw new IllegalStateException("Structure template " + path + " is not a JSON object");
			}
			JsonObject root = parsed.getAsJsonObject();
			if (root.has("variant") && !root.get("variant").getAsString().equals(variant.id())) {
				throw new IllegalStateException("Variant mismatch in " + path);
			}
			int width = root.get("width").getAsInt();
			int height = root.get("height").getAsInt();
			int length = root.get("length").getAsInt();
			JsonArray anchorJson = root.getAsJsonArray("anchor");
			int anchorX = anchorJson.get(0).getAsInt();
			int anchorY = anchorJson.get(1).getAsInt();
			int anchorZ = anchorJson.get(2).getAsInt();
			JsonObject ruin = root.getAsJsonObject("ruin");
			if (ruin == null || !ruin.has("outer_chance") || !ruin.has("inner_chance")) {
				throw new IllegalStateException("Missing ruin chances in " + path);
			}
			float outerChance = ruin.get("outer_chance").getAsFloat();
			float innerChance = ruin.get("inner_chance").getAsFloat();
			if (!(outerChance > 0f && outerChance < 1f && innerChance > 0f && innerChance < outerChance)) {
				throw new IllegalStateException("Invalid ruin chances in " + path + ": outer=" + outerChance + " inner=" + innerChance);
			}
			Map<Character, String> palette = new LinkedHashMap<>();
			Map<Character, BlockState> states = new LinkedHashMap<>();
			JsonObject paletteJson = root.getAsJsonObject("palette");
			for (String key : paletteJson.keySet()) {
				if (key.length() != 1) {
					throw new IllegalStateException("Palette symbol must be one char: " + key + " in " + path);
				}
				char symbol = key.charAt(0);
				if (symbol == '.' || symbol == 'R') {
					throw new IllegalStateException("Palette symbol '" + symbol + "' is reserved in " + path);
				}
				String blockId = paletteJson.get(key).getAsString();
				Block block = BuiltInRegistries.BLOCK.getOptional(Identifier.parse(blockId)).orElse(null);
				if (block == null || block == Blocks.AIR) {
					throw new IllegalStateException("Unknown block '" + blockId + "' in " + path);
				}
				palette.put(symbol, blockId);
				states.put(symbol, block.defaultBlockState());
			}
			JsonArray layersJson = root.getAsJsonArray("layers");
			if (layersJson.size() != height) {
				throw new IllegalStateException("layers count != height in " + path);
			}
			String[][] layers = new String[height][length];
			int solid = 0;
			for (int y = 0; y < height; y++) {
				JsonArray layer = layersJson.get(y).getAsJsonArray();
				if (layer.size() != length) {
					throw new IllegalStateException("layer " + y + " rows != length in " + path);
				}
				for (int z = 0; z < length; z++) {
					String row = layer.get(z).getAsString();
					if (row.length() != width) {
						throw new IllegalStateException("layer " + y + " row " + z + " width != " + width + " in " + path);
					}
					for (int x = 0; x < width; x++) {
						char c = row.charAt(x);
						if (c != '.' && c != 'R' && !palette.containsKey(c)) {
							throw new IllegalStateException("Unknown symbol '" + c + "' in " + path);
						}
						if (c != '.' && c != 'R') {
							solid++;
						}
					}
					layers[y][z] = row;
				}
			}
			// Центральная область 5×3×5 (ядро и пласты) должна быть свободна в шаблоне
			for (int dy = 0; dy <= 2; dy++) {
				int ly = anchorY + dy;
				if (ly < 0 || ly >= height) {
					throw new IllegalStateException("Central chamber out of bounds in " + path);
				}
				for (int dz = -2; dz <= 2; dz++) {
					for (int dx = -2; dx <= 2; dx++) {
						int x = anchorX + dx;
						int z = anchorZ + dz;
						if (x < 0 || x >= width || z < 0 || z >= length) {
							throw new IllegalStateException("Central chamber out of bounds in " + path);
						}
						char c = layers[ly][z].charAt(x);
						if (c != '.' && c != 'R') {
							throw new IllegalStateException("Central chamber cell is occupied in " + path
								+ " at x=" + dx + " y=" + dy + " z=" + dz);
						}
					}
				}
			}
			byte[][][] damage = classifyDamage(layers, width, height, length, palette);
			int exterior = 0;
			int interior = 0;
			int deep = 0;
			for (int y = 0; y < height; y++) {
				for (int z = 0; z < length; z++) {
					for (int x = 0; x < width; x++) {
						switch (damage[y][z][x]) {
							case 1 -> exterior++;
							case 2 -> interior++;
							case 3 -> deep++;
							default -> {
							}
						}
					}
				}
			}
			float expectedPost = solid - exterior * outerChance - interior * innerChance;
			switch (variant) {
				case SMALL -> {
					if (solid < 200 || expectedPost < 200f) {
						throw new IllegalStateException("Too small small template " + path + ": solid=" + solid);
					}
				}
				case MEDIUM -> {
					if (solid < 1100 || expectedPost < 1100f || expectedPost > 1400f) {
						throw new IllegalStateException("Medium template out of range " + path + ": solid=" + solid);
					}
				}
				case LARGE -> {
					if (solid < 5000 || expectedPost < 5000f) {
						throw new IllegalStateException("Large template too small " + path + ": solid=" + solid);
					}
				}
			}
			return new Template(kind, variant, width, height, length, anchorX, anchorY, anchorZ,
				outerChance, innerChance, Map.copyOf(palette), Map.copyOf(states), layers, solid,
				exterior, interior, deep, expectedPost, damage);
		} catch (IllegalStateException error) {
			throw error;
		} catch (Exception error) {
			throw new IllegalStateException("Failed to read structure template " + path, error);
		}
	}

	/**
	 * Классы повреждения: 2D-заливка воздуха от краёв каждого слоя даёт внешний воздух;
	 * твёрдые клетки на краю/рядом с внешним воздухом/на верхнем слое — класс 1 (внешняя
	 * оболочка); рядом с замкнутым внутренним воздухом — класс 2 (внутренние стены);
	 * остальные — класс 3 (глубокий массив, не повреждается).
	 */
	private static byte[][][] classifyDamage(String[][] layers, int width, int height, int length,
			Map<Character, String> palette) {
		boolean[][][] outside = new boolean[height][length][width];
		for (int y = 0; y < height; y++) {
			ArrayDeque<int[]> queue = new ArrayDeque<>();
			for (int x = 0; x < width; x++) {
				for (int z : new int[] {0, length - 1}) {
					if (!isSolid(layers, palette, x, y, z) && !outside[y][z][x]) {
						outside[y][z][x] = true;
						queue.add(new int[] {x, z});
					}
				}
			}
			for (int z = 0; z < length; z++) {
				for (int x : new int[] {0, width - 1}) {
					if (!isSolid(layers, palette, x, y, z) && !outside[y][z][x]) {
						outside[y][z][x] = true;
						queue.add(new int[] {x, z});
					}
				}
			}
			while (!queue.isEmpty()) {
				int[] cur = queue.removeFirst();
				for (int[] dir : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
					int nx = cur[0] + dir[0];
					int nz = cur[1] + dir[1];
					if (nx >= 0 && nx < width && nz >= 0 && nz < length
							&& !outside[y][nz][nx] && !isSolid(layers, palette, nx, y, nz)) {
						outside[y][nz][nx] = true;
						queue.add(new int[] {nx, nz});
					}
				}
			}
		}
		byte[][][] damage = new byte[height][length][width];
		for (int y = 0; y < height; y++) {
			for (int z = 0; z < length; z++) {
				for (int x = 0; x < width; x++) {
					if (!isSolid(layers, palette, x, y, z)) {
						continue;
					}
					boolean exterior = x == 0 || x == width - 1 || z == 0 || z == length - 1;
					if (!exterior) {
						for (int[] dir : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
							int nx = x + dir[0];
							int nz = z + dir[1];
							if (nx >= 0 && nx < width && nz >= 0 && nz < length
									&& !isSolid(layers, palette, nx, y, nz) && outside[y][nz][nx]) {
								exterior = true;
								break;
							}
						}
					}
					if (!exterior) {
						if (y == height - 1) {
							exterior = true;
						} else if (!isSolid(layers, palette, x, y + 1, z) && outside[y + 1][z][x]) {
							exterior = true;
						}
					}
					if (exterior) {
						damage[y][z][x] = 1;
						continue;
					}
					boolean interior = false;
					for (int[] dir : new int[][] {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}}) {
						int nx = x + dir[0];
						int ny = y + dir[1];
						int nz = z + dir[2];
						if (nx >= 0 && nx < width && ny >= 0 && ny < height && nz >= 0 && nz < length
								&& !isSolid(layers, palette, nx, ny, nz)) {
							interior = true;
							break;
						}
					}
					damage[y][z][x] = (byte) (interior ? 2 : 3);
				}
			}
		}
		return damage;
	}

	private static boolean isSolid(String[][] layers, Map<Character, String> palette, int x, int y, int z) {
		return palette.containsKey(layers[y][z].charAt(x));
	}
}
