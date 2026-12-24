package com.wiliel.antiquarium.artifact;

import net.minecraft.util.RandomSource;

/**
 * Все трофеи музея. Вес задаёт шанс находки, ценность - вклад в славу музея,
 * rank - порядок редкости (0 обычная ... 3 эпическая), сам Rarity живёт в регистрации.
 */
public enum ArtifactKind {
	CLAY_IDOL("clay_idol", 0, 7, 12, "dawn"),
	BRONZE_CROW("bronze_crow", 0, 7, 14, "bronze"),
	BONE_HARP("bone_harp", 1, 5, 28, "north"),
	GLASS_PRISM("glass_prism", 1, 5, 32, "sea"),
	ASTROLABE("astrolabe", 2, 3, 60, "stars"),
	SHAMAN_MASK("shaman_mask", 2, 3, 64, "ritual"),
	OBSIDIAN_TEAR("obsidian_tear", 3, 2, 120, "ash"),
	GOLDEN_EGG("golden_egg", 3, 1, 180, "sun"),
	/** Награды за полностью раскопанные сооружения; в обычных пластах не выпадают (weight 0). */
	BARROW_CROWN("barrow_crown", 3, 0, 220, "barrow"),
	SUN_SCARAB("sun_scarab", 3, 0, 200, "sun"),
	TIDE_PEARL("tide_pearl", 3, 0, 210, "sea"),
	JADE_MASK("jade_mask", 3, 0, 190, "ritual"),
	FROST_TEAR("frost_tear", 3, 0, 195, "north"),
	EMBER_SIGIL("ember_sigil", 3, 0, 205, "ash"),
	VOID_EYE("void_eye", 3, 0, 230, "stars");

	private static final ArtifactKind[] VALUES = values();

	private final String id;
	private final int rank;
	private final int weight;
	private final int value;
	private final String era;

	ArtifactKind(String id, int rank, int weight, int value, String era) {
		this.id = id;
		this.rank = rank;
		this.weight = weight;
		this.value = value;
		this.era = era;
	}

	public String id() {
		return id;
	}

	public static ArtifactKind byId(String id) {
		for (ArtifactKind kind : VALUES) {
			if (kind.id.equals(id)) {
				return kind;
			}
		}
		return null;
	}

	public int rank() {
		return rank;
	}

	public int weight() {
		return weight;
	}

	public int value() {
		return value;
	}

	public String era() {
		return era;
	}

	/** Можно ли выбить трофей из обычного осадочного пласта. */
	public boolean rollable() {
		return weight > 0;
	}

	public static ArtifactKind roll(RandomSource random) {
		return pick(random.nextInt(totalWeight()));
	}

	public static int totalWeight() {
		int total = 0;
		for (ArtifactKind kind : VALUES) {
			total += kind.weight;
		}
		return total;
	}

	/** Детерминированный выбор по числу [0, totalWeight) - тестируется без Minecraft. */
	public static ArtifactKind pick(int roll) {
		int pick = Math.floorMod(roll, totalWeight());
		for (ArtifactKind kind : VALUES) {
			pick -= kind.weight;
			if (pick < 0) {
				return kind;
			}
		}
		return CLAY_IDOL;
	}
}
