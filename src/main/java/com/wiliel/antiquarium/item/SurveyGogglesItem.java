package com.wiliel.antiquarium.item;

import com.wiliel.antiquarium.ModItems;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

/**
 * Очки разведчика: сквозь землю показывают переливающийся силуэт погребённых
 * курганов. Работают в слоте шлема, в слоте головы Curios или в руке.
 */
public class SurveyGogglesItem extends Item implements ICurioItem {
	public SurveyGogglesItem(Properties properties) {
		super(properties);
	}

	/** Надеты ли очки: в руке, в ванильном слоте шлема или в Curios. */
	public static boolean isWorn(Player player) {
		if (player == null) {
			return false;
		}
		if (player.getMainHandItem().is(ModItems.SURVEY_GOGGLES.get())
				|| player.getOffhandItem().is(ModItems.SURVEY_GOGGLES.get())) {
			return true;
		}
		if (player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.SURVEY_GOGGLES.get())) {
			return true;
		}
		try {
			var inventory = CuriosApi.getCuriosInventory(player).orElse(null);
			if (inventory == null) {
				return false;
			}
			// прямой обход слотов: не зависит от кэша findFirstCurio и корректен в том же тике
			for (var handler : inventory.getCurios().values()) {
				var stacks = handler.getStacks();
				for (int i = 0; i < stacks.getSlots(); i++) {
					if (stacks.getStackInSlot(i).is(ModItems.SURVEY_GOGGLES.get())) {
						return true;
					}
				}
			}
			return false;
		} catch (RuntimeException ignored) {
			return false;
		}
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
			Consumer<Component> tooltip, TooltipFlag flag) {
		tooltip.accept(Component.translatable("tooltip.antiquarium.survey_goggles").withStyle(ChatFormatting.AQUA));
		tooltip.accept(Component.translatable("tooltip.antiquarium.survey_goggles.hint").withStyle(ChatFormatting.DARK_GRAY));
	}
}
