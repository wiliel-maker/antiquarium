package com.wiliel.antiquarium.client;

import com.wiliel.antiquarium.probe.ProbeUi;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

public final class ClientProbeUi implements ProbeUi.Opener {
	@Override
	public void open(Level level, BlockPos pos, Direction face) {
		Minecraft.getInstance().setScreenAndShow(new FieldJournalScreen(level, pos, face));
	}
}
