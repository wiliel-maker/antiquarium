package com.wiliel.antiquarium.restoration;

import com.wiliel.antiquarium.ModItems;
import com.wiliel.antiquarium.artifact.ArtifactKind;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Серверная проверка мини-игры реставрации: списание осколков и выдача трофея. */
public final class RestorationHelper {
	public static final int MAX_MISTAKES = 3;

	private RestorationHelper() {
	}

	public static int count(ServerPlayer player, Item item) {
		var inventory = player.getInventory();
		int total = 0;
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (stack.is(item)) {
				total += stack.getCount();
			}
		}
		return total;
	}

	public static void consume(ServerPlayer player, Item item, int count) {
		var inventory = player.getInventory();
		int left = count;
		for (int i = 0; i < inventory.getContainerSize() && left > 0; i++) {
			ItemStack stack = inventory.getItem(i);
			if (stack.is(item)) {
				int take = Math.min(left, stack.getCount());
				stack.shrink(take);
				left -= take;
			}
		}
	}

	public static boolean canAfford(ServerPlayer player, RestorationRecipes.Recipe recipe) {
		for (var entry : recipe.cost().entrySet()) {
			if (count(player, entry.getKey()) < entry.getValue()) {
				return false;
			}
		}
		return true;
	}

	/** Старый API: успех, если ошибок меньше максимума (используется тестами/утилитами). */
	public static void complete(ServerPlayer player, int artifactOrdinal, int mistakes) {
		complete(player, artifactOrdinal, mistakes, mistakes < MAX_MISTAKES);
	}

	/** Вызывается из сетевого обработчика по завершении мини-игры. */
	public static void complete(ServerPlayer player, int artifactOrdinal, int mistakes, boolean success) {
		RestorationRecipes.Recipe recipe = RestorationRecipes.byOrdinal(artifactOrdinal);
		if (recipe == null) {
			return;
		}
		ArtifactKind kind = recipe.kind();
		if (!success) {
			// Провал: тратится один осколок основного типа (если есть).
			Item main = recipe.cost().keySet().iterator().next();
			if (count(player, main) > 0) {
				consume(player, main, 1);
			}
			player.sendOverlayMessage(Component.translatable("message.antiquarium.restoration_failed"));
			player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_BREAK.value(), SoundSource.PLAYERS, 0.9f, 0.8f);
			return;
		}
		if (!canAfford(player, recipe)) {
			player.sendOverlayMessage(Component.translatable("message.antiquarium.restoration_no_shards"));
			return;
		}
		for (var entry : recipe.cost().entrySet()) {
			consume(player, entry.getKey(), entry.getValue());
		}
		ItemStack result = ModItems.artifactStack(kind, "restoration");
		if (!player.getInventory().add(result)) {
			net.minecraft.world.level.block.Block.popResource(player.level(), player.blockPosition(), result);
		}
		player.sendOverlayMessage(Component.translatable("message.antiquarium.restoration_success",
			Component.translatable("item.antiquarium." + kind.id())));
		player.level().playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,
			SoundSource.PLAYERS, 0.8f, 1.1f);
		player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
			SoundSource.PLAYERS, 1.0f, 1.0f);
	}
}
