package com.wiliel.antiquarium.client;

import com.wiliel.antiquarium.artifact.ArtifactKind;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;

/**
 * Костяной варган — «Мелодия»: пять костяных струн играют короткую мелодию,
 * её нужно повторить в том же порядке. 3 раунда (3, 4 и 4 ноты).
 */
final class MelodyGame extends RestorationGame {
	static final int KEYS = 5;
	static final int KEY_W = 34;
	static final int KEY_H = 56;
	static final int KEY_GAP = 10;
	private static final float[] PITCHES = {0.7f, 0.85f, 1.0f, 1.15f, 1.3f};

	private int[] sequence = new int[0];
	private int played;
	private boolean inputPhase;
	private int playTimer;
	private int highlightKey = -1;
	private int highlightTicks;
	private int inputPos;

	MelodyGame(RestorationScreen screen, ArtifactKind kind) {
		super(screen, kind);
	}

	@Override
	void startRound() {
		int length = round == 0 ? 3 : 4;
		sequence = new int[length];
		int prev = -1;
		for (int i = 0; i < length; i++) {
			int key;
			do {
				key = random.nextInt(KEYS);
			} while (key == prev);
			sequence[i] = key;
			prev = key;
		}
		played = 0;
		inputPhase = false;
		inputPos = 0;
		highlightKey = -1;
		highlightTicks = 0;
		playTimer = 5;
	}

	@Override
	void tick() {
		if (highlightTicks > 0) {
			highlightTicks--;
			if (highlightTicks == 0) {
				highlightKey = -1;
			}
		}
		if (!inputPhase) {
			if (playTimer > 0) {
				playTimer--;
			}
			if (playTimer == 0) {
				if (played < sequence.length) {
					highlightKey = sequence[played];
					highlightTicks = 5;
					played++;
					playNote(highlightKey);
					playTimer = 6;
				} else {
					inputPhase = true;
					highlightKey = -1;
				}
			}
		}
	}

	private static int keyStartX(int x) {
		return x + (RestorationScreen.PANEL_W - (KEYS * KEY_W + (KEYS - 1) * KEY_GAP)) / 2;
	}

	private static int keyY(int y) {
		return y + 112;
	}

	private void playNote(int key) {
		screen.playSound(SoundEvents.NOTE_BLOCK_HARP.value(), 0.9f, PITCHES[key]);
	}

	int debugNextKey() {
		return inputPhase && inputPos < sequence.length ? sequence[inputPos] : -1;
	}

	double[] debugKeyCenter(int key, int x, int y) {
		int kx = keyStartX(x) + key * (KEY_W + KEY_GAP);
		return new double[] { kx + KEY_W / 2.0, keyY(y) + KEY_H / 2.0 };
	}

	void debugSkipPlayback() {
		inputPhase = true;
		highlightKey = -1;
		highlightTicks = 0;
	}

	@Override
	boolean onClick(int mx, int my, int x, int y) {
		int sx = keyStartX(x);
		int ky = keyY(y);
		int key = -1;
		for (int i = 0; i < KEYS; i++) {
			int kx = sx + i * (KEY_W + KEY_GAP);
			if (mx >= kx && mx < kx + KEY_W && my >= ky && my < ky + KEY_H) {
				key = i;
			}
		}
		if (key < 0) {
			return false;
		}
		if (!inputPhase) {
			// пока играет мелодия — клики по струнам не засчитываются
			return true;
		}
		playNote(key);
		if (key == sequence[inputPos]) {
			inputPos++;
			if (inputPos >= sequence.length) {
				registerWin();
			}
		} else {
			wrongReset();
		}
		return true;
	}

	@Override
	void render(GuiGraphicsExtractor graphics, int x, int y, int mouseX, int mouseY, float partialTick) {
		int sx = keyStartX(x);
		int ky = keyY(y);
		String prompt = tr(inputPhase ? "screen.antiquarium.restoration.melody.input"
			: "screen.antiquarium.restoration.melody.listen");
		AtlasFont.drawCentered(graphics, prompt, x + RestorationScreen.PANEL_W / 2f, y + 99f, 7.5f,
			inputPhase ? GOLD : MUTED);
		for (int i = 0; i < KEYS; i++) {
			int kx = sx + i * (KEY_W + KEY_GAP);
			boolean active = highlightKey == i;
			boolean hover = inputPhase && mouseX >= kx && mouseX < kx + KEY_W && mouseY >= ky && mouseY < ky + KEY_H;
			int border = active ? 0xFFFFD86B : (hover ? 0xFFB8862E : FRAME);
			graphics.fill(kx - 2, ky - 2, kx + KEY_W + 2, ky + KEY_H + 2, border);
			graphics.fill(kx, ky, kx + KEY_W, ky + KEY_H, active ? 0xFFF6E3AE : PARCH);
			graphics.fill(kx, ky, kx + KEY_W, ky + 2, 0x33FFFFFF);
			// Струна
			graphics.fill(kx + KEY_W / 2 - 1, ky + 8, kx + KEY_W / 2 + 1, ky + KEY_H - 8,
				active ? 0xAA3A2A1A : 0x553A2A1A);
			// Костяные колки
			graphics.fill(kx + 6, ky + 5, kx + KEY_W - 6, ky + 8, 0xFF9A8668);
			graphics.fill(kx + 6, ky + KEY_H - 8, kx + KEY_W - 6, ky + KEY_H - 5, 0xFF9A8668);
		}
		// Точки-ноты: сколько сыграно
		int len = sequence.length;
		for (int i = 0; i < len; i++) {
			int cx = x + RestorationScreen.PANEL_W / 2 - (len - 1) * 6 + i * 12;
			int cy = y + 178;
			int color = inputPhase && i < inputPos ? TEAL : (inputPhase && i == inputPos ? GOLD_BRIGHT : 0xFF9A8668);
			graphics.fill(cx - 2, cy - 2, cx + 3, cy + 3, color);
		}
	}

	@Override
	String instructionLine1() {
		return tr("screen.antiquarium.restoration.melody.1");
	}

	@Override
	String instructionLine2() {
		return tr("screen.antiquarium.restoration.melody.2");
	}

	@Override
	String hint() {
		return tr("screen.antiquarium.restoration.melody.hint");
	}
}
