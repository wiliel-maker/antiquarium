package com.wiliel.antiquarium.worldgen;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;

/**
 * Формы храмов (наборы смещений осадочных пластов вокруг ядра).
 * Все формы помещаются в объём 5×3×5 (dx,dz ∈ [-2..2], dy ∈ [0..2]).
 */
public final class SiteShapes {
	public static final String RING = "ring";
	public static final String CROSS = "cross";
	public static final String LONG = "long";
	public static final String ROOFED = "roofed";
	public static final String DIAMOND = "diamond";
	public static final String TIERED = "tiered";
	public static final String PYRAMID = "pyramid";

	public static final List<String> NAMES = List.of(RING, CROSS, LONG, ROOFED, DIAMOND, TIERED, PYRAMID);

	private SiteShapes() {
	}

	public static boolean isKnown(String name) {
		return NAMES.contains(name);
	}

	public static List<BlockPos> offsets(String shape) {
		List<BlockPos> positions = new ArrayList<>();
		switch (shape == null ? RING : shape) {
			case CROSS -> {
				addRing3(positions);
				positions.add(new BlockPos(-2, 0, 0));
				positions.add(new BlockPos(2, 0, 0));
				positions.add(new BlockPos(0, 0, -2));
				positions.add(new BlockPos(0, 0, 2));
				positions.add(new BlockPos(0, 1, 0));
			}
			case LONG -> {
				for (int dx = -1; dx <= 1; dx++) {
					for (int dz = -2; dz <= 2; dz++) {
						if (dx != 0 || dz != 0) {
							positions.add(new BlockPos(dx, 0, dz));
						}
					}
				}
				positions.add(new BlockPos(0, 1, -1));
				positions.add(new BlockPos(0, 1, 0));
				positions.add(new BlockPos(0, 1, 1));
			}
			case ROOFED -> {
				addRing3(positions);
				positions.add(new BlockPos(-1, 1, -1));
				positions.add(new BlockPos(1, 1, -1));
				positions.add(new BlockPos(-1, 1, 1));
				positions.add(new BlockPos(1, 1, 1));
				positions.add(new BlockPos(0, 1, 0));
			}
			case DIAMOND -> {
				for (int dx = -2; dx <= 2; dx++) {
					for (int dz = -2; dz <= 2; dz++) {
						int dist = Math.abs(dx) + Math.abs(dz);
						if (dist == 1 || dist == 2) {
							positions.add(new BlockPos(dx, 0, dz));
						}
					}
				}
				positions.add(new BlockPos(0, 1, 0));
				positions.add(new BlockPos(0, 2, 0));
			}
			case TIERED -> {
				addRing3(positions);
				addRing3At(positions, 1);
				positions.add(new BlockPos(0, 2, 0));
			}
			case PYRAMID -> {
				for (int dx = -2; dx <= 2; dx++) {
					for (int dz = -2; dz <= 2; dz++) {
						if (Math.abs(dx) == 2 || Math.abs(dz) == 2) {
							positions.add(new BlockPos(dx, 0, dz));
						}
					}
				}
				addRing3At(positions, 1);
				positions.add(new BlockPos(0, 2, 0));
			}
			default -> {
				addRing3(positions);
				positions.add(new BlockPos(0, 1, 0));
			}
		}
		return distinct(positions);
	}

	private static void addRing3(List<BlockPos> out) {
		addRing3At(out, 0);
	}

	private static void addRing3At(List<BlockPos> out, int dy) {
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				if (dx != 0 || dz != 0) {
					out.add(new BlockPos(dx, dy, dz));
				}
			}
		}
	}

	private static List<BlockPos> distinct(List<BlockPos> positions) {
		Set<BlockPos> unique = new LinkedHashSet<>(positions);
		return List.copyOf(unique);
	}
}
