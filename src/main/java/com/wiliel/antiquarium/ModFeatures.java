package com.wiliel.antiquarium;

import com.mojang.serialization.MapCodec;
import com.wiliel.antiquarium.worldgen.RelicSiteFeature;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModFeatures {
	public static final DeferredRegister<MapCodec<? extends Feature>> FEATURE_TYPES =
		DeferredRegister.create(Registries.FEATURE_TYPE, Antiquarium.MOD_ID);

	static {
		FEATURE_TYPES.register("relic_site", () -> RelicSiteFeature.CODEC);
	}

	private ModFeatures() {
	}

	public static void register(IEventBus eventBus) {
		FEATURE_TYPES.register(eventBus);
	}
}
