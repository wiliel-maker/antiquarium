package com.wiliel.antiquarium.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.wiliel.antiquarium.Antiquarium;
import com.wiliel.antiquarium.ModDataComponents;
import com.wiliel.antiquarium.journal.JournalData;
import com.wiliel.antiquarium.worldgen.SiteKind;
import java.util.Arrays;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/**
 * Дневник исследователя — раскрытая книга-разворот на два листа (6 листов = 12 страниц
 * + форзацы). Все страницы, подсказки и анимация открытия нарисованы (PNG, RU/EN), без
 * системных шрифтов. Перелистывание трёхмерное: лист вращается вокруг корешка, его лицевая
 * сторона уходит к корешку, а обратная сторона (следующая страница) раскрывается на левой
 * половине разворота; страница не исчезает, а переходит на другую часть книги.
 */
public class ExpeditionJournalScreen extends Screen {
	// Логические размеры раскрытой книги (включая кожаный переплёт 10 px вокруг страниц).
	private static final int BOOK_W = 700;
	private static final int BOOK_H = 240;
	private static final int PAGE_W = 340;
	private static final int PAGE_H = 220;
	private static final int LEFT_X = 10;
	private static final int RIGHT_X = 350;
	private static final int PAGE_Y = 10;
	private static final int SPINE_X = 350;

	private static final int PAGE_TEX_W = 680;
	private static final int PAGE_TEX_H = 440;
	private static final int FRAME_TEX_W = 1400;
	private static final int FRAME_TEX_H = 480;
	private static final int OPEN_COLS = 6;
	private static final int OPEN_ROWS = 4;
	private static final int OPEN_FRAMES = 24;
	private static final int OPEN_TICKS = 16; // 0.8 секунды, ~30 кадров/с
	private static final int FLIP_TICKS = 20; // 1 секунда
	private static final int FLIP_STRIPS = 40;
	private static final int STRIP_SRC_W = PAGE_TEX_W / FLIP_STRIPS; // 17
	private static final double FLIP_BEND = 0.18;

	private static final int PAGE_COUNT = 1 + 4 + 7; // титул + 4 инструмента + 7 храмов
	private static final int SPREAD_COUNT = 7;       // 6 листов + два форзаца
	private static final int TEMPLE_START = 5;
	private static final int ENDPAPER_LEFT = -1;
	private static final int ENDPAPER_RIGHT = -2;
	private static final String DIGITS = "0123456789-:XYZ ";
	private static final int DIGIT_CELL_W = 40;
	private static final int DIGIT_CELL_H = 56;

	private static final String[] TOOL_FILES = {
		"tool_field_probe", "tool_trowel", "tool_brush", "tool_survey_goggles"
	};

	private final ItemStack journalStack;
	private JournalData data;
	private int spread;
	private int ageTicks;
	private boolean opening = true;
	private int pendingSpread = -1;
	private int targetSpread = -1;
	private int flipTicks;
	private boolean flipForward = true;
	private final int[] hintOffsets = new int[SiteKind.values().length];

	public ExpeditionJournalScreen(ItemStack journalStack) {
		super(Component.empty());
		this.journalStack = journalStack;
		this.data = journalStack.getOrDefault(ModDataComponents.JOURNAL_DATA.get(), JournalData.empty());
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	// --- dev-хуки для смоука ---

	/** Мгновенно открыть разворот (0..6). */
	public void debugOpenSpread(int spreadIndex) {
		opening = false;
		ageTicks = 0;
		pendingSpread = -1;
		targetSpread = -1;
		flipTicks = 0;
		spread = Mth.clamp(spreadIndex, 0, SPREAD_COUNT - 1);
		Arrays.fill(hintOffsets, 0);
	}

	/** Текущий или целевой разворот. */
	public int debugSpread() {
		return pendingSpread >= 0 ? pendingSpread : spread;
	}

	/** Экранные логические координаты центра стрелки (для настоящего mouseClicked). */
	public double[] debugArrowCenter(boolean right) {
		float scale = bookScale();
		int bx = bookX();
		int by = bookY();
		float bw = BOOK_W * scale;
		float bh = BOOK_H * scale;
		double cx = right ? bx + bw + 19 : bx - 19;
		double cy = by + bh / 2.0;
		return new double[] { cx, cy };
	}

	/** Экранные логические координаты точки в зоне подсказки страницы (слева/справа). */
	public double[] debugHintCenter(boolean rightPage) {
		float scale = bookScale();
		int bx = bookX();
		int by = bookY();
		double bookX = (rightPage ? RIGHT_X : LEFT_X) + PAGE_W / 2.0;
		double bookY = PAGE_Y + 180;
		return new double[] { bx + bookX * scale, by + bookY * scale };
	}

	/** Экранные логические координаты центра точки-индикатора разворота. */
	public double[] debugDotCenter(int index) {
		float scale = bookScale();
		int bx = bookX();
		int by = bookY();
		int bw = Math.round(BOOK_W * scale);
		int bh = Math.round(BOOK_H * scale);
		int startX = bx + (bw - SPREAD_COUNT * 10) / 2;
		return new double[] { startX + index * 10 + 5, by + bh + 8 };
	}

	@Override
	public void tick() {
		if (opening) {
			ageTicks++;
			if (ageTicks >= OPEN_TICKS) {
				finishOpening();
			}
			return;
		}
		if (pendingSpread >= 0) {
			flipTicks++;
			if (flipTicks >= FLIP_TICKS) {
				spread = pendingSpread;
				pendingSpread = -1;
				flipTicks = 0;
				Arrays.fill(hintOffsets, 0);
				if (targetSpread >= 0 && spread != targetSpread) {
					int step = targetSpread > spread ? 1 : -1;
					pendingSpread = spread + step;
					flipForward = step > 0;
					flipTicks = 0;
				} else {
					targetSpread = -1;
				}
			}
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		// В 26.3 кнопки мыши — SDL-коды: 1 = ЛКМ, 3 = ПКМ.
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
			return super.mouseClicked(event, doubleClick);
		}
		if (opening) {
			if (ageTicks >= 4) {
				finishOpening();
			}
			return true;
		}
		if (pendingSpread >= 0) {
			return true;
		}
		int mouseX = (int) event.x();
		int mouseY = (int) event.y();
		int bx = bookX();
		int by = bookY();
		int bw = Math.round(BOOK_W * bookScale());
		int bh = Math.round(BOOK_H * bookScale());
		int midY = by + bh / 2;
		// Стрелки по бокам книги.
		if (inside(mouseX, mouseY, bx - 34, midY - 14, 30, 28)) {
			turnSpread(-1, true);
			return true;
		}
		if (inside(mouseX, mouseY, bx + bw + 4, midY - 14, 30, 28)) {
			turnSpread(1, true);
			return true;
		}
		// Точки-индикаторы разворотов.
		int dot = dotAt(mouseX, mouseY);
		if (dot >= 0 && dot != spread) {
			jumpToSpread(dot);
			return true;
		}
		// Координаты внутри книги.
		float scale = bookScale();
		float bmx = (mouseX - bx) / scale;
		float bmy = (mouseY - by) / scale;
		if (bmx >= LEFT_X && bmx < RIGHT_X + PAGE_W && bmy >= PAGE_Y && bmy <= PAGE_Y + PAGE_H) {
			boolean leftSide = bmx < RIGHT_X;
			float localX = leftSide ? bmx - LEFT_X : bmx - RIGHT_X;
			float localY = bmy - PAGE_Y;
			int pageIndex = leftSide ? leftPage(spread) : rightPage(spread);
			// Клик по полосе подсказки на странице храма листает собранные уровни.
			if (pageIndex >= TEMPLE_START && localX >= 12 && localX <= PAGE_W - 12
					&& localY >= 146 && localY <= 212) {
				if (cycleHint(pageIndex)) {
					return true;
				}
			}
			// Клик по внешнему краю страницы перелистывает разворот.
			if (localX < PAGE_W * 0.22f) {
				turnSpread(-1, true);
				return true;
			}
			if (localX > PAGE_W * 0.78f) {
				turnSpread(1, true);
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		// KeyEvent.key() — скан-код (как InputConstants.KEY_*), keycode() — SDL-код клавиши.
		if (opening) {
			if (event.isEscape()) {
				return super.keyPressed(event);
			}
			finishOpening();
			return true;
		}
		int key = event.key();
		if (key == InputConstants.KEY_LEFT || key == InputConstants.KEY_A || key == InputConstants.KEY_PAGEUP) {
			turnSpread(-1, true);
			return true;
		}
		if (key == InputConstants.KEY_RIGHT || key == InputConstants.KEY_D
				|| key == InputConstants.KEY_PAGEDOWN || key == InputConstants.KEY_SPACE) {
			turnSpread(1, true);
			return true;
		}
		return super.keyPressed(event);
	}

	private void finishOpening() {
		opening = false;
		ageTicks = 0;
		spread = 0;
		Arrays.fill(hintOffsets, 0);
	}

	private boolean cycleHint(int pageIndex) {
		SiteKind kind = SiteKind.values()[pageIndex - TEMPLE_START];
		JournalData.TempleEntry entry = data.entry(kind);
		if (entry.hintLevel() > 1) {
			int idx = kind.ordinal();
			hintOffsets[idx] = (hintOffsets[idx] + 1) % entry.hintLevel();
			playUiSound(0.6f, 1.15f);
			return true;
		}
		return false;
	}

	private void turnSpread(int direction, boolean sound) {
		if (pendingSpread >= 0 || opening) {
			return;
		}
		int next = spread + direction;
		if (next < 0 || next >= SPREAD_COUNT) {
			return;
		}
		targetSpread = -1;
		startFlip(next, direction > 0, sound);
	}

	private void jumpToSpread(int target) {
		target = Mth.clamp(target, 0, SPREAD_COUNT - 1);
		if (target == spread) {
			return;
		}
		targetSpread = target;
		int step = target > spread ? 1 : -1;
		startFlip(spread + step, step > 0, true);
	}

	private void startFlip(int next, boolean forward, boolean sound) {
		pendingSpread = next;
		flipForward = forward;
		flipTicks = 0;
		if (sound) {
			playUiSound(0.8f, forward ? 1.05f : 0.95f);
		}
	}

	private void playUiSound(float volume, float pitch) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) {
			mc.player.playSound(SoundEvents.BOOK_PAGE_TURN, volume, pitch);
		}
	}

	private static boolean inside(int mx, int my, int bx, int by, int bw, int bh) {
		return mx >= bx && mx < bx + bw && my >= by && my < by + bh;
	}

	// --- геометрия книги на экране ---

	private float bookScale() {
		float maxW = Math.max(160f, width - 72f);
		float maxH = Math.max(100f, height - 46f);
		return Math.min(1.0f, Math.min(maxW / BOOK_W, maxH / BOOK_H));
	}

	private int bookX() {
		return Math.round((width - BOOK_W * bookScale()) / 2f);
	}

	private int bookY() {
		float total = BOOK_H * bookScale() + 16f;
		return Math.round((height - total) / 2f);
	}

	private int dotAt(int mx, int my) {
		float scale = bookScale();
		int bx = bookX();
		int by = bookY();
		int bw = Math.round(BOOK_W * scale);
		int bh = Math.round(BOOK_H * scale);
		int cy = by + bh + 8;
		if (my < cy - 5 || my > cy + 5) {
			return -1;
		}
		int startX = bx + (bw - SPREAD_COUNT * 10) / 2;
		for (int i = 0; i < SPREAD_COUNT; i++) {
			int cx = startX + i * 10 + 5;
			if (Math.abs(mx - cx) <= 4) {
				return i;
			}
		}
		return -1;
	}

	// --- отрисовка ---

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		data = journalStack.getOrDefault(ModDataComponents.JOURNAL_DATA.get(), JournalData.empty());
		graphics.fillGradient(0, 0, width, height, 0xAA000000, 0x66000000);
		int bx = bookX();
		int by = bookY();
		float scale = bookScale();
		int bw = Math.round(BOOK_W * scale);
		int bh = Math.round(BOOK_H * scale);
		drawBookShadow(graphics, bx, by, bw, bh);
		graphics.pose().pushMatrix();
		graphics.pose().translate(bx, by);
		graphics.pose().scale(scale, scale);
		if (opening) {
			// partialTick даёт плавную смену кадров на каждом кадре рендера, а не рывками по 20 тиков/с
			float openAge = ageTicks + Mth.clamp(partialTick, 0f, 1f);
			int frame = Mth.clamp((int) (openAge * OPEN_FRAMES / OPEN_TICKS), 0, OPEN_FRAMES - 1);
			drawOpenFrame(graphics, frame);
			graphics.pose().popMatrix();
			return;
		}
		if (pendingSpread >= 0) {
			float progress = Mth.clamp((flipTicks + partialTick) / FLIP_TICKS, 0f, 1f);
			renderFlip(graphics, progress);
		} else {
			renderSpread(graphics, spread);
		}
		graphics.pose().popMatrix();
		drawChrome(graphics, bx, by, bw, bh, mouseX, mouseY, pendingSpread < 0);
	}

	private void drawBookShadow(GuiGraphicsExtractor graphics, int bx, int by, int bw, int bh) {
		graphics.fill(bx + 4, by + bh - 2, bx + bw - 4, by + bh + 6, 0x33000000);
		graphics.fill(bx + 10, by + bh + 6, bx + bw - 10, by + bh + 11, 0x22000000);
		graphics.fill(bx + 18, by + bh + 11, bx + bw - 18, by + bh + 15, 0x14000000);
		graphics.fill(bx + bw - 2, by + 8, bx + bw + 5, by + bh - 2, 0x33000000);
		graphics.fill(bx + bw + 5, by + 16, bx + bw + 9, by + bh - 10, 0x22000000);
		graphics.fill(bx - 5, by + 8, bx, by + bh - 2, 0x22000000);
	}

	private void drawOpenFrame(GuiGraphicsExtractor graphics, int frame) {
		Identifier sheet = tex("open.png");
		float u = (frame % OPEN_COLS) * FRAME_TEX_W;
		float v = (frame / OPEN_COLS) * FRAME_TEX_H;
		graphics.blit(RenderPipelines.GUI_TEXTURED, sheet, 0, 0, u, v, BOOK_W, BOOK_H,
			FRAME_TEX_W, FRAME_TEX_H, FRAME_TEX_W * OPEN_COLS, FRAME_TEX_H * OPEN_ROWS, 0xFFFFFFFF);
	}

	private int leftPage(int spreadIndex) {
		return spreadIndex <= 0 ? ENDPAPER_LEFT : 2 * spreadIndex - 1;
	}

	private int rightPage(int spreadIndex) {
		int page = 2 * spreadIndex;
		return page <= PAGE_COUNT - 1 ? page : ENDPAPER_RIGHT;
	}

	private Identifier pageTexture(int pageIndex) {
		if (pageIndex == ENDPAPER_LEFT) {
			return tex("endpaper_left.png");
		}
		if (pageIndex == ENDPAPER_RIGHT) {
			return tex("endpaper_right.png");
		}
		if (pageIndex == 0) {
			return tex("cover.png");
		}
		if (pageIndex >= 1 && pageIndex <= 4) {
			return tex(TOOL_FILES[pageIndex - 1] + ".png");
		}
		SiteKind kind = SiteKind.values()[pageIndex - TEMPLE_START];
		JournalData.TempleEntry entry = data.entry(kind);
		if (!entry.discovered()) {
			return tex("temple_" + kind.id() + "_locked.png");
		}
		if (entry.opened()) {
			return tex("temple_" + kind.id() + "_opened.png");
		}
		if (entry.cleared()) {
			return tex("temple_" + kind.id() + "_cleared.png");
		}
		return tex("temple_" + kind.id() + ".png");
	}

	private void renderSpread(GuiGraphicsExtractor graphics, int spreadIndex) {
		drawFrame(graphics);
		drawPage(graphics, leftPage(spreadIndex), LEFT_X, PAGE_Y, true);
		drawPage(graphics, rightPage(spreadIndex), RIGHT_X, PAGE_Y, true);
		drawRibbon(graphics);
	}

	private void drawFrame(GuiGraphicsExtractor graphics) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, sharedTex("book_frame.png"), 0, 0, 0f, 0f,
			BOOK_W, BOOK_H, FRAME_TEX_W, FRAME_TEX_H, FRAME_TEX_W, FRAME_TEX_H, 0xFFFFFFFF);
	}

	/** Страница на своём месте: текстура + динамические подсказки/координаты. */
	private void drawPage(GuiGraphicsExtractor graphics, int pageIndex, int px, int py, boolean withHints) {
		Identifier texture = pageTexture(pageIndex);
		graphics.blit(RenderPipelines.GUI_TEXTURED, texture, px, py, 0f, 0f, PAGE_W, PAGE_H,
			PAGE_TEX_W, PAGE_TEX_H, PAGE_TEX_W, PAGE_TEX_H, 0xFFFFFFFF);
		if (withHints && pageIndex >= TEMPLE_START) {
			drawHints(graphics, px, py, pageIndex);
		}
	}

	private void drawRibbon(GuiGraphicsExtractor graphics) {
		int cx = SPINE_X;
		graphics.fill(cx - 5, 220, cx + 5, 234, 0xFF9C2C2A);
		graphics.fill(cx - 4, 234, cx + 4, 236, 0xFF9C2C2A);
		graphics.fill(cx - 2, 236, cx + 2, 238, 0xFF9C2C2A);
		graphics.fill(cx - 5, 220, cx - 4, 236, 0xFF6E1C1B);
		graphics.fill(cx + 4, 220, cx + 5, 236, 0xFF6E1C1B);
		graphics.fill(cx - 3, 222, cx - 2, 233, 0x66E07068);
	}

	private void renderFlip(GuiGraphicsExtractor graphics, float progress) {
		float eased = 0.5f - 0.5f * Mth.cos(Mth.PI * Mth.clamp(progress, 0f, 1f));
		int from = spread;
		int leafFront;
		int leafBack;
		int underLeft;
		int underRight;
		if (flipForward) {
			int to = from + 1;
			leafFront = 2 * from;
			leafBack = 2 * from + 1;
			underLeft = leftPage(from);
			underRight = rightPage(to);
		} else {
			int to = from - 1;
			leafFront = 2 * to;
			leafBack = 2 * to + 1;
			underLeft = leftPage(to);
			underRight = rightPage(from);
		}
		float phi = (flipForward ? eased : 1f - eased) * Mth.PI;
		float sinP = Mth.sin(phi);
		float cosP = Mth.cos(phi);

		drawFrame(graphics);
		drawPage(graphics, underLeft, LEFT_X, PAGE_Y, true);
		drawPage(graphics, underRight, RIGHT_X, PAGE_Y, true);

		// Дополнительная мягкая тень на странице под поднимающимся листом.
		if (sinP > 0.02f) {
			int a = (int) (70 * sinP);
			if (cosP >= 0) {
				graphics.fillGradient(SPINE_X, PAGE_Y, SPINE_X + 34, PAGE_Y + PAGE_H, (a << 24) | 0x140C08, 0x00140C08);
			} else {
				graphics.fillGradient(SPINE_X - 34, PAGE_Y, SPINE_X, PAGE_Y + PAGE_H, 0x00140C08, (a << 24) | 0x140C08);
			}
		}

		drawLeaf(graphics, phi, sinP, cosP, leafFront, leafBack);
		drawRibbon(graphics);
	}

	/**
	 * Лист, вращающийся вокруг корешка. phi=0 — лежит справа лицом (front), phi=π — лежит
	 * слева обратной стороной (back). При 0<phi<π/2 видна лицевая сторона справа от корешка,
	 * при π/2<phi<π — обратная сторона слева; в обоих случаях лист рисуется 40 полосами с
	 * изгибом, потемнением, тенью у корешка и бликом на кромке.
	 */
	private void drawLeaf(GuiGraphicsExtractor graphics, float phi, float sinP, float cosP, int frontPage, int backPage) {
		if (sinP < 0.015f) {
			if (cosP >= 0) {
				drawPage(graphics, frontPage, RIGHT_X, PAGE_Y, false);
			} else {
				drawPage(graphics, backPage, LEFT_X, PAGE_Y, false);
			}
			return;
		}
		boolean front = phi < Mth.PI / 2f;
		int pageIndex = front ? frontPage : backPage;
		Identifier texture = pageTexture(pageIndex);
		double[] xs = new double[FLIP_STRIPS + 1];
		double acc = 0;
		double stripW = (double) PAGE_W / FLIP_STRIPS;
		for (int k = 0; k <= FLIP_STRIPS; k++) {
			if (k > 0) {
				double sm = (k - 0.5) / FLIP_STRIPS;
				double local = phi + FLIP_BEND * Math.sin(Math.PI * sm);
				acc += Math.cos(local) * stripW;
			}
			xs[k] = acc;
		}
		for (int k = 0; k < FLIP_STRIPS; k++) {
			double x1f = SPINE_X + xs[k];
			double x2f = SPINE_X + xs[k + 1];
			int x1 = (int) Math.round(Math.min(x1f, x2f));
			int x2 = (int) Math.round(Math.max(x1f, x2f));
			int dw = x2 - x1;
			if (dw <= 0) {
				continue;
			}
			double sm = (k + 0.5) / FLIP_STRIPS;
			double local = phi + FLIP_BEND * Math.sin(Math.PI * sm);
			double base = front ? 0.52 + 0.48 * Math.max(-0.2, Math.cos(local))
				: 0.52 + 0.48 * Math.max(-0.2, -Math.cos(local));
			double spec = 0.24 * sinP * Mth.clamp((float) ((sm - 0.68) / 0.32), 0f, 1f);
			double spineShade = 1.0 - 0.30 * sinP * (1.0 - Mth.clamp((float) (sm / 0.40), 0f, 1f));
			double f = Mth.clamp(base * spineShade + spec, 0.18, 1.0);
			int shade = (int) (255 * f);
			int color = 0xFF000000 | (shade << 16) | (shade << 8) | shade;
			int srcU = front ? k * STRIP_SRC_W : PAGE_TEX_W - (k + 1) * STRIP_SRC_W;
			int dy = (int) Math.round(-6.0 * sinP * Math.sin(Math.PI * sm));
			graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x1, PAGE_Y + dy,
				(float) srcU, 0f, dw, PAGE_H, STRIP_SRC_W, PAGE_TEX_H, PAGE_TEX_W, PAGE_TEX_H, color);
		}
		// Тень у корешка на самом листе.
		int spineAlpha = (int) (130 * sinP);
		if (front) {
			graphics.fillGradient(SPINE_X, PAGE_Y, SPINE_X + 15, PAGE_Y + PAGE_H,
				(spineAlpha << 24) | 0x180E08, 0x00180E08);
		} else {
			graphics.fillGradient(SPINE_X - 15, PAGE_Y, SPINE_X, PAGE_Y + PAGE_H,
				0x00180E08, (spineAlpha << 24) | 0x180E08);
		}
		// Блик на свободной кромке листа.
		int freeX = (int) Math.round(SPINE_X + xs[FLIP_STRIPS]);
		int edgeAlpha = Math.min(190, (int) (150 * sinP));
		if (front && freeX > LEFT_X + 4) {
			graphics.fillGradient(freeX - 3, PAGE_Y + 2, freeX, PAGE_Y + PAGE_H - 2,
				(edgeAlpha << 24) | 0xFFF2D6, 0x00FFF2D6);
		} else if (!front && freeX < RIGHT_X + PAGE_W - 4) {
			graphics.fillGradient(freeX, PAGE_Y + 2, freeX + 3, PAGE_Y + PAGE_H - 2,
				0x00FFF2D6, (edgeAlpha << 24) | 0xFFF2D6);
		}
	}

	private void drawChrome(GuiGraphicsExtractor graphics, int bx, int by, int bw, int bh,
			int mouseX, int mouseY, boolean interactive) {
		int midY = by + bh / 2;
		boolean canLeft = spread > 0 || pendingSpread >= 0 && targetSpread >= 0;
		boolean canRight = spread < SPREAD_COUNT - 1 || pendingSpread >= 0 && targetSpread >= 0;
		boolean hoverLeft = interactive && inside(mouseX, mouseY, bx - 34, midY - 14, 30, 28);
		boolean hoverRight = interactive && inside(mouseX, mouseY, bx + bw + 4, midY - 14, 30, 28);
		blit(graphics, sharedTex("nav_left.png"), bx - 32, midY - 11, 27, 22, 54, 44,
			!canLeft && pendingSpread < 0 ? 0x55C0B8A8 : (hoverLeft ? 0xFFFFFFFF : 0xFFC0B8A8));
		blit(graphics, sharedTex("nav_right.png"), bx + bw + 5, midY - 11, 27, 22, 54, 44,
			!canRight && pendingSpread < 0 ? 0x55C0B8A8 : (hoverRight ? 0xFFFFFFFF : 0xFFC0B8A8));
		// Точки-индикаторы разворотов (7).
		int cy = by + bh + 8;
		int startX = bx + (bw - SPREAD_COUNT * 10) / 2;
		int activeIndex = pendingSpread >= 0 ? (targetSpread >= 0 ? targetSpread : pendingSpread) : spread;
		int hoverDot = interactive ? dotAt(mouseX, mouseY) : -1;
		for (int i = 0; i < SPREAD_COUNT; i++) {
			int cx = startX + i * 10 + 5;
			boolean active = i == activeIndex;
			int color = active ? 0xFFF0C878 : (i == hoverDot ? 0xFFDCC8A0 : 0x998C7A5F);
			graphics.fill(cx - 2, cy - 1, cx + 3, cy + 1, color);
			graphics.fill(cx - 1, cy - 2, cx + 2, cy + 2, color);
			if (active) {
				graphics.fill(cx, cy - 3, cx + 1, cy + 3, color);
				graphics.fill(cx - 3, cy, cx + 4, cy + 1, color);
			}
		}
	}

	private void drawHints(GuiGraphicsExtractor graphics, int px, int py, int pageIndex) {
		SiteKind kind = SiteKind.values()[pageIndex - TEMPLE_START];
		JournalData.TempleEntry entry = data.entry(kind);
		int level = entry.hintLevel();
		if (level <= 0) {
			return;
		}
		int offset = hintOffsets[kind.ordinal()];
		int shown = level - (offset % level);
		int stripY = py + 157;
		if (shown >= 5 && entry.hintTarget().isEmpty()) {
			blit(graphics, tex("hint_unknown.png"), px + 19, stripY, 302, 33, 604, 66, 0xFFFFFFFF);
		} else {
			blit(graphics, tex("hint_" + kind.id() + "_" + shown + ".png"), px + 19, stripY, 302, 33, 604, 66, 0xFFFFFFFF);
		}
		if (shown >= 5 && entry.hintTarget().isPresent()) {
			BlockPos target = entry.hintTarget().get();
			drawDigits(graphics, "X:" + target.getX() + " Y:" + target.getY() + " Z:" + target.getZ(),
				px + PAGE_W / 2, py + 195, 0xFF2F3E52);
		}
		for (int i = 0; i < 5; i++) {
			int cx = px + PAGE_W / 2 - 20 + i * 10;
			int cy = py + 151;
			int color = i < level ? (i + 1 == shown ? 0xFFE8A02E : 0xFF3C8672) : 0x668C7A5F;
			graphics.fill(cx - 2, cy - 1, cx + 3, cy + 1, color);
			graphics.fill(cx - 1, cy - 2, cx + 2, cy + 2, color);
			if (i + 1 == shown && level > 1) {
				graphics.fill(cx - 3, cy, cx + 4, cy + 1, color);
			}
		}
	}

	private void drawDigits(GuiGraphicsExtractor graphics, String text, int centerX, int y, int color) {
		int cellW = 9;
		int cellH = 12;
		int advance = 10;
		int width = text.length() * advance - 1;
		int startX = centerX - width / 2;
		Identifier atlas = sharedTex("digits.png");
		int textureW = DIGITS.length() * DIGIT_CELL_W;
		for (int i = 0; i < text.length(); i++) {
			char ch = Character.toUpperCase(text.charAt(i));
			if (ch == ' ') {
				continue;
			}
			int index = DIGITS.indexOf(ch);
			if (index < 0) {
				continue;
			}
			graphics.blit(RenderPipelines.GUI_TEXTURED, atlas, startX + i * advance, y,
				(float) (index * DIGIT_CELL_W), 0f, cellW, cellH, DIGIT_CELL_W, DIGIT_CELL_H,
				textureW, DIGIT_CELL_H, color);
		}
	}

	private static Identifier tex(String name) {
		return Antiquarium.id("textures/gui/journal/" + languageFolder() + "/" + name);
	}

	private static Identifier sharedTex(String name) {
		return Antiquarium.id("textures/gui/journal/" + name);
	}

	/** Папка с нарисованными текстами: ru для русского языка, en для остальных. */
	private static String languageFolder() {
		Minecraft mc = Minecraft.getInstance();
		if (mc != null && mc.getLanguageManager() != null) {
			String selected = mc.getLanguageManager().getSelected();
			if (selected != null && selected.toLowerCase(Locale.ROOT).startsWith("ru")) {
				return "ru";
			}
		}
		return "en";
	}

	private static void blit(GuiGraphicsExtractor graphics, Identifier texture, int x, int y, int w, int h,
			int texW, int texH, int color) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0f, 0f, w, h, texW, texH, texW, texH, color);
	}
}
