package com.wiliel.antiquarium.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.wiliel.antiquarium.Antiquarium;
import com.wiliel.antiquarium.artifact.ArtifactItem;
import com.wiliel.antiquarium.block.entity.DisplayCaseBlockEntity;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Витрина-реликварий: парящий трофей, вращающиеся рунные круги, луч,
 * россыпь искр и вспышка при установке нового экспоната. Цвет ауры зависит
 * от редкости трофея (rank 0..3), поэтому каждая находка выглядит особенной.
 */
public class DisplayCaseRenderer implements BlockEntityRenderer<DisplayCaseBlockEntity, DisplayCaseRenderState> {
	private static final Identifier RING_OUTER = Antiquarium.id("textures/particle/rune_ring_outer.png");
	private static final Identifier RING_INNER = Antiquarium.id("textures/particle/rune_ring_inner.png");
	private static final Identifier HALO = Antiquarium.id("textures/particle/halo.png");
	private static final Identifier SPARK = Antiquarium.id("textures/particle/spark.png");
	private static final Identifier SHOCK_RING = Antiquarium.id("textures/particle/shock_ring.png");
	private static final Identifier LIGHT_BEAM = Antiquarium.id("textures/particle/light_beam.png");

	private static final float REVEAL_TICKS = 28.0f;
	private static final int FULL_LIGHT = 0xF000F0;
	/** RenderState в 26.3 пересоздаётся, поэтому момент установки помним по позиции. */
	private static final Map<BlockPos, RevealData> REVEALS = new HashMap<>();

	private record RevealData(String itemId, float startTime, int blockEntityId) {
	}

	public DisplayCaseRenderer(BlockEntityRendererProvider.Context context) {
	}

	@Override
	public DisplayCaseRenderState createRenderState() {
		return new DisplayCaseRenderState();
	}

	@Override
	public void extractRenderState(DisplayCaseBlockEntity blockEntity, DisplayCaseRenderState state, float partialTick,
			Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
		BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTick, cameraPos, crumblingOverlay);
		Level level = blockEntity.getLevel();
		state.time = (level != null ? level.getGameTime() : 0) + partialTick;

		ItemStack stack = blockEntity.getDisplay();
		String id = stack.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
		int rank = rankOf(stack);
		BlockPos pos = blockEntity.getBlockPos();
		if (id.isEmpty()) {
			REVEALS.remove(pos);
			state.revealStart = -10_000f;
		} else {
			int entityId = System.identityHashCode(blockEntity);
			RevealData data = REVEALS.get(pos);
			if (data == null || data.blockEntityId() != entityId || !data.itemId().equals(id)) {
				data = new RevealData(id, state.time, entityId);
				REVEALS.put(pos, data);
			}
			state.revealStart = data.startTime();
		}
		if (REVEALS.size() > 512) {
			REVEALS.clear();
			if (!id.isEmpty()) {
				REVEALS.put(pos, new RevealData(id, state.time, System.identityHashCode(blockEntity)));
			}
		}
		state.itemId = id;
		state.rank = rank;

		state.item.clear();
		state.itemBounds = new net.minecraft.world.phys.AABB(0, 0, 0, 0, 0, 0);
		if (!stack.isEmpty()) {
			Minecraft.getInstance().getItemModelResolver().updateForTopItem(state.item, stack,
				ItemDisplayContext.FIXED, level, null, 0);
			if (!state.item.isEmpty()) {
				state.itemBounds = state.item.getModelBoundingBox();
			}
		}
	}

	private static int rankOf(ItemStack stack) {
		return stack.getItem() instanceof ArtifactItem artifact ? artifact.kind().rank() : 0;
	}

	@Override
	public void submit(DisplayCaseRenderState state, PoseStack poseStack, SubmitNodeCollector collector,
			CameraRenderState cameraRenderState) {
		if (state.item.isEmpty()) {
			return;
		}
		float time = state.time;
		int rank = state.rank;
		float pulse = 0.5f + 0.5f * Mth.sin(time * 0.06f);
		float age = state.time - state.revealStart;
		boolean revealing = state.revealStart > -9_000f && age >= 0.0f && age < REVEAL_TICKS;
		float revealProgress = revealing ? Mth.clamp(age / REVEAL_TICKS, 0f, 1f) : 1f;

		// мягкое световое пятно на подиуме
		submitHorizontalQuad(poseStack, collector, HALO, 0.445f, 2.5f, 0f,
			fxColor(rank, 82 + (int) (30 * pulse)));

		// три рунных круга: дальний полупрозрачный, большой и внутренний — вращаются встречно
		submitHorizontalQuad(poseStack, collector, RING_OUTER, 0.451f, 2.55f, -time * 0.009f,
			fxColor(rank, 95 + (int) (30 * pulse)));
		submitHorizontalQuad(poseStack, collector, RING_OUTER, 0.458f, 2.05f, time * 0.014f,
			fxColor(rank, 225 + (int) (30 * pulse)));
		submitHorizontalQuad(poseStack, collector, RING_INNER, 0.468f, 1.62f, -time * 0.022f,
			fxColor(rank, 210 + (int) (45 * pulse)));

		// малый венец под парящим трофеем
		submitHorizontalQuad(poseStack, collector, RING_INNER, 0.60f + 0.01f * Mth.sin(time * 0.05f), 1.08f,
			time * 0.03f, fxColor(rank, 170 + (int) (35 * pulse)));

		// объёмный луч, медленно поворачивающийся крест-накрест; внутри — яркое ядро
		int beamAlpha = 132 + (int) (48 * pulse);
		for (int i = 0; i < 4; i++) {
			float yaw = i * (float) (Math.PI / 4.0) + time * 0.0035f;
			submitVerticalPlane(poseStack, collector, LIGHT_BEAM, 0.5f, 1.04f, 0.5f,
				0.98f, 1.52f, yaw, fxColor(rank, beamAlpha));
		}
		int coreAlpha = 175 + (int) (55 * pulse);
		for (int i = 0; i < 2; i++) {
			float yaw = i * (float) (Math.PI / 2.0) + time * 0.006f;
			submitVerticalPlane(poseStack, collector, LIGHT_BEAM, 0.5f, 1.00f, 0.5f,
				0.34f, 1.42f, yaw, argb(coreAlpha, 0xFFF4DC));
		}

		// ореол за трофеем; покачивание небольшое, чтобы трофей не выходил за стекло витрины
		float bob = Mth.sin(time * 0.05f) * 0.012f + Mth.sin(time * 0.11f) * 0.003f;
		float swayX = Mth.cos(time * 0.031f) * 0.015f;
		float swayZ = Mth.sin(time * 0.023f) * 0.015f;
		float itemY = ITEM_CENTER_Y + bob;
		// вертикальная печать-портал за трофеем (два скрещённых круга)
		for (int i = 0; i < 2; i++) {
			float yaw = i * (float) (Math.PI / 2.0) + time * 0.007f;
			submitVerticalPlane(poseStack, collector, RING_OUTER, 0.5f + swayX, itemY + 0.02f, 0.5f + swayZ,
				1.42f, 1.42f, yaw, fxColor(rank, 118 + (int) (34 * pulse)));
		}
		int haloAlpha = 124 + (int) (36 * pulse);
		submitVerticalPlane(poseStack, collector, HALO, 0.5f + swayX, itemY, 0.5f + swayZ,
			1.2f, 1.2f, 0f, fxColor(rank, haloAlpha));
		submitVerticalPlane(poseStack, collector, HALO, 0.5f + swayX, itemY, 0.5f + swayZ,
			1.2f, 1.2f, (float) (Math.PI / 2.0), fxColor(rank, haloAlpha));

		// искры, кружащие вокруг витрины
		submitOrbitingSparks(poseStack, collector, time, rank, revealing ? revealProgress : 1f);

		// вспышка установки: расходящиеся кольца, световой столб и фонтан искр
		if (revealing) {
			float fade = (1f - revealProgress) * (1f - revealProgress);
			float reach = 1f - (1f - revealProgress) * (1f - revealProgress);
			float ringScale = 0.55f + 2.35f * reach;
			int ringAlpha = (int) (235 * fade);
			submitHorizontalQuad(poseStack, collector, SHOCK_RING, 0.86f, ringScale, time * 0.04f,
				fxColor(rank, ringAlpha));
			submitHorizontalQuad(poseStack, collector, SHOCK_RING, 0.475f, ringScale * 1.15f, -time * 0.04f,
				fxColor(rank, ringAlpha / 2));
			submitHorizontalQuad(poseStack, collector, HALO, 0.90f, 1.2f + 1.7f * reach, 0f,
				fxColor(rank, (int) (120 * fade)));
			submitVerticalPlane(poseStack, collector, HALO, 0.5f, 0.86f, 0.5f,
				1.1f + 1.0f * reach, 1.1f + 1.0f * reach, 0f, fxColor(rank, ringAlpha / 2));
			submitVerticalPlane(poseStack, collector, HALO, 0.5f, 0.86f, 0.5f,
				1.1f + 1.0f * reach, 1.1f + 1.0f * reach, (float) (Math.PI / 2.0),
				fxColor(rank, ringAlpha / 2));
			for (int i = 0; i < 18; i++) {
				float angle = i / 18f * Mth.TWO_PI + 0.35f * i;
				float radius = 0.22f + 1.15f * reach * (0.82f + 0.18f * Mth.sin(i * 2.7f));
				float px = 0.5f + Mth.cos(angle) * radius;
				float pz = 0.5f + Mth.sin(angle) * radius;
				float py = 0.58f + 0.62f * reach * (0.55f + 0.45f * (0.5f + 0.5f * Mth.sin(i * 1.9f + 0.7f)));
				float size = 0.20f * (0.8f + 0.35f * fade);
				int sparkAlpha = (int) (255 * (0.25f + 0.75f * fade));
				submitSpark(poseStack, collector, px, py, pz, size,
					i % 3 == 0 ? fxColor(rank, sparkAlpha) : argb(sparkAlpha, 0xFFF0C8));
			}
		}

		// сам трофей: вписываем его габариты в стеклянную камеру витрины
		// (внутри блока x/z 1..15 px, y 4..14 px; сверху крышка на y=14 px, снизу пьедестал до y=7 px).
		float tiltX = Mth.sin(time * 0.037f) * 0.075f;
		float tiltZ = Mth.cos(time * 0.043f) * 0.055f;
		float extraSpin = 0f;
		float revealFactor = 1f;
		if (revealing) {
			float p = Mth.clamp(age / 14.0f, 0f, 1f);
			float c1 = 1.70158f;
			float c3 = c1 + 1f;
			float back = 1f + c3 * (float) Math.pow(p - 1f, 3) + c1 * (float) Math.pow(p - 1f, 2);
			// без перелёта выше полного размера, чтобы даже в анимации не выйти за стекло
			revealFactor = Math.max(0.02f, Math.min(1f, back));
			extraSpin = (1f - p) * 1.9f;
		}
		Fit fit = fitToChamber(state.itemBounds);
		float itemScale = fit.scale() * revealFactor;
		poseStack.pushPose();
		poseStack.translate(0.5f + swayX, itemY, 0.5f + swayZ);
		poseStack.mulPose(new Matrix4f().rotateY(time * 0.02f + extraSpin));
		poseStack.mulPose(new Matrix4f().rotateX(tiltX));
		poseStack.mulPose(new Matrix4f().rotateZ(tiltZ));
		poseStack.scale(itemScale, itemScale, itemScale);
		// центрируем габариты модели, а не её локальное начало координат
		poseStack.translate(-fit.centerX(), -fit.centerY(), -fit.centerZ());
		state.item.submit(poseStack, collector, FULL_LIGHT, OverlayTexture.NO_OVERLAY, 0);
		poseStack.popPose();
	}

	/** Центр плавающего трофея по высоте: между пьедесталом (y≈0.4375) и крышкой стекла (y=0.875). */
	private static final float ITEM_CENTER_Y = 0.655f;
	/** Максимальные амплитуды покачивания (блоки). */
	private static final float BOB_MAX = 0.015f;
	private static final float SWAY_MAX = 0.015f;
	/** Внутренние границы стеклянной камеры с небольшим запасом. */
	private static final float CHAMBER_XZ_HALF = 0.4375f - 0.03f;
	private static final float CHAMBER_BOTTOM = 7f / 16f + 0.0075f;
	private static final float CHAMBER_TOP = 14f / 16f - 0.01f;
	private static final float TILT_X_MAX = 0.075f;
	private static final float TILT_Z_MAX = 0.055f;

	private record Fit(float centerX, float centerY, float centerZ, float scale) {
	}

	/**
	 * Подбирает масштаб и центр так, чтобы повёрнутая вокруг Y и слегка наклонённая модель
	 * целиком помещалась в стеклянной камере витрины с учётом покачивания и вращения.
	 */
	private static Fit fitToChamber(net.minecraft.world.phys.AABB bounds) {
		double sx = bounds.maxX - bounds.minX;
		double sy = bounds.maxY - bounds.minY;
		double sz = bounds.maxZ - bounds.minZ;
		if (!(sx > 1.0e-5) || !(sy > 1.0e-5)) {
			// запасной вариант для пустых/плоских габаритов
			sx = 1.0;
			sy = 1.0;
			sz = 0.0625;
			return new Fit(0f, 0f, 0f, 0.34f);
		}
		double hx = sx * 0.5;
		double hy = sy * 0.5;
		double hz = Math.max(sz * 0.5, 0.001);
		// верхняя оценка вертикального и горизонтального вылета после наклонов X/Z и вращения Y
		double sinX = Math.sin(TILT_X_MAX);
		double cosX = Math.cos(TILT_X_MAX);
		double sinZ = Math.sin(TILT_Z_MAX);
		double cosZ = Math.cos(TILT_Z_MAX);
		double reachY = hy * cosX * cosZ + hx * sinZ + hz * sinX * cosZ;
		double reachXZ = Math.hypot(hx * cosZ + hy * sinZ, hz * cosX + hy * sinX);
		double verticalRoom = Math.min(ITEM_CENTER_Y - CHAMBER_BOTTOM, CHAMBER_TOP - ITEM_CENTER_Y) - BOB_MAX;
		double scaleY = verticalRoom / Math.max(reachY, 1.0e-4);
		double scaleXZ = (CHAMBER_XZ_HALF - SWAY_MAX) / Math.max(reachXZ, 1.0e-4);
		float scale = (float) Mth.clamp(Math.min(scaleY, scaleXZ), 0.05, 0.45);
		return new Fit((float) ((bounds.minX + bounds.maxX) * 0.5),
			(float) ((bounds.minY + bounds.maxY) * 0.5),
			(float) ((bounds.minZ + bounds.maxZ) * 0.5), scale);
	}

	private static void submitOrbitingSparks(PoseStack poseStack, SubmitNodeCollector collector, float time,
			int rank, float reveal) {
		int count = 16;
		for (int i = 0; i < count; i++) {
			float phase = i * 2.399963f;
			float orbit = time * (0.032f + (i % 3) * 0.006f) + phase;
			float radius = 0.27f + 0.11f * Mth.sin(time * 0.021f + i * 1.3f);
			float px = 0.5f + Mth.cos(orbit) * radius;
			float pz = 0.5f + Mth.sin(orbit) * radius;
			float py = 0.58f + 0.42f * (0.5f + 0.5f * Mth.sin(time * 0.04f + i * 1.7f));
			float twinkle = 0.45f + 0.55f * Mth.sin(time * 0.13f + i * 2.1f);
			float size = (0.16f + 0.09f * twinkle) * (0.6f + 0.4f * reveal);
			int alpha = (int) ((160 + 95 * twinkle) * (0.55f + 0.45f * reveal));
			int color = i % 4 == 0 ? fxColor(rank, alpha) : argb(alpha, 0xFFE9B8);
			submitSpark(poseStack, collector, px, py, pz, size, color);
		}
		// четыре крупных искры на внешней орбите
		for (int i = 0; i < 4; i++) {
			float orbit = -time * 0.017f + i * (float) (Math.PI / 2.0);
			float px = 0.5f + Mth.cos(orbit) * 0.56f;
			float pz = 0.5f + Mth.sin(orbit) * 0.56f;
			float py = 0.72f + 0.08f * Mth.sin(time * 0.05f + i * 1.4f);
			int alpha = 175 + (int) (80 * (0.5f + 0.5f * Mth.sin(time * 0.09f + i * 2.2f)));
			submitSpark(poseStack, collector, px, py, pz, 0.27f, fxColor(rank, alpha));
		}
	}

	private static void submitSpark(PoseStack poseStack, SubmitNodeCollector collector, float cx, float cy,
			float cz, float size, int color) {
		for (int k = 0; k < 3; k++) {
			float yaw = k * (float) (Math.PI / 3.0);
			poseStack.pushPose();
			poseStack.translate(cx, cy, cz);
			poseStack.mulPose(new Matrix4f().rotateY(yaw));
			float half = size * 0.5f;
			collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(SPARK), (pose, vertices) -> {
				vertices.addVertex(pose, -half, half, 0f).setColor(color).setUv(0f, 0f)
					.setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_LIGHT).setNormal(pose, 0f, 0f, 1f);
				vertices.addVertex(pose, -half, -half, 0f).setColor(color).setUv(0f, 1f)
					.setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_LIGHT).setNormal(pose, 0f, 0f, 1f);
				vertices.addVertex(pose, half, -half, 0f).setColor(color).setUv(1f, 1f)
					.setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_LIGHT).setNormal(pose, 0f, 0f, 1f);
				vertices.addVertex(pose, half, half, 0f).setColor(color).setUv(1f, 0f)
					.setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_LIGHT).setNormal(pose, 0f, 0f, 1f);
			});
			poseStack.popPose();
		}
	}

	private static void submitHorizontalQuad(PoseStack poseStack, SubmitNodeCollector collector, Identifier texture,
			float y, float scale, float spinRadians, int color) {
		poseStack.pushPose();
		poseStack.translate(0.5f, y, 0.5f);
		poseStack.mulPose(new Matrix4f().rotateY(spinRadians));
		poseStack.scale(scale, 1.0f, scale);
		collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(texture), (pose, vertices) -> {
			vertices.addVertex(pose, -0.5f, 0f, -0.5f).setColor(color).setUv(0f, 0f)
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_LIGHT).setNormal(pose, 0f, 1f, 0f);
			vertices.addVertex(pose, -0.5f, 0f, 0.5f).setColor(color).setUv(0f, 1f)
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_LIGHT).setNormal(pose, 0f, 1f, 0f);
			vertices.addVertex(pose, 0.5f, 0f, 0.5f).setColor(color).setUv(1f, 1f)
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_LIGHT).setNormal(pose, 0f, 1f, 0f);
			vertices.addVertex(pose, 0.5f, 0f, -0.5f).setColor(color).setUv(1f, 0f)
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_LIGHT).setNormal(pose, 0f, 1f, 0f);
		});
		poseStack.popPose();
	}

	private static void submitVerticalPlane(PoseStack poseStack, SubmitNodeCollector collector, Identifier texture,
			float cx, float cy, float cz, float width, float height, float yawRadians, int color) {
		poseStack.pushPose();
		poseStack.translate(cx, cy, cz);
		poseStack.mulPose(new Matrix4f().rotateY(yawRadians));
		float hw = width * 0.5f;
		float hh = height * 0.5f;
		collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(texture), (pose, vertices) -> {
			vertices.addVertex(pose, -hw, hh, 0f).setColor(color).setUv(0f, 0f)
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_LIGHT).setNormal(pose, 0f, 0f, 1f);
			vertices.addVertex(pose, -hw, -hh, 0f).setColor(color).setUv(0f, 1f)
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_LIGHT).setNormal(pose, 0f, 0f, 1f);
			vertices.addVertex(pose, hw, -hh, 0f).setColor(color).setUv(1f, 1f)
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_LIGHT).setNormal(pose, 0f, 0f, 1f);
			vertices.addVertex(pose, hw, hh, 0f).setColor(color).setUv(1f, 0f)
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_LIGHT).setNormal(pose, 0f, 0f, 1f);
		});
		poseStack.popPose();
	}

	private static int fxColor(int rank, int alpha) {
		return switch (rank) {
			case 0 -> argb(alpha, 0xFFE2B0);
			case 1 -> argb(alpha, 0xA8FFF4);
			case 2 -> argb(alpha, 0xD4BEFF);
			default -> argb(alpha, 0xFFE09A);
		};
	}

	private static int argb(int alpha, int rgb) {
		return (Mth.clamp(alpha, 0, 255) << 24) | (rgb & 0xFFFFFF);
	}
}
