package com.wiliel.antiquarium.block;

import com.wiliel.antiquarium.ModBlockEntities;
import com.wiliel.antiquarium.ModBlocks;
import com.wiliel.antiquarium.ModItems;
import com.wiliel.antiquarium.block.entity.SiteCoreBlockEntity;
import com.wiliel.antiquarium.journal.JournalHelper;
import com.wiliel.antiquarium.journal.SiteIndex;
import com.wiliel.antiquarium.worldgen.SiteKind;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Реликварий храма. Пока очищено не больше 80% пластов, камера запечатана;
 * после порога она открывается и отдаёт реликвию своего типа сооружения.
 */
public class SiteCoreBlock extends BaseEntityBlock {
	public static final BooleanProperty READY = BooleanProperty.create("ready");
	private final SiteKind kind;

	public SiteCoreBlock(Properties properties, SiteKind kind) {
		super(properties);
		this.kind = kind;
		registerDefaultState(stateDefinition.any().setValue(READY, false));
	}

	public SiteKind kind() {
		return kind;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
		builder.add(READY);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new SiteCoreBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (level.isClientSide() || type != ModBlockEntities.SITE_CORE.get()) {
			return null;
		}
		return (lvl, pos, st, be) -> SiteCoreBlockEntity.serverTick(lvl, pos, st, (SiteCoreBlockEntity) be);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		return openCore(state, level, pos, player);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		return openCore(state, level, pos, player);
	}

	private InteractionResult openCore(BlockState state, Level level, BlockPos pos, Player player) {
		if (!state.getValue(READY)) {
			if (!level.isClientSide()) {
				// На случай, если тикер ещё не успел обновить состояние.
				if (level.getBlockEntity(pos) instanceof SiteCoreBlockEntity core) {
					core.refreshReady(level, pos, state, player instanceof net.minecraft.server.level.ServerPlayer serverPlayer ? serverPlayer : null);
				}
				int remaining = SiteCoreBlockEntity.remainingDigSites(level, pos);
				player.sendOverlayMessage(Component.translatable("message.antiquarium.core_locked", remaining));
			}
			return InteractionResult.SUCCESS;
		}
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (!(player instanceof ServerPlayer serverPlayer) || !(level.getBlockEntity(pos) instanceof SiteCoreBlockEntity core)) {
			return InteractionResult.SUCCESS;
		}
		ItemStack inHand = player.getMainHandItem();
		String tool = ModItems.toolKey(inHand);
		if (inHand.isEmpty() && player.getOffhandItem().isEmpty()) {
			// Осмотр печати: показать порядок инструментов.
			if (!core.isTrialActive()) {
				core.startTrial(randomTrial(level.getRandom()));
			}
			revealSequence(serverPlayer, core.trialSequence(), core.trialStep());
			return InteractionResult.SUCCESS;
		}
		if (tool == null) {
			serverPlayer.sendOverlayMessage(Component.translatable("message.antiquarium.trial_use_tools"));
			return InteractionResult.SUCCESS;
		}
		if (!core.isTrialActive()) {
			// Первое касание инструментом запускает испытание и показывает узор.
			core.startTrial(randomTrial(level.getRandom()));
			revealSequence(serverPlayer, core.trialSequence(), 0);
			return InteractionResult.SUCCESS;
		}
		int result = core.submitTrial(tool);
		if (result == 1) {
			serverPlayer.sendOverlayMessage(Component.translatable("message.antiquarium.trial_progress",
				core.trialStep(), SiteCoreBlockEntity.TRIAL_LENGTH));
			level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.9f,
				0.8f + 0.12f * core.trialStep());
			return InteractionResult.SUCCESS;
		}
		if (result == 0) {
			// Ошибка: облако пыли, звук и сброс последовательности.
			level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.9f, 0.7f);
			level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.BLOCKS, 0.8f, 0.6f);
			if (level instanceof ServerLevel serverLevel) {
				serverLevel.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5,
					26, 0.45, 0.35, 0.45, 0.04);
				serverLevel.sendParticles(ParticleTypes.ASH, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
					18, 0.5, 0.25, 0.5, 0.03);
			}
			serverPlayer.sendOverlayMessage(Component.translatable("message.antiquarium.trial_failed"));
			serverPlayer.sendSystemMessage(Component.translatable("message.antiquarium.trial_failed"));
			return InteractionResult.SUCCESS;
		}
		// result == 2: печать пройдена — вскрываем камеру.
		RandomSource random = level.getRandom();
		Block.popResource(level, pos, ModItems.artifactStack(kind.reward(), "temple:" + kind.id()));
		for (int i = 0; i < 4; i++) {
			Block.popResource(level, pos, new ItemStack(randomFragment(random)));
		}
		// Внутри храма всегда лежит часть страницы-подсказки следующего уровня и карта раскопок.
		Block.popResource(level, pos, ModItems.hintFragment(4 + random.nextInt(2)));
		Block.popResource(level, pos, new ItemStack(ModItems.DIG_MAP.get()));
		level.playSound(null, pos, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.BLOCKS, 1.0f, 1.0f);
		level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0f, 0.8f);
		level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.0f, 0.55f);
		if (level instanceof ServerLevel serverLevel) {
			serverLevel.sendParticles(ParticleTypes.WHITE_ASH,
				pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 28, 0.5, 0.25, 0.5, 0.025);
			SiteIndex.remove(serverLevel, pos);
		}
		JournalHelper.markOpened(serverPlayer, kind);
		level.removeBlock(pos, false);
		return InteractionResult.SUCCESS;
	}

	/** Случайный узор печати: 4 инструмента без повторов подряд. */
	public static String randomTrial(RandomSource random) {
		StringBuilder builder = new StringBuilder();
		String previous = "";
		for (int i = 0; i < SiteCoreBlockEntity.TRIAL_LENGTH; i++) {
			String pick = previous;
			int guard = 0;
			while (pick.equals(previous) && guard++ < 8) {
				pick = SiteCoreBlockEntity.TRIAL_TOOLS[random.nextInt(SiteCoreBlockEntity.TRIAL_TOOLS.length)];
			}
			if (i > 0) {
				builder.append(',');
			}
			builder.append(pick);
			previous = pick;
		}
		return builder.toString();
	}

	public static Component sequenceComponent(String sequence) {
		net.minecraft.network.chat.MutableComponent result = Component.empty();
		String[] parts = sequence.split(",");
		for (int i = 0; i < parts.length; i++) {
			if (i > 0) {
				result.append(" · ");
			}
			result.append(Component.translatable(toolItemKey(parts[i])));
		}
		return result;
	}

	public static String toolItemKey(String symbol) {
		return "item.antiquarium." + (symbol.equals("probe") ? "field_probe" : symbol);
	}

	private static void revealSequence(ServerPlayer player, String sequence, int step) {
		Component seq = sequenceComponent(sequence);
		if (step > 0 && step < SiteCoreBlockEntity.TRIAL_LENGTH) {
			player.sendOverlayMessage(Component.translatable("message.antiquarium.trial_sequence_progress", seq, step));
		} else {
			player.sendOverlayMessage(Component.translatable("message.antiquarium.trial_sequence", seq));
		}
		player.sendSystemMessage(Component.translatable("message.antiquarium.trial_sequence_chat", seq));
	}

	private static Item randomFragment(RandomSource random) {
		return switch (random.nextInt(4)) {
			case 0 -> ModItems.POTTERY_SHARD.get();
			case 1 -> ModItems.BONE_FRAGMENT.get();
			case 2 -> ModItems.METAL_FRAGMENT.get();
			default -> ModItems.GLASS_SHARD.get();
		};
	}

	@Override
	protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
		SiteIndex.remove(level, pos);
		super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
	}

	/** Подсказка соседнему пласту: найти ядро храма рядом для сообщения о прогрессе. */
	public static BlockPos findNearbyCore(Level level, BlockPos pos) {
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				for (int dy = -1; dy <= 2; dy++) {
					BlockPos candidate = pos.offset(dx, dy, dz);
					if (level.getBlockState(candidate).getBlock() instanceof SiteCoreBlock) {
						return candidate;
					}
				}
			}
		}
		return null;
	}
}
