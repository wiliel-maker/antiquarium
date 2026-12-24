package com.wiliel.antiquarium.client;

import com.wiliel.antiquarium.Antiquarium;
import com.wiliel.antiquarium.block.DigSiteBlock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Полевой журнал: вертикальный срез грунта под точкой замера, астролябия
 * с вращающейся стрелкой и мерцающая отметка ближайшей аномалии.
 */
public class FieldJournalScreen extends Screen {
	private static final Identifier BACKGROUND = Antiquarium.id("textures/gui/field_journal_hd.png");
	private static final Identifier COMPASS = Antiquarium.id("textures/gui/journal_compass.png");
	private static final Identifier NEEDLE = Antiquarium.id("textures/gui/journal_needle.png");
	private static final Identifier HALO = Antiquarium.id("textures/gui/journal_halo.png");
	private static final Identifier MOTE = Antiquarium.id("textures/particle/mote.png");

	private static final int PANEL_W = 284;
	private static final int PANEL_H = 192;
	private static final int TEX_W = 568;
	private static final int TEX_H = 384;
	private static final int SAMPLE_DEPTH = 10;
	private static final int ROW_H = 12;
	private static final int START_Y = 42;
	private static final int TITLE_COLOR = 0xFF4A3A28;
	private static final int TEXT_COLOR = 0xFF5A4A35;
	private static final int MUTED_COLOR = 0xFF8C7A5F;
	private static final int GOLD_COLOR = 0xFFB8862E;

	private final Level level;
	private final BlockPos origin;
	private final List<Strata> strata = new ArrayList<>();
	private final Anomaly anomaly;
	private final long openedAt = System.nanoTime();

	public FieldJournalScreen(Level level, BlockPos origin, Direction face) {
		super(Component.translatable("screen.antiquarium.field_journal"));
		this.level = level;
		this.origin = origin;

		for (int i = 0; i < SAMPLE_DEPTH; i++) {
			BlockPos pos = origin.below(i);
			BlockState state = level.getBlockState(pos);
			strata.add(new Strata(pos.getY(),
				Component.translatable(state.getBlock().getDescriptionId()),
				state.getBlock().defaultMapColor().col,
				state.isAir()));
		}
		this.anomaly = findAnomaly();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		float elapsed = (System.nanoTime() - openedAt) / 1_000_000_000f;
		float progress = Math.min(1f, elapsed / 0.28f);
		float eased = 1f - (1f - progress) * (1f - progress) * (1f - progress);
		int x = (width - PANEL_W) / 2;
		int y = (height - PANEL_H) / 2 + Math.round((1f - eased) * 12f);
		float scale = 0.94f + 0.06f * eased;

		graphics.pose().pushMatrix();
		graphics.pose().translate(x + PANEL_W / 2f, y + PANEL_H / 2f);
		graphics.pose().scale(scale, scale);
		graphics.pose().translate(-(x + PANEL_W / 2f), -(y + PANEL_H / 2f));

		// пергамент с рамкой и водяным знаком астролябии
		graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, x, y, 0f, 0f,
			PANEL_W, PANEL_H, TEX_W, TEX_H, TEX_W, TEX_H, 0xFFFFFFFF);

		// Весь текст — «атласным» штриховым шрифтом мода (AtlasFont), без стандартного шрифта Minecraft.
		AtlasFont.draw(graphics, title.getString(), x + 40, y + 11, 8.5f, TITLE_COLOR);
		AtlasFont.draw(graphics, Component.translatable("screen.antiquarium.sample", origin.getY()).getString(),
			x + 40, y + 22.5f, 7f, MUTED_COLOR);

		drawStrata(graphics, x, y, elapsed);
		drawAnomaly(graphics, x, y, elapsed);

		AtlasFont.drawFittedLine(graphics, Component.translatable("screen.antiquarium.hint").getString(),
			x + 40, y + PANEL_H - 21, PANEL_W - 80, 7f, 5.5f, MUTED_COLOR, "left");
		graphics.pose().popMatrix();
	}

	private void drawStrata(GuiGraphicsExtractor graphics, int x, int y, float elapsed) {
		int startY = y + START_Y;
		for (int i = 0; i < strata.size(); i++) {
			Strata layer = strata.get(i);
			float local = Math.clamp((elapsed - 0.05f - i * 0.022f) / 0.16f, 0f, 1f);
			float rowEase = 1f - (1f - local) * (1f - local);
			int shift = Math.round((1f - rowEase) * -5f);
			int rowY = startY + i * ROW_H;

			// образец грунта с рамкой и бликом
			int swX = x + 22 + shift;
			graphics.fill(swX, rowY, swX + 18, rowY + 11, 0xCC2A2118);
			int color = layer.air() ? 0xFF3A3226 : (0xFF000000 | layer.color());
			graphics.fill(swX + 1, rowY + 1, swX + 17, rowY + 10, color);
			graphics.fill(swX + 1, rowY + 1, swX + 17, rowY + 2, 0x33FFFFFF);
			graphics.fill(swX + 1, rowY + 9, swX + 17, rowY + 10, 0x33000000);
			graphics.fill(swX + 1, rowY + 1, swX + 2, rowY + 10, 0x22FFFFFF);

			int textColor = layer.air() ? MUTED_COLOR : TEXT_COLOR;
			AtlasFont.draw(graphics, String.valueOf(layer.y()), x + 46 + shift, rowY + 1, 7.5f, MUTED_COLOR);
			AtlasFont.drawFittedLine(graphics, layer.name().getString(), x + 72 + shift, rowY + 1,
				100, 7.5f, 5.5f, textColor, "left");
		}
	}

	private void drawAnomaly(GuiGraphicsExtractor graphics, int x, int y, float elapsed) {
		int startY = y + START_Y;
		int rulerX = x + 184;
		double t = elapsed;

		AtlasFont.draw(graphics, Component.translatable("screen.antiquarium.anomaly").getString(),
			rulerX, y + 11, 8.5f, TITLE_COLOR);

		// линейка глубины: деления напротив каждого пласта
		for (int i = 0; i < SAMPLE_DEPTH; i++) {
			int tickY = startY + i * ROW_H + 5;
			int len = i % 3 == 0 ? 7 : 4;
			graphics.fill(rulerX, tickY, rulerX + len, tickY + 1, 0x668C7A5F);
		}

		int compassCx = x + 232;
		int compassCy = y + 106;
		boolean hasAnomaly = anomaly != null;

		if (hasAnomaly) {
			int row = Math.clamp(anomaly.depth(), 0, SAMPLE_DEPTH - 1);
			int markerCx = x + 197;
			int markerCy = startY + row * ROW_H + 5;
			float pulse = 0.5f + 0.5f * (float) Math.sin(t * 3.2);

			// пульсирующий ореол и знак вопроса
			int haloAlpha = Math.round(120 + 105 * pulse);
			blitHalo(graphics, markerCx, markerCy, 18, (haloAlpha << 24) | 0xFFFFFF);
			blitHalo(graphics, markerCx, markerCy, 24 + Math.round(3 * pulse), (Math.round(60 + 50 * pulse) << 24) | 0xF2C66E);
			AtlasFont.drawCentered(graphics, "?", markerCx, markerCy - 4, 7f,
				((Math.round(185 + 70 * pulse)) << 24) | 0xFFE29A);

			AtlasFont.draw(graphics, Component.translatable("screen.antiquarium.depth", anomaly.depth()).getString(),
				rulerX, y + 22.5f, 7f, GOLD_COLOR);
		}

		// астролябия
		int compassAlpha = hasAnomaly ? 255 : 120;
		graphics.blit(RenderPipelines.GUI_TEXTURED, COMPASS,
			compassCx - 29, compassCy - 29, 0f, 0f, 58, 58, 160, 160, 160, 160, (compassAlpha << 24) | 0xFFFFFF);

		// медленно вращающаяся стрелка-развёртка (бирюзовая дымка)
		float sweepDeg = (float) ((t * 62.0) % 360.0);
		blitNeedle(graphics, compassCx, compassCy, 54, sweepDeg, 0x78A8F0EE);

		if (hasAnomaly) {
			int dx = anomaly.pos().getX() - origin.getX();
			int dz = anomaly.pos().getZ() - origin.getZ();
			float targetDeg = (float) Math.toDegrees(Math.atan2(dz, dx)) + 90f;
			float pulse = 0.5f + 0.5f * (float) Math.sin(t * 3.2);
			blitNeedle(graphics, compassCx, compassCy, 58, targetDeg,
				((Math.round(200 + 45 * pulse)) << 24) | 0xFFE3A6);
			// подписи ниже водяного знака астролябии (он заканчивается на y≈140) и выше линии y=167
			AtlasFont.drawFittedLine(graphics,
				Component.translatable("screen.antiquarium.direction." + directionKey()).getString(),
				compassCx - 44, y + 144, 88, 7f, 5.5f, TEXT_COLOR, "center");
			AtlasFont.drawCentered(graphics, Component.translatable("screen.antiquarium.meters", anomaly.distance()).getString(),
				compassCx, y + 153.5f, 7.2f, GOLD_COLOR);
		} else {
			AtlasFont.drawWrapped(graphics, Component.translatable("screen.antiquarium.anomaly_none").getString(),
				compassCx - 44, y + 143, 88, 6.6f, MUTED_COLOR, "center", 1.2f);
		}

		// парящие пылинки-искры
		for (int i = 0; i < 9; i++) {
			long seed = (long) (t * 14.0) + i * 73L;
			int sx = x + 188 + (int) (hash(seed) % 78);
			int sy = y + 44 + (int) (hash(seed * 3 + 7) % 118);
			int alpha = (int) (70 + 85 * (0.5 + 0.5 * Math.sin(t * 1.8 + i)));
			int color = i % 3 == 0 ? 0xB8F4F0 : 0xFFE4AE;
			graphics.blit(RenderPipelines.GUI_TEXTURED, MOTE, sx, sy, 0f, 0f, 4, 4, 16, 16, 16, 16,
				(alpha << 24) | color);
		}
	}

	private static void blitHalo(GuiGraphicsExtractor graphics, int cx, int cy, int size, int color) {
		int half = size / 2;
		graphics.blit(RenderPipelines.GUI_TEXTURED, HALO, cx - half, cy - half, 0f, 0f,
			size, size, 64, 64, 64, 64, color);
	}

	private static void blitNeedle(GuiGraphicsExtractor graphics, int cx, int cy, int size, float degrees, int color) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(cx, cy);
		graphics.pose().rotate((float) Math.toRadians(degrees));
		graphics.blit(RenderPipelines.GUI_TEXTURED, NEEDLE, -size / 2, -size / 2, 0f, 0f,
			size, size, 64, 64, 64, 64, color);
		graphics.pose().popMatrix();
	}

	private int directionIndex() {
		if (anomaly == null) {
			return 0;
		}
		int dx = anomaly.pos().getX() - origin.getX();
		int dz = anomaly.pos().getZ() - origin.getZ();
		if (dx == 0 && dz == 0) {
			return 0;
		}
		return Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(dz, dx)) / 45.0), 8);
	}

	private String directionKey() {
		return switch (directionIndex()) {
			case 0 -> "east";
			case 1 -> "south_east";
			case 2 -> "south";
			case 3 -> "south_west";
			case 4 -> "west";
			case 5 -> "north_west";
			case 6 -> "north";
			default -> "north_east";
		};
	}

	private static long hash(long value) {
		long mixed = value * 0x9E3779B97F4A7C15L;
		mixed ^= mixed >>> 29;
		return mixed & Long.MAX_VALUE;
	}

	private Anomaly findAnomaly() {
		int radius = 24;
		BlockPos best = null;
		double bestDistance = Double.MAX_VALUE;
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				for (int dy = -16; dy <= 16; dy++) {
					BlockPos pos = origin.offset(dx, dy, dz);
					if (level.getBlockState(pos).getBlock() instanceof DigSiteBlock) {
						double distance = dx * (double) dx + dy * (double) dy + dz * (double) dz;
						if (distance < bestDistance) {
							bestDistance = distance;
							best = pos;
						}
					}
				}
			}
		}
		if (best == null) {
			return null;
		}
		int depth = origin.getY() - best.getY();
		int meters = (int) Math.round(Math.sqrt(bestDistance));
		return new Anomaly(best, depth, meters);
	}

	private record Strata(int y, Component name, int color, boolean air) {
	}

	private record Anomaly(BlockPos pos, int depth, int distance) {
	}
}
