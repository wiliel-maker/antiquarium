package com.wiliel.antiquarium.client;

import net.minecraft.client.Minecraft;

/** Клиентская точка входа для открытия реставрационного стола. */
public final class ClientRestorationOpener {
	private ClientRestorationOpener() {
	}

	public static void open() {
		Minecraft.getInstance().setScreenAndShow(new RestorationScreen());
	}
}
