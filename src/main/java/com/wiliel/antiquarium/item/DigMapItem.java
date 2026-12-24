package com.wiliel.antiquarium.item;

import com.wiliel.antiquarium.journal.JournalHelper;
import com.wiliel.antiquarium.journal.SiteIndex;
import net.minecraft.core.particles.ParticleTypes;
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
 * Карта раскопок: расходуемый чертёж. Указывает на ближайший храм в радиусе
 * 128 блоков, открывает его в дневнике (и для очков разведчика) и называет
 * координаты. Если поблизости ничего нет — карта не тратится.
 */
public class DigMapItem extends Item {
	public static final double SEARCH_RADIUS = 128.0;

	public DigMapItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		return activate(level, player, hand == InteractionHand.MAIN_HAND ? player.getMainHandItem() : player.getOffhandItem());
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		return activate(context.getLevel(), context.getPlayer(), context.getItemInHand());
	}

	private InteractionResult activate(Level level, Player player, ItemStack stack) {
		if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer
				&& level instanceof ServerLevel serverLevel) {
			SiteIndex.Target target = SiteIndex.nearest(serverLevel, null, serverPlayer.position(), SEARCH_RADIUS);
			if (target == null) {
				serverPlayer.sendOverlayMessage(Component.translatable("message.antiquarium.dig_map_empty"));
				return InteractionResult.CONSUME;
			}
			JournalHelper.discoverCore(serverLevel, target.pos(), serverPlayer);
			net.minecraft.core.BlockPos pos = target.pos();
			serverPlayer.sendOverlayMessage(Component.translatable("message.antiquarium.dig_map_found",
				pos.getX(), pos.getY(), pos.getZ()));
			serverLevel.sendParticles(ParticleTypes.ENCHANT, serverPlayer.getX(), serverPlayer.getY() + 1.2,
				serverPlayer.getZ(), 18, 0.5, 0.4, 0.5, 0.05);
			serverLevel.playSound(null, serverPlayer.blockPosition(), SoundEvents.BOOK_PAGE_TURN,
				SoundSource.PLAYERS, 0.8f, 1.2f);
			if (!serverPlayer.isCreative()) {
				stack.shrink(1);
			}
		}
		return InteractionResult.SUCCESS;
	}
}
