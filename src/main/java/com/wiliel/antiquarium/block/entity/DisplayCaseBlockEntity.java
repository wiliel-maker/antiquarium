package com.wiliel.antiquarium.block.entity;

import com.wiliel.antiquarium.ModBlockEntities;
import com.wiliel.antiquarium.museum.MuseumData;
import com.wiliel.antiquarium.museum.MuseumFame;
import com.wiliel.antiquarium.museum.MuseumHelper;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Витрина музея: хранит один трофей, помнит владельца (первого, кто её занял)
 * и периодически привлекает посетителей — частицы, звон и +1 к славе музея.
 */
public class DisplayCaseBlockEntity extends BlockEntity {
	private ItemStack display = ItemStack.EMPTY;
	@Nullable
	private UUID owner;
	private int tickCounter;

	public DisplayCaseBlockEntity(BlockPos pos, BlockState blockState) {
		super(ModBlockEntities.DISPLAY_CASE.get(), pos, blockState);
	}

	public ItemStack getDisplay() {
		return display;
	}

	public void setDisplay(ItemStack stack) {
		display = stack;
		setChanged();
		if (level != null) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
		}
	}

	public ItemStack removeDisplay() {
		ItemStack removed = display;
		display = ItemStack.EMPTY;
		setChanged();
		if (level != null) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
		}
		return removed;
	}

	@Nullable
	public UUID getOwner() {
		return owner;
	}

	public void setOwnerIfAbsent(UUID playerId) {
		if (owner == null) {
			owner = playerId;
			setChanged();
		}
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, DisplayCaseBlockEntity blockEntity) {
		if (++blockEntity.tickCounter % 60 != 0) {
			return;
		}
		if (blockEntity.display.isEmpty() || !(level instanceof ServerLevel serverLevel)) {
			return;
		}
		RandomSource random = serverLevel.getRandom();
		if (random.nextInt(4) != 0) {
			return;
		}
		double cx = pos.getX() + 0.5;
		double cy = pos.getY() + 1.0;
		double cz = pos.getZ() + 0.5;
		serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, cx, cy, cz, 4, 0.4, 0.3, 0.4, 0.0);
		serverLevel.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.35f,
			1.35f + random.nextFloat() * 0.35f);
		UUID ownerId = blockEntity.owner;
		if (ownerId != null) {
			MuseumHelper.addVisitorFame(serverLevel, ownerId, 1);
			MuseumData data = MuseumData.get(serverLevel);
			int fameLevel = MuseumFame.levelFor(data.player(ownerId).totalFame());
			if (fameLevel >= 2 && random.nextBoolean()) {
				serverLevel.sendParticles(ParticleTypes.ENCHANT, cx, cy + 0.1, cz, 4, 0.35, 0.25, 0.35, 0.02);
			}
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		if (!display.isEmpty()) {
			output.store("display", ItemStack.CODEC, display);
		}
		output.store("owner", com.mojang.serialization.Codec.STRING, owner == null ? "" : owner.toString());
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		display = input.read("display", ItemStack.CODEC).orElse(ItemStack.EMPTY);
		String ownerText = input.read("owner", com.mojang.serialization.Codec.STRING).orElse("");
		try {
			owner = ownerText.isEmpty() ? null : UUID.fromString(ownerText);
		} catch (IllegalArgumentException error) {
			owner = null;
		}
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveCustomOnly(registries);
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}
}
