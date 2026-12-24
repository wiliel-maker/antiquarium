package com.wiliel.antiquarium.journal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wiliel.antiquarium.worldgen.SiteKind;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;

/**
 * Прогресс дневника исследователя: для каждого типа храма — открыт ли он,
 * очищен ли (>80%), вскрыт ли, и насколько собраны части подсказки (0..5).
 */
public final class JournalData {
	public record TempleEntry(SiteKind kind, boolean discovered, boolean cleared, boolean opened,
			int hintLevel, Optional<BlockPos> hintTarget) {
		public static final Codec<TempleEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			SiteKind.CODEC.fieldOf("kind").forGetter(TempleEntry::kind),
			Codec.BOOL.optionalFieldOf("discovered", false).forGetter(TempleEntry::discovered),
			Codec.BOOL.optionalFieldOf("cleared", false).forGetter(TempleEntry::cleared),
			Codec.BOOL.optionalFieldOf("opened", false).forGetter(TempleEntry::opened),
			Codec.intRange(0, 5).optionalFieldOf("hint_level", 0).forGetter(TempleEntry::hintLevel),
			BlockPos.CODEC.optionalFieldOf("hint_target").forGetter(TempleEntry::hintTarget)
		).apply(instance, TempleEntry::new));

		public static TempleEntry empty(SiteKind kind) {
			return new TempleEntry(kind, false, false, false, 0, Optional.empty());
		}

		public TempleEntry asDiscovered() {
			return new TempleEntry(kind, true, cleared, opened, hintLevel, hintTarget);
		}

		public TempleEntry asCleared() {
			return new TempleEntry(kind, discovered, true, opened, hintLevel, hintTarget);
		}

		public TempleEntry asOpened() {
			return new TempleEntry(kind, true, true, true, hintLevel, hintTarget);
		}

		public TempleEntry withHint(int level, Optional<BlockPos> target) {
			Optional<BlockPos> nextTarget = target.isPresent() ? target : hintTarget;
			return new TempleEntry(kind, discovered, cleared, opened, level, nextTarget);
		}
	}

	public static final Codec<JournalData> CODEC = TempleEntry.CODEC.listOf().xmap(
		JournalData::fromList,
		data -> new ArrayList<>(data.entries.values()));

	private final EnumMap<SiteKind, TempleEntry> entries = new EnumMap<>(SiteKind.class);

	private JournalData() {
		for (SiteKind kind : SiteKind.values()) {
			entries.put(kind, TempleEntry.empty(kind));
		}
	}

	public static JournalData empty() {
		return new JournalData();
	}

	private static JournalData fromList(List<TempleEntry> list) {
		JournalData data = new JournalData();
		for (TempleEntry entry : list) {
			if (entry != null && entry.kind() != null) {
				data.entries.put(entry.kind(), entry);
			}
		}
		return data;
	}

	public TempleEntry entry(SiteKind kind) {
		return entries.getOrDefault(kind, TempleEntry.empty(kind));
	}

	public Collection<TempleEntry> entries() {
		return List.copyOf(entries.values());
	}

	private JournalData put(TempleEntry entry) {
		JournalData copy = new JournalData();
		copy.entries.putAll(entries);
		copy.entries.put(entry.kind(), entry);
		return copy;
	}

	public JournalData discover(SiteKind kind) {
		TempleEntry entry = entry(kind);
		return entry.discovered() ? this : put(entry.asDiscovered());
	}

	public JournalData markCleared(SiteKind kind) {
		TempleEntry entry = entry(kind);
		return entry.cleared() ? this : put(entry.asCleared());
	}

	public JournalData markOpened(SiteKind kind) {
		TempleEntry entry = entry(kind);
		return entry.opened() ? this : put(entry.asOpened());
	}

	public JournalData withHint(SiteKind kind, int level, Optional<BlockPos> target) {
		TempleEntry entry = entry(kind);
		int nextLevel = Math.max(entry.hintLevel(), Math.clamp(level, 0, 5));
		return put(entry.withHint(nextLevel, target));
	}

	public int totalOpened() {
		int count = 0;
		for (TempleEntry entry : entries.values()) {
			if (entry.opened()) {
				count++;
			}
		}
		return count;
	}

	public int totalHintLevels() {
		int sum = 0;
		for (TempleEntry entry : entries.values()) {
			sum += entry.hintLevel();
		}
		return sum;
	}

	@Override
	public boolean equals(Object other) {
		if (this == other) {
			return true;
		}
		return other instanceof JournalData data && entries.equals(data.entries);
	}

	@Override
	public int hashCode() {
		return entries.hashCode();
	}
}
