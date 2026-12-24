package com.wiliel.antiquarium.network;

import com.wiliel.antiquarium.museum.MuseumHelper;
import com.wiliel.antiquarium.museum.MuseumSyncPayload;
import com.wiliel.antiquarium.restoration.RestorationHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Регистрация сетевых пакетов мода (каталог музея и мини-игра реставрации). */
public final class ModNetwork {
	private ModNetwork() {
	}

	public static void register(RegisterPayloadHandlersEvent event) {
		PayloadRegistrar registrar = event.registrar("1");
		registrar.playToServer(RequestMuseumPayload.TYPE, RequestMuseumPayload.STREAM_CODEC, ModNetwork::onRequestMuseum);
		registrar.playToClient(MuseumSyncPayload.TYPE, MuseumSyncPayload.STREAM_CODEC, ModNetwork::onMuseumSync);
		registrar.playToServer(RestorationPayload.TYPE, RestorationPayload.STREAM_CODEC, ModNetwork::onRestoration);
	}

	private static void onRequestMuseum(RequestMuseumPayload payload, IPayloadContext context) {
		if (context.player() instanceof ServerPlayer player) {
			MuseumHelper.sendSnapshot(player);
		}
	}

	private static void onMuseumSync(MuseumSyncPayload payload, IPayloadContext context) {
		com.wiliel.antiquarium.client.ClientMuseumData.handle(payload);
	}

	private static void onRestoration(RestorationPayload payload, IPayloadContext context) {
		if (context.player() instanceof ServerPlayer player) {
			RestorationHelper.complete(player, payload.artifactOrdinal(), payload.mistakes(), payload.success());
		}
	}
}
