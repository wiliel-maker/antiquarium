package com.wiliel.antiquarium;

import com.wiliel.antiquarium.artifact.ArtifactBonuses;
import com.wiliel.antiquarium.artifact.ArtifactItem;
import com.wiliel.antiquarium.artifact.ArtifactKind;
import com.wiliel.antiquarium.item.DigMapItem;
import com.wiliel.antiquarium.item.ExpeditionJournalItem;
import com.wiliel.antiquarium.item.FieldProbeItem;
import com.wiliel.antiquarium.item.GeoradarItem;
import com.wiliel.antiquarium.item.HintFragmentItem;
import com.wiliel.antiquarium.item.MuseumCatalogueItem;
import com.wiliel.antiquarium.item.SurveyGogglesItem;
import com.wiliel.antiquarium.journal.JournalData;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
	public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Antiquarium.MOD_ID);
	private static final Map<ArtifactKind, DeferredItem<ArtifactItem>> ARTIFACTS = new EnumMap<>(ArtifactKind.class);

	public static final DeferredItem<Item> FIELD_PROBE = register("field_probe", FieldProbeItem::new,
		new Item.Properties().stacksTo(1));
	public static final DeferredItem<Item> STEEL_PROBE = register("steel_probe", props -> new FieldProbeItem(props, 40.0),
		new Item.Properties().stacksTo(1));
	public static final DeferredItem<Item> TROWEL = register("trowel", Item::new, new Item.Properties().durability(160));
	public static final DeferredItem<Item> BRONZE_TROWEL = register("bronze_trowel", Item::new, new Item.Properties().durability(320));
	public static final DeferredItem<Item> BRUSH = register("brush", Item::new, new Item.Properties().durability(96));
	public static final DeferredItem<Item> DIAMOND_BRUSH = register("diamond_brush", Item::new, new Item.Properties().durability(256));
	public static final DeferredItem<Item> SURVEY_GOGGLES = register("survey_goggles", SurveyGogglesItem::new,
		new Item.Properties().stacksTo(1)
			// «предметы для головы» можно надеть и в обычный слот шлема, не только в Curios
			.component(net.minecraft.core.component.DataComponents.EQUIPPABLE,
				net.minecraft.world.item.equipment.Equippable.builder(net.minecraft.world.entity.EquipmentSlot.HEAD)
					.setEquipSound(net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER)
					.setDamageOnHurt(false)
					.build()));
	public static final DeferredItem<Item> GEORADAR = register("georadar", GeoradarItem::new,
		new Item.Properties().stacksTo(1));
	public static final DeferredItem<Item> EXPEDITION_JOURNAL = registerJournal();
	public static final DeferredItem<Item> HINT_FRAGMENT = register("hint_fragment", HintFragmentItem::new,
		new Item.Properties().stacksTo(16));
	public static final DeferredItem<Item> DIG_MAP = register("dig_map", DigMapItem::new,
		new Item.Properties().stacksTo(16));
	public static final DeferredItem<Item> MUSEUM_CATALOGUE = register("museum_catalogue", MuseumCatalogueItem::new,
		new Item.Properties().stacksTo(1));

	public static final DeferredItem<Item> POTTERY_SHARD = register("pottery_shard", Item::new, new Item.Properties());
	public static final DeferredItem<Item> BONE_FRAGMENT = register("bone_fragment", Item::new, new Item.Properties());
	public static final DeferredItem<Item> METAL_FRAGMENT = register("metal_fragment", Item::new, new Item.Properties());
	public static final DeferredItem<Item> GLASS_SHARD = register("glass_shard", Item::new, new Item.Properties());

	public static final DeferredItem<BlockItem> DIG_SITE_ITEM = ITEMS.registerSimpleBlockItem("dig_site", ModBlocks.DIG_SITE);
	public static final DeferredItem<BlockItem> DISPLAY_CASE_ITEM = ITEMS.registerSimpleBlockItem("display_case", ModBlocks.DISPLAY_CASE);
	public static final DeferredItem<BlockItem> CURATOR_DESK_ITEM = ITEMS.registerSimpleBlockItem("curator_desk", ModBlocks.CURATOR_DESK);
	public static final DeferredItem<BlockItem> RESTORATION_TABLE_ITEM = ITEMS.registerSimpleBlockItem("restoration_table", ModBlocks.RESTORATION_TABLE);
	public static final DeferredItem<BlockItem> BURIAL_CORE_ITEM = ITEMS.registerSimpleBlockItem("burial_core", ModBlocks.BURIAL_CORE);
	public static final DeferredItem<BlockItem> SUN_CORE_ITEM = ITEMS.registerSimpleBlockItem("sun_core", ModBlocks.SUN_CORE);
	public static final DeferredItem<BlockItem> TIDE_CORE_ITEM = ITEMS.registerSimpleBlockItem("tide_core", ModBlocks.TIDE_CORE);
	public static final DeferredItem<BlockItem> JADE_CORE_ITEM = ITEMS.registerSimpleBlockItem("jade_core", ModBlocks.JADE_CORE);
	public static final DeferredItem<BlockItem> FROST_CORE_ITEM = ITEMS.registerSimpleBlockItem("frost_core", ModBlocks.FROST_CORE);
	public static final DeferredItem<BlockItem> EMBER_CORE_ITEM = ITEMS.registerSimpleBlockItem("ember_core", ModBlocks.EMBER_CORE);
	public static final DeferredItem<BlockItem> VOID_CORE_ITEM = ITEMS.registerSimpleBlockItem("void_core", ModBlocks.VOID_CORE);

	static {
		for (ArtifactKind kind : ArtifactKind.values()) {
			DeferredItem<ArtifactItem> item = register(kind.id(), properties -> new ArtifactItem(kind, properties),
				ArtifactBonuses.apply(kind, new Item.Properties().rarity(rarity(kind)).stacksTo(16)));
			ARTIFACTS.put(kind, item);
		}
	}

	private ModItems() {
	}

	public static void register(IEventBus eventBus) {
		ITEMS.register(eventBus);
	}

	public static Item artifact(ArtifactKind kind) {
		return ARTIFACTS.get(kind).get();
	}

	public static ItemStack artifactStack(ArtifactKind kind) {
		return artifactStack(kind, "");
	}

	/** Трофей с пометкой, где он найден (для музейного каталога). */
	public static ItemStack artifactStack(ArtifactKind kind, String source) {
		ItemStack stack = new ItemStack(artifact(kind));
		if (source != null && !source.isEmpty()) {
			stack.set(ModDataComponents.FOUND_SOURCE.get(), source);
		}
		com.wiliel.antiquarium.artifact.ArtifactQuality.roll(stack, source == null ? null : java.util.concurrent.ThreadLocalRandom.current());
		return stack;
	}

	public static ItemStack hintFragment(int tier) {
		ItemStack stack = new ItemStack(HINT_FRAGMENT.get());
		stack.set(ModDataComponents.HINT_TIER.get(), Math.clamp(tier, 1, 5));
		return stack;
	}

	public static ItemStack hintFragment(int tier, int count) {
		ItemStack stack = hintFragment(tier);
		stack.setCount(count);
		return stack;
	}

	public static boolean isTrowel(ItemStack stack) {
		return stack.is(TROWEL.get()) || stack.is(BRONZE_TROWEL.get());
	}

	public static int trowelPower(ItemStack stack) {
		return stack.is(BRONZE_TROWEL.get()) ? 2 : 1;
	}

	public static boolean isBrush(ItemStack stack) {
		return stack.is(BRUSH.get()) || stack.is(DIAMOND_BRUSH.get());
	}

	public static int brushCompleteAt(ItemStack stack) {
		return stack.is(DIAMOND_BRUSH.get()) ? 2 : 3;
	}

	/** Символ инструмента для испытания печати: brush / trowel / probe, либо null. */
	public static String toolKey(ItemStack stack) {
		if (isBrush(stack)) {
			return "brush";
		}
		if (isTrowel(stack)) {
			return "trowel";
		}
		if (stack.getItem() instanceof FieldProbeItem) {
			return "probe";
		}
		return null;
	}

	private static DeferredItem<Item> registerJournal() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Antiquarium.id("expedition_journal"));
		return ITEMS.register("expedition_journal", () -> new ExpeditionJournalItem(new Item.Properties()
			.stacksTo(1).setId(key)
			.component(ModDataComponents.JOURNAL_DATA.get(), JournalData.empty())));
	}

	private static net.minecraft.world.item.Rarity rarity(ArtifactKind kind) {
		return switch (kind.rank()) {
			case 0 -> net.minecraft.world.item.Rarity.COMMON;
			case 1 -> net.minecraft.world.item.Rarity.UNCOMMON;
			case 2 -> net.minecraft.world.item.Rarity.RARE;
			default -> net.minecraft.world.item.Rarity.EPIC;
		};
	}

	private static <T extends Item> DeferredItem<T> register(String name, Function<Item.Properties, T> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Antiquarium.id(name));
		return ITEMS.register(name, () -> factory.apply(properties.setId(key)));
	}
}
