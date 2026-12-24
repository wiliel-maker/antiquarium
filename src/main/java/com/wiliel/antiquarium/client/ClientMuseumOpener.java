package com.wiliel.antiquarium.client;

import net.minecraft.client.Minecraft;

/** Клиентская точка входа для открытия музейного каталога. */
public final class ClientMuseumOpener {
	private ClientMuseumOpener() {
	}

	public static void open() {
		ClientMuseumData.request();
		Minecraft.getInstance().setScreenAndShow(new MuseumCatalogueScreen());
	}
}
