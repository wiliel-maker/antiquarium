package com.wiliel.antiquarium;

import com.wiliel.antiquarium.artifact.ArtifactKind;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModTabs {
	public static final DeferredRegister<CreativeModeTab> TABS =
		DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Antiquarium.MOD_ID);

	public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = TABS.register("main",
		() -> CreativeModeTab.builder()
			.title(Component.translatable("itemGroup.antiquarium.main"))
			.icon(() -> new ItemStack(ModItems.FIELD_PROBE.get()))
			.displayItems((parameters, output) -> {
				output.accept(ModItems.FIELD_PROBE.get());
				output.accept(ModItems.STEEL_PROBE.get());
				output.accept(ModItems.TROWEL.get());
				output.accept(ModItems.BRONZE_TROWEL.get());
				output.accept(ModItems.BRUSH.get());
				output.accept(ModItems.DIAMOND_BRUSH.get());
				output.accept(ModItems.SURVEY_GOGGLES.get());
				output.accept(ModItems.GEORADAR.get());
				output.accept(ModItems.EXPEDITION_JOURNAL.get());
				for (int tier = 1; tier <= 5; tier++) {
					output.accept(ModItems.hintFragment(tier));
				}
				output.accept(ModItems.DIG_MAP.get());
				output.accept(ModItems.MUSEUM_CATALOGUE.get());
				output.accept(ModItems.CURATOR_DESK_ITEM.get());
				output.accept(ModItems.RESTORATION_TABLE_ITEM.get());
				output.accept(ModItems.DIG_SITE_ITEM.get());
				output.accept(ModItems.DISPLAY_CASE_ITEM.get());
				output.accept(ModItems.BURIAL_CORE_ITEM.get());
				output.accept(ModItems.SUN_CORE_ITEM.get());
				output.accept(ModItems.TIDE_CORE_ITEM.get());
				output.accept(ModItems.JADE_CORE_ITEM.get());
				output.accept(ModItems.FROST_CORE_ITEM.get());
				output.accept(ModItems.EMBER_CORE_ITEM.get());
				output.accept(ModItems.VOID_CORE_ITEM.get());
				output.accept(ModItems.POTTERY_SHARD.get());
				output.accept(ModItems.BONE_FRAGMENT.get());
				output.accept(ModItems.METAL_FRAGMENT.get());
				output.accept(ModItems.GLASS_SHARD.get());
				for (ArtifactKind kind : ArtifactKind.values()) {
					output.accept(ModItems.artifact(kind));
				}
			})
			.build());

	private ModTabs() {
	}

	public static void register(IEventBus eventBus) {
		TABS.register(eventBus);
	}
}
