package com.wiliel.antiquarium.client;

import com.wiliel.antiquarium.Antiquarium;
import com.wiliel.antiquarium.artifact.ArtifactKind;
import com.wiliel.antiquarium.restoration.RestorationHelper;
import java.util.Random;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/**
 * Общая основа мини-игр реставрационного стола. У каждого трофея своя игра
 * (или своя механика, если она подходит по смыслу), но правила одни:
 * 3 раунда, 3 ошибки — и осколок потерян. Экран рисует общую шапку (название,
 * образец, инструкция, раунд, ошибки), игра — своё поле внизу панели.
 */
abstract class RestorationGame {
	static final int ROUNDS = 3;
	// Поле игры внутри панели 360×220 (логические координаты от её левого верхнего угла).
	static final int PLAY_X = 14;
	static final int PLAY_Y = 96;
	static final int PLAY_W = RestorationScreen.PANEL_W - 28;
	static final int PLAY_H = 92;

	static final int INK = 0xFF3A2A1A;
	static final int INK_TITLE = 0xFF4A2C18;
	static final int MUTED = 0xFF7A664A;
	static final int GOLD = 0xFF9A6A1E;
	static final int GOLD_BRIGHT = 0xFFE8A02E;
	static final int GREEN = 0xFF2E6B3A;
	static final int RED = 0xFF9A2E2A;
	static final int PARCH = 0xFFE6D2A8;
	static final int PARCH_LIGHT = 0xFFF0D9A8;
	static final int FRAME = 0xFF6E5236;
	static final int DARK = 0xFF2A1E14;
	static final int TEAL = 0xFF2E7A64;
	static final int CYAN = 0xFF9CE8FF;

	protected final RestorationScreen screen;
	protected final ArtifactKind kind;
	protected final Random random = new Random();
	protected int round;
	protected int mistakes;

	RestorationGame(RestorationScreen screen, ArtifactKind kind) {
		this.screen = screen;
		this.kind = kind;
	}

	final void begin() {
		round = 0;
		mistakes = 0;
		startRound();
	}

	/** Подготовить текущий раунд (в начале игры и после каждой победы/ошибки). */
	abstract void startRound();

	void tick() {
	}

	/** Обработка ЛКМ в логических координатах экрана; true — клик поглощён. */
	abstract boolean onClick(int mx, int my, int x, int y);

	abstract void render(GuiGraphicsExtractor graphics, int x, int y, int mouseX, int mouseY, float partialTick);

	abstract String instructionLine1();

	abstract String instructionLine2();

	abstract String hint();

	/** Награда за пройденный раунд: следующий раунд или финал. */
	protected final void registerWin() {
		round++;
		screen.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.8f, 1.0f + 0.15f * round);
		if (round >= ROUNDS) {
			screen.finishGame(true, mistakes);
		} else {
			startRound();
		}
	}

	/** Засчитать ошибку; true — лимит ошибок исчерпан и реставрация провалена. */
	protected boolean registerMistake() {
		mistakes++;
		screen.playSound(SoundEvents.AMETHYST_BLOCK_BREAK, 0.8f, 0.7f);
		if (mistakes >= RestorationHelper.MAX_MISTAKES) {
			screen.finishGame(false, mistakes);
			return true;
		}
		return false;
	}

	/** Сколько ошибок показывать в шапке (по умолчанию — всего за реставрацию). */
	public int mistakesShown() {
		return mistakes;
	}

	/** Лимит ошибок, который показывать в шапке. */
	public int maxMistakesShown() {
		return RestorationHelper.MAX_MISTAKES;
	}

	/** Ошибка с перезапуском текущего раунда. */
	protected final void wrongReset() {
		if (!registerMistake()) {
			startRound();
		}
	}

	/** Dev-хук для смоука: засчитать раунд как пройденный или как ошибку. */
	public void debugSolve(boolean correct) {
		if (correct) {
			registerWin();
		} else {
			registerMistake();
		}
	}

	public String debugName() {
		return kind.id();
	}

	protected static long now() {
		return System.currentTimeMillis();
	}

	protected static String tr(String key, Object... args) {
		return Component.translatable(key, args).getString();
	}

	protected static void blitItem(GuiGraphicsExtractor graphics, String id, int x, int y, int w, int h, int color) {
		Identifier texture = Antiquarium.id("textures/item/" + id + ".png");
		graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0f, 0f, w, h, 32, 32, 32, 32, color);
	}
}
