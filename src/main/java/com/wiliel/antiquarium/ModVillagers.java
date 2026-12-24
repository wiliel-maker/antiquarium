package com.wiliel.antiquarium;

import com.google.common.collect.ImmutableSet;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.trading.TradeSet;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Житель-археолог: рабочее место — стол хранителя, продаёт части страниц-подсказок. */
public final class ModVillagers {
	public static final DeferredRegister<PoiType> POI_TYPES =
		DeferredRegister.create(Registries.POINT_OF_INTEREST_TYPE, Antiquarium.MOD_ID);
	public static final DeferredRegister<VillagerProfession> PROFESSIONS =
		DeferredRegister.create(Registries.VILLAGER_PROFESSION, Antiquarium.MOD_ID);

	public static final ResourceKey<PoiType> CURATOR_DESK_POI_KEY =
		ResourceKey.create(Registries.POINT_OF_INTEREST_TYPE, Antiquarium.id("curator_desk"));

	public static final DeferredHolder<PoiType, PoiType> CURATOR_DESK_POI = POI_TYPES.register("curator_desk",
		() -> new PoiType(Set.of(ModBlocks.CURATOR_DESK.get().defaultBlockState()), 1, 1));

	public static final DeferredHolder<VillagerProfession, VillagerProfession> ARCHAEOLOGIST = PROFESSIONS.register(
		"archaeologist", () -> new VillagerProfession(
			Component.translatable("entity.antiquarium.archaeologist"),
			holder -> holder.is(CURATOR_DESK_POI_KEY),
			holder -> holder.is(CURATOR_DESK_POI_KEY),
			ImmutableSet.of(),
			ImmutableSet.of(),
			SoundEvents.VILLAGER_WORK_CARTOGRAPHER,
			tradeSets()));

	private ModVillagers() {
	}

	private static Int2ObjectMap<ResourceKey<TradeSet>> tradeSets() {
		Int2ObjectMap<ResourceKey<TradeSet>> map = new Int2ObjectOpenHashMap<>();
		for (int level = 1; level <= 5; level++) {
			map.put(level, ResourceKey.create(Registries.TRADE_SET,
				Antiquarium.id("archaeologist/level_" + level)));
		}
		return map;
	}

	public static void register(IEventBus eventBus) {
		POI_TYPES.register(eventBus);
		PROFESSIONS.register(eventBus);
	}
}
