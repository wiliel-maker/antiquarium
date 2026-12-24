package com.wiliel.antiquarium.client;

import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.phys.AABB;

public class DisplayCaseRenderState extends BlockEntityRenderState {
	public final ItemStackRenderState item = new ItemStackRenderState();
	/** Габариты модели трофея в локальных координатах (с учётом display-трансформа FIXED). */
	public AABB itemBounds = new AABB(0, 0, 0, 0, 0, 0);
	public float time;
	public String itemId = "";
	public int rank;
	public float revealStart = -10_000f;
}
