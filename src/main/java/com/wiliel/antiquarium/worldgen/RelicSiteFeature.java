package com.wiliel.antiquarium.worldgen;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wiliel.antiquarium.ModBlocks;
import com.wiliel.antiquarium.block.DigSiteBlock;
import com.wiliel.antiquarium.journal.SiteIndex;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/**
 * Погребённый реликварий (храм): полноценная подземная структура-шаблон
 * (data/antiquarium/structure/<kind>.json, ≥200 блоков, спроектирована под
 * биом), внутри которой в центре стоит ядро и осадочные пласты раскопок.
 * Шаблоны спроектированы SubQ Savant 1.4 Free и проверены на логику и
 * сочетания блоков (см. tools/validate_resources.py, SelfTest).
 */
public record RelicSiteFeature(SiteKind kind) implements Feature {
	public static final MapCodec<RelicSiteFeature> CODEC = RecordCodecBuilder.mapCodec(instance ->
		instance.group(SiteKind.CODEC.fieldOf("kind").forGetter(RelicSiteFeature::kind))
			.apply(instance, RelicSiteFeature::new));

	@Override
	public MapCodec<RelicSiteFeature> codec() {
		return CODEC;
	}

	@Override
	public boolean place(WorldGenLevel level, ChunkGenerator chunkGenerator, RandomSource random, BlockPos origin) {
		float chance = SiteProfiles.generationChance(kind);
		if (chance < 1.0f && random.nextFloat() > chance) {
			return false;
		}
		// Случайный размер: small 60%, medium 30%, large 10%.
		return placeVariant(level, random, origin, TempleStructures.Variant.roll(random));
	}

	/** Постановка храма заданного размера (используется также SelfTest для проверки всех вариантов). */
	public boolean placeVariant(WorldGenLevel level, RandomSource random, BlockPos origin, TempleStructures.Variant variant) {
		// Проверяем центральный объём 5×4×5 (камера с ядром): он должен лежать в подходящей породе.
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				for (int dy = -1; dy <= 2; dy++) {
					BlockPos check = origin.offset(dx, dy, dz);
					if (!isHost(level.getBlockState(check), kind)) {
						return false;
					}
				}
			}
		}
		TempleStructures.Template template = TempleStructures.get(kind, variant);
		for (int ly = 0; ly < template.height(); ly++) {
			for (int z = 0; z < template.length(); z++) {
				for (int x = 0; x < template.width(); x++) {
					char c = template.cell(x, ly, z);
					BlockPos pos = origin.offset(x - template.anchorX(), ly - template.anchorY(), z - template.anchorZ());
					if (c == '.' || c == 'R') {
						if (!level.getBlockState(pos).isAir()) {
							level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
						}
						continue;
					}
					// Руины: часть внешних и внутренних стен не ставится — остаётся порода окружения.
					// Внутренние стены (класс 2) повреждаются реже внешних (класс 1), глубокий массив (3) цел.
					byte damageClass = template.damageClassAt(x, ly, z);
					if (damageClass == 1 && random.nextFloat() < template.outerChance()) {
						continue;
					}
					if (damageClass == 2 && random.nextFloat() < template.innerChance()) {
						continue;
					}
					level.setBlock(pos, template.stateAt(x, ly, z), 2);
				}
			}
		}

		// В центре — ядро и пласты раскопок по форме из профиля.
		BlockState core = ModBlocks.core(kind).defaultBlockState();
		BlockState dig = ModBlocks.DIG_SITE.get().defaultBlockState().setValue(DigSiteBlock.LAYER, 1);
		level.setBlock(origin, core, 2);
		for (BlockPos offset : SiteProfiles.offsets(kind)) {
			level.setBlock(origin.offset(offset), dig, 2);
		}
		ServerLevel serverLevel = level instanceof ServerLevel direct ? direct
			: level instanceof WorldGenRegion region ? region.getLevel() : null;
		if (serverLevel != null) {
			SiteIndex.add(serverLevel, origin.immutable(), kind);
		}
		return true;
	}

	private static boolean isStone(BlockState state) {
		return state.is(BlockTags.STONE_ORE_REPLACEABLES) || state.is(BlockTags.DEEPSLATE_ORE_REPLACEABLES);
	}

	public static boolean isHost(BlockState state, SiteKind kind) {
		return switch (kind) {
			case BARROW, JADE -> isStone(state);
			case SUN -> isStone(state) || state.is(Blocks.SANDSTONE) || state.is(Blocks.RED_SANDSTONE)
				|| state.is(Blocks.SAND) || state.is(Blocks.RED_SAND);
			case TIDE -> isStone(state) || state.is(Blocks.SAND) || state.is(Blocks.GRAVEL)
				|| state.is(Blocks.CLAY) || state.is(Blocks.SANDSTONE) || state.is(Blocks.DIRT);
			case FROST -> isStone(state) || state.is(Blocks.PACKED_ICE) || state.is(Blocks.BLUE_ICE)
				|| state.is(Blocks.ICE) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.DIRT) || state.is(Blocks.GRAVEL);
			case EMBER -> state.is(Blocks.NETHERRACK) || state.is(Blocks.BASALT) || state.is(Blocks.BLACKSTONE)
				|| state.is(Blocks.SOUL_SAND) || state.is(Blocks.SOUL_SOIL) || state.is(Blocks.GRAVEL)
				|| state.is(Blocks.MAGMA_BLOCK);
			case VOID -> state.is(Blocks.END_STONE);
		};
	}

	/** Блок-рубашка, которым заменяется объём 5×4×5 (по умолчанию — из профиля храма). */
	public static Block shellBlock(SiteKind kind) {
		return SiteProfiles.shellBlock(kind);
	}
}
