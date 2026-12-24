package com.wiliel.antiquarium.block;

import com.wiliel.antiquarium.ModBlockEntities;
import com.wiliel.antiquarium.artifact.ArtifactItem;
import com.wiliel.antiquarium.artifact.ArtifactKind;
import com.wiliel.antiquarium.artifact.ArtifactQuality;
import com.wiliel.antiquarium.block.entity.DisplayCaseBlockEntity;
import com.wiliel.antiquarium.museum.MuseumHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Витрина музея: хранит один трофей и медленно вращает его над пьедесталом.
 * Проклятый трофей можно очистить аметистом или золотым слитком прямо в витрине.
 */
public class DisplayCaseBlock extends BaseEntityBlock {
	public static final BooleanProperty OCCUPIED = BooleanProperty.create("occupied");

	public DisplayCaseBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(OCCUPIED, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
		builder.add(OCCUPIED);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new DisplayCaseBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (level.isClientSide() || type != ModBlockEntities.DISPLAY_CASE.get()) {
			return null;
		}
		return (lvl, pos, st, be) -> DisplayCaseBlockEntity.serverTick(lvl, pos, st, (DisplayCaseBlockEntity) be);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		if (stack.isEmpty()) {
			// пустая рука: пусть ваниль вызовет useWithoutItem и заберёт трофей
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}
		if (!(level.getBlockEntity(pos) instanceof DisplayCaseBlockEntity displayCase)) {
			return InteractionResult.PASS;
		}
		// Очищение проклятого трофея аметистом или золотом.
		if (!displayCase.getDisplay().isEmpty()
				&& (stack.is(Items.AMETHYST_SHARD) || stack.is(Items.GOLD_INGOT))
				&& ArtifactQuality.isCursed(displayCase.getDisplay())) {
			if (!level.isClientSide()) {
				ItemStack shown = displayCase.getDisplay();
				ArtifactKind kind = MuseumHelper.kindOf(shown);
				if (kind != null) {
					int oldValue = ArtifactQuality.value(shown, kind);
					ItemStack cleansed = shown.copy();
					ArtifactQuality.applyState(cleansed, ArtifactQuality.NORMAL);
					int newValue = ArtifactQuality.value(cleansed, kind);
					displayCase.setDisplay(cleansed);
					if (level instanceof ServerLevel serverLevel) {
						MuseumHelper.onDisplayRevalued(serverLevel, displayCase.getOwner(), kind, oldValue, newValue);
						serverLevel.sendParticles(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
							16, 0.3, 0.3, 0.3, 0.04);
						serverLevel.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0f, 1.4f);
					}
					if (!player.isCreative()) {
						stack.shrink(1);
					}
					player.sendOverlayMessage(Component.translatable("message.antiquarium.curse_cleansed"));
				}
			}
			return InteractionResult.SUCCESS;
		}
		if (!(stack.getItem() instanceof ArtifactItem)) {
			return InteractionResult.PASS;
		}
		if (displayCase.getDisplay().isEmpty()) {
			if (!level.isClientSide()) {
				ItemStack shown = stack.copyWithCount(1);
				if (player instanceof ServerPlayer serverPlayer) {
					displayCase.setOwnerIfAbsent(serverPlayer.getUUID());
				}
				displayCase.setDisplay(shown);
				level.setBlock(pos, state.setValue(OCCUPIED, true), 3);
				if (level instanceof ServerLevel serverLevel) {
					MuseumHelper.onDisplayAdded(serverLevel, displayCase.getOwner(), shown,
						player instanceof ServerPlayer sp ? sp : null);
				}
				stack.shrink(1);
				level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_PLACE, SoundSource.BLOCKS, 0.8f, 1.2f);
				level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.85f, 1.15f);
			}
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.PASS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.getBlockEntity(pos) instanceof DisplayCaseBlockEntity displayCase && !displayCase.getDisplay().isEmpty()) {
			if (!level.isClientSide()) {
				ItemStack display = displayCase.removeDisplay();
				if (level instanceof ServerLevel serverLevel) {
					MuseumHelper.onDisplayRemoved(serverLevel, displayCase.getOwner(), display);
				}
				if (!player.getInventory().add(display)) {
					net.minecraft.world.level.block.Block.popResource(level, pos, display);
				}
				level.setBlock(pos, state.setValue(OCCUPIED, false), 3);
				level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.8f, 1.0f);
			}
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.PASS;
	}

	@Override
	protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
		if (level.getBlockEntity(pos) instanceof DisplayCaseBlockEntity displayCase && !displayCase.getDisplay().isEmpty()) {
			MuseumHelper.onDisplayRemoved(level, displayCase.getOwner(), displayCase.getDisplay());
			net.minecraft.world.level.block.Block.popResource(level, pos, displayCase.getDisplay());
		}
		super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
	}
}
