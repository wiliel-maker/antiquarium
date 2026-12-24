package com.wiliel.antiquarium.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.wiliel.antiquarium.artifact.ArtifactKind;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;

/**
 * Типы погребённых сооружений (храмов-реликвариев). У каждого свой блок-ядро,
 * своя награда-реликвия, свой биом и своя тема оформления.
 */
public enum SiteKind {
	BARROW("barrow", "burial_core", ArtifactKind.BARROW_CROWN),
	SUN("sun", "sun_core", ArtifactKind.SUN_SCARAB),
	TIDE("tide", "tide_core", ArtifactKind.TIDE_PEARL),
	JADE("jade", "jade_core", ArtifactKind.JADE_MASK),
	FROST("frost", "frost_core", ArtifactKind.FROST_TEAR),
	EMBER("ember", "ember_core", ArtifactKind.EMBER_SIGIL),
	VOID("void", "void_core", ArtifactKind.VOID_EYE);

	/** Смещения пластов вокруг ядра: кольцо 3×3 на уровне ядра и один пласт-крыша сверху. */
	public static final List<BlockPos> STANDARD_DIG_OFFSETS = List.of(
		new BlockPos(-1, 0, -1), new BlockPos(0, 0, -1), new BlockPos(1, 0, -1),
		new BlockPos(-1, 0, 0), new BlockPos(1, 0, 0),
		new BlockPos(-1, 0, 1), new BlockPos(0, 0, 1), new BlockPos(1, 0, 1),
		new BlockPos(0, 1, 0)
	);

	public static final Codec<SiteKind> CODEC = Codec.STRING.comapFlatMap(
		id -> Arrays.stream(values())
			.filter(kind -> kind.id.equals(id))
			.findFirst()
			.map(DataResult::success)
			.orElseGet(() -> DataResult.error(() -> "Unknown site kind: " + id)),
		SiteKind::id);

	private final String id;
	private final String coreBlockId;
	private final ArtifactKind reward;

	SiteKind(String id, String coreBlockId, ArtifactKind reward) {
		this.id = id;
		this.coreBlockId = coreBlockId;
		this.reward = reward;
	}

	public String id() {
		return id;
	}

	public String coreBlockId() {
		return coreBlockId;
	}

	public ArtifactKind reward() {
		return reward;
	}

	/** Форма по умолчанию (может быть переопределена в config/antiquarium-temples.json). */
	public String defaultShape() {
		return SiteProfiles.defaultShape(this);
	}

	/** Пласты храма с учётом профиля из конфига. */
	public List<BlockPos> digOffsets() {
		return SiteProfiles.offsets(this);
	}
}
