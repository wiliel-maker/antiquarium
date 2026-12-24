package com.wiliel.antiquarium.item;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** Музейный каталог: экран со всеми трофеями, ценностью, эпохой, статусом и славой музея. */
public class MuseumCatalogueItem extends Item {
	public MuseumCatalogueItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide()) {
			com.wiliel.antiquarium.client.ClientMuseumOpener.open();
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
			Consumer<Component> tooltip, TooltipFlag flag) {
		tooltip.accept(Component.translatable("tooltip.antiquarium.museum_catalogue").withStyle(ChatFormatting.GOLD));
		tooltip.accept(Component.translatable("tooltip.antiquarium.museum_catalogue.hint").withStyle(ChatFormatting.DARK_GRAY));
	}
}
