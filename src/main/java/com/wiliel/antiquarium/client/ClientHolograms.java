package com.wiliel.antiquarium.client;

import com.wiliel.antiquarium.block.SiteCoreBlock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Клиентский поиск ядер курганов рядом с игроком. Сканирует небольшой объём
 * раз в полсекунды, только пока надеты очки разведчика, и отдаёт список
 * рендереру голограммы.
 */
public final class ClientHolograms {
	private static final int RADIUS = 28;
	private static final int VERTICAL = 16;
	private static final int SCAN_INTERVAL = 10;

	private static int tickCounter;
	private static List<BlockPos> sites = List.of();

	private ClientHolograms() {
	}

	public static void onClientTick(ClientTickEvent.Post event) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || client.level == null) {
			sites = List.of();
			return;
		}
		if (!HologramRenderer.isWearingGoggles(client.player)) {
			if (!sites.isEmpty()) {
				sites = List.of();
			}
			return;
		}
		if (++tickCounter % SCAN_INTERVAL != 0) {
			return;
		}
		List<BlockPos> found = new ArrayList<>();
		BlockPos center = client.player.blockPosition();
		for (BlockPos pos : BlockPos.betweenClosed(
				center.offset(-RADIUS, -VERTICAL, -RADIUS),
				center.offset(RADIUS, VERTICAL, RADIUS))) {
			if (client.level.getBlockState(pos).getBlock() instanceof SiteCoreBlock) {
				found.add(pos.immutable());
			}
		}
		sites = List.copyOf(found);
	}

	public static List<BlockPos> sites() {
		return sites;
	}
}
