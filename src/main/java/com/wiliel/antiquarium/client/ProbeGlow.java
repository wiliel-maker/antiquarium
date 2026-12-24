package com.wiliel.antiquarium.client;

import com.wiliel.antiquarium.block.DigSiteBlock;
import com.wiliel.antiquarium.item.FieldProbeItem;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Мирное мерцание погребённых пластов, когда в руке полевой щуп.
 */
public final class ProbeGlow {
	private static final int RADIUS = 8;
	private static int tickCounter;

	private ProbeGlow() {
	}

	public static void onClientTick(ClientTickEvent.Post event) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || client.level == null || ++tickCounter % 10 != 0) {
			return;
		}
		ItemStack held = client.player.getMainHandItem();
		if (!(held.getItem() instanceof FieldProbeItem)) {
			return;
		}
		BlockPos center = client.player.blockPosition();
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-RADIUS, -RADIUS, -RADIUS),
				center.offset(RADIUS, RADIUS, RADIUS))) {
			if (client.level.getBlockState(pos).getBlock() instanceof DigSiteBlock
					&& client.level.getRandom().nextFloat() < 0.12f) {
				client.level.addParticle(ParticleTypes.GLOW,
					pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 0.0, 0.02, 0.0);
			}
		}
	}
}
