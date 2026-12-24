package com.wiliel.antiquarium;

import com.wiliel.antiquarium.artifact.RelicSets;
import com.wiliel.antiquarium.network.ModNetwork;
import com.wiliel.antiquarium.worldgen.SiteProfiles;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(Antiquarium.MOD_ID)
public final class Antiquarium {
	public static final String MOD_ID = "antiquarium";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public Antiquarium(IEventBus modEventBus, ModContainer modContainer) {
		try {
			SiteProfiles.load();
		} catch (RuntimeException error) {
			LOGGER.warn("Antiquarium: не удалось загрузить профили храмов: {}", error.getMessage());
		}
		ModDataComponents.register(modEventBus);
		ModBlocks.register(modEventBus);
		ModItems.register(modEventBus);
		ModBlockEntities.register(modEventBus);
		ModTabs.register(modEventBus);
		ModFeatures.register(modEventBus);
		ModVillagers.register(modEventBus);
		modEventBus.addListener(ModNetwork::register);
		NeoForge.EVENT_BUS.addListener(RelicSets::onPlayerTick);
		if (net.neoforged.fml.loading.FMLEnvironment.getDist() == net.neoforged.api.distmarker.Dist.CLIENT) {
			com.wiliel.antiquarium.client.AntiquariumClient.init(modEventBus);
		}
		if (System.getProperty("antiquarium.selftest") != null) {
			NeoForge.EVENT_BUS.addListener(
				(net.neoforged.neoforge.event.server.ServerStartedEvent event) -> com.wiliel.antiquarium.dev.SelfTest.onServerStarted(event.getServer()));
		}
		LOGGER.info("Antiquarium: каталог древностей открыт");
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
