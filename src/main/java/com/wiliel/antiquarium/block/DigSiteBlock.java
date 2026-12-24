package com.wiliel.antiquarium.block;

import com.wiliel.antiquarium.ModItems;
import com.wiliel.antiquarium.artifact.ArtifactKind;
import com.wiliel.antiquarium.block.entity.SiteCoreBlockEntity;
import com.wiliel.antiquarium.journal.JournalHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Осадочный пласт с находкой. Слои снимаются лопаткой (бронзовая снимает два
 * слоя, дождь размягчает верхний), затем находку вычищают кистью (алмазная
 * справляется за 3 мазка вместо 4; снег замедляет кисть). Первое касание
 * пласта открывает храм для дневника и очков.
 */
public class DigSiteBlock extends Block {
	public static final IntegerProperty LAYER = IntegerProperty.create("layer", 0, 3);
	public static final BooleanProperty SEALED = BooleanProperty.create("sealed");
	public static final IntegerProperty BRUSH = IntegerProperty.create("brush", 0, 3);

	public DigSiteBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(LAYER, 3).setValue(SEALED, false).setValue(BRUSH, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LAYER, SEALED, BRUSH);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		if (state.getValue(SEALED)) {
			return brushFind(stack, state, level, pos, player);
		}
		return digLayer(stack, state, level, pos, player);
	}

	/** Погода над пластом: дождь размягчает грунт, снег затрудняет кисть. */
	public static Biome.Precipitation weatherAt(Level level, BlockPos pos) {
		if (!level.isRaining() || !level.canSeeSky(pos.above())) {
			return Biome.Precipitation.NONE;
		}
		return level.precipitationAt(pos.above());
	}

	private InteractionResult digLayer(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player) {
		if (ModItems.isTrowel(stack)) {
			if (!level.isClientSide()) {
				discoverFor(player, level, pos);
				int layer = state.getValue(LAYER);
				if (layer > 0) {
					int power = ModItems.trowelPower(stack);
					if (weatherAt(level, pos) == Biome.Precipitation.RAIN) {
						power += 1; // дождь размягчает верхний слой
					}
					int next = Math.max(0, layer - power);
					level.setBlock(pos, state.setValue(LAYER, next), 3);
					level.playSound(null, pos, SoundEvents.SUSPICIOUS_GRAVEL_BREAK, SoundSource.BLOCKS, 0.8f, 1.1f);
					dropDebris(level, pos);
					stack.hurtAndBreak(1, player, InteractionHand.MAIN_HAND);
				} else {
					level.setBlock(pos, state.setValue(SEALED, true).setValue(BRUSH, 0), 3);
					level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 0.7f, 0.8f);
				}
			} else {
				dust(level, pos, ParticleTypes.ASH, 12);
			}
			return InteractionResult.SUCCESS;
		}

		if (!level.isClientSide()) {
			player.sendSystemMessage(Component.translatable("message.antiquarium.need_trowel"));
		}
		return InteractionResult.SUCCESS;
	}

	private InteractionResult brushFind(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player) {
		if (!ModItems.isBrush(stack)) {
			if (!level.isClientSide()) {
				player.sendSystemMessage(Component.translatable("message.antiquarium.need_brush"));
			}
			return InteractionResult.CONSUME;
		}

		if (!level.isClientSide()) {
			discoverFor(player, level, pos);
			// Снегопад: кисть идёт медленнее — часть мазков пропускается.
			if (weatherAt(level, pos) == Biome.Precipitation.SNOW && level.getRandom().nextBoolean()) {
				dust(level, pos, ParticleTypes.SNOWFLAKE, 6);
				level.playSound(null, pos, SoundEvents.BRUSH_GRAVEL, SoundSource.BLOCKS, 0.45f, 0.8f);
				return InteractionResult.SUCCESS;
			}
			int brush = state.getValue(BRUSH);
			int need = ModItems.brushCompleteAt(stack);
			if (brush < need) {
				level.setBlock(pos, state.setValue(BRUSH, brush + 1), 3);
				level.playSound(null, pos, SoundEvents.BRUSH_GRAVEL, SoundSource.BLOCKS, 1.0f, 1.0f);
				stack.hurtAndBreak(1, player, InteractionHand.MAIN_HAND);
			} else {
				ArtifactKind kind = ArtifactKind.roll(level.getRandom());
				revealFx(level, pos);
				Block.popResource(level, pos, ModItems.artifactStack(kind, "dig_site"));
				level.removeBlock(pos, false);
				level.playSound(null, pos, SoundEvents.BRUSH_GRAVEL_COMPLETED, SoundSource.BLOCKS, 1.0f, 1.0f);
				level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.0f, 0.75f);
				level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0f, 0.9f);
				level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.65f, 1.35f);
				// Если пласт принадлежит храму — сообщаем прогресс, вклад и обновляем ядро.
				BlockPos corePos = SiteCoreBlock.findNearbyCore(level, pos);
				if (corePos != null) {
					int total = SiteCoreBlockEntity.totalDigSites(level, corePos);
					int left = SiteCoreBlockEntity.remainingDigSites(level, corePos);
					int mine = 0;
					if (level.getBlockEntity(corePos) instanceof SiteCoreBlockEntity core) {
						if (player instanceof ServerPlayer serverPlayer) {
							core.recordContribution(serverPlayer);
							mine = core.contributionCount(serverPlayer.getUUID());
						}
						core.refreshReady(level, corePos, level.getBlockState(corePos),
							player instanceof ServerPlayer sp ? sp : null);
					}
					player.sendOverlayMessage(Component.translatable("message.antiquarium.mound_progress",
						total - left, total, mine));
					// В пластах храма иногда попадаются обрывки страниц-подсказок.
					if (level.getRandom().nextFloat() < 0.35f) {
						Block.popResource(level, pos, ModItems.hintFragment(1 + level.getRandom().nextInt(3)));
					}
				}
			}
		} else {
			dust(level, pos, ParticleTypes.WHITE_ASH, 12);
		}
		return InteractionResult.SUCCESS;
	}

	private static void discoverFor(Player player, Level level, BlockPos pos) {
		if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
			BlockPos nearCore = SiteCoreBlock.findNearbyCore(level, pos);
			if (nearCore != null) {
				JournalHelper.discoverCore(serverLevel, nearCore, serverPlayer);
			}
		}
	}

	private void dropDebris(Level level, BlockPos pos) {
		RandomSource random = level.getRandom();
		int roll = random.nextInt(100);
		ItemStack drop;
		if (roll < 25) {
			drop = new ItemStack(Items.GRAVEL);
		} else if (roll < 45) {
			drop = new ItemStack(Items.BONE_MEAL);
		} else if (roll < 60) {
			drop = new ItemStack(Items.CLAY_BALL);
		} else if (roll < 85) {
			drop = randomFragment(random);
		} else {
			drop = ItemStack.EMPTY;
		}
		if (!drop.isEmpty()) {
			Block.popResource(level, pos, drop);
		}
	}

	private static ItemStack randomFragment(RandomSource random) {
		return switch (random.nextInt(4)) {
			case 0 -> new ItemStack(ModItems.POTTERY_SHARD.get());
			case 1 -> new ItemStack(ModItems.BONE_FRAGMENT.get());
			case 2 -> new ItemStack(ModItems.METAL_FRAGMENT.get());
			default -> new ItemStack(ModItems.GLASS_SHARD.get());
		};
	}

	private static void dust(Level level, BlockPos pos, SimpleParticleType particle, int count) {
		RandomSource random = level.getRandom();
		for (int i = 0; i < count; i++) {
			double x = pos.getX() + 0.2 + random.nextDouble() * 0.6;
			double y = pos.getY() + 0.2 + random.nextDouble() * 0.8;
			double z = pos.getZ() + 0.2 + random.nextDouble() * 0.6;
			level.addParticle(particle, x, y, z,
				(random.nextDouble() - 0.5) * 0.02, 0.02 + random.nextDouble() * 0.03,
				(random.nextDouble() - 0.5) * 0.02);
		}
	}

	/** Торжественная пылевая вспышка находки: видна всем игрокам рядом с раскопом. */
	private static void revealFx(Level level, BlockPos pos) {
		if (!(level instanceof ServerLevel serverLevel)) {
			return;
		}
		double cx = pos.getX() + 0.5;
		double cy = pos.getY() + 0.65;
		double cz = pos.getZ() + 0.5;
		serverLevel.sendParticles(ParticleTypes.WHITE_ASH, cx, cy + 0.10, cz, 26, 0.42, 0.18, 0.42, 0.02);
		serverLevel.sendParticles(ParticleTypes.ASH, cx, cy + 0.15, cz, 18, 0.36, 0.20, 0.36, 0.02);
	}
}
