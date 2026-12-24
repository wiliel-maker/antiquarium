package com.wiliel.antiquarium.client;

import com.wiliel.antiquarium.artifact.ArtifactKind;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;

/**
 * Золотое яйцо — «Три гнезда»: показывают, где золотое яйцо, затем гнёзда
 * несколько раз меняются местами. Нужно проследить и кликнуть по нужному
 * гнезду. 3 раунда: 3, 4 и 5 перестановок.
 */
final class ShellShuffleGame extends RestorationGame {
	private enum Phase { SHOW, SHUFFLE, ANSWER }

	private static final long SHOW_MS = 2200;
	private static final long SWAP_MS = 420;
	private static final int SLOT_SPACING = 86;

	private Phase phase = Phase.SHOW;
	private long phaseStart;
	private int golden;
	private final int[] content = {0, 1, 2};
	private int swapsNeeded;
	private int swapsDone;
	private boolean swapping;
	private int swapA;
	private int swapB;
	private long swapStart;

	ShellShuffleGame(RestorationScreen screen, ArtifactKind kind) {
		super(screen, kind);
	}

	@Override
	void startRound() {
		phase = Phase.SHOW;
		phaseStart = now();
		golden = random.nextInt(3);
		content[0] = 0;
		content[1] = 1;
		content[2] = 2;
		swapsNeeded = 3 + Math.min(round, ROUNDS - 1);
		swapsDone = 0;
		swapping = false;
	}

	@Override
	void tick() {
		update(now());
	}

	private void update(long t) {
		if (phase == Phase.SHOW) {
			if (t - phaseStart >= SHOW_MS) {
				phase = Phase.SHUFFLE;
				phaseStart = t;
				swapsDone = 0;
				swapping = false;
			} else {
				return;
			}
		}
		if (phase == Phase.SHUFFLE) {
			int guard = 0;
			while (guard++ < 16) {
				if (swapping) {
					if (t - swapStart >= SWAP_MS) {
						int tmp = content[swapA];
						content[swapA] = content[swapB];
						content[swapB] = tmp;
						swapsDone++;
						swapping = false;
					} else {
						break;
					}
				} else {
					if (swapsDone >= swapsNeeded) {
						phase = Phase.ANSWER;
						phaseStart = t;
						break;
					}
					int a = random.nextInt(3);
					int b;
					do {
						b = random.nextInt(3);
					} while (b == a);
					swapA = a;
					swapB = b;
					swapStart = t;
					swapping = true;
					screen.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.3f, 0.85f + random.nextFloat() * 0.3f);
				}
			}
		}
	}

	private static int slotX(float index, int x) {
		return Math.round(x + RestorationScreen.PANEL_W / 2f + (index - 1f) * SLOT_SPACING);
	}

	double[] debugSlotCenter(int slot, int x, int y) {
		return new double[] { slotX(slot, x), y + 136 };
	}

	int debugWinnerSlot() {
		for (int slot = 0; slot < 3; slot++) {
			if (content[slot] == golden) {
				return slot;
			}
		}
		return 0;
	}

	void debugSkipToAnswer() {
		update(now());
		if (phase == Phase.SHUFFLE && swapping) {
			int tmp = content[swapA];
			content[swapA] = content[swapB];
			content[swapB] = tmp;
			swapping = false;
		}
		phase = Phase.ANSWER;
		phaseStart = now();
	}

	@Override
	boolean onClick(int mx, int my, int x, int y) {
		long t = now();
		update(t);
		if (my < y + 106 || my > y + 174) {
			return false;
		}
		int slot = -1;
		for (int i = 0; i < 3; i++) {
			if (Math.abs(mx - slotX(i, x)) <= 43) {
				slot = i;
			}
		}
		if (slot < 0) {
			return false;
		}
		if (phase != Phase.ANSWER) {
			return true;
		}
		if (content[slot] == golden) {
			registerWin();
		} else {
			wrongReset();
		}
		return true;
	}

	@Override
	void render(GuiGraphicsExtractor graphics, int x, int y, int mouseX, int mouseY, float partialTick) {
		int cy = y + 136;
		float[] positions = {0f, 1f, 2f};
		if (phase == Phase.SHUFFLE && swapping) {
			float p = (float) Math.min(1.0, Math.max(0.0, (now() - swapStart) / (double) SWAP_MS));
			float ease = p * p * (3f - 2f * p);
			positions[swapA] = swapA + (swapB - swapA) * ease;
			positions[swapB] = swapB + (swapA - swapB) * ease;
		}
		// Гнёзда
		for (int slot = 0; slot < 3; slot++) {
			int sx = slotX(slot, x);
			graphics.fill(sx - 22, cy + 14, sx + 22, cy + 20, 0xFF4A2E1A);
			graphics.fill(sx - 28, cy + 18, sx + 28, cy + 25, 0xFF8A5A32);
			graphics.fill(sx - 24, cy + 16, sx + 24, cy + 19, 0xFFB8862E);
		}
		// Яйца
		for (int slot = 0; slot < 3; slot++) {
			int ex = slotX(positions[slot], x);
			boolean showGolden = phase == Phase.SHOW && content[slot] == golden;
			if (showGolden) {
				graphics.fill(ex - 22, cy - 22, ex + 22, cy - 20, 0x99FFE08A);
				graphics.fill(ex - 22, cy + 20, ex + 22, cy + 22, 0x99FFE08A);
				graphics.fill(ex - 22, cy - 20, ex - 20, cy + 20, 0x99FFE08A);
				graphics.fill(ex + 20, cy - 20, ex + 22, cy + 20, 0x99FFE08A);
				blitItem(graphics, kind.id(), ex - 19, cy - 19, 38, 38, 0xFFFFFFFF);
			} else {
				drawPlainEgg(graphics, ex, cy);
			}
		}
		// Подсказка-статус и подсветка гнезда
		String prompt = switch (phase) {
			case SHOW -> tr("screen.antiquarium.restoration.shell.show");
			case SHUFFLE -> tr("screen.antiquarium.restoration.shell.shuffle");
			case ANSWER -> tr("screen.antiquarium.restoration.shell.answer");
		};
		int promptColor = phase == Phase.SHUFFLE ? MUTED : GOLD;
		AtlasFont.drawCentered(graphics, prompt, x + RestorationScreen.PANEL_W / 2f, y + 99f, 7.5f, promptColor);
		if (phase == Phase.ANSWER && mouseY >= y + 106 && mouseY <= y + 174) {
			for (int slot = 0; slot < 3; slot++) {
				if (Math.abs(mouseX - slotX(slot, x)) <= 43) {
					int sx = slotX(slot, x);
					graphics.fill(sx - 26, cy + 25, sx + 26, cy + 28, GOLD_BRIGHT);
				}
			}
		}
	}

	private static void drawPlainEgg(GuiGraphicsExtractor graphics, int cx, int cy) {
		int body = 0xFFEADFC8;
		int shade = 0xFFD6C7A8;
		int edge = 0xFF8A7A5E;
		graphics.fill(cx - 10, cy - 18, cx + 10, cy - 14, edge);
		graphics.fill(cx - 14, cy - 14, cx + 14, cy - 6, edge);
		graphics.fill(cx - 16, cy - 6, cx + 16, cy + 10, edge);
		graphics.fill(cx - 13, cy + 10, cx + 13, cy + 16, edge);
		graphics.fill(cx - 8, cy + 16, cx + 8, cy + 19, edge);
		graphics.fill(cx - 8, cy - 16, cx + 8, cy - 13, body);
		graphics.fill(cx - 12, cy - 13, cx + 12, cy - 6, body);
		graphics.fill(cx - 14, cy - 6, cx + 14, cy + 9, body);
		graphics.fill(cx - 11, cy + 9, cx + 11, cy + 14, body);
		graphics.fill(cx - 6, cy + 14, cx + 6, cy + 17, body);
		graphics.fill(cx + 7, cy - 10, cx + 12, cy + 8, shade);
		graphics.fill(cx - 10, cy - 12, cx - 6, cy - 9, 0xFFF7F0E0);
		graphics.fill(cx - 6, cy, cx - 3, cy + 3, 0xFFB8A888);
		graphics.fill(cx + 1, cy + 6, cx + 4, cy + 9, 0xFFB8A888);
		graphics.fill(cx - 2, cy - 8, cx, cy - 6, 0xFFB8A888);
	}

	@Override
	String instructionLine1() {
		return tr("screen.antiquarium.restoration.shell.1");
	}

	@Override
	String instructionLine2() {
		return tr("screen.antiquarium.restoration.shell.2");
	}

	@Override
	String hint() {
		return tr("screen.antiquarium.restoration.shell.hint");
	}
}
