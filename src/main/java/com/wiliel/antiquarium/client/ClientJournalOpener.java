package com.wiliel.antiquarium.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

/** Клиентская точка входа для открытия дневника (чтобы общий код не ссылался на Screen напрямую). */
public final class ClientJournalOpener {
	private ClientJournalOpener() {
	}

	public static void open(ItemStack journalStack) {
		Minecraft.getInstance().setScreenAndShow(new ExpeditionJournalScreen(journalStack));
	}
}
