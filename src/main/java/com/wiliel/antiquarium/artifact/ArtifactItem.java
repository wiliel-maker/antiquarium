package com.wiliel.antiquarium.artifact;

import com.wiliel.antiquarium.ModDataComponents;
import com.wiliel.antiquarium.museum.MuseumHelper;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.TooltipDisplay;
import org.jspecify.annotations.Nullable;
import top.theillusivec4.curios.api.CurioAttributeModifiers;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

public class ArtifactItem extends Item implements ICurioItem {
	private final ArtifactKind kind;

	public ArtifactItem(ArtifactKind kind, Properties properties) {
		super(properties);
		this.kind = kind;
	}

	public ArtifactKind kind() {
		return kind;
	}

	/**
	 * Бонусы трофея в слотах Curios: берём ванильные ATTRIBUTE_MODIFIERS (включая качество
	 * «освящённый/проклятый») и отдаём их Curios, чтобы они работали в слотах necklace/charm.
	 */
	@Override
	public CurioAttributeModifiers getDefaultCurioAttributeModifiers(ItemStack stack) {
		ItemAttributeModifiers vanilla = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
		CurioAttributeModifiers.Builder builder = CurioAttributeModifiers.builder();
		for (ItemAttributeModifiers.Entry entry : vanilla.modifiers()) {
			builder.addModifier(entry.attribute(), entry.modifier());
		}
		return builder.build().withTooltip(false);
	}

	@Override
	public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
		if (owner instanceof ServerPlayer player && player.tickCount % 20 == 0) {
			MuseumHelper.noteFound(player, kind, stack.getOrDefault(ModDataComponents.FOUND_SOURCE.get(), ""));
		}
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
			Consumer<Component> tooltip, TooltipFlag flag) {
		tooltip.accept(Component.translatable("tooltip.antiquarium.era." + kind.era()).withStyle(ChatFormatting.DARK_GRAY));
		tooltip.accept(Component.translatable("tooltip.antiquarium.value", ArtifactQuality.value(stack, kind))
			.withStyle(ChatFormatting.GOLD));
		if (ArtifactQuality.isBlessed(stack)) {
			tooltip.accept(Component.translatable("tooltip.antiquarium.state.blessed.line").withStyle(ChatFormatting.GREEN));
		} else if (ArtifactQuality.isCursed(stack)) {
			tooltip.accept(Component.translatable("tooltip.antiquarium.state.cursed.line").withStyle(ChatFormatting.DARK_RED));
		}
		String source = stack.getOrDefault(ModDataComponents.FOUND_SOURCE.get(), "");
		if (!source.isEmpty()) {
			String key = source.startsWith("temple:")
				? "tooltip.antiquarium.found.temple." + source.substring("temple:".length())
				: "tooltip.antiquarium.found." + source;
			tooltip.accept(Component.translatable(key).withStyle(ChatFormatting.BLUE));
		}
		tooltip.accept(Component.translatable("tooltip.antiquarium.lore." + kind.id())
			.withStyle(ChatFormatting.ITALIC, ChatFormatting.GRAY));
	}
}
