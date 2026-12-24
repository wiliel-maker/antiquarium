package com.wiliel.antiquarium;

import com.wiliel.antiquarium.block.DigSiteBlock;
import com.wiliel.antiquarium.block.DisplayCaseBlock;
import com.wiliel.antiquarium.block.RestorationTableBlock;
import com.wiliel.antiquarium.block.SiteCoreBlock;
import com.wiliel.antiquarium.worldgen.SiteKind;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
	public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Antiquarium.MOD_ID);

	public static final DeferredBlock<Block> DIG_SITE = BLOCKS.registerBlock("dig_site", DigSiteBlock::new,
		() -> BlockBehaviour.Properties.of().mapColor(MapColor.DIRT).strength(0.5f).sound(SoundType.GRAVEL).noOcclusion());

	public static final DeferredBlock<Block> DISPLAY_CASE = BLOCKS.registerBlock("display_case", DisplayCaseBlock::new,
		() -> BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).strength(0.4f).sound(SoundType.GLASS)
			.noOcclusion().lightLevel(state -> 7));

	public static final DeferredBlock<Block> CURATOR_DESK = BLOCKS.registerBlock("curator_desk", Block::new,
		() -> BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0f).sound(SoundType.WOOD).noOcclusion());

	public static final DeferredBlock<Block> RESTORATION_TABLE = BLOCKS.registerBlock("restoration_table", RestorationTableBlock::new,
		() -> BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0f).sound(SoundType.WOOD).noOcclusion());

	public static final DeferredBlock<SiteCoreBlock> BURIAL_CORE = registerCore(SiteKind.BARROW, MapColor.STONE);
	public static final DeferredBlock<SiteCoreBlock> SUN_CORE = registerCore(SiteKind.SUN, MapColor.SAND);
	public static final DeferredBlock<SiteCoreBlock> TIDE_CORE = registerCore(SiteKind.TIDE, MapColor.WATER);
	public static final DeferredBlock<SiteCoreBlock> JADE_CORE = registerCore(SiteKind.JADE, MapColor.PLANT);
	public static final DeferredBlock<SiteCoreBlock> FROST_CORE = registerCore(SiteKind.FROST, MapColor.ICE);
	public static final DeferredBlock<SiteCoreBlock> EMBER_CORE = registerCore(SiteKind.EMBER, MapColor.NETHER);
	public static final DeferredBlock<SiteCoreBlock> VOID_CORE = registerCore(SiteKind.VOID, MapColor.COLOR_BLACK);

	private ModBlocks() {
	}

	private static DeferredBlock<SiteCoreBlock> registerCore(SiteKind kind, MapColor color) {
		return BLOCKS.registerBlock(kind.coreBlockId(), props -> new SiteCoreBlock(props, kind),
			() -> BlockBehaviour.Properties.of().mapColor(color).strength(1.5f).sound(SoundType.STONE)
				.lightLevel(state -> state.getValue(SiteCoreBlock.READY) ? 9 : 2));
	}

	/** Блок-ядро для типа сооружения. */
	public static Block core(SiteKind kind) {
		return switch (kind) {
			case BARROW -> BURIAL_CORE.get();
			case SUN -> SUN_CORE.get();
			case TIDE -> TIDE_CORE.get();
			case JADE -> JADE_CORE.get();
			case FROST -> FROST_CORE.get();
			case EMBER -> EMBER_CORE.get();
			case VOID -> VOID_CORE.get();
		};
	}

	public static void register(IEventBus eventBus) {
		BLOCKS.register(eventBus);
	}
}
