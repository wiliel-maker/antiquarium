package com.wiliel.antiquarium.artifact;

import com.wiliel.antiquarium.Antiquarium;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/**
 * Бонусы трофеев. Модификаторы атрибутов работают и в слотах Curios:
 * библиотека применяет атрибуты надетых предметов так же, как брони.
 */
public final class ArtifactBonuses {
	private ArtifactBonuses() {
	}

	public static Item.Properties apply(ArtifactKind kind, Item.Properties properties) {
		ItemAttributeModifiers.Builder builder = ItemAttributeModifiers.builder();
		switch (kind) {
			case CLAY_IDOL -> add(builder, Attributes.MAX_HEALTH, kind, 2.0, AttributeModifier.Operation.ADD_VALUE);
			case BRONZE_CROW -> add(builder, Attributes.FALL_DAMAGE_MULTIPLIER, kind, -0.25, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
			case BONE_HARP -> add(builder, Attributes.MOVEMENT_SPEED, kind, 0.05, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
			case GLASS_PRISM -> add(builder, Attributes.OXYGEN_BONUS, kind, 1.0, AttributeModifier.Operation.ADD_VALUE);
			case ASTROLABE -> add(builder, Attributes.LUCK, kind, 1.0, AttributeModifier.Operation.ADD_VALUE);
			case SHAMAN_MASK -> add(builder, Attributes.ARMOR, kind, 2.0, AttributeModifier.Operation.ADD_VALUE);
			case OBSIDIAN_TEAR -> add(builder, Attributes.BURNING_TIME, kind, -0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
			case GOLDEN_EGG -> add(builder, Attributes.LUCK, kind, 2.0, AttributeModifier.Operation.ADD_VALUE);
			case BARROW_CROWN -> {
				add(builder, Attributes.ARMOR, kind, 3.0, AttributeModifier.Operation.ADD_VALUE);
				add(builder, Attributes.MAX_HEALTH, kind, 2.0, AttributeModifier.Operation.ADD_VALUE);
				add(builder, Attributes.LUCK, kind, 1.0, AttributeModifier.Operation.ADD_VALUE);
			}
			case SUN_SCARAB -> add(builder, Attributes.ATTACK_DAMAGE, kind, 2.0, AttributeModifier.Operation.ADD_VALUE);
			case TIDE_PEARL -> {
				add(builder, Attributes.OXYGEN_BONUS, kind, 3.0, AttributeModifier.Operation.ADD_VALUE);
				add(builder, Attributes.MOVEMENT_SPEED, kind, 0.03, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
			}
			case JADE_MASK -> {
				add(builder, Attributes.ARMOR, kind, 4.0, AttributeModifier.Operation.ADD_VALUE);
				add(builder, Attributes.KNOCKBACK_RESISTANCE, kind, 0.25, AttributeModifier.Operation.ADD_VALUE);
			}
			case FROST_TEAR -> {
				add(builder, Attributes.FALL_DAMAGE_MULTIPLIER, kind, -0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
				add(builder, Attributes.KNOCKBACK_RESISTANCE, kind, 0.15, AttributeModifier.Operation.ADD_VALUE);
			}
			case EMBER_SIGIL -> add(builder, Attributes.BURNING_TIME, kind, -0.75, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
			case VOID_EYE -> {
				add(builder, Attributes.MAX_HEALTH, kind, 4.0, AttributeModifier.Operation.ADD_VALUE);
				add(builder, Attributes.LUCK, kind, 1.0, AttributeModifier.Operation.ADD_VALUE);
			}
		}
		return properties.component(DataComponents.ATTRIBUTE_MODIFIERS, builder.build());
	}

	private static void add(ItemAttributeModifiers.Builder builder, Holder<Attribute> attribute, ArtifactKind kind,
			double amount, AttributeModifier.Operation operation) {
		builder.add(attribute, new AttributeModifier(Antiquarium.id("artifact/" + kind.id()), amount, operation),
			EquipmentSlotGroup.ANY);
	}
}
