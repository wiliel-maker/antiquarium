package com.wiliel.antiquarium.client;

import com.wiliel.antiquarium.ModBlockEntities;
import com.wiliel.antiquarium.probe.ProbeUi;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Клиентская инициализация. Вызывается из главного класса только на клиенте,
 * на выделенном сервере этот класс вообще не загружается.
 */
public final class AntiquariumClient {
	private AntiquariumClient() {
	}

	public static void init(IEventBus modEventBus) {
		ProbeUi.set(new ClientProbeUi());
		modEventBus.addListener(AntiquariumClient::registerRenderers);
		modEventBus.addListener(AntiquariumClient::registerRenderPipelines);
		NeoForge.EVENT_BUS.addListener(ProbeGlow::onClientTick);
		NeoForge.EVENT_BUS.addListener(ClientHolograms::onClientTick);
		NeoForge.EVENT_BUS.addListener(HologramRenderer::onExtractLevel);
		NeoForge.EVENT_BUS.addListener(HologramRenderer::onSubmitGeometry);
		if (System.getProperty("antiquarium.clientsmoke") != null) {
			NeoForge.EVENT_BUS.addListener(com.wiliel.antiquarium.dev.ClientSmoke::onClientTick);
		}
	}

	private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
		event.registerBlockEntityRenderer(ModBlockEntities.DISPLAY_CASE.get(), DisplayCaseRenderer::new);
	}

	private static void registerRenderPipelines(RegisterRenderPipelinesEvent event) {
		HologramRenderer.registerPipeline(event);
	}
}
