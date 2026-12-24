package com.wiliel.antiquarium.client;

import com.wiliel.antiquarium.artifact.ArtifactKind;
import com.wiliel.antiquarium.restoration.RestorationHelper;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;

/**
 * Маска шамана — «Пары рун»: шесть закрытых табличек, под ними три пары
 * одинаковых рун. Открой все пары; несовпадение — ошибка, таблички закроются.
 */
final class RunePairsGame extends RestorationGame {
	private static final int COLS = 3;
	private static final int CARD_W = 60;
	private static final int CARD_H = 40;
	private static final int GAP_X = 12;
	private static final int GAP_Y = 10;
	private static final int START_X = 78; // (360 - (3*60 + 2*12)) / 2
	private static final int START_Y = 98;

	private final int[] cardRune = new int[6];
	private final boolean[] revealed = new boolean[6];
	private final boolean[] matched = new boolean[6];
	private int first = -1;
	private int second = -1;
	private int hideTimer;
	/** Ошибки только на текущей доске: на каждый уровень даётся 3 свои жизни. */
	private int roundMistakes;

	RunePairsGame(RestorationScreen screen, ArtifactKind kind) {
		super(screen, kind);
	}

	@Override
	void startRound() {
		List<Integer> runes = new ArrayList<>();
		for (int i = 0; i < RuneGlyphs.RUNES.length; i++) {
			runes.add(i);
		}
		Collections.shuffle(runes, random);
		int[] order = new int[6];
		for (int i = 0; i < 6; i++) {
			order[i] = runes.get(i / 2);
		}
		for (int i = 5; i > 0; i--) {
			int j = random.nextInt(i + 1);
			int tmp = order[i];
			order[i] = order[j];
			order[j] = tmp;
		}
		for (int i = 0; i < 6; i++) {
			cardRune[i] = order[i];
			revealed[i] = false;
			matched[i] = false;
		}
		first = -1;
		second = -1;
		hideTimer = 0;
		roundMistakes = 0;
	}

	@Override
	protected boolean registerMistake() {
		mistakes++;
		roundMistakes++;
		screen.playSound(SoundEvents.AMETHYST_BLOCK_BREAK, 0.8f, 0.7f);
		if (roundMistakes >= RestorationHelper.MAX_MISTAKES) {
			screen.finishGame(false, mistakes);
			return true;
		}
		return false;
	}

	@Override
	public int mistakesShown() {
		return roundMistakes;
	}

	@Override
	void tick() {
		if (hideTimer > 0) {
			hideTimer--;
			if (hideTimer == 0 && first >= 0 && second >= 0) {
				revealed[first] = false;
				revealed[second] = false;
				first = -1;
				second = -1;
			}
		}
	}

	private static int cardX(int idx, int x) {
		return x + START_X + (idx % COLS) * (CARD_W + GAP_X);
	}

	private static int cardY(int idx, int y) {
		return y + START_Y + (idx / COLS) * (CARD_H + GAP_Y);
	}

	double[] debugCardCenter(int idx, int x, int y) {
		return new double[] { cardX(idx, x) + CARD_W / 2.0, cardY(idx, y) + CARD_H / 2.0 };
	}

	/** Индексы ещё не открытой пары (для смоука) или null, если ждём закрытия. */
	int[] debugPairIndices() {
		if (hideTimer > 0) {
			return null;
		}
		for (int i = 0; i < 6; i++) {
			if (!matched[i] && !revealed[i]) {
				for (int j = i + 1; j < 6; j++) {
					if (!matched[j] && !revealed[j] && cardRune[j] == cardRune[i]) {
						return new int[] { i, j };
					}
				}
			}
		}
		return null;
	}

	private void handleCard(int idx) {
		if (matched[idx] || revealed[idx] || hideTimer > 0) {
			return;
		}
		revealed[idx] = true;
		if (first < 0) {
			first = idx;
			screen.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.4f, 1.0f);
			return;
		}
		int a = first;
		int b = idx;
		if (cardRune[a] == cardRune[b]) {
			matched[a] = true;
			matched[b] = true;
			first = -1;
			second = -1;
			screen.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.8f, 1.1f + 0.1f * round);
			boolean all = true;
			for (boolean m : matched) {
				all &= m;
			}
			if (all) {
				registerWin();
			}
		} else {
			second = b;
			if (!registerMistake()) {
				hideTimer = 10;
			}
		}
	}

	@Override
	boolean onClick(int mx, int my, int x, int y) {
		if (hideTimer > 0) {
			return false;
		}
		for (int i = 0; i < 6; i++) {
			int cx = cardX(i, x);
			int cy = cardY(i, y);
			if (mx >= cx && mx < cx + CARD_W && my >= cy && my < cy + CARD_H) {
				handleCard(i);
				return true;
			}
		}
		return false;
	}

	@Override
	void render(GuiGraphicsExtractor graphics, int x, int y, int mouseX, int mouseY, float partialTick) {
		for (int i = 0; i < 6; i++) {
			int cx = cardX(i, x);
			int cy = cardY(i, y);
			boolean face = revealed[i] || matched[i];
			boolean hover = !face && hideTimer == 0 && mouseX >= cx && mouseX < cx + CARD_W && mouseY >= cy && mouseY < cy + CARD_H;
			int border = matched[i] ? TEAL : (hover ? 0xFFB8862E : FRAME);
			graphics.fill(cx - 2, cy - 2, cx + CARD_W + 2, cy + CARD_H + 2, border);
			if (face) {
				graphics.fill(cx, cy, cx + CARD_W, cy + CARD_H, PARCH);
				graphics.fill(cx, cy, cx + CARD_W, cy + 2, 0x33FFFFFF);
				RuneGlyphs.draw(graphics, RuneGlyphs.RUNES[cardRune[i]], cx + 19, cy + 9, 3,
					matched[i] ? GREEN : INK);
			} else {
				graphics.fill(cx, cy, cx + CARD_W, cy + CARD_H, 0xFF5A3A22);
				graphics.fill(cx + 3, cy + 3, cx + CARD_W - 3, cy + CARD_H - 3, 0xFF6E4A2C);
				int mx = cx + CARD_W / 2;
				int my = cy + CARD_H / 2;
				graphics.fill(mx - 4, my - 7, mx + 4, my + 7, 0xFFB8862E);
				graphics.fill(mx - 7, my - 4, mx + 7, my + 4, 0xFFB8862E);
				graphics.fill(mx - 2, my - 2, mx + 2, my + 2, 0xFF6E4A2C);
			}
		}
	}

	@Override
	String instructionLine1() {
		return tr("screen.antiquarium.restoration.pairs.1");
	}

	@Override
	String instructionLine2() {
		return tr("screen.antiquarium.restoration.pairs.2");
	}

	@Override
	String hint() {
		return tr("screen.antiquarium.restoration.pairs.hint");
	}
}
