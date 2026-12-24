package com.wiliel.antiquarium.client;

import com.wiliel.antiquarium.artifact.ArtifactKind;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Обсидиановая слеза — «Зеркальное отражение»: обсидиановое зеркало отражает
 * руну слева направо; из четырёх обломков нужно найти точное отражение.
 */
final class MirrorMatchGame extends RestorationGame {
	private static final int SAMPLE_X = 22;
	private static final int CARD_X = 96;
	private static final int CARD_Y = 114;
	private static final int CARD = 52;
	private static final int CARD_GAP = 10;

	private int[] sample;
	private int[][] options;
	private int correctSlot;

	MirrorMatchGame(RestorationScreen screen, ArtifactKind kind) {
		super(screen, kind);
	}

	@Override
	void startRound() {
		int glyph = RuneGlyphs.ASYMMETRIC[random.nextInt(RuneGlyphs.ASYMMETRIC.length)];
		sample = RuneGlyphs.RUNES[glyph];
		int[] mirror = RuneGlyphs.flipH(sample);
		int[] original = sample;
		int[] vertical = RuneGlyphs.flipV(sample);
		int[] turned = RuneGlyphs.rotate180(sample);
		List<int[]> variants = new ArrayList<>(List.of(mirror, original, vertical, turned));
		Collections.shuffle(variants, random);
		options = new int[4][];
		correctSlot = 0;
		for (int i = 0; i < 4; i++) {
			options[i] = variants.get(i);
			if (options[i] == mirror) {
				correctSlot = i;
			}
		}
	}

	int debugCorrectSlot() {
		return correctSlot;
	}

	double[] debugSlotCenter(int slot, int x, int y) {
		int cx = x + CARD_X + slot * (CARD + CARD_GAP);
		return new double[] { cx + CARD / 2.0, y + CARD_Y + CARD / 2.0 };
	}

	private void handleSlot(int slot) {
		if (slot < 0 || slot >= 4) {
			return;
		}
		if (slot == correctSlot) {
			registerWin();
		} else {
			wrongReset();
		}
	}

	@Override
	boolean onClick(int mx, int my, int x, int y) {
		int sx = x + CARD_X;
		int cy = y + CARD_Y;
		for (int slot = 0; slot < 4; slot++) {
			int cx = sx + slot * (CARD + CARD_GAP);
			if (mx >= cx && mx < cx + CARD && my >= cy && my < cy + CARD) {
				handleSlot(slot);
				return true;
			}
		}
		return false;
	}

	@Override
	void render(GuiGraphicsExtractor graphics, int x, int y, int mouseX, int mouseY, float partialTick) {
		int sy = y + CARD_Y;
		// Образец
		int sx = x + SAMPLE_X;
		graphics.fill(sx - 2, sy - 2, sx + CARD + 2, sy + CARD + 2, 0xFFB8862E);
		graphics.fill(sx, sy, sx + CARD, sy + CARD, PARCH);
		graphics.fill(sx, sy, sx + CARD, sy + 2, 0x33FFFFFF);
		RuneGlyphs.draw(graphics, sample, sx + 12, sy + 12, 4, INK);
		// Стрелка зеркала (от образца к отражениям)
		int ax = x + 79;
		int ay = sy + 26;
		graphics.fill(ax, ay - 1, ax + 7, ay + 2, FRAME);
		for (int i = 0; i < 5; i++) {
			int half = 4 - i;
			graphics.fill(ax + 5 + i, ay - half, ax + 6 + i, ay + half + 1, FRAME);
		}
		// Варианты
		int sx0 = x + CARD_X;
		for (int slot = 0; slot < 4; slot++) {
			int cx = sx0 + slot * (CARD + CARD_GAP);
			boolean hover = mouseX >= cx && mouseX < cx + CARD && mouseY >= sy && mouseY < sy + CARD;
			graphics.fill(cx - 2, sy - 2, cx + CARD + 2, sy + CARD + 2, hover ? 0xFFB8862E : FRAME);
			graphics.fill(cx, sy, cx + CARD, sy + CARD, PARCH);
			graphics.fill(cx, sy, cx + CARD, sy + 2, 0x33FFFFFF);
			RuneGlyphs.draw(graphics, options[slot], cx + 12, sy + 12, 4, INK);
		}
	}

	@Override
	String instructionLine1() {
		return tr("screen.antiquarium.restoration.mirror.1");
	}

	@Override
	String instructionLine2() {
		return tr("screen.antiquarium.restoration.mirror.2");
	}

	@Override
	String hint() {
		return tr("screen.antiquarium.restoration.mirror.hint");
	}
}
