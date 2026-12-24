package com.wiliel.antiquarium.journal;

import com.wiliel.antiquarium.ModDataComponents;
import com.wiliel.antiquarium.ModItems;
import com.wiliel.antiquarium.block.SiteCoreBlock;
import com.wiliel.antiquarium.block.entity.SiteCoreBlockEntity;
import com.wiliel.antiquarium.worldgen.SiteKind;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Серверные операции с дневником исследователя и частями подсказок:
 * отметки об открытии/очистке храмов, вклеивание частей страниц.
 */
public final class JournalHelper {
	private JournalHelper() {
	}

	@Nullable
	public static ItemStack findJournal(Player player) {
		Inventory inventory = player.getInventory();
		ItemStack main = player.getMainHandItem();
		if (main.is(ModItems.EXPEDITION_JOURNAL.get())) {
			return main;
		}
		ItemStack off = player.getOffhandItem();
		if (off.is(ModItems.EXPEDITION_JOURNAL.get())) {
			return off;
		}
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (stack.is(ModItems.EXPEDITION_JOURNAL.get())) {
				return stack;
			}
		}
		return null;
	}

	public static JournalData readJournal(ItemStack stack) {
		return stack.getOrDefault(ModDataComponents.JOURNAL_DATA.get(), JournalData.empty());
	}

	public static JournalData readJournal(Player player) {
		ItemStack journal = findJournal(player);
		return journal == null ? JournalData.empty() : readJournal(journal);
	}

	public static boolean updateJournal(Player player, java.util.function.UnaryOperator<JournalData> change) {
		ItemStack journal = findJournal(player);
		if (journal == null) {
			return false;
		}
		JournalData current = readJournal(journal);
		JournalData next = change.apply(current);
		journal.set(ModDataComponents.JOURNAL_DATA.get(), next);
		return true;
	}

	/** Прямое обнаружение храма (щуп, раскопки, близость). */
	public static void discoverCore(ServerLevel level, BlockPos corePos, @Nullable ServerPlayer credit) {
		if (!(level.getBlockState(corePos).getBlock() instanceof SiteCoreBlock coreBlock)) {
			return;
		}
		boolean newlyDiscovered = false;
		if (level.getBlockEntity(corePos) instanceof SiteCoreBlockEntity coreEntity) {
			if (credit != null) {
				coreEntity.setOwnerIfAbsent(credit);
			}
			newlyDiscovered = coreEntity.markDiscovered(level);
		}
		SiteKind kind = coreBlock.kind();
		if (credit != null) {
			boolean journalUpdated = updateJournal(credit, data -> data.discover(kind));
			if (newlyDiscovered || journalUpdated) {
				credit.sendOverlayMessage(Component.translatable("message.antiquarium.temple_discovered",
					Component.translatable(coreBlock.getDescriptionId())));
			}
			if (!journalUpdated) {
				credit.sendOverlayMessage(Component.translatable("message.antiquarium.journal_required"));
			}
			return;
		}
		double radiusSqr = 24.0 * 24.0;
		for (ServerPlayer player : level.players()) {
			if (player.distanceToSqr(corePos.getX() + 0.5, corePos.getY() + 0.5, corePos.getZ() + 0.5) <= radiusSqr) {
				boolean journalUpdated = updateJournal(player, data -> data.discover(kind));
				if (journalUpdated) {
					player.sendOverlayMessage(Component.translatable("message.antiquarium.temple_discovered",
						Component.translatable(coreBlock.getDescriptionId())));
				}
			}
		}
	}

	/** Щуп: находит ближайшее ядро храма в радиусе и открывает его для игрока. */
	public static void discoverNearbyWithProbe(ServerPlayer player, BlockPos clickedPos) {
		discoverNearbyWithProbe(player, clickedPos, 24.0);
	}

	public static boolean discoverNearbyWithProbe(ServerPlayer player, BlockPos clickedPos, double radius) {
		ServerLevel level = player.level() instanceof ServerLevel serverLevel ? serverLevel : null;
		if (level == null) {
			return false;
		}
		SiteIndex.Target target = SiteIndex.nearest(level, null, Vec3.atCenterOf(clickedPos), radius);
		if (target != null) {
			discoverCore(level, target.pos(), player);
			return true;
		}
		return false;
	}

	public static void markCleared(ServerLevel level, BlockPos corePos, @Nullable ServerPlayer credit, SiteKind kind) {
		double radiusSqr = 48.0 * 48.0;
		if (credit != null) {
			updateJournal(credit, data -> data.markCleared(kind));
			credit.sendOverlayMessage(Component.translatable("message.antiquarium.temple_cleared"));
		}
		for (ServerPlayer player : level.players()) {
			if (credit != null && player.getUUID().equals(credit.getUUID())) {
				continue;
			}
			if (player.distanceToSqr(corePos.getX() + 0.5, corePos.getY() + 0.5, corePos.getZ() + 0.5) <= radiusSqr) {
				updateJournal(player, data -> data.markCleared(kind));
				player.sendOverlayMessage(Component.translatable("message.antiquarium.temple_cleared"));
			}
		}
	}

	public static void markOpened(ServerPlayer player, SiteKind kind) {
		updateJournal(player, data -> data.markOpened(kind));
	}

	/**
	 * Вклеивает часть страницы (tier 1..5). Выбирает ещё не открытый храм с
	 * наименьшим прогрессом подсказки; для 5-го уровня ищет координаты ядра.
	 */
	public static boolean applyHintFragment(ServerPlayer player, ItemStack fragment) {
		int tier = fragment.getOrDefault(ModDataComponents.HINT_TIER.get(), 1);
		tier = Math.clamp(tier, 1, 5);
		ItemStack journal = findJournal(player);
		if (journal == null) {
			player.sendOverlayMessage(Component.translatable("message.antiquarium.journal_required"));
			return false;
		}
		ServerLevel level = player.level() instanceof ServerLevel serverLevel ? serverLevel : null;
		JournalData data = readJournal(journal);
		SiteKind bestKind = null;
		BlockPos bestTarget = null;
		int bestScore = Integer.MAX_VALUE;
		for (SiteKind kind : SiteKind.values()) {
			JournalData.TempleEntry entry = data.entry(kind);
			if (entry.opened() || entry.hintLevel() >= tier) {
				continue;
			}
			SiteIndex.Target target = level == null ? null
				: SiteIndex.nearest(level, kind, player.position(), 100000.0);
			if (tier >= 5 && target == null) {
				continue;
			}
			int score = (entry.discovered() ? 4 : 0) + (target == null ? 2 : 0) + entry.hintLevel();
			if (score < bestScore) {
				bestScore = score;
				bestKind = kind;
				bestTarget = target == null ? null : target.pos();
			}
		}
		if (bestKind == null && tier >= 5) {
			// Ни одного ядра этого типа в индексе — всё равно вклеиваем, но без координат.
			for (SiteKind kind : SiteKind.values()) {
				JournalData.TempleEntry entry = data.entry(kind);
				if (entry.opened() || entry.hintLevel() >= tier) {
					continue;
				}
				int score = (entry.discovered() ? 4 : 0) + entry.hintLevel();
				if (score < bestScore) {
					bestScore = score;
					bestKind = kind;
					bestTarget = null;
				}
			}
		}
		if (bestKind == null) {
			player.sendOverlayMessage(Component.translatable("message.antiquarium.all_hints_collected"));
			return false;
		}
		final SiteKind chosen = bestKind;
		final BlockPos target = bestTarget;
		final int levelTier = tier;
		updateJournal(player, current -> current.withHint(chosen, levelTier, Optional.ofNullable(target)));
		Component coreName = Component.translatable("block.antiquarium." + chosen.coreBlockId());
		player.sendOverlayMessage(Component.translatable("message.antiquarium.hint_applied", coreName, tier));
		return true;
	}
}
