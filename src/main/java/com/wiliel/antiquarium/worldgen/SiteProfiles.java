package com.wiliel.antiquarium.worldgen;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.wiliel.antiquarium.Antiquarium;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.loading.FMLPaths;
import org.jspecify.annotations.Nullable;

/**
 * Редактируемый JSON-профиль храмов (config/antiquarium-temples.json):
 * форма (см. SiteShapes), блок-рубашка (или пустая строка — без рубашки)
 * и шанс генерации 0..1. Применяется при загрузке мира/сервера; если файла
 * нет, он создаётся со значениями по умолчанию.
 */
public final class SiteProfiles {
	public record Profile(SiteKind kind, String shape, @Nullable Block shell, float generationChance) {
		public List<BlockPos> offsets() {
			return SiteShapes.offsets(shape);
		}
	}

	private static final Map<SiteKind, Profile> PROFILES = new EnumMap<>(SiteKind.class);
	private static volatile boolean loaded;

	private SiteProfiles() {
	}

	public static synchronized void load() {
		if (loaded) {
			return;
		}
		loaded = true;
		PROFILES.clear();
		Path path = configPath();
		try {
			if (!Files.isRegularFile(path)) {
				writeDefaults(path);
			}
			read(path);
		} catch (Exception error) {
			Antiquarium.LOGGER.warn("SiteProfiles: не удалось прочитать {}: {}", path, error.getMessage());
		}
		for (SiteKind kind : SiteKind.values()) {
			PROFILES.putIfAbsent(kind, defaults(kind));
		}
	}

	/** Перечитать конфиг (используется при старте сервера и в тестах). */
	public static synchronized void reload() {
		loaded = false;
		load();
	}

	public static Profile profile(SiteKind kind) {
		load();
		return PROFILES.getOrDefault(kind, defaults(kind));
	}

	public static List<BlockPos> offsets(SiteKind kind) {
		return profile(kind).offsets();
	}

	@Nullable
	public static Block shellBlock(SiteKind kind) {
		return profile(kind).shell();
	}

	public static float generationChance(SiteKind kind) {
		return profile(kind).generationChance();
	}

	public static Profile defaults(SiteKind kind) {
		return new Profile(kind, kind.defaultShape(), defaultShell(kind), 1.0f);
	}

	public static String defaultShape(SiteKind kind) {
		return switch (kind) {
			case BARROW -> SiteShapes.RING;
			case SUN -> SiteShapes.CROSS;
			case TIDE -> SiteShapes.LONG;
			case JADE -> SiteShapes.ROOFED;
			case FROST -> SiteShapes.DIAMOND;
			case EMBER -> SiteShapes.TIERED;
			case VOID -> SiteShapes.PYRAMID;
		};
	}

	@Nullable
	public static Block defaultShell(SiteKind kind) {
		return switch (kind) {
			case BARROW -> null;
			case SUN -> Blocks.SANDSTONE;
			case TIDE -> Blocks.PRISMARINE;
			case JADE -> Blocks.MOSSY_COBBLESTONE;
			case FROST -> Blocks.PACKED_ICE;
			case EMBER -> Blocks.BLACKSTONE;
			case VOID -> Blocks.END_STONE_BRICKS;
		};
	}

	private static Path configPath() {
		return FMLPaths.CONFIGDIR.get().resolve("antiquarium-temples.json");
	}

	private static void writeDefaults(Path path) throws IOException {
		JsonObject root = new JsonObject();
		root.addProperty("_comment", "Antiquarium temple profiles. shape: ring|cross|long|roofed|diamond|tiered|pyramid; shell: block id or empty string for none; generation_chance: 0.0..1.0");
		JsonObject sites = new JsonObject();
		for (SiteKind kind : SiteKind.values()) {
			Profile profile = defaults(kind);
			JsonObject entry = new JsonObject();
			entry.addProperty("shape", profile.shape());
			entry.addProperty("shell", profile.shell() == null ? "" : BuiltInRegistries.BLOCK.getKey(profile.shell()).toString());
			entry.addProperty("generation_chance", profile.generationChance());
			sites.add(kind.id(), entry);
		}
		root.add("sites", sites);
		Files.createDirectories(path.getParent());
		Files.writeString(path, new GsonBuilder().setPrettyPrinting().create().toJson(root) + System.lineSeparator(),
			StandardCharsets.UTF_8);
		Antiquarium.LOGGER.info("SiteProfiles: создан профиль по умолчанию {}", path);
	}

	private static void read(Path path) throws IOException {
		JsonElement parsed = JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8));
		if (!parsed.isJsonObject()) {
			return;
		}
		JsonObject sites = parsed.getAsJsonObject().getAsJsonObject("sites");
		if (sites == null) {
			return;
		}
		for (SiteKind kind : SiteKind.values()) {
			if (!sites.has(kind.id()) || !sites.get(kind.id()).isJsonObject()) {
				continue;
			}
			JsonObject entry = sites.getAsJsonObject(kind.id());
			Profile fallback = defaults(kind);
			String shape = entry.has("shape") ? entry.get("shape").getAsString() : fallback.shape();
			if (!SiteShapes.isKnown(shape)) {
				Antiquarium.LOGGER.warn("SiteProfiles: неизвестная форма '{}' у {} — используется {}", shape, kind.id(), fallback.shape());
				shape = fallback.shape();
			}
			Block shell = fallback.shell();
			if (entry.has("shell")) {
				String shellId = entry.get("shell").getAsString();
				if (shellId.isBlank()) {
					shell = null;
				} else {
					Block resolved = BuiltInRegistries.BLOCK.getOptional(Identifier.parse(shellId)).orElse(null);
					if (resolved == null || resolved == Blocks.AIR) {
						Antiquarium.LOGGER.warn("SiteProfiles: неизвестный блок рубашки '{}' у {} — оставлен прежний", shellId, kind.id());
					} else {
						shell = resolved;
					}
				}
			}
			float chance = fallback.generationChance();
			if (entry.has("generation_chance")) {
				chance = Math.clamp(entry.get("generation_chance").getAsFloat(), 0.0f, 1.0f);
			}
			PROFILES.put(kind, new Profile(kind, shape, shell, chance));
		}
	}
}
