package com.wiliel.antiquarium.item;

import com.wiliel.antiquarium.ModDataComponents;
import com.wiliel.antiquarium.journal.JournalHelper;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * Часть страницы с подсказкой. Уровень 1..5 задаётся компонентом hint_tier;
 * ПКМ вклеивает часть в дневник исследователя.
 */
public class HintFragmentItem extends Item {
	public HintFragmentItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
			if (JournalHelper.applyHintFragment(serverPlayer, stack)) {
				if (!serverPlayer.isCreative()) {
					stack.shrink(1);
				}
				return InteractionResult.CONSUME;
			}
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
			Consumer<Component> tooltip, TooltipFlag flag) {
		int tier = stack.getOrDefault(ModDataComponents.HINT_TIER.get(), 1);
		tooltip.accept(Component.translatable("tooltip.antiquarium.hint_fragment", tier).withStyle(ChatFormatting.GRAY));
		tooltip.accept(Component.translatable("tooltip.antiquarium.hint_fragment.use").withStyle(ChatFormatting.DARK_GRAY));
	}
}
