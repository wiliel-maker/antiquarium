package com.wiliel.antiquarium.item;

import com.wiliel.antiquarium.journal.JournalHelper;
import com.wiliel.antiquarium.probe.ProbeUi;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/**
 * Полевой щуп: «слышит» ближайшее ядро храма в радиусе (24 блока, у стального —
 * 40; в грозу радиус больше на 12). Открывает найденный храм для дневника и очков.
 */
public class FieldProbeItem extends Item {
	private final double radius;

	public FieldProbeItem(Properties properties) {
		this(properties, 24.0);
	}

	public FieldProbeItem(Properties properties, double radius) {
		super(properties);
		this.radius = radius;
	}

	public double radius() {
		return radius;
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		com.wiliel.antiquarium.Antiquarium.LOGGER.debug("PROBE useOn: client={}, pos={}",
			context.getLevel().isClientSide(), context.getClickedPos());
		if (context.getLevel().isClientSide()) {
			ProbeUi.open(context.getLevel(), context.getClickedPos(), context.getClickedFace());
			context.getLevel().playLocalSound(context.getClickedPos(), SoundEvents.AMETHYST_BLOCK_CHIME,
				SoundSource.PLAYERS, 0.6f, 1.4f, false);
		} else if (context.getPlayer() instanceof ServerPlayer serverPlayer) {
			double effective = radius + (context.getLevel().isThundering() ? 12.0 : 0.0);
			JournalHelper.discoverNearbyWithProbe(serverPlayer, context.getClickedPos(), effective);
		}
		return InteractionResult.SUCCESS;
	}
}
