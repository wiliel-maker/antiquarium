package com.wiliel.antiquarium;

import com.wiliel.antiquarium.block.entity.DisplayCaseBlockEntity;
import com.wiliel.antiquarium.block.entity.SiteCoreBlockEntity;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
	public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
		DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Antiquarium.MOD_ID);

	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DisplayCaseBlockEntity>> DISPLAY_CASE =
		BLOCK_ENTITY_TYPES.register("display_case",
			() -> new BlockEntityType<>(DisplayCaseBlockEntity::new, Set.of(ModBlocks.DISPLAY_CASE.get())));

	// id "burial_core" сохранён для совместимости с сохранениями 0.4.0; тип один на все ядра храмов.
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SiteCoreBlockEntity>> SITE_CORE =
		BLOCK_ENTITY_TYPES.register("burial_core",
			() -> new BlockEntityType<>(SiteCoreBlockEntity::new, Set.of(
				ModBlocks.BURIAL_CORE.get(), ModBlocks.SUN_CORE.get(), ModBlocks.TIDE_CORE.get(),
				ModBlocks.JADE_CORE.get(), ModBlocks.FROST_CORE.get(), ModBlocks.EMBER_CORE.get(),
				ModBlocks.VOID_CORE.get())));

	private ModBlockEntities() {
	}

	public static void register(IEventBus eventBus) {
		BLOCK_ENTITY_TYPES.register(eventBus);
	}
}
