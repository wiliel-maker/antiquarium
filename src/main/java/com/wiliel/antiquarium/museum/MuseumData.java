package com.wiliel.antiquarium.museum;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wiliel.antiquarium.Antiquarium;
import com.wiliel.antiquarium.artifact.ArtifactKind;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Данные музея по игрокам: какие трофеи найдены и где, что выставлено в
 * витринах (ценность и количество), слава посетителей и полученный уровень.
 */
public final class MuseumData extends SavedData {
	public static final class PlayerMuseum {
		final Set<ArtifactKind> found = EnumSet.noneOf(ArtifactKind.class);
		final Map<ArtifactKind, String> foundWhere = new EnumMap<>(ArtifactKind.class);
		final Map<ArtifactKind, Integer> displayedCount = new EnumMap<>(ArtifactKind.class);
		int displayedValue;
		int visitorFame;
		int claimedLevel;

		public boolean found(ArtifactKind kind) {
			return found.contains(kind);
		}

		public Set<ArtifactKind> foundSet() {
			return EnumSet.copyOf(found);
		}

		public String foundWhere(ArtifactKind kind) {
			return foundWhere.getOrDefault(kind, "");
		}

		public int displayedCount(ArtifactKind kind) {
			return displayedCount.getOrDefault(kind, 0);
		}

		public Map<ArtifactKind, Integer> displayedMap() {
			return new EnumMap<>(displayedCount);
		}

		public int displayedValue() {
			return displayedValue;
		}

		public int visitorFame() {
			return visitorFame;
		}

		public int claimedLevel() {
			return claimedLevel;
		}

		public int totalFame() {
			return displayedValue + visitorFame;
		}

		public static final Codec<PlayerMuseum> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.STRING.listOf().optionalFieldOf("found", List.of()).forGetter(m -> ids(m.found)),
			Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("found_where", Map.of())
				.forGetter(m -> stringMap(m.foundWhere)),
			Codec.INT.optionalFieldOf("displayed_value", 0).forGetter(m -> m.displayedValue),
			Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("displayed_count", Map.of())
				.forGetter(m -> intMap(m.displayedCount)),
			Codec.INT.optionalFieldOf("visitor_fame", 0).forGetter(m -> m.visitorFame),
			Codec.INT.optionalFieldOf("claimed_level", 0).forGetter(m -> m.claimedLevel)
		).apply(instance, PlayerMuseum::fromCodec));

		private static List<String> ids(Set<ArtifactKind> set) {
			List<String> list = new ArrayList<>();
			for (ArtifactKind kind : set) {
				list.add(kind.id());
			}
			return list;
		}

		private static Map<String, String> stringMap(Map<ArtifactKind, String> map) {
			Map<String, String> out = new LinkedHashMap<>();
			map.forEach((kind, value) -> out.put(kind.id(), value));
			return out;
		}

		private static Map<String, Integer> intMap(Map<ArtifactKind, Integer> map) {
			Map<String, Integer> out = new LinkedHashMap<>();
			map.forEach((kind, value) -> out.put(kind.id(), value));
			return out;
		}

		private static PlayerMuseum fromCodec(List<String> found, Map<String, String> where, int displayedValue,
				Map<String, Integer> displayedCount, int visitorFame, int claimedLevel) {
			PlayerMuseum museum = new PlayerMuseum();
			for (String id : found) {
				ArtifactKind kind = ArtifactKind.byId(id);
				if (kind != null) {
					museum.found.add(kind);
				}
			}
			where.forEach((id, source) -> {
				ArtifactKind kind = ArtifactKind.byId(id);
				if (kind != null && !source.isEmpty()) {
					museum.foundWhere.put(kind, source);
				}
			});
			museum.displayedValue = displayedValue;
			displayedCount.forEach((id, count) -> {
				ArtifactKind kind = ArtifactKind.byId(id);
				if (kind != null && count > 0) {
					museum.displayedCount.put(kind, count);
				}
			});
			museum.visitorFame = visitorFame;
			museum.claimedLevel = claimedLevel;
			return museum;
		}
	}

	public static final Codec<MuseumData> CODEC = Codec.unboundedMap(Codec.STRING, PlayerMuseum.CODEC)
		.xmap(MuseumData::new, MuseumData::toMap);
	public static final SavedDataType<MuseumData> TYPE =
		new SavedDataType<>(Antiquarium.id("museum_data"), MuseumData::new, CODEC);
	public static final int VISITOR_FAME_CAP = 300;

	private final Map<UUID, PlayerMuseum> players = new HashMap<>();

	private MuseumData() {
	}

	private MuseumData(Map<String, PlayerMuseum> source) {
		source.forEach((key, value) -> {
			try {
				players.put(UUID.fromString(key), value);
			} catch (IllegalArgumentException ignored) {
			}
		});
	}

	private Map<String, PlayerMuseum> toMap() {
		Map<String, PlayerMuseum> map = new LinkedHashMap<>();
		players.forEach((uuid, museum) -> map.put(uuid.toString(), museum));
		return map;
	}

	public static MuseumData get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(TYPE);
	}

	public PlayerMuseum player(UUID playerId) {
		return players.computeIfAbsent(playerId, id -> new PlayerMuseum());
	}
}
