package com.wiliel.antiquarium.museum;

/** Уровни славы музея: пороги и звания (косметика — звание в каталоге и эффекты в залах). */
public enum MuseumFame {
	CURIO(0),
	COLLECTOR(150),
	KEEPER(400),
	ANTIQUARIAN(800),
	MASTER(1400),
	LEGEND(2200);

	private final int threshold;

	MuseumFame(int threshold) {
		this.threshold = threshold;
	}

	public int threshold() {
		return threshold;
	}

	public String titleKey() {
		return "museum.antiquarium.fame." + name().toLowerCase(java.util.Locale.ROOT);
	}

	public static int levelFor(int fame) {
		int level = 0;
		for (MuseumFame value : values()) {
			if (fame >= value.threshold) {
				level = value.ordinal();
			}
		}
		return level;
	}

	public static MuseumFame byLevel(int level) {
		MuseumFame[] values = values();
		return values[Math.clamp(level, 0, values.length - 1)];
	}

	public static MuseumFame next(int level) {
		MuseumFame[] values = values();
		int next = Math.clamp(level + 1, 0, values.length - 1);
		return values[next];
	}

	public static boolean isMax(int level) {
		return level >= values().length - 1;
	}
}
