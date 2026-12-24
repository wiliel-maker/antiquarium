package com.wiliel.antiquarium.journal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wiliel.antiquarium.Antiquarium;
import com.wiliel.antiquarium.block.SiteCoreBlock;
import com.wiliel.antiquarium.worldgen.SiteKind;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Индекс всех сгенерированных ядер храмов в мире. Нужен жителю-археологу
 * и подсказкам, чтобы выдавать координаты реально существующих сооружений.
 */
public final class SiteIndex extends SavedData {
	public record Entry(BlockPos pos, SiteKind kind) {
		public static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			BlockPos.CODEC.fieldOf("pos").forGetter(Entry::pos),
			SiteKind.CODEC.fieldOf("kind").forGetter(Entry::kind)
		).apply(instance, Entry::new));
	}

	public record Target(BlockPos pos, SiteKind kind, double distance) {
	}

	public static final Codec<SiteIndex> CODEC = Entry.CODEC.listOf().xmap(SiteIndex::new, SiteIndex::toEntries);
	public static final SavedDataType<SiteIndex> TYPE =
		new SavedDataType<>(Antiquarium.id("site_index"), SiteIndex::new, CODEC);

	private final Map<BlockPos, SiteKind> sites = new HashMap<>();

	private SiteIndex() {
	}

	private SiteIndex(List<Entry> entries) {
		for (Entry entry : entries) {
			sites.put(entry.pos(), entry.kind());
		}
	}

	private List<Entry> toEntries() {
		List<Entry> list = new ArrayList<>(sites.size());
		sites.forEach((pos, kind) -> list.add(new Entry(pos, kind)));
		return list;
	}

	public static SiteIndex get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(TYPE);
	}

	public static void add(ServerLevel level, BlockPos pos, SiteKind kind) {
		SiteIndex index = get(level);
		if (index.sites.put(pos.immutable(), kind) == null) {
			index.setDirty();
		}
	}

	public static void remove(ServerLevel level, BlockPos pos) {
		SiteIndex index = get(level);
		if (index.sites.remove(pos) != null) {
			index.setDirty();
		}
	}

	/** Чистка устаревших записей без изменения карты во время обхода (иначе CME). */
	private static List<Map.Entry<BlockPos, SiteKind>> snapshotAndPrune(ServerLevel level, SiteIndex index) {
		List<Map.Entry<BlockPos, SiteKind>> snapshot = new ArrayList<>();
		List<BlockPos> stale = new ArrayList<>();
		for (Map.Entry<BlockPos, SiteKind> entry : new HashMap<>(index.sites).entrySet()) {
			BlockPos pos = entry.getKey();
			SiteKind siteKind = entry.getValue();
			// getBlockState может подгрузить чанк и запустить генерацию, которая снова трогает SiteIndex,
			// поэтому обходим снимок, а не живую карту.
			if (!(level.getBlockState(pos).getBlock() instanceof SiteCoreBlock core) || core.kind() != siteKind) {
				stale.add(pos);
				continue;
			}
			snapshot.add(Map.entry(pos, siteKind));
		}
		if (!stale.isEmpty()) {
			for (BlockPos pos : stale) {
				index.sites.remove(pos);
			}
			index.setDirty();
		}
		return snapshot;
	}

	/** Ближайшее существующее ядро (при kind == null — любого типа). */
	@Nullable
	public static Target nearest(ServerLevel level, @Nullable SiteKind kind, Vec3 from, double maxDistance) {
		SiteIndex index = get(level);
		double bestDistanceSqr = maxDistance * maxDistance;
		BlockPos bestPos = null;
		SiteKind bestKind = null;
		for (Map.Entry<BlockPos, SiteKind> entry : snapshotAndPrune(level, index)) {
			BlockPos pos = entry.getKey();
			SiteKind siteKind = entry.getValue();
			if (kind != null && siteKind != kind) {
				continue;
			}
			double distanceSqr = from.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
			if (distanceSqr <= bestDistanceSqr) {
				bestDistanceSqr = distanceSqr;
				bestPos = pos;
				bestKind = siteKind;
			}
		}
		return bestPos == null ? null : new Target(bestPos, bestKind, Math.sqrt(bestDistanceSqr));
	}

	/** Все существующие ядра в радиусе (для георадара). */
	public static List<Target> allNear(ServerLevel level, Vec3 from, double maxDistance) {
		SiteIndex index = get(level);
		double maxSqr = maxDistance * maxDistance;
		List<Target> found = new ArrayList<>();
		for (Map.Entry<BlockPos, SiteKind> entry : snapshotAndPrune(level, index)) {
			BlockPos pos = entry.getKey();
			SiteKind siteKind = entry.getValue();
			double distanceSqr = from.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
			if (distanceSqr <= maxSqr) {
				found.add(new Target(pos, siteKind, Math.sqrt(distanceSqr)));
			}
		}
		found.sort(java.util.Comparator.comparingDouble(Target::distance));
		return found;
	}
}
