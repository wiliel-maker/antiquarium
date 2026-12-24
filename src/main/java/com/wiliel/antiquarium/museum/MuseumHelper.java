package com.wiliel.antiquarium.museum;

import com.wiliel.antiquarium.artifact.ArtifactItem;
import com.wiliel.antiquarium.artifact.ArtifactKind;
import com.wiliel.antiquarium.artifact.ArtifactQuality;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Серверная логика музея: находки, витрины, слава, уровни и снимок для каталога. */
public final class MuseumHelper {
	private MuseumHelper() {
	}

	@Nullable
	public static ArtifactKind kindOf(ItemStack stack) {
		return stack.getItem() instanceof ArtifactItem artifact ? artifact.kind() : null;
	}

	public static void noteFound(ServerPlayer player, ArtifactKind kind, String source) {
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		MuseumData data = MuseumData.get(level);
		MuseumData.PlayerMuseum museum = data.player(player.getUUID());
		boolean changed = museum.found.add(kind);
		if (!source.isEmpty() && museum.foundWhere(kind).isEmpty()) {
			museum.foundWhere.put(kind, source);
			changed = true;
		}
		if (changed) {
			data.setDirty();
		}
	}

	/** Витрина приняла трофей. Возвращает новый уровень славы, если он вырос. */
	public static int onDisplayAdded(ServerLevel level, @Nullable UUID ownerId, ItemStack stack, @Nullable ServerPlayer inserter) {
		ArtifactKind kind = kindOf(stack);
		if (kind == null || ownerId == null) {
			return -1;
		}
		MuseumData data = MuseumData.get(level);
		MuseumData.PlayerMuseum museum = data.player(ownerId);
		int beforeLevel = MuseumFame.levelFor(museum.totalFame());
		int value = ArtifactQuality.value(stack, kind);
		museum.displayedValue += value;
		museum.displayedCount.merge(kind, 1, Integer::sum);
		museum.found.add(kind);
		if (museum.foundWhere(kind).isEmpty()) {
			String source = stack.getOrDefault(com.wiliel.antiquarium.ModDataComponents.FOUND_SOURCE.get(), "");
			museum.foundWhere.put(kind, source.isEmpty() ? "display" : source);
		}
		data.setDirty();
		int afterLevel = MuseumFame.levelFor(museum.totalFame());
		if (afterLevel > museum.claimedLevel) {
			boolean leveled = afterLevel > beforeLevel;
			museum.claimedLevel = afterLevel;
			data.setDirty();
			ServerPlayer target = inserter != null && inserter.getUUID().equals(ownerId) ? inserter
				: level.getServer().getPlayerList().getPlayer(ownerId);
			if (target != null) {
				if (leveled) {
					announceLevel(target, level, afterLevel);
				}
				if (inserter != null && inserter.getUUID().equals(ownerId)) {
					// небольшой подарок за рост уровня
					target.giveExperiencePoints(20 * afterLevel);
				}
			}
			return afterLevel;
		}
		return museum.claimedLevel;
	}

	public static void onDisplayRemoved(ServerLevel level, @Nullable UUID ownerId, ItemStack stack) {
		ArtifactKind kind = kindOf(stack);
		if (kind == null || ownerId == null) {
			return;
		}
		MuseumData data = MuseumData.get(level);
		MuseumData.PlayerMuseum museum = data.player(ownerId);
		int value = ArtifactQuality.value(stack, kind);
		museum.displayedValue = Math.max(0, museum.displayedValue - value);
		int count = museum.displayedCount.getOrDefault(kind, 0);
		if (count <= 1) {
			museum.displayedCount.remove(kind);
		} else {
			museum.displayedCount.put(kind, count - 1);
		}
		data.setDirty();
	}

	public static void onDisplayRevalued(ServerLevel level, @Nullable UUID ownerId, ArtifactKind kind, int oldValue, int newValue) {
		if (ownerId == null) {
			return;
		}
		MuseumData data = MuseumData.get(level);
		MuseumData.PlayerMuseum museum = data.player(ownerId);
		museum.displayedValue = Math.max(0, museum.displayedValue + (newValue - oldValue));
		data.setDirty();
	}

	public static void addVisitorFame(ServerLevel level, @Nullable UUID ownerId, int amount) {
		if (ownerId == null || amount <= 0) {
			return;
		}
		MuseumData data = MuseumData.get(level);
		MuseumData.PlayerMuseum museum = data.player(ownerId);
		if (museum.visitorFame >= MuseumData.VISITOR_FAME_CAP) {
			return;
		}
		museum.visitorFame = Math.min(MuseumData.VISITOR_FAME_CAP, museum.visitorFame + amount);
		data.setDirty();
		int newLevel = MuseumFame.levelFor(museum.totalFame());
		if (newLevel > museum.claimedLevel) {
			museum.claimedLevel = newLevel;
			data.setDirty();
			ServerPlayer target = level.getServer().getPlayerList().getPlayer(ownerId);
			if (target != null) {
				announceLevel(target, level, newLevel);
			}
		}
	}

	private static void announceLevel(ServerPlayer player, ServerLevel level, int newLevel) {
		MuseumFame fame = MuseumFame.byLevel(newLevel);
		player.sendOverlayMessage(Component.translatable("message.antiquarium.museum_level_up",
			Component.translatable(fame.titleKey())));
		level.playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,
			SoundSource.PLAYERS, 0.9f, 1.0f);
	}

	public static int levelFor(MuseumData.PlayerMuseum museum) {
		return MuseumFame.levelFor(museum.totalFame());
	}

	/** Снимок данных игрока для клиентского экрана каталога. */
	public static MuseumSyncPayload snapshot(ServerLevel level, ServerPlayer player) {
		MuseumData data = MuseumData.get(level);
		MuseumData.PlayerMuseum museum = data.player(player.getUUID());
		List<ArtifactKind> found = new ArrayList<>(museum.foundSet());
		List<String> foundIds = new ArrayList<>();
		List<String> where = new ArrayList<>();
		for (ArtifactKind kind : found) {
			foundIds.add(kind.id());
			where.add(museum.foundWhere(kind));
		}
		List<String> displayed = new ArrayList<>();
		for (Map.Entry<ArtifactKind, Integer> entry : museum.displayedMap().entrySet()) {
			displayed.add(entry.getKey().id() + ":" + entry.getValue());
		}
		return new MuseumSyncPayload(foundIds, where, displayed, museum.displayedValue(),
			museum.visitorFame(), museum.claimedLevel());
	}

	public static void sendSnapshot(ServerPlayer player) {
		if (player.level() instanceof ServerLevel level) {
			net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, snapshot(level, player));
		}
	}
}
