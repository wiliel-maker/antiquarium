package com.wiliel.antiquarium.client;

import com.wiliel.antiquarium.artifact.ArtifactKind;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Глиняная фигурка — «Обломки»: из четырёх черепков нужно выбрать тот,
 * что повёрнут точно так же, как образец. 3 раунда, ошибка — новый набор.
 */
final class ShardTurnGame extends RestorationGame {
	static final int TILE = 52;
	static final int GAP = 16;

	private final int[] tileRotation = new int[4];

	ShardTurnGame(RestorationScreen screen, ArtifactKind kind) {
		super(screen, kind);
	}

	@Override
	void startRound() {
		// Разные углы-обманки (45/90/135/180), чтобы даже симметричная иконка
		// не давала двух визуально одинаковых вариантов.
		List<Integer> pool = new ArrayList<>(List.of(45, 90, 135, 180));
		Collections.shuffle(pool, random);
		int correctSlot = random.nextInt(4);
		int decoy = 0;
		for (int slot = 0; slot < 4; slot++) {
			tileRotation[slot] = slot == correctSlot ? 0 : pool.get(decoy++);
		}
	}

	private static int startX(int x) {
		return x + (RestorationScreen.PANEL_W - (4 * TILE + 3 * GAP)) / 2;
	}

	private static int tileY(int y) {
		return y + 116;
	}

	int debugCorrectSlot() {
		for (int slot = 0; slot < 4; slot++) {
			if (tileRotation[slot] == 0) {
				return slot;
			}
		}
		return 0;
	}

	double[] debugTileCenter(int slot, int x, int y) {
		int tx = startX(x) + slot * (TILE + GAP);
		return new double[] { tx + TILE / 2.0, tileY(y) + TILE / 2.0 };
	}

	void handleSlot(int slot) {
		if (slot < 0 || slot >= 4) {
			return;
		}
		if (tileRotation[slot] == 0) {
			registerWin();
		} else {
			wrongReset();
		}
	}

	@Override
	boolean onClick(int mx, int my, int x, int y) {
		int sx = startX(x);
		int ty = tileY(y);
		for (int slot = 0; slot < 4; slot++) {
			int tx = sx + slot * (TILE + GAP);
			if (mx >= tx && mx < tx + TILE && my >= ty && my < ty + TILE) {
				handleSlot(slot);
				return true;
			}
		}
		return false;
	}

	@Override
	void render(GuiGraphicsExtractor graphics, int x, int y, int mouseX, int mouseY, float partialTick) {
		int sx = startX(x);
		int ty = tileY(y);
		for (int slot = 0; slot < 4; slot++) {
			int tx = sx + slot * (TILE + GAP);
			boolean hover = mouseX >= tx && mouseX < tx + TILE && mouseY >= ty && mouseY < ty + TILE;
			graphics.fill(tx - 2, ty - 2, tx + TILE + 2, ty + TILE + 2, hover ? 0xFFB8862E : FRAME);
			graphics.fill(tx, ty, tx + TILE, ty + TILE, PARCH);
			graphics.fill(tx, ty, tx + TILE, ty + 2, 0x33FFFFFF);
			int cx = tx + TILE / 2;
			int cy = ty + TILE / 2;
			graphics.pose().pushMatrix();
			graphics.pose().translate(cx, cy);
			graphics.pose().rotate((float) Math.toRadians(tileRotation[slot]));
			blitItem(graphics, kind.id(), -14, -14, 28, 28, 0xFFFFFFFF);
			graphics.pose().popMatrix();
		}
	}

	@Override
	String instructionLine1() {
		return tr("screen.antiquarium.restoration.instruction");
	}

	@Override
	String instructionLine2() {
		return tr("screen.antiquarium.restoration.instruction_2");
	}

	@Override
	String hint() {
		return tr("screen.antiquarium.restoration.puzzle_hint");
	}
}
