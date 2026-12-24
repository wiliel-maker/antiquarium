package com.wiliel.antiquarium.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.wiliel.antiquarium.Antiquarium;
import com.wiliel.antiquarium.artifact.ArtifactKind;
import com.wiliel.antiquarium.network.RestorationPayload;
import com.wiliel.antiquarium.restoration.RestorationHelper;
import com.wiliel.antiquarium.restoration.RestorationRecipes;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * Реставрационный стол: выбери трофей из доступных по осколкам, затем пройди
 * мини-игру, привязанную к этому трофею (у каждого из 8 своя механика: обломки,
 * ковка, мелодия, луч призмы, пары рун, зеркальное отражение, кольца
 * астролябии, три гнезда). 3 раунда, 3 ошибки — провал и потеря осколка.
 * Успех списывает осколки на сервере и выдаёт трофей.
 */
public class RestorationScreen extends Screen {
	static final int PANEL_W = 360;
	private static final int PANEL_H = 220;
	private static final int TEX_W = 720;
	private static final int TEX_H = 440;
	private static final int ROW_H = 29;
	private static final int SELECT_TOP = 53;
	private static final Identifier BACKGROUND = Antiquarium.id("textures/gui/restoration_table_hd.png");
	private static final int INK = 0xFF3A2A1A;
	private static final int INK_TITLE = 0xFF4A2C18;
	private static final int MUTED = 0xFF7A664A;
	private static final int GOLD = 0xFF9A6A1E;
	private static final int GREEN = 0xFF2E6B3A;
	private static final int RED = 0xFF9A2E2A;

	private static final int START_W = 124;
	private static final int START_H = 28;

	private boolean puzzle;
	/** Трофей выбран, но мини-игра ещё ждёт нажатия «Начать» — таймеры и раунды не запущены. */
	private boolean awaitingStart;
	private int selectedOrdinal = -1;
	private RestorationGame game;
	private String statusKey = "";
	private boolean statusGood;
	private int statusTicks;

	public RestorationScreen() {
		super(Component.translatable("screen.antiquarium.restoration.title"));
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private int originX() {
		return (width - PANEL_W) / 2;
	}

	private int originY() {
		return (height - PANEL_H) / 2;
	}

	@Override
	public void tick() {
		if (statusTicks > 0) {
			statusTicks--;
		}
		if (puzzle && game != null && !awaitingStart) {
			game.tick();
		}
	}

	private static int countClient(Inventory inventory, Item item) {
		int total = 0;
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (stack.is(item)) {
				total += stack.getCount();
			}
		}
		return total;
	}

	private boolean hasCost(Inventory inventory, RestorationRecipes.Recipe recipe) {
		for (var entry : recipe.cost().entrySet()) {
			if (countClient(inventory, entry.getKey()) < entry.getValue()) {
				return false;
			}
		}
		return true;
	}

	private void setStatus(String key, boolean good, int ticks) {
		statusKey = key;
		statusGood = good;
		statusTicks = ticks;
	}

	// --- Мини-игры ---

	private RestorationGame createGame(ArtifactKind kind) {
		return switch (kind) {
			case CLAY_IDOL -> new ShardTurnGame(this, kind);
			case BRONZE_CROW -> new ForgeStopGame(this, kind);
			case BONE_HARP -> new MelodyGame(this, kind);
			case GLASS_PRISM -> new PrismBeamGame(this, kind);
			case SHAMAN_MASK -> new RunePairsGame(this, kind);
			case OBSIDIAN_TEAR -> new MirrorMatchGame(this, kind);
			case ASTROLABE -> new AstrolabeRingsGame(this, kind);
			case GOLDEN_EGG -> new ShellShuffleGame(this, kind);
			default -> new ShardTurnGame(this, kind);
		};
	}

	void finishGame(boolean success, int mistakes) {
		ClientPacketDistributor.sendToServer(new RestorationPayload(selectedOrdinal, mistakes, success));
		puzzle = false;
		setStatus(success ? "screen.antiquarium.restoration.status_success" : "screen.antiquarium.restoration.status_failed",
			success, 80);
	}

	void playSound(SoundEvent event, float volume, float pitch) {
		if (minecraft != null && minecraft.player != null) {
			minecraft.player.playSound(event, volume, pitch);
		}
	}

	/** Dev-хук: сразу открыть мини-игру, минуя экран ожидания «Начать». */
	public void debugStart(int ordinal) {
		startPuzzle(ordinal);
		beginGame();
	}

	public boolean debugAwaitingStart() {
		return puzzle && awaitingStart;
	}

	public double[] debugStartButtonCenter() {
		return new double[] { originX() + PANEL_W / 2.0, originY() + 162 };
	}

	public int debugCorrectSlot() {
		return game instanceof ShardTurnGame g ? g.debugCorrectSlot() : 0;
	}

	public void debugClickCorrect() {
		if (game instanceof ShardTurnGame g) {
			g.handleSlot(g.debugCorrectSlot());
		}
	}

	public void debugClickWrong() {
		if (game instanceof ShardTurnGame g) {
			g.handleSlot((g.debugCorrectSlot() + 1) % 4);
		}
	}

	public boolean debugPuzzleActive() {
		return puzzle;
	}

	public String debugGameName() {
		return game == null ? "none" : game.debugName();
	}

	public void debugSolveRound() {
		if (puzzle && game != null && !awaitingStart) {
			game.debugSolve(true);
		}
	}

	public void debugMistake() {
		if (puzzle && game != null && !awaitingStart) {
			game.debugSolve(false);
		}
	}

	public int debugRound() {
		return game == null ? 0 : game.round;
	}

	public int debugMistakes() {
		return game == null ? 0 : game.mistakes;
	}

	public int debugMistakesShown() {
		return game == null ? 0 : game.mistakesShown();
	}

	/** Только для dev-смоука: логический центр строки выбора (0..7). */
	public double[] debugSelectRowCenter(int index) {
		int col = index % 2;
		int row = index / 2;
		int rx = originX() + 14 + col * (PANEL_W - 28) / 2;
		int ry = originY() + SELECT_TOP + row * ROW_H;
		int rw = (PANEL_W - 28) / 2 - 4;
		return new double[] { rx + rw / 2.0, ry + (ROW_H - 2) / 2.0 };
	}

	/** Только для dev-смоука: логический центр плитки «обломков» (slot 0..3). */
	public double[] debugTileCenter(int slot) {
		return game instanceof ShardTurnGame g
			? g.debugTileCenter(slot, originX(), originY())
			: new double[] { originX() + PANEL_W / 2.0, originY() + PANEL_H / 2.0 };
	}

	public double[] debugMelodyKeyCenter(int key) {
		return game instanceof MelodyGame g
			? g.debugKeyCenter(key, originX(), originY())
			: new double[] { 0, 0 };
	}

	public int debugMelodyNextKey() {
		return game instanceof MelodyGame g ? g.debugNextKey() : -1;
	}

	public void debugMelodySkipPlayback() {
		if (game instanceof MelodyGame g) {
			g.debugSkipPlayback();
		}
	}

	public double[] debugPairCardCenter(int idx) {
		return game instanceof RunePairsGame g
			? g.debugCardCenter(idx, originX(), originY())
			: new double[] { 0, 0 };
	}

	public int[] debugPairIndices() {
		return game instanceof RunePairsGame g ? g.debugPairIndices() : null;
	}

	public double[] debugMirrorSlotCenter(int slot) {
		return game instanceof MirrorMatchGame g
			? g.debugSlotCenter(slot, originX(), originY())
			: new double[] { 0, 0 };
	}

	public int debugMirrorCorrectSlot() {
		return game instanceof MirrorMatchGame g ? g.debugCorrectSlot() : 0;
	}

	public double[] debugRingCenter(int ring) {
		return game instanceof AstrolabeRingsGame g
			? g.debugRingCenter(ring, originX(), originY())
			: new double[] { 0, 0 };
	}

	public int debugRingClicks(int ring) {
		return game instanceof AstrolabeRingsGame g ? g.debugRingClicks(ring) : 0;
	}

	public boolean debugForgeReady() {
		return game instanceof ForgeStopGame g && g.debugInZone();
	}

	public double[] debugForgeCenter() {
		return game instanceof ForgeStopGame g
			? g.debugStrikeCenter(originX(), originY())
			: new double[] { originX() + PANEL_W / 2.0, originY() + 147 };
	}

	public boolean debugPrismReady() {
		return game instanceof PrismBeamGame g && g.debugInWindow();
	}

	public double[] debugPrismCenter() {
		return game instanceof PrismBeamGame g
			? g.debugClickCenter(originX(), originY())
			: new double[] { originX() + PANEL_W / 2.0, originY() + 140 };
	}

	public double[] debugShellSlotCenter(int slot) {
		return game instanceof ShellShuffleGame g
			? g.debugSlotCenter(slot, originX(), originY())
			: new double[] { 0, 0 };
	}

	public int debugShellWinner() {
		return game instanceof ShellShuffleGame g ? g.debugWinnerSlot() : 0;
	}

	public void debugShellSkipToAnswer() {
		if (game instanceof ShellShuffleGame g) {
			g.debugSkipToAnswer();
		}
	}

	private void startPuzzle(int ordinal) {
		RestorationRecipes.Recipe recipe = RestorationRecipes.byOrdinal(ordinal);
		if (recipe == null) {
			return;
		}
		selectedOrdinal = ordinal;
		puzzle = true;
		awaitingStart = true;
		statusTicks = 0;
		game = createGame(recipe.kind());
	}

	/** Запуск мини-игры после нажатия «Начать»: только теперь стартуют раунды и таймеры. */
	private void beginGame() {
		if (!puzzle || !awaitingStart || game == null) {
			return;
		}
		awaitingStart = false;
		game.begin();
		playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.6f, 1.0f);
	}

	private void cancelPuzzle() {
		puzzle = false;
		awaitingStart = false;
	}

	// --- Ввод ---

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (puzzle && awaitingStart && !event.isEscape()) {
			int key = event.key();
			if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER
				|| key == InputConstants.KEY_SPACE) {
				beginGame();
				return true;
			}
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
			return super.mouseClicked(event, doubleClick);
		}
		int x = originX();
		int y = originY();
		int mx = (int) event.x();
		int my = (int) event.y();
		if (puzzle) {
			if (mx >= x + PANEL_W - 104 && my >= y + 13 && my < y + 27) {
				cancelPuzzle();
				return true;
			}
			if (awaitingStart) {
				int bx = x + (PANEL_W - START_W) / 2;
				int by = y + 148;
				if (mx >= bx && mx < bx + START_W && my >= by && my < by + START_H) {
					beginGame();
					return true;
				}
				return super.mouseClicked(event, doubleClick);
			}
			if (game != null && game.onClick(mx, my, x, y)) {
				return true;
			}
			return super.mouseClicked(event, doubleClick);
		}
		// Выбор трофея
		if (mx >= x + 14 && mx < x + PANEL_W - 14 && my >= y + SELECT_TOP && my < y + SELECT_TOP + 4 * ROW_H) {
			int col = mx < x + PANEL_W / 2 ? 0 : 1;
			int row = (my - (y + SELECT_TOP)) / ROW_H;
			int index = row * 2 + col;
			List<RestorationRecipes.Recipe> recipes = RestorationRecipes.all();
			if (index >= 0 && index < recipes.size()) {
				RestorationRecipes.Recipe recipe = recipes.get(index);
				if (minecraft != null && minecraft.player != null && hasCost(minecraft.player.getInventory(), recipe)) {
					startPuzzle(index);
				} else {
					setStatus("screen.antiquarium.restoration.no_shards", false, 50);
					if (minecraft != null && minecraft.player != null) {
						minecraft.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.5f, 0.8f);
					}
				}
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	// --- Отрисовка ---

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		graphics.fillGradient(0, 0, width, height, 0x99000000, 0x55000000);
		int x = originX();
		int y = originY();
		graphics.fill(x + 4, y + 4, x + PANEL_W + 4, y + PANEL_H + 4, 0x44000000);
		graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, x, y, 0f, 0f, PANEL_W, PANEL_H,
			TEX_W, TEX_H, TEX_W, TEX_H, 0xFFFFFFFF);
		if (puzzle) {
			renderPuzzle(graphics, x, y, mouseX, mouseY, partialTick);
		} else {
			renderSelect(graphics, x, y, mouseX, mouseY);
		}
		if (statusTicks > 0 && !statusKey.isEmpty()) {
			String msg = Component.translatable(statusKey).getString();
			int w = Math.round(AtlasFont.width(msg, 7.5f));
			int bx = x + PANEL_W / 2 - w / 2 - 6;
			int by = y + PANEL_H - 28;
			graphics.fill(bx, by, bx + w + 12, by + 15, 0xDD2A1E14);
			AtlasFont.draw(graphics, msg, bx + 6, by + 2.6f, 7.5f, statusGood ? 0xFF9CE0A8 : 0xFFF0A0A0);
		}
	}

	private void renderSelect(GuiGraphicsExtractor graphics, int x, int y, int mouseX, int mouseY) {
		// Весь текст — «атласным» штриховым шрифтом мода (AtlasFont).
		AtlasFont.drawCentered(graphics, Component.translatable("screen.antiquarium.restoration.title").getString(),
			x + PANEL_W / 2f, y + 13, 9.5f, INK_TITLE);
		AtlasFont.drawCentered(graphics, Component.translatable("screen.antiquarium.restoration.subtitle").getString(),
			x + PANEL_W / 2f, y + 27, 7.5f, MUTED);
		graphics.fill(x + 16, y + 40, x + PANEL_W - 16, y + 41, 0x553A2A1A);
		List<RestorationRecipes.Recipe> recipes = RestorationRecipes.all();
		Inventory inventory = minecraft == null || minecraft.player == null ? null : minecraft.player.getInventory();
		for (int i = 0; i < recipes.size(); i++) {
			RestorationRecipes.Recipe recipe = recipes.get(i);
			int col = i % 2;
			int row = i / 2;
			int rx = x + 14 + col * (PANEL_W - 28) / 2;
			int ry = y + SELECT_TOP + row * ROW_H;
			int rw = (PANEL_W - 28) / 2 - 4;
			boolean hover = mouseX >= rx && mouseX < rx + rw && mouseY >= ry && mouseY < ry + ROW_H - 2;
			boolean affordable = inventory != null && hasCost(inventory, recipe);
			graphics.fill(rx, ry, rx + rw, ry + ROW_H - 2, hover ? 0x33B8862E : 0x163A2A1A);
			blitItem(graphics, recipe.kind().id(), rx + 3, ry + 3, 20, 20, 0xFFFFFFFF);
			AtlasFont.drawFittedLine(graphics,
				Component.translatable("item.antiquarium." + recipe.kind().id()).getString(),
				rx + 27, ry + 1.5f, rw - 30, 8f, 6f, INK, "left");
			Item shard = recipe.cost().keySet().iterator().next();
			int need = recipe.cost().values().iterator().next();
			int have = inventory == null ? 0 : countClient(inventory, shard);
			blitItem(graphics, itemId(shard), rx + 27, ry + 13, 10, 10, 0xFFFFFFFF);
			Component cost = Component.translatable("screen.antiquarium.restoration.cost_line",
				have, need, Component.translatable(shard.getDescriptionId()));
			AtlasFont.drawFittedLine(graphics, cost.getString(), rx + 41, ry + 14.5f, rw - 43, 7f, 5.5f,
				affordable ? GREEN : RED, "left");
		}
		if (statusTicks <= 0) {
			AtlasFont.drawCentered(graphics, Component.translatable("screen.antiquarium.restoration.hint").getString(),
				x + PANEL_W / 2f, y + PANEL_H - 27, 7.5f, MUTED);
		}
	}

	private void renderPuzzle(GuiGraphicsExtractor graphics, int x, int y, int mouseX, int mouseY, float partialTick) {
		if (game == null) {
			puzzle = false;
			return;
		}
		ArtifactKind kind = game.kind;
		AtlasFont.drawFittedLine(graphics, Component.translatable("screen.antiquarium.restoration.puzzle_title",
			Component.translatable("item.antiquarium." + kind.id())).getString(),
			x + 40, y + 14, 204, 9f, 6.5f, INK_TITLE, "center");
		// Кнопка «назад» в палитре пергамента, не задевает угловой орнамент
		int backX = x + PANEL_W - 104;
		int backW = 62;
		boolean backHover = mouseX >= backX && mouseX < backX + backW && mouseY >= y + 13 && mouseY < y + 27;
		graphics.fill(backX - 1, y + 12, backX + backW + 1, y + 28, 0xFF6E5236);
		graphics.fill(backX, y + 13, backX + backW, y + 27, backHover ? 0xFFF0D9A8 : 0xFFE3CDA0);
		graphics.fill(backX, y + 13, backX + backW, y + 14, 0x55FFFFFF);
		AtlasFont.drawCentered(graphics, Component.translatable("screen.antiquarium.restoration.back").getString(),
			backX + backW / 2f, y + 16.5f, 7.5f, INK);
		// Образец трофея (под разделительной линией фона y+51, не пересекает её)
		int sampleX = x + 16;
		int sampleY = y + 54;
		int sampleSize = 38;
		graphics.fill(sampleX - 2, sampleY - 2, sampleX + sampleSize + 2, sampleY + sampleSize + 2, 0xCC2A1E14);
		graphics.fill(sampleX, sampleY, sampleX + sampleSize, sampleY + sampleSize, 0xFFE6D2A8);
		blitItem(graphics, kind.id(), sampleX + 5, sampleY + 5, 28, 28, 0xFFFFFFFF);
		// Инструкция, раунд, ошибки
		int textX = x + 62;
		int textW = PANEL_W - 62 - 14;
		AtlasFont.drawFittedLine(graphics, game.instructionLine1(), textX, y + 53.5f, textW, 7.5f, 6f, INK, "left");
		AtlasFont.drawFittedLine(graphics, game.instructionLine2(), textX, y + 64.5f, textW, 7.0f, 5.8f, MUTED, "left");
		String roundText = Component.translatable("screen.antiquarium.restoration.round",
			game.round + 1, RestorationGame.ROUNDS).getString();
		float roundSize = AtlasFont.drawFittedLine(graphics, roundText, textX, y + 76f, 150, 8f, 6.5f, GOLD, "left");
		Component mistakeText = Component.translatable("screen.antiquarium.restoration.mistakes",
			game.mistakesShown(), game.maxMistakesShown());
		AtlasFont.drawFittedLine(graphics, mistakeText.getString(), x + 150, y + 76f, PANEL_W - 150 - 14, 7.2f, 6f,
			game.mistakesShown() == 0 ? MUTED : RED, "right");
		// Три ромбика-раунда сразу после строки раунда
		int diamondsX = textX + Math.round(AtlasFont.width(roundText, roundSize)) + 10;
		for (int i = 0; i < RestorationGame.ROUNDS; i++) {
			int dx = diamondsX + i * 12;
			int dy = y + 80;
			int color = i < game.round ? 0xFF2E7A64 : (i == game.round ? 0xFFE8A02E : 0xFF9A8668);
			graphics.fill(dx - 2, dy - 3, dx + 3, dy + 4, color);
			graphics.fill(dx - 3, dy - 2, dx + 4, dy + 3, color);
			graphics.fill(dx - 1, dy - 2, dx + 2, dy + 2, 0x55FFFFFF);
		}
		// Поле конкретной мини-игры или экран ожидания с кнопкой «Начать»
		if (awaitingStart) {
			renderReady(graphics, x, y, mouseX, mouseY);
		} else {
			game.render(graphics, x, y, mouseX, mouseY, partialTick);
		}
		AtlasFont.drawCentered(graphics, game.hint(), x + PANEL_W / 2f, y + PANEL_H - 27, 7.5f, MUTED);
	}

	private void renderReady(GuiGraphicsExtractor graphics, int x, int y, int mouseX, int mouseY) {
		// Крупная иконка выбранного трофея
		int icon = 44;
		int ix = x + (PANEL_W - icon) / 2;
		int iy = y + 100;
		graphics.fill(ix - 3, iy - 3, ix + icon + 3, iy + icon + 3, 0xCC2A1E14);
		graphics.fill(ix, iy, ix + icon, iy + icon, 0xFFE6D2A8);
		graphics.fill(ix, iy, ix + icon, iy + 2, 0x33FFFFFF);
		blitItem(graphics, game.kind.id(), ix + 6, iy + 6, 32, 32, 0xFFFFFFFF);
		// Кнопка «Начать»
		int bx = x + (PANEL_W - START_W) / 2;
		int by = y + 148;
		boolean hover = mouseX >= bx && mouseX < bx + START_W && mouseY >= by && mouseY < by + START_H;
		graphics.fill(bx - 2, by - 2, bx + START_W + 2, by + START_H + 2, hover ? 0xFFB8862E : 0xFF6E5236);
		graphics.fill(bx, by, bx + START_W, by + START_H, hover ? 0xFFF3DDA4 : 0xFFE3CDA0);
		graphics.fill(bx, by, bx + START_W, by + 2, 0x55FFFFFF);
		graphics.fill(bx, by + START_H - 2, bx + START_W, by + START_H, 0x333A2A1A);
		AtlasFont.drawCentered(graphics, Component.translatable("screen.antiquarium.restoration.start").getString(),
			bx + START_W / 2f, by + 8.5f, 9.5f, INK_TITLE);
	}

	private static String itemId(Item item) {
		return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath();
	}

	private static void blitItem(GuiGraphicsExtractor graphics, String id, int x, int y, int w, int h, int color) {
		Identifier texture = Antiquarium.id("textures/item/" + id + ".png");
		graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0f, 0f, w, h, 32, 32, 32, 32, color);
	}
}
