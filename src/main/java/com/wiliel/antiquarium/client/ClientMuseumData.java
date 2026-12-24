package com.wiliel.antiquarium.client;

import com.wiliel.antiquarium.museum.MuseumSyncPayload;
import com.wiliel.antiquarium.network.RequestMuseumPayload;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Клиентский кэш последнего снимка музея (для экрана каталога). Загружается только на клиенте. */
public final class ClientMuseumData {
	private static volatile MuseumSyncPayload snapshot;

	private ClientMuseumData() {
	}

	public static void request() {
		snapshot = null;
		ClientPacketDistributor.sendToServer(RequestMuseumPayload.INSTANCE);
	}

	public static void handle(MuseumSyncPayload payload) {
		snapshot = payload;
		Minecraft mc = Minecraft.getInstance();
		if (mc.gui.screen() instanceof MuseumCatalogueScreen screen) {
			screen.onSync();
		}
	}

	public static MuseumSyncPayload snapshot() {
		return snapshot;
	}

	public static void setForDebug(MuseumSyncPayload payload) {
		snapshot = payload;
	}
}
