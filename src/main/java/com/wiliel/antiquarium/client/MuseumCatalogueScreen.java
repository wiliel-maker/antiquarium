package com.wiliel.antiquarium.client;

import com.wiliel.antiquarium.Antiquarium;
import com.wiliel.antiquarium.artifact.ArtifactKind;
import com.wiliel.antiquarium.museum.MuseumFame;
import com.wiliel.antiquarium.museum.MuseumSyncPayload;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Музейный каталог: все 15 трофеев в две колонки, редкость, ценность, эпоха,
 * где найден и стоит ли в витрине; слава музея, звание и прогресс до следующего.
 * Текст — стандартные переводимые компоненты (язык переключается автоматически).
 */
public class MuseumCatalogueScreen extends Screen {
	private static final int PANEL_W = 380;
	private static final int PANEL_H = 230;
	private static final int TEX_W = 760;
	private static final int TEX_H = 460;
	private static final int INK = 0xFF3A2A1A;
	private static final int INK_TITLE = 0xFF4A2C18;
	private static final int MUTED = 0xFF7A664A;
	private static final int GOLD = 0xFF9A6A1E;
	private static final int GREEN = 0xFF2E6B3A;
	private static final int RED = 0xFF8A2E2A;
	private static final Identifier BACKGROUND = Antiquarium.id("textures/gui/museum_catalogue_hd.png");
	private static final int ROW_H = 12;
	private static final int GRID_TOP = 59;
	private static final int COL_X0 = 14;
	private static final int COL_X1 = 194;
	private static final int DETAIL_TOP = 160;

	private int selected;
	private boolean nothingSent;

	public MuseumCatalogueScreen() {
		super(Component.translatable("screen.antiquarium.museum.title"));
		this.selected = firstFoundIndex();
	}

	/** Только для dev-смоука: подставить снимок без сети. */
	public void debugSetSnapshot(MuseumSyncPayload payload) {
		ClientMuseumData.setForDebug(payload);
	}

	public void onSync() {
		nothingSent = true;
	}

	/** Только для dev-смоука: выбрать трофей по индексу. */
	public void debugSelect(int index) {
		selected = Math.clamp(index, 0, ArtifactKind.values().length - 1);
	}

	public int debugSelected() {
		return selected;
	}

	/** Только для dev-смоука: логический центр строки трофея (для проверки mouseClicked). */
	public double[] debugRowCenter(int index) {
		int[] r = rowRect(index, originX(), originY());
		return new double[] { r[0] + r[2] / 2.0, r[1] + r[3] / 2.0 };
	}

	private static int firstFoundIndex() {
		MuseumSyncPayload snapshot = ClientMuseumData.snapshot();
		if (snapshot != null) {
			for (String id : snapshot.found()) {
				ArtifactKind kind = ArtifactKind.byId(id);
				if (kind != null) {
					return kind.ordinal();
				}
			}
		}
		return 0;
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

	/** Экранный прямоугольник строки i (0..14) в двух колонках. */
	private int[] rowRect(int index, int x, int y) {
		int col = index < 8 ? 0 : 1;
		int row = index < 8 ? index : index - 8;
		int rx = x + (col == 0 ? COL_X0 : COL_X1);
		int ry = y + GRID_TOP + row * ROW_H;
		return new int[] { rx, ry, 172, ROW_H };
	}

	private int rowAt(int mouseX, int mouseY, int x, int y) {
		for (int i = 0; i < ArtifactKind.values().length; i++) {
			int[] r = rowRect(i, x, y);
			if (mouseX >= r[0] && mouseX < r[0] + r[2] && mouseY >= r[1] && mouseY < r[1] + r[3]) {
				return i;
			}
		}
		return -1;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) {
			int hit = rowAt((int) event.x(), (int) event.y(), originX(), originY());
			if (hit >= 0) {
				selected = hit;
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		graphics.fillGradient(0, 0, width, height, 0x99000000, 0x55000000);
		int x = originX();
		int y = originY();
		graphics.fill(x + 4, y + 4, x + PANEL_W + 4, y + PANEL_H + 4, 0x44000000);
		graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, x, y, 0f, 0f, PANEL_W, PANEL_H,
			TEX_W, TEX_H, TEX_W, TEX_H, 0xFFFFFFFF);
		MuseumSyncPayload snapshot = ClientMuseumData.snapshot();
		if (snapshot == null) {
			AtlasFont.drawCentered(graphics, Component.translatable("screen.antiquarium.museum.loading").getString(),
				x + PANEL_W / 2, y + PANEL_H / 2 - 4, 9f, MUTED);
			return;
		}
		Set<ArtifactKind> found = EnumSet.noneOf(ArtifactKind.class);
		Map<ArtifactKind, String> where = new EnumMap<>(ArtifactKind.class);
		for (int i = 0; i < snapshot.found().size(); i++) {
			ArtifactKind kind = ArtifactKind.byId(snapshot.found().get(i));
			if (kind == null) {
				continue;
			}
			found.add(kind);
			if (i < snapshot.where().size()) {
				where.put(kind, snapshot.where().get(i));
			}
		}
		Map<ArtifactKind, Integer> displayed = new EnumMap<>(ArtifactKind.class);
		for (String entry : snapshot.displayed()) {
			int split = entry.lastIndexOf(':');
			if (split <= 0) {
				continue;
			}
			ArtifactKind kind = ArtifactKind.byId(entry.substring(0, split));
			if (kind != null) {
				try {
					displayed.put(kind, Integer.parseInt(entry.substring(split + 1)));
				} catch (NumberFormatException ignored) {
				}
			}
		}
		int fame = snapshot.totalFame();
		int level = MuseumFame.levelFor(fame);
		MuseumFame current = MuseumFame.byLevel(level);
		MuseumFame next = MuseumFame.next(level);
		boolean max = MuseumFame.isMax(level);

		// Заголовок и слава: заголовки отступают от угловых завитков, строки не касаются линий.
		AtlasFont.draw(graphics, title.getString(), x + 48, y + 18.5f, 8.3f, INK_TITLE);
		Component titleComp = Component.translatable(current.titleKey());
		AtlasFont.drawRight(graphics, titleComp.getString(), x + PANEL_W - 48, y + 19, 7f, GOLD);
		Component stats = Component.translatable("screen.antiquarium.museum.stats", fame, found.size(),
			ArtifactKind.values().length, displayed.values().stream().mapToInt(Integer::intValue).sum());
		AtlasFont.drawFittedLine(graphics, stats.getString(), x + 28, y + 30, PANEL_W - 56, 6.8f, 6f, INK, "left");
		// Полоса прогресса до следующего звания
		int barX = x + 28;
		int barW = PANEL_W - 56;
		int barY = y + 41;
		graphics.fill(barX, barY, barX + barW, barY + 4, 0x553A2A1A);
		int prev = current.threshold();
		int nextT = max ? prev : next.threshold();
		float ratio = max ? 1f : Math.clamp((fame - prev) / (float) Math.max(1, nextT - prev), 0f, 1f);
		int fillW = Math.max(2, Math.round(barW * ratio));
		graphics.fill(barX, barY, barX + fillW, barY + 4, 0xFFB8862E);
		graphics.fill(barX, barY, barX + fillW, barY + 1, 0xFFE8C878);
		Component progress;
		if (max) {
			progress = Component.translatable("screen.antiquarium.museum.max_level",
				snapshot.visitorFame());
		} else {
			progress = Component.translatable("screen.antiquarium.museum.next_level",
				Component.translatable(next.titleKey()), Math.max(0, nextT - fame),
				snapshot.visitorFame());
		}
		AtlasFont.drawFittedLine(graphics, progress.getString(), x + 28, y + 47, PANEL_W - 56, 6.8f, 6f, MUTED, "left");
		graphics.fill(x + 16, y + 58, x + PANEL_W - 16, y + 59, 0x553A2A1A);

		// Две колонки трофеев
		int hover = rowAt(mouseX, mouseY, x, y);
		ArtifactKind[] kinds = ArtifactKind.values();
		for (int i = 0; i < kinds.length; i++) {
			ArtifactKind kind = kinds[i];
			int[] r = rowRect(i, x, y);
			boolean isFound = found.contains(kind);
			int count = displayed.getOrDefault(kind, 0);
			if (i == selected || i == hover) {
				int fill = i == selected ? 0x33B8862E : 0x1F3A2A1A;
				graphics.fill(r[0] - 2, r[1], r[0] + r[2] + 2, r[1] + r[3], fill);
			}
			blitIcon(graphics, kind, r[0], r[1], 11, 11, isFound ? 0xFFFFFFFF : 0xFF6A6258);
			Component name = Component.translatable("item.antiquarium." + kind.id());
			int nameColor = isFound ? rowColor(kind) : MUTED;
			AtlasFont.drawFittedLine(graphics, name.getString(), r[0] + 15, r[1] + 1f, r[2] - 23, 7.5f, 6f, nameColor, "left");
			int dotColor = count > 0 ? GREEN : (isFound ? GOLD : 0x668C7A5F);
			graphics.fill(r[0] + r[2] - 6, r[1] + 4, r[0] + r[2] - 1, r[1] + 9, dotColor);
		}

		// Карточка выбранного трофея (4 строки внутри нижней панели)
		ArtifactKind sel = kinds[Math.clamp(selected, 0, kinds.length - 1)];
		boolean selFound = found.contains(sel);
		int selCount = displayed.getOrDefault(sel, 0);
		int panelY = y + DETAIL_TOP;
		blitIcon(graphics, sel, x + 26, panelY + 12, 22, 22, selFound ? 0xFFFFFFFF : 0xFF6A6258);
		int tx = x + 56;
		int tw = PANEL_W - 56 - 22;
		AtlasFont.drawFittedLine(graphics, Component.translatable("item.antiquarium." + sel.id()).getString(),
			tx, panelY + 2, tw, 8.5f, 7f, INK_TITLE, "left");
		AtlasFont.drawFittedLine(graphics, Component.translatable("screen.antiquarium.museum.detail_line",
			Component.translatable("tooltip.antiquarium.era." + sel.era()),
			Component.translatable(rarityKey(sel))).getString(), tx, panelY + 14, tw, 7.5f, 6f, MUTED, "left");
		AtlasFont.drawFittedLine(graphics, Component.translatable("screen.antiquarium.museum.detail_value",
			sel.value(), Component.translatable(statusKey(selFound, selCount))).getString(), tx, panelY + 24.5f, tw,
			7.5f, 6f, selCount > 0 ? GREEN : GOLD, "left");
		Component foundLine;
		if (selFound) {
			String source = where.getOrDefault(sel, "");
			foundLine = Component.translatable("screen.antiquarium.museum.found_where",
				Component.translatable(sourceKey(source)));
		} else {
			foundLine = Component.translatable("screen.antiquarium.museum.not_found");
		}
		AtlasFont.drawFittedLine(graphics, foundLine.getString(), tx, panelY + 35, tw, 7.5f, 6f, INK, "left");
	}

	private static int rowColor(ArtifactKind kind) {
		return switch (kind.rank()) {
			case 0 -> 0xFF3A2A1A;
			case 1 -> 0xFF2E4E3A;
			case 2 -> 0xFF2E3E6E;
			default -> 0xFF6A3A12;
		};
	}

	private static String rarityKey(ArtifactKind kind) {
		return switch (kind.rank()) {
			case 0 -> "tooltip.antiquarium.rarity.common";
			case 1 -> "tooltip.antiquarium.rarity.uncommon";
			case 2 -> "tooltip.antiquarium.rarity.rare";
			default -> "tooltip.antiquarium.rarity.epic";
		};
	}

	private static String statusKey(boolean found, int displayed) {
		if (displayed > 0) {
			return "screen.antiquarium.museum.status_displayed";
		}
		return found ? "screen.antiquarium.museum.status_owned" : "screen.antiquarium.museum.status_unknown";
	}

	private static String sourceKey(String source) {
		if (source == null || source.isEmpty()) {
			return "tooltip.antiquarium.found.collection";
		}
		if (source.startsWith("temple:")) {
			return "tooltip.antiquarium.found.temple." + source.substring("temple:".length());
		}
		return "tooltip.antiquarium.found." + source;
	}

	private static void blitIcon(GuiGraphicsExtractor graphics, ArtifactKind kind, int x, int y, int w, int h, int color) {
		Identifier texture = Antiquarium.id("textures/item/" + kind.id() + ".png");
		graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0f, 0f, w, h, 32, 32, 32, 32, color);
	}
}
