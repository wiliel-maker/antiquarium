package com.wiliel.antiquarium.artifact;

import com.wiliel.antiquarium.Antiquarium;
import com.wiliel.antiquarium.ModDataComponents;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import org.jspecify.annotations.Nullable;

/**
 * Состояние реликвии: обычная, освящённая или проклятая.
 * Освящённая даёт +1 удачи и +1 брони и стоит дороже; проклятая — +3 урона,
 * но −3 здоровья и дешевле. Проклятие снимается аметистом или золотом в витрине.
 */
public final class ArtifactQuality {
	public static final int NORMAL = 0;
	public static final int BLESSED = 1;
	public static final int CURSED = 2;
	public static final float BLESSED_CHANCE = 0.12f;
	public static final float CURSED_CHANCE = 0.12f;

	private ArtifactQuality() {
	}

	public static int state(ItemStack stack) {
		return stack.getOrDefault(ModDataComponents.RELIC_STATE.get(), NORMAL);
	}

	public static boolean isBlessed(ItemStack stack) {
		return state(stack) == BLESSED;
	}

	public static boolean isCursed(ItemStack stack) {
		return state(stack) == CURSED;
	}

	/** Случайное состояние при находке (12% освящённая, 12% проклятая). */
	public static void roll(ItemStack stack, @Nullable Random random) {
		if (random == null || stack.has(ModDataComponents.RELIC_STATE.get())) {
			return;
		}
		float value = random.nextFloat();
		if (value < BLESSED_CHANCE) {
			applyState(stack, BLESSED);
		} else if (value < BLESSED_CHANCE + CURSED_CHANCE) {
			applyState(stack, CURSED);
		}
	}

	public static void roll(ItemStack stack) {
		roll(stack, ThreadLocalRandom.current());
	}

	/** Меняет состояние и пересобирает модификаторы атрибутов предмета. */
	public static void applyState(ItemStack stack, int newState) {
		int clamped = Math.clamp(newState, NORMAL, CURSED);
		if (clamped == NORMAL) {
			stack.remove(ModDataComponents.RELIC_STATE.get());
		} else {
			stack.set(ModDataComponents.RELIC_STATE.get(), clamped);
		}
		ItemStack fresh = new ItemStack(stack.getItem());
		ItemAttributeModifiers modifiers = fresh.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
		if (clamped == BLESSED) {
			modifiers = modifiers
				.withModifierAdded(Attributes.LUCK, new AttributeModifier(Antiquarium.id("quality/blessed_luck"), 1.0,
					AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.ANY)
				.withModifierAdded(Attributes.ARMOR, new AttributeModifier(Antiquarium.id("quality/blessed_armor"), 1.0,
					AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.ANY);
		} else if (clamped == CURSED) {
			modifiers = modifiers
				.withModifierAdded(Attributes.ATTACK_DAMAGE, new AttributeModifier(Antiquarium.id("quality/cursed_might"), 3.0,
					AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.ANY)
				.withModifierAdded(Attributes.MAX_HEALTH, new AttributeModifier(Antiquarium.id("quality/cursed_frailty"), -3.0,
					AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.ANY);
		}
		stack.set(DataComponents.ATTRIBUTE_MODIFIERS, modifiers);
	}

	/** Ценность трофея для музея с учётом состояния. */
	public static int value(ItemStack stack, ArtifactKind kind) {
		int base = kind.value();
		return switch (state(stack)) {
			case BLESSED -> Math.round(base * 1.5f);
			case CURSED -> Math.round(base * 0.75f);
			default -> base;
		};
	}

	@Nullable
	public static Component stateName(ItemStack stack) {
		return switch (state(stack)) {
			case BLESSED -> Component.translatable("tooltip.antiquarium.state.blessed");
			case CURSED -> Component.translatable("tooltip.antiquarium.state.cursed");
			default -> null;
		};
	}

	/** Проверка для тестов: есть ли у стека модификатор с данным id. */
	public static boolean hasModifier(ItemStack stack, String path) {
		ItemAttributeModifiers modifiers = stack.get(DataComponents.ATTRIBUTE_MODIFIERS);
		if (modifiers == null) {
			return false;
		}
		net.minecraft.resources.Identifier id = Antiquarium.id(path);
		for (ItemAttributeModifiers.Entry entry : modifiers.modifiers()) {
			if (entry.modifier().id().equals(id)) {
				return true;
			}
		}
		return false;
	}

	/** Суммарный бонус атрибута из quality-модификаторов (для тестов). */
	public static double qualityBonus(ItemStack stack, Holder<Attribute> attribute) {
		ItemAttributeModifiers modifiers = stack.get(DataComponents.ATTRIBUTE_MODIFIERS);
		if (modifiers == null) {
			return 0.0;
		}
		double sum = 0.0;
		for (ItemAttributeModifiers.Entry entry : modifiers.modifiers()) {
			if (entry.attribute().equals(attribute) && entry.modifier().id().getNamespace().equals(Antiquarium.MOD_ID)
					&& entry.modifier().id().getPath().startsWith("quality/")) {
				sum += entry.modifier().amount();
			}
		}
		return sum;
	}
}
