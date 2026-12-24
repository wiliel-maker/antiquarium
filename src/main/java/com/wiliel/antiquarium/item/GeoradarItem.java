package com.wiliel.antiquarium.item;

import com.wiliel.antiquarium.journal.JournalHelper;
import com.wiliel.antiquarium.journal.SiteIndex;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * Георадар: активный прибор разведки. Посылает волну и находит все храмы
 * в радиусе 48 блоков (записывает их в дневник и делает видимыми для очков),
 * затем перезаряжается 10 секунд.
 */
public class GeoradarItem extends Item {
	public static final double RADIUS = 48.0;
	public static final int COOLDOWN_TICKS = 200;

	public GeoradarItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		return activate(level, player, player.getItemInHand(hand));
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		return activate(context.getLevel(), context.getPlayer(), context.getItemInHand());
	}

	private InteractionResult activate(Level level, Player player, ItemStack stack) {
		if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer
				&& level instanceof ServerLevel serverLevel) {
			if (serverPlayer.getCooldowns().isOnCooldown(stack)) {
				return InteractionResult.CONSUME;
			}
			List<SiteIndex.Target> targets = SiteIndex.allNear(serverLevel, serverPlayer.position(), RADIUS);
			for (SiteIndex.Target target : targets) {
				JournalHelper.discoverCore(serverLevel, target.pos(), serverPlayer);
			}
			if (targets.isEmpty()) {
				serverPlayer.sendOverlayMessage(Component.translatable("message.antiquarium.georadar_empty"));
			} else {
				serverPlayer.sendOverlayMessage(Component.translatable("message.antiquarium.georadar_found", targets.size()));
			}
			serverLevel.playSound(null, serverPlayer.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE,
				SoundSource.PLAYERS, 1.0f, 0.5f);
			serverPlayer.getCooldowns().addCooldown(stack, COOLDOWN_TICKS);
		}
		return InteractionResult.SUCCESS;
	}
}
