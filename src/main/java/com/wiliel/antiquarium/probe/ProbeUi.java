package com.wiliel.antiquarium.probe;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

/**
 * Мост между общим кодом и клиентским экраном полевого журнала.
 * На выделенном сервере открыватель остаётся пустым.
 */
public final class ProbeUi {
	private static Opener opener = (level, pos, face) -> { };

	public interface Opener {
		void open(Level level, BlockPos pos, Direction face);
	}

	private ProbeUi() {
	}

	public static void set(Opener value) {
		opener = value;
	}

	public static void open(Level level, BlockPos pos, Direction face) {
		opener.open(level, pos, face);
	}
}
