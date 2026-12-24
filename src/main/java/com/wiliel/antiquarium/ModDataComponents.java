package com.wiliel.antiquarium;

import com.mojang.serialization.Codec;
import com.wiliel.antiquarium.journal.JournalData;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModDataComponents {
	public static final DeferredRegister.DataComponents DATA_COMPONENTS =
		DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Antiquarium.MOD_ID);

	public static final DeferredHolder<DataComponentType<?>, DataComponentType<JournalData>> JOURNAL_DATA =
		DATA_COMPONENTS.registerComponentType("journal_data", builder -> builder.persistent(JournalData.CODEC));

	public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> HINT_TIER =
		DATA_COMPONENTS.registerComponentType("hint_tier", builder -> builder.persistent(Codec.intRange(1, 5)));

	/** Где найден трофей: "dig_site", "temple:<kind>", "restoration". */
	public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> FOUND_SOURCE =
		DATA_COMPONENTS.registerComponentType("found_source", builder -> builder.persistent(Codec.STRING));

	/** Состояние реликвии: 0 — обычная, 1 — освящённая, 2 — проклятая. */
	public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> RELIC_STATE =
		DATA_COMPONENTS.registerComponentType("relic_state", builder -> builder.persistent(Codec.intRange(0, 2)));

	private ModDataComponents() {
	}

	public static void register(IEventBus eventBus) {
		DATA_COMPONENTS.register(eventBus);
	}
}
