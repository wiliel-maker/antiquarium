package com.wiliel.antiquarium.client;

import com.wiliel.antiquarium.artifact.ArtifactKind;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;

/**
 * Морская астролябия — «Кольца»: три кольца с метками нужно свести к северной
 * отметке сверху. Клик по кольцу поворачивает его на свой шаг (45°, 135°, 225°),
 * за раунд дано ограниченное число поворотов; кончились без победы — ошибка.
 */
final class AstrolabeRingsGame extends RestorationGame {
	private static final int RING_COUNT = 3;
	private static final int[] RADII = {17, 31, 45};
	private static final int[] STEPS = {1, 3, 5}; // шаг в восьмых оборота
	private static final int CX = 180;
	private static final int CY = 141;

	private final int[] pos = new int[RING_COUNT];
	private int moves;
	private int budget;

	AstrolabeRingsGame(RestorationScreen screen, ArtifactKind kind) {
		super(screen, kind);
	}

	@Override
	void startRound() {
		int neededTotal = 0;
		for (int i = 0; i < RING_COUNT; i++) {
			int needed = 1 + random.nextInt(3);
			neededTotal += needed;
			pos[i] = (8 - (needed * STEPS[i]) % 8) % 8;
		}
		budget = neededTotal + 2;
		moves = 0;
	}

	private static int nearestRing(double dx, double dy) {
		double d = Math.hypot(dx, dy);
		if (d > 56) {
			return -1;
		}
		if (d < 24) {
			return 0;
		}
		if (d < 38) {
			return 1;
		}
		return 2;
	}

	double[] debugRingCenter(int ring, int x, int y) {
		return new double[] { x + CX, y + CY - RADII[ring] };
	}

	int debugRingClicks(int ring) {
		int s = STEPS[ring];
		int inv = switch (s) {
			case 1 -> 1;
			case 3 -> 3;
			default -> 5;
		};
		return (((8 - pos[ring]) % 8) * inv) % 8;
	}

	@Override
	boolean onClick(int mx, int my, int x, int y) {
		int ring = nearestRing(mx - (x + CX), my - (y + CY));
		if (ring < 0) {
			return false;
		}
		moves++;
		pos[ring] = (pos[ring] + STEPS[ring]) % 8;
		screen.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.4f, 0.8f + ring * 0.12f);
		boolean all = true;
		for (int p : pos) {
			all &= p == 0;
		}
		if (all) {
			registerWin();
		} else if (moves >= budget) {
			wrongReset();
		}
		return true;
	}

	@Override
	void render(GuiGraphicsExtractor graphics, int x, int y, int mouseX, int mouseY, float partialTick) {
		int cx = x + CX;
		int cy = y + CY;
		int left = Math.max(0, budget - moves);
		AtlasFont.drawFittedLine(graphics, tr("screen.antiquarium.restoration.astrolabe.moves_left", left),
			x + 14, y + 130, 118, 8f, 6f, left <= 2 ? RED : GOLD, "center");
		int hovered = nearestRing(mouseX - cx, mouseY - cy);
		// Окружности колец (частая пунктирная обводка)
		for (int i = 0; i < RING_COUNT; i++) {
			double r = RADII[i];
			int dots = 48;
			int outline = hovered == i ? 0xCCB8862E : 0x996E5236;
			for (int k = 0; k < dots; k++) {
				double a = k * 2.0 * Math.PI / dots;
				int sx = (int) Math.round(cx + Math.cos(a) * r);
				int sy = (int) Math.round(cy + Math.sin(a) * r);
				graphics.fill(sx - 1, sy - 1, sx + 1, sy + 1, outline);
			}
		}
		// Восемь положений метки на каждом кольце
		for (int i = 0; i < RING_COUNT; i++) {
			double r = RADII[i];
			for (int k = 0; k < 8; k++) {
				double a = Math.toRadians(-90 + k * 45);
				int sx = (int) Math.round(cx + Math.cos(a) * r);
				int sy = (int) Math.round(cy + Math.sin(a) * r);
				if (k == pos[i]) {
					graphics.fill(sx - 4, sy - 4, sx + 4, sy + 4, DARK);
					graphics.fill(sx - 3, sy - 3, sx + 3, sy + 3, GOLD_BRIGHT);
					graphics.fill(sx - 1, sy - 1, sx + 1, sy + 1, 0xFFFFF2C8);
				} else if (k == 0) {
					graphics.fill(sx - 2, sy - 2, sx + 3, sy + 3, TEAL);
				} else {
					graphics.fill(sx - 2, sy - 2, sx + 2, sy + 2, 0xFF9A8668);
				}
			}
		}
		// Северная отметка сверху
		graphics.fill(cx - 1, y + 89, cx + 1, y + 96, TEAL);
		graphics.fill(cx - 4, y + 91, cx + 4, y + 94, TEAL);
		// Сама астролябия в центре
		blitItem(graphics, kind.id(), cx - 13, cy - 13, 26, 26, 0xFFFFFFFF);
	}

	@Override
	String instructionLine1() {
		return tr("screen.antiquarium.restoration.astrolabe.1");
	}

	@Override
	String instructionLine2() {
		return tr("screen.antiquarium.restoration.astrolabe.2");
	}

	@Override
	String hint() {
		return tr("screen.antiquarium.restoration.astrolabe.hint");
	}
}
