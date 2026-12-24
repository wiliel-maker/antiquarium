package com.wiliel.antiquarium.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.wiliel.antiquarium.Antiquarium;
import com.wiliel.antiquarium.block.DigSiteBlock;
import com.wiliel.antiquarium.block.SiteCoreBlock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

/**
 * Голограмма погребённых храмов для очков разведчика. Рисуется поверх мира
 * (без проверки глубины), поэтому силуэт виден сквозь землю.
 *
 * С 0.8.2 силуэт строится как единая внешняя поверхность объединения блоков
 * (жадное слияние граней соседних клеток): внутренние грани и рамки отдельных
 * блоков не рисуются, поэтому не видно контура блоков — только цельный
 * полупрозрачный сине-тёмный силуэт храма. Яркость/прозрачность плавно
 * мерцает раз в 4 секунды. Отдельного маркера-шара/столба над ядром нет —
 * только сам силуэт (0.8.4).
 */
public final class HologramRenderer {
	public static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
		.withLocation(Antiquarium.id("pipeline/hologram"))
		.withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
		.build();

	private static final ContextKey<HoloFrame> FRAME_KEY =
		new ContextKey<>(Antiquarium.id("hologram_frame"));
	private static final float VIEW_DISTANCE = 40.0f;
	/** Период мерцания в тиках: 80 тиков = 4 секунды. */
	private static final float PULSE_PERIOD_TICKS = 80.0f;
	/** Насыщенный сине-тёмный цвет голограммы (0.8.3: синее и темнее прежнего #60C4FF). */
	private static final int HOLOGRAM_RGB = 0x2B62C8;
	/** Максимальная непрозрачность силуэта (умножается на мерцание и затухание). */
	private static final float SOLID_ALPHA = 96.0f;
	private static RenderType holoType;

	/** Клетка объединения блоков храма в координатах относительно ядра. */
	private record Cell(int x, int y, int z) {
	}

	/** Грань внешней поверхности (4 вершины, обход снаружи против часовой стрелки). */
	private record HoloQuad(
		float ax, float ay, float az,
		float bx, float by, float bz,
		float cx, float cy, float cz,
		float dx, float dy, float dz) {
	}

	private record HoloSite(int x, int y, int z, List<HoloQuad> quads, float fade) {
	}

	private record HoloFrame(float time, List<HoloSite> sites) {
	}

	private HologramRenderer() {
	}

	public static void registerPipeline(RegisterRenderPipelinesEvent event) {
		event.registerPipeline(PIPELINE);
		holoType = RenderType.create("antiquarium_hologram",
			RenderSetup.builder(PIPELINE).createRenderSetup());
	}

	public static boolean isWearingGoggles(net.minecraft.world.entity.player.Player player) {
		return com.wiliel.antiquarium.item.SurveyGogglesItem.isWorn(player);
	}

	/** Собирает сквозьземные силуэты храмов в состояние кадра. */
	public static void onExtractLevel(ExtractLevelRenderStateEvent event) {
		LevelRenderState renderState = event.getRenderState();
		LocalPlayer player = Minecraft.getInstance().player;
		Level level = event.getLevel();
		if (player == null || !isWearingGoggles(player)) {
			renderState.setRenderData(FRAME_KEY, null);
			return;
		}
		Vec3 camera = event.getCamera().position();
		float time = level.getGameTime() + event.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		List<HoloSite> sites = new ArrayList<>();
		for (BlockPos corePos : ClientHolograms.sites()) {
			double distance = Vec3.atCenterOf(corePos).distanceTo(camera);
			if (distance > VIEW_DISTANCE) {
				continue;
			}
			BlockState coreState = level.getBlockState(corePos);
			if (!(coreState.getBlock() instanceof SiteCoreBlock coreBlock)) {
				continue;
			}
			// Очки показывают только уже прямо обнаруженные храмы.
			if (!(level.getBlockEntity(corePos) instanceof com.wiliel.antiquarium.block.entity.SiteCoreBlockEntity coreEntity)
					|| !coreEntity.isDiscovered()) {
				continue;
			}
			float fade = Mth.clamp((VIEW_DISTANCE - (float) distance) / 8.0f, 0.0f, 1.0f);
			Set<Cell> cells = new HashSet<>();
			cells.add(new Cell(0, 0, 0));
			for (BlockPos offset : coreBlock.kind().digOffsets()) {
				if (level.getBlockState(corePos.offset(offset)).getBlock() instanceof DigSiteBlock) {
					cells.add(new Cell(offset.getX(), offset.getY(), offset.getZ()));
				}
			}
			List<HoloQuad> quads = buildSurface(cells);
			if (!quads.isEmpty()) {
				sites.add(new HoloSite(corePos.getX(), corePos.getY(), corePos.getZ(), quads, fade));
			}
		}
		renderState.setRenderData(FRAME_KEY, sites.isEmpty() ? null : new HoloFrame(time, List.copyOf(sites)));
	}

	/**
	 * Строит внешнюю поверхность объединения клеток: для каждого из 6 направлений
	 * берёт только грани, сосед которых не занят, и сливает соседние грани в
	 * прямоугольники (жадное слияние). Внутри силуэта граней нет.
	 */
	private static List<HoloQuad> buildSurface(Set<Cell> cells) {
		List<HoloQuad> quads = new ArrayList<>();
		for (int axis = 0; axis < 3; axis++) {
			for (int sign = -1; sign <= 1; sign += 2) {
				Map<Integer, Set<Integer>> masks = new TreeMap<>();
				for (Cell cell : cells) {
					if (cells.contains(step(cell, axis, sign))) {
						continue;
					}
					int plane = planeFor(cell, axis, sign);
					int u = axis == 0 ? cell.z() : cell.x();
					int v = axis == 0 ? cell.y() : (axis == 1 ? cell.z() : cell.y());
					masks.computeIfAbsent(plane, k -> new HashSet<>()).add(pack(u, v));
				}
				for (Map.Entry<Integer, Set<Integer>> entry : masks.entrySet()) {
					int plane = entry.getKey();
					for (int[] rect : greedyMerge(entry.getValue())) {
						float p = plane;
						float u0 = rect[0];
						float v0 = rect[1];
						float u1 = rect[2];
						float v1 = rect[3];
						quads.add(makeQuad(axis, sign, p, u0, v0, u1, v1));
					}
				}
			}
		}
		return quads;
	}

	private static Cell step(Cell cell, int axis, int sign) {
		return switch (axis) {
			case 0 -> new Cell(cell.x() + sign, cell.y(), cell.z());
			case 1 -> new Cell(cell.x(), cell.y() + sign, cell.z());
			default -> new Cell(cell.x(), cell.y(), cell.z() + sign);
		};
	}

	private static int planeFor(Cell cell, int axis, int sign) {
		int coord = switch (axis) {
			case 0 -> cell.x();
			case 1 -> cell.y();
			default -> cell.z();
		};
		return sign > 0 ? coord + 1 : coord;
	}

	private static int pack(int u, int v) {
		return ((u + 128) << 16) | ((v + 128) & 0xFFFF);
	}

	private static int unpackU(int key) {
		return (key >> 16) - 128;
	}

	private static int unpackV(int key) {
		return (key & 0xFFFF) - 128;
	}

	/** Сливает множество клеток маски в прямоугольники [u0,v0,u1,v1). */
	private static List<int[]> greedyMerge(Set<Integer> mask) {
		Set<Integer> left = new HashSet<>(mask);
		List<int[]> rects = new ArrayList<>();
		while (!left.isEmpty()) {
			int best = Integer.MAX_VALUE;
			for (int key : left) {
				if (key < best) {
					best = key;
				}
			}
			int u0 = unpackU(best);
			int v0 = unpackV(best);
			int u1 = u0;
			while (left.contains(pack(u1 + 1, v0))) {
				u1++;
			}
			int v1 = v0;
			expand:
			while (true) {
				for (int u = u0; u <= u1; u++) {
					if (!left.contains(pack(u, v1 + 1))) {
						break expand;
					}
				}
				v1++;
			}
			for (int u = u0; u <= u1; u++) {
				for (int v = v0; v <= v1; v++) {
					left.remove(pack(u, v));
				}
			}
			rects.add(new int[] { u0, v0, u1 + 1, v1 + 1 });
		}
		return rects;
	}

	private static HoloQuad makeQuad(int axis, int sign, float p, float u0, float v0, float u1, float v1) {
		if (axis == 0) {
			// Плоскость X: u = z, v = y
			if (sign > 0) {
				return new HoloQuad(p, v0, u1, p, v0, u0, p, v1, u0, p, v1, u1);
			}
			return new HoloQuad(p, v0, u0, p, v0, u1, p, v1, u1, p, v1, u0);
		}
		if (axis == 1) {
			// Плоскость Y: u = x, v = z
			if (sign > 0) {
				return new HoloQuad(u0, p, v0, u0, p, v1, u1, p, v1, u1, p, v0);
			}
			return new HoloQuad(u0, p, v1, u0, p, v0, u1, p, v0, u1, p, v1);
		}
		// Плоскость Z: u = x, v = y
		if (sign > 0) {
			return new HoloQuad(u0, v0, p, u1, v0, p, u1, v1, p, u0, v1, p);
		}
		return new HoloQuad(u1, v0, p, u0, v0, p, u0, v1, p, u1, v1, p);
	}

	public static void onSubmitGeometry(SubmitCustomGeometryEvent event) {
		HoloFrame frame = event.getLevelRenderState().getRenderData(FRAME_KEY);
		if (frame == null || holoType == null) {
			return;
		}
		// Единое для всего силуэта мерцание прозрачности: 35..100 условных единиц (период 80 тиков).
		float pulse = 0.5f - 0.5f * Mth.cos(frame.time() * (Mth.TWO_PI / PULSE_PERIOD_TICKS));
		float brightness = 0.35f + 0.65f * pulse;
		Vec3 camera = event.getLevelRenderState().cameraRenderState.pos;
		PoseStack poseStack = event.getPoseStack();
		SubmitNodeCollector collector = event.getSubmitNodeCollector();
		for (HoloSite site : frame.sites()) {
			float factor = brightness * site.fade();
			int fillColor = tint((int) (SOLID_ALPHA * factor));
			poseStack.pushPose();
			poseStack.translate(site.x() - camera.x, site.y() - camera.y, site.z() - camera.z);
			collector.submitCustomGeometry(poseStack, holoType, (pose, vertices) -> {
				for (HoloQuad q : site.quads()) {
					quad(vertices, pose, q.ax(), q.ay(), q.az(), q.bx(), q.by(), q.bz(),
						q.cx(), q.cy(), q.cz(), q.dx(), q.dy(), q.dz(), fillColor);
				}
			});
			poseStack.popPose();
		}
	}

	private static void quad(VertexConsumer vertices, PoseStack.Pose pose,
			float ax, float ay, float az, float bx, float by, float bz,
			float cx, float cy, float cz, float dx, float dy, float dz, int color) {
		vertices.addVertex(pose, ax, ay, az).setColor(color);
		vertices.addVertex(pose, bx, by, bz).setColor(color);
		vertices.addVertex(pose, cx, cy, cz).setColor(color);
		vertices.addVertex(pose, dx, dy, dz).setColor(color);
	}

	/** Синий цвет голограммы с заданной прозрачностью (обычное альфа-смешивание). */
	private static int tint(int alpha) {
		return (Mth.clamp(alpha, 0, 255) << 24) | (HOLOGRAM_RGB & 0xFFFFFF);
	}
}
