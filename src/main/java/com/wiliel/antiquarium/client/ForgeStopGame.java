package com.wiliel.antiquarium.client;

import com.wiliel.antiquarium.artifact.ArtifactKind;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Бронзовая фибула-ворон — «Ковка»: молот ходит по заготовке, нужно ударить
 * точно в золотую зону. Три точных удара подряд, промах — ошибка.
 */
final class ForgeStopGame extends RestorationGame {
	private static final int BAR_W = 228;
	private static final int BAR_H = 14;
	private static final double[] HALF_BY_ROUND = {0.10, 0.085, 0.072};
	private static final long[] PERIOD_BY_ROUND = {1800, 1450, 1150};

	private long roundStart;
	private float zoneCenter;
	private float zoneHalf;
	private long period;
	private int flashTicks;
	private boolean flashGood;

	ForgeStopGame(RestorationScreen screen, ArtifactKind kind) {
		super(screen, kind);
	}

	@Override
	void startRound() {
		int r = Math.min(round, ROUNDS - 1);
		zoneHalf = (float) HALF_BY_ROUND[r];
		zoneCenter = 0.26f + random.nextFloat() * 0.48f;
		period = PERIOD_BY_ROUND[r];
		roundStart = now();
	}

	@Override
	void tick() {
		if (flashTicks > 0) {
			flashTicks--;
		}
	}

	private float markerFraction(long t) {
		long elapsed = Math.max(0, t - roundStart);
		double p = (elapsed % (2 * period)) / (double) period;
		return (float) (p <= 1.0 ? p : 2.0 - p);
	}

	private static int barX(int x) {
		return x + 66;
	}

	private static int barY(int y) {
		return y + 140;
	}

	boolean debugInZone() {
		return Math.abs(markerFraction(now()) - zoneCenter) <= zoneHalf * 0.9f;
	}

	double[] debugStrikeCenter(int x, int y) {
		return new double[] { barX(x) + BAR_W / 2.0, barY(y) + BAR_H / 2.0 };
	}

	@Override
	boolean onClick(int mx, int my, int x, int y) {
		if (mx < x + 44 || mx > x + 316 || my < y + 114 || my > y + 178) {
			return false;
		}
		long t = now();
		boolean hit = Math.abs(markerFraction(t) - zoneCenter) <= zoneHalf;
		if (hit) {
			flashGood = true;
			flashTicks = 8;
			registerWin();
		} else {
			flashGood = false;
			flashTicks = 8;
			wrongReset();
		}
		return true;
	}

	@Override
	void render(GuiGraphicsExtractor graphics, int x, int y, int mouseX, int mouseY, float partialTick) {
		int bx = barX(x);
		int by = barY(y);
		// Наковальня под шкалой
		graphics.fill(bx + BAR_W / 2 - 34, by + BAR_H + 8, bx + BAR_W / 2 + 34, by + BAR_H + 14, FRAME);
		graphics.fill(bx + BAR_W / 2 - 18, by + BAR_H + 14, bx + BAR_W / 2 + 18, by + BAR_H + 22, 0xFF5A3A22);
		// Шкала
		graphics.fill(bx - 4, by - 4, bx + BAR_W + 4, by + BAR_H + 4, FRAME);
		graphics.fill(bx, by, bx + BAR_W, by + BAR_H, PARCH);
		// Золотая зона
		int zx0 = bx + Math.round((zoneCenter - zoneHalf) * BAR_W);
		int zx1 = bx + Math.round((zoneCenter + zoneHalf) * BAR_W);
		graphics.fill(zx0, by, zx1, by + BAR_H, 0xFFD69A3A);
		graphics.fill(zx0 + 2, by + 3, zx1 - 2, by + 6, 0x66FFFFFF);
		// Молот
		long t = now();
		float f = markerFraction(t);
		int mpos = bx + Math.round(f * BAR_W);
		graphics.fill(mpos - 2, by - 14, mpos + 2, by + 28, DARK);
		graphics.fill(mpos - 7, by - 16, mpos + 7, by - 6, DARK);
		graphics.fill(mpos - 4, by - 13, mpos + 4, by - 9, 0xFF9A8668);
		// Вспышка удара
		if (flashTicks > 0) {
			int spark = flashGood ? 0xCCFFE08A : 0xCCE07A6A;
			graphics.fill(mpos - 12, by + 4, mpos - 8, by + 8, spark);
			graphics.fill(mpos + 8, by + 4, mpos + 12, by + 8, spark);
			graphics.fill(mpos - 2, by + 24, mpos + 2, by + 30, spark);
		}
	}

	@Override
	String instructionLine1() {
		return tr("screen.antiquarium.restoration.forge.1");
	}

	@Override
	String instructionLine2() {
		return tr("screen.antiquarium.restoration.forge.2");
	}

	@Override
	String hint() {
		return tr("screen.antiquarium.restoration.forge.hint");
	}
}
