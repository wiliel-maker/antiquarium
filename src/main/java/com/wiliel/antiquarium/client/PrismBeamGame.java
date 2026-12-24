package com.wiliel.antiquarium.client;

import com.wiliel.antiquarium.artifact.ArtifactKind;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Стеклянная призма — «Луч света»: призма внизу пускает луч, который качается
 * по дуге; нужно кликнуть, когда луч попадёт в сияющий кристалл. 3 раунда,
 * скорость качания растёт, окно кристалла сужается.
 */
final class PrismBeamGame extends RestorationGame {
	private static final double SWEEP_DEG = 42.0;
	private static final double BEAM_LEN = 72.0;
	private static final int PRISM_X = 180;
	private static final int PRISM_Y = 176;
	private static final double[] WINDOW_DEG = {8.0, 7.0, 6.0};
	private static final long[] SWING_MS = {1150, 950, 800};

	private long roundStart;
	private long oneWayMs;
	private double targetAngle;
	private double windowDeg;

	PrismBeamGame(RestorationScreen screen, ArtifactKind kind) {
		super(screen, kind);
	}

	@Override
	void startRound() {
		int r = Math.min(round, ROUNDS - 1);
		windowDeg = WINDOW_DEG[r];
		oneWayMs = SWING_MS[r];
		targetAngle = -30.0 + random.nextDouble() * 60.0;
		roundStart = now();
	}

	private double currentAngle(long t) {
		long elapsed = Math.max(0, t - roundStart);
		double p = (elapsed % (2 * oneWayMs)) / (double) oneWayMs;
		double f = p <= 1.0 ? p : 2.0 - p;
		return -SWEEP_DEG + 2.0 * SWEEP_DEG * f;
	}

	boolean debugInWindow() {
		return Math.abs(currentAngle(now()) - targetAngle) <= windowDeg * 0.9;
	}

	double[] debugClickCenter(int x, int y) {
		return new double[] { x + PRISM_X, y + 140 };
	}

	@Override
	boolean onClick(int mx, int my, int x, int y) {
		if (mx < x + PLAY_X || mx > x + PLAY_X + PLAY_W || my < y + PLAY_Y || my > y + PLAY_Y + PLAY_H) {
			return false;
		}
		double cur = currentAngle(now());
		if (Math.abs(cur - targetAngle) <= windowDeg) {
			registerWin();
		} else {
			wrongReset();
		}
		return true;
	}

	@Override
	void render(GuiGraphicsExtractor graphics, int x, int y, int mouseX, int mouseY, float partialTick) {
		long t = now();
		double curDeg = currentAngle(t);
		double curRad = Math.toRadians(curDeg);
		int cx = x + PRISM_X;
		int cy = y + PRISM_Y;
		int endX = (int) Math.round(cx + Math.sin(curRad) * BEAM_LEN);
		int endY = (int) Math.round(cy - Math.cos(curRad) * BEAM_LEN);
		boolean inTarget = Math.abs(curDeg - targetAngle) <= windowDeg;
		int beamColor = inTarget ? 0xFFE8FFB0 : 0xCC9CE8FF;
		int coreColor = inTarget ? 0xFFFFFFFF : 0xAAFFFFFF;
		// Луч: отрезок из маленьких квадратов (без поворота позы, чтобы точно совпадать с расчётом цели)
		for (int i = 0; i <= (int) BEAM_LEN; i++) {
			int px = (int) Math.round(cx + (endX - cx) * (i / BEAM_LEN));
			int py = (int) Math.round(cy + (endY - cy) * (i / BEAM_LEN));
			graphics.fill(px - 2, py - 2, px + 2, py + 2, beamColor);
			if ((i & 1) == 0) {
				graphics.fill(px - 1, py - 1, px + 1, py + 1, coreColor);
			}
		}
		// Кристалл-цель (ромб)
		double trad = Math.toRadians(targetAngle);
		int tx = (int) Math.round(cx + Math.sin(trad) * BEAM_LEN);
		int ty = (int) Math.round(cy - Math.cos(trad) * BEAM_LEN);
		int gem = inTarget ? 0xFFFFF2A8 : 0xFFE8C45A;
		diamond(graphics, tx, ty, 7, DARK);
		diamond(graphics, tx, ty, 5, gem);
		diamond(graphics, tx, ty, 2, 0xFFFFFFFF);
		// Риски размаха по краям дуги
		for (int sign = -1; sign <= 1; sign += 2) {
			double edge = Math.toRadians(sign * SWEEP_DEG);
			int ex = (int) Math.round(cx + Math.sin(edge) * BEAM_LEN);
			int ey = (int) Math.round(cy - Math.cos(edge) * BEAM_LEN);
			graphics.fill(ex - 2, ey - 2, ex + 2, ey + 2, 0xFF9A8668);
		}
		// Призма
		graphics.fill(cx - 14, cy + 13, cx + 14, cy + 16, FRAME);
		blitItem(graphics, kind.id(), cx - 13, cy - 13, 26, 26, 0xFFFFFFFF);
	}

	private static void diamond(GuiGraphicsExtractor graphics, int cx, int cy, int radius, int color) {
		for (int dy = -radius; dy <= radius; dy++) {
			int span = radius - Math.abs(dy);
			graphics.fill(cx - span, cy + dy, cx + span + 1, cy + dy + 1, color);
		}
	}

	@Override
	String instructionLine1() {
		return tr("screen.antiquarium.restoration.prism.1");
	}

	@Override
	String instructionLine2() {
		return tr("screen.antiquarium.restoration.prism.2");
	}

	@Override
	String hint() {
		return tr("screen.antiquarium.restoration.prism.hint");
	}
}
