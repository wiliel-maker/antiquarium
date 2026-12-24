package com.wiliel.antiquarium.block.entity;

import com.mojang.serialization.Codec;
import com.wiliel.antiquarium.Antiquarium;
import com.wiliel.antiquarium.ModBlockEntities;
import com.wiliel.antiquarium.block.DigSiteBlock;
import com.wiliel.antiquarium.block.SiteCoreBlock;
import com.wiliel.antiquarium.journal.JournalHelper;
import com.wiliel.antiquarium.worldgen.SiteKind;
import com.wiliel.antiquarium.worldgen.SiteProfiles;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Ядро реликвария (храма). Следит за долей расчищенных пластов: как только
 * очищено строго больше 80% сооружения, храм считается очищенным (READY),
 * выдаётся ачивка, и камеру можно вскрыть (после короткого испытания печати).
 * Хранит владельца-первооткрывателя и вклад участников раскопок.
 */
public class SiteCoreBlockEntity extends BlockEntity {
	/** Порог очистки в процентах (строго больше). */
	public static final int CLEARED_PERCENT_THRESHOLD = 80;
	public static final String[] TRIAL_TOOLS = {"brush", "trowel", "probe"};
	public static final int TRIAL_LENGTH = 4;

	private int tickCounter;
	private boolean discovered;
	@Nullable
	private UUID owner;
	private final Map<UUID, Integer> contributions = new HashMap<>();
	private String trialSequence = "";
	private int trialStep;
	private boolean trialActive;

	public SiteCoreBlockEntity(BlockPos pos, BlockState blockState) {
		super(ModBlockEntities.SITE_CORE.get(), pos, blockState);
	}

	public boolean isDiscovered() {
		return discovered;
	}

	/** Помечает храм как прямо обнаруженный; после этого его видно в очках разведчика. */
	public boolean markDiscovered(Level level) {
		if (discovered) {
			return false;
		}
		discovered = true;
		setChanged();
		if (level != null) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
		}
		return true;
	}

	@Nullable
	public UUID owner() {
		return owner;
	}

	/** Первый обнаруживший храм становится его «владельцем» для ачивки помощи. */
	public void setOwnerIfAbsent(ServerPlayer player) {
		if (owner == null) {
			owner = player.getUUID();
			setChanged();
		}
	}

	public void recordContribution(ServerPlayer player) {
		contributions.merge(player.getUUID(), 1, Integer::sum);
		setChanged();
	}

	public int contributionCount(UUID playerId) {
		return contributions.getOrDefault(playerId, 0);
	}

	public Map<UUID, Integer> contributions() {
		return Map.copyOf(contributions);
	}

	// --- Испытание печати при вскрытии камеры ---

	public boolean isTrialActive() {
		return trialActive;
	}

	public String trialSequence() {
		return trialSequence;
	}

	public int trialStep() {
		return trialStep;
	}

	/** Запускает новое испытание (порядок из 4 инструментов). */
	public void startTrial(String sequence) {
		trialSequence = sequence;
		trialStep = 0;
		trialActive = true;
		setChanged();
	}

	/**
	 * Проверяет ход в испытании. Возвращает 1 — верно (есть прогресс), 2 — печать
	 * открыта (вся последовательность пройдена), 0 — ошибка (испытание сброшено).
	 */
	public int submitTrial(String symbol) {
		if (!trialActive || trialSequence.isEmpty()) {
			return 0;
		}
		String[] parts = trialSequence.split(",");
		if (trialStep >= parts.length || !parts[trialStep].equals(symbol)) {
			trialActive = false;
			trialStep = 0;
			trialSequence = "";
			setChanged();
			return 0;
		}
		trialStep++;
		if (trialStep >= parts.length) {
			trialActive = false;
			trialStep = 0;
			trialSequence = "";
			setChanged();
			return 2;
		}
		setChanged();
		return 1;
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.store("discovered", Codec.BOOL, discovered);
		output.store("owner", Codec.STRING, owner == null ? "" : owner.toString());
		output.store("contributions", Codec.STRING, encodeContributions());
		output.store("trial_sequence", Codec.STRING, trialSequence);
		output.store("trial_step", Codec.INT, trialStep);
		output.store("trial_active", Codec.BOOL, trialActive);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		discovered = input.read("discovered", Codec.BOOL).orElse(false);
		String ownerText = input.read("owner", Codec.STRING).orElse("");
		owner = ownerText.isEmpty() ? null : parseUuid(ownerText);
		contributions.clear();
		String contribText = input.read("contributions", Codec.STRING).orElse("");
		if (!contribText.isEmpty()) {
			for (String pair : contribText.split(";")) {
				String[] parts = pair.split(":");
				if (parts.length == 2) {
					UUID id = parseUuid(parts[0]);
					if (id != null) {
						try {
							contributions.put(id, Integer.parseInt(parts[1]));
						} catch (NumberFormatException ignored) {
						}
					}
				}
			}
		}
		trialSequence = input.read("trial_sequence", Codec.STRING).orElse("");
		trialStep = input.read("trial_step", Codec.INT).orElse(0);
		trialActive = input.read("trial_active", Codec.BOOL).orElse(false);
	}

	private String encodeContributions() {
		StringBuilder builder = new StringBuilder();
		contributions.forEach((id, count) -> {
			if (!builder.isEmpty()) {
				builder.append(';');
			}
			builder.append(id).append(':').append(count);
		});
		return builder.toString();
	}

	@Nullable
	private static UUID parseUuid(String text) {
		try {
			return UUID.fromString(text);
		} catch (IllegalArgumentException error) {
			return null;
		}
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveCustomOnly(registries);
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Nullable
	public static SiteKind kindAt(Level level, BlockPos corePos) {
		return level.getBlockState(corePos).getBlock() instanceof SiteCoreBlock core ? core.kind() : null;
	}

	public static int totalDigSites(Level level, BlockPos corePos) {
		SiteKind kind = kindAt(level, corePos);
		return kind == null ? 0 : SiteProfiles.offsets(kind).size();
	}

	public static int remainingDigSites(Level level, BlockPos corePos) {
		SiteKind kind = kindAt(level, corePos);
		if (kind == null) {
			return 0;
		}
		List<BlockPos> offsets = SiteProfiles.offsets(kind);
		int remaining = 0;
		for (BlockPos offset : offsets) {
			if (level.getBlockState(corePos.offset(offset)).getBlock() instanceof DigSiteBlock) {
				remaining++;
			}
		}
		return remaining;
	}

	/** Очищено ли строго больше 80% пластов храма. */
	public static boolean isClearedEnough(Level level, BlockPos corePos) {
		int total = totalDigSites(level, corePos);
		if (total <= 0) {
			return false;
		}
		int cleared = total - remainingDigSites(level, corePos);
		return cleared * 100 > total * CLEARED_PERCENT_THRESHOLD;
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, SiteCoreBlockEntity blockEntity) {
		if (++blockEntity.tickCounter % 10 != 0) {
			return;
		}
		if (!blockEntity.discovered && level instanceof ServerLevel serverLevel) {
			double radiusSqr = 10.0 * 10.0;
			for (ServerPlayer player : serverLevel.players()) {
				if (player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= radiusSqr) {
					JournalHelper.discoverCore(serverLevel, pos, player);
					break;
				}
			}
		}
		blockEntity.refreshReady(level, pos, state, null);
	}

	/** Сверяет состояние READY с долей очистки; при переходе в очищенное выдаёт ачивку. */
	public boolean refreshReady(Level level, BlockPos pos, BlockState state, @Nullable ServerPlayer credit) {
		if (level.isClientSide()) {
			return false;
		}
		boolean shouldBeReady = isClearedEnough(level, pos);
		boolean ready = state.getValue(SiteCoreBlock.READY);
		if (shouldBeReady == ready) {
			return false;
		}
		level.setBlock(pos, state.setValue(SiteCoreBlock.READY, shouldBeReady), 3);
		if (shouldBeReady) {
			level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.0f, 0.65f);
			level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.8f, 0.8f);
			if (level instanceof ServerLevel serverLevel && state.getBlock() instanceof SiteCoreBlock core) {
				JournalHelper.markCleared(serverLevel, pos, credit, core.kind());
			}
			awardCleared(level, pos, credit);
		}
		return true;
	}

	/** Выдаёт clear_site всем участникам, а помощникам (не владельцу) — coop_help и бонус. */
	private void awardCleared(Level level, BlockPos pos, @Nullable ServerPlayer credit) {
		if (!(level instanceof ServerLevel serverLevel)) {
			return;
		}
		AdvancementHolder clearAdv = serverLevel.getServer().getAdvancements().get(Antiquarium.id("clear_site"));
		AdvancementHolder helpAdv = serverLevel.getServer().getAdvancements().get(Antiquarium.id("coop_help"));
		if (clearAdv == null) {
			Antiquarium.LOGGER.warn("ADVANCEMENT: antiquarium:clear_site не найден");
		}
		Map<UUID, Integer> helpers = Map.copyOf(contributions);
		for (ServerPlayer player : serverLevel.players()) {
			UUID id = player.getUUID();
			int part = helpers.getOrDefault(id, 0);
			boolean isCredit = credit != null && credit.getUUID().equals(id);
			if (!isCredit && part <= 0) {
				continue;
			}
			if (clearAdv != null) {
				award(player, clearAdv, "cleared");
			}
			if (part > 0 && !isCredit) {
				// Бонус помощникам: немного опыта и удачи.
				player.giveExperiencePoints(30 + 10 * part);
				player.addEffect(new MobEffectInstance(MobEffects.LUCK, 1200, 0, true, false, true));
				if (helpAdv != null) {
					award(player, helpAdv, "helped");
				}
			}
		}
	}

	private static void award(ServerPlayer player, AdvancementHolder advancement, String criterion) {
		try {
			player.getAdvancements().award(advancement, criterion);
		} catch (RuntimeException exception) {
			Antiquarium.LOGGER.debug("ADVANCEMENT: не удалось выдать {} игроку {}: {}",
				advancement.id(), player.getScoreboardName(), exception.getMessage());
		}
	}

	public static Identifier coopAdvancementId() {
		return Antiquarium.id("coop_help");
	}
}
