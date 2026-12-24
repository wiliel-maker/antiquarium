package com.wiliel.antiquarium.dev;

import com.wiliel.antiquarium.Antiquarium;
import com.wiliel.antiquarium.ModBlocks;
import com.wiliel.antiquarium.ModDataComponents;
import com.wiliel.antiquarium.ModItems;
import com.wiliel.antiquarium.ModVillagers;
import com.wiliel.antiquarium.artifact.ArtifactItem;
import com.wiliel.antiquarium.artifact.ArtifactKind;
import com.wiliel.antiquarium.artifact.ArtifactQuality;
import com.wiliel.antiquarium.artifact.RelicSets;
import com.wiliel.antiquarium.block.DigSiteBlock;
import com.wiliel.antiquarium.block.SiteCoreBlock;
import com.wiliel.antiquarium.block.entity.DisplayCaseBlockEntity;
import com.wiliel.antiquarium.block.entity.SiteCoreBlockEntity;
import com.wiliel.antiquarium.item.FieldProbeItem;
import com.wiliel.antiquarium.journal.JournalData;
import com.wiliel.antiquarium.journal.JournalHelper;
import com.wiliel.antiquarium.journal.SiteIndex;
import com.wiliel.antiquarium.museum.MuseumData;
import com.wiliel.antiquarium.museum.MuseumFame;
import com.wiliel.antiquarium.museum.MuseumHelper;
import com.wiliel.antiquarium.museum.MuseumSyncPayload;
import com.wiliel.antiquarium.restoration.RestorationHelper;
import com.wiliel.antiquarium.restoration.RestorationRecipes;
import com.wiliel.antiquarium.worldgen.RelicSiteFeature;
import com.wiliel.antiquarium.worldgen.SiteKind;
import com.wiliel.antiquarium.worldgen.SiteProfiles;
import com.wiliel.antiquarium.worldgen.SiteShapes;
import com.wiliel.antiquarium.worldgen.TempleStructures;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

/**
 * Серверный смоук-тест механик через настоящий конвейер взаимодействия.
 * Запускается только с -Dantiquarium.selftest=1 и сам гасит сервер.
 */
public final class SelfTest {
	private static int checks;
	private static int failures;
	private static int skipped;

	private SelfTest() {
	}

	public static void onServerStarted(MinecraftServer server) {
		ServerLevel level = server.overworld();
		try {
			level.setRainLevel(0f);
			level.setThunderLevel(0f);
			excavation(level);
			tierToolsAndWeather(level);
			displayCase(level);
			siteCore(level);
			siteFeatures(level);
			profilesAndShapes();
			journalAndHints(level);
			museumAndQuality(level);
			relicSets();
			restoration(level);
			georadarAndMap(level);
			coop(level);
			villagerTrades(level);
			advancements(server);
			curiosTags();
			curiosEquip(level);
			bonuses();
		} catch (Throwable error) {
			failures++;
			Antiquarium.LOGGER.error("SELFTEST: сценарий упал", error);
		}
		Antiquarium.LOGGER.info("ANTIQUARIUM SELFTEST: проверок {}, провалов {}, пропусков {}", checks, failures, skipped);
		server.halt(false);
	}

	private static void check(boolean condition, String name) {
		checks++;
		if (condition) {
			Antiquarium.LOGGER.info("SELFTEST OK: {}", name);
		} else {
			failures++;
			Antiquarium.LOGGER.error("SELFTEST FAIL: {}", name);
		}
	}

	private static void skip(String name) {
		skipped++;
		Antiquarium.LOGGER.info("SELFTEST SKIP: {}", name);
	}

	private static boolean useOn(FakePlayer player, ServerLevel level, BlockPos pos, ItemStack stack) {
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
		player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
		return true;
	}

	private static ItemStack toolStack(String symbol) {
		return switch (symbol) {
			case "brush" -> new ItemStack(ModItems.BRUSH.get());
			case "trowel" -> new ItemStack(ModItems.TROWEL.get());
			default -> new ItemStack(ModItems.FIELD_PROBE.get());
		};
	}

	private static void clearInventory(FakePlayer player) {
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			player.getInventory().setItem(i, ItemStack.EMPTY);
		}
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
	}

	private static void excavation(ServerLevel level) {
		FakePlayer player = FakePlayerFactory.getMinecraft(level);
		BlockPos pos = player.blockPosition().above(3);
		BlockState site = ModBlocks.DIG_SITE.get().defaultBlockState().setValue(DigSiteBlock.LAYER, 3);
		level.setBlock(pos, site, 3);

		ItemStack trowel = new ItemStack(ModItems.TROWEL.get());
		for (int expected = 2; expected >= 0; expected--) {
			useOn(player, level, pos, trowel);
			check(level.getBlockState(pos).getValue(DigSiteBlock.LAYER) == expected, "лопатка снимает слой до " + expected);
		}
		useOn(player, level, pos, trowel);
		check(level.getBlockState(pos).getValue(DigSiteBlock.SEALED), "после слоёв находка запечатана");

		ItemStack brush = new ItemStack(ModItems.BRUSH.get());
		for (int expected = 1; expected <= 3; expected++) {
			useOn(player, level, pos, brush);
			check(level.getBlockState(pos).getValue(DigSiteBlock.BRUSH) == expected, "кисть, мазок " + expected);
		}
		useOn(player, level, pos, brush);
		check(level.getBlockState(pos).isAir(), "после расчистки пласт исчез");
		boolean dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2.0))
			.stream().anyMatch(entity -> entity.getItem().getItem() instanceof ArtifactItem);
		check(dropped, "выпал трофей");
		// убираем выпавшие предметы, чтобы не мешали дальше
		level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3.0)).forEach(ItemEntity::discard);
	}

	private static void tierToolsAndWeather(ServerLevel level) {
		FakePlayer player = FakePlayerFactory.getMinecraft(level);
		BlockPos pos = player.blockPosition().offset(6, 30, 4);
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				level.setBlock(pos.offset(dx, 2, dz), Blocks.AIR.defaultBlockState(), 3);
			}
		}
		// Бронзовая лопатка снимает два слоя за раз
		level.setBlock(pos, ModBlocks.DIG_SITE.get().defaultBlockState().setValue(DigSiteBlock.LAYER, 3), 3);
		useOn(player, level, pos, new ItemStack(ModItems.BRONZE_TROWEL.get()));
		check(level.getBlockState(pos).getValue(DigSiteBlock.LAYER) == 1, "бронзовая лопатка снимает два слоя");
		useOn(player, level, pos, new ItemStack(ModItems.BRONZE_TROWEL.get()));
		useOn(player, level, pos, new ItemStack(ModItems.BRONZE_TROWEL.get()));
		check(level.getBlockState(pos).getValue(DigSiteBlock.SEALED), "бронзовая лопатка запечатывает пласт");
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);

		// Дождь размягчает верхний пласт (если биом тёплый и вообще бывает дождь)
		level.setRainLevel(1.0f);
		level.setThunderLevel(0.0f);
		int sx = player.getBlockX() + 6;
		int sz = player.getBlockZ() + 4;
		int sy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, sx, sz) + 1;
		BlockPos rainPos = new BlockPos(sx, sy, sz);
		Biome.Precipitation precip = DigSiteBlock.weatherAt(level, rainPos);
		if (precip == Biome.Precipitation.RAIN) {
			level.setBlock(rainPos, ModBlocks.DIG_SITE.get().defaultBlockState().setValue(DigSiteBlock.LAYER, 3), 3);
			useOn(player, level, rainPos, new ItemStack(ModItems.TROWEL.get()));
			check(level.getBlockState(rainPos).getValue(DigSiteBlock.LAYER) == 1,
				"дождь: обычная лопатка снимает два слоя");
			level.setBlock(rainPos, Blocks.AIR.defaultBlockState(), 3);
		} else {
			skip("дождь: биом в точке теста не даёт дождя (" + precip + ")");
		}
		level.setRainLevel(0f);

		// Алмазная кисть: 3 мазка вместо 4
		BlockPos brushPos = pos.above(2);
		level.setBlock(brushPos, ModBlocks.DIG_SITE.get().defaultBlockState()
			.setValue(DigSiteBlock.LAYER, 0).setValue(DigSiteBlock.SEALED, true).setValue(DigSiteBlock.BRUSH, 0), 3);
		ItemStack diamondBrush = new ItemStack(ModItems.DIAMOND_BRUSH.get());
		useOn(player, level, brushPos, diamondBrush);
		check(level.getBlockState(brushPos).getValue(DigSiteBlock.BRUSH) == 1, "алмазная кисть: мазок 1");
		useOn(player, level, brushPos, diamondBrush);
		check(level.getBlockState(brushPos).getValue(DigSiteBlock.BRUSH) == 2, "алмазная кисть: мазок 2");
		useOn(player, level, brushPos, diamondBrush);
		check(level.getBlockState(brushPos).isAir(), "алмазная кисть: после 3-го мазка пласт исчез");
		level.getEntitiesOfClass(ItemEntity.class, new AABB(brushPos).inflate(3.0)).forEach(ItemEntity::discard);

		// Стальной щуп: радиус 40
		check(((FieldProbeItem) ModItems.STEEL_PROBE.get()).radius() == 40.0, "стальной щуп: радиус 40");
		check(((FieldProbeItem) ModItems.FIELD_PROBE.get()).radius() == 24.0, "полевой щуп: радиус 24");
	}

	private static void displayCase(ServerLevel level) {
		FakePlayer player = FakePlayerFactory.getMinecraft(level);
		BlockPos pos = player.blockPosition().above(4);
		level.setBlock(pos, ModBlocks.DISPLAY_CASE.get().defaultBlockState(), 3);
		MuseumData.PlayerMuseum museum = MuseumData.get(level).player(player.getUUID());
		int valueBefore = museum.displayedValue();

		useOn(player, level, pos, new ItemStack(ModItems.artifact(ArtifactKind.GOLDEN_EGG)));
		boolean stored = level.getBlockEntity(pos) instanceof DisplayCaseBlockEntity displayCase
			&& !displayCase.getDisplay().isEmpty();
		check(stored, "витрина принимает трофей");
		check(museum.displayedValue() == valueBefore + ArtifactKind.GOLDEN_EGG.value(),
			"музей: витрина добавляет ценность трофея к славе");
		check(level.getBlockEntity(pos) instanceof DisplayCaseBlockEntity dc && player.getUUID().equals(dc.getOwner()),
			"музей: витрина запоминает владельца");

		useOn(player, level, pos, ItemStack.EMPTY);
		boolean returned = level.getBlockEntity(pos) instanceof DisplayCaseBlockEntity displayCase
			&& displayCase.getDisplay().isEmpty();
		check(returned, "витрина возвращает трофей");
		check(museum.displayedValue() == valueBefore, "музей: снятие трофея уменьшает славу");
		player.getInventory().clearContent();
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
	}

	private static void siteCore(ServerLevel level) {
		FakePlayer player = FakePlayerFactory.getMinecraft(level);
		clearInventory(player);
		ItemStack journal = new ItemStack(ModItems.EXPEDITION_JOURNAL.get());
		player.getInventory().setItem(20, journal);
		BlockPos corePos = player.blockPosition().above(10);
		for (BlockPos offset : SiteKind.BARROW.digOffsets()) {
			level.setBlock(corePos.offset(offset), Blocks.AIR.defaultBlockState(), 3);
		}
		level.setBlock(corePos, ModBlocks.BURIAL_CORE.get().defaultBlockState(), 3);
		for (BlockPos offset : SiteKind.BARROW.digOffsets()) {
			level.setBlock(corePos.offset(offset), ModBlocks.DIG_SITE.get().defaultBlockState()
				.setValue(DigSiteBlock.LAYER, 1), 3);
		}
		int total = SiteKind.BARROW.digOffsets().size();
		check(SiteCoreBlockEntity.remainingDigSites(level, corePos) == total, "храм: все пласты на месте");
		useOn(player, level, corePos, new ItemStack(ModItems.BRUSH.get()));
		check(!level.getBlockState(corePos).getValue(SiteCoreBlock.READY),
			"храм: камера запечатана до расчистки");
		check(level.getBlockEntity(corePos) instanceof SiteCoreBlockEntity coreNew && !coreNew.isDiscovered(),
			"храм: до обнаружения скрыт от очков");
		JournalHelper.discoverCore(level, corePos, player);
		check(level.getBlockEntity(corePos) instanceof SiteCoreBlockEntity coreDisc && coreDisc.isDiscovered(),
			"обнаружение: храм становится видимым для очков");
		check(level.getBlockEntity(corePos) instanceof SiteCoreBlockEntity coreOwner
			&& player.getUUID().equals(coreOwner.owner()), "обнаружение: первый открывший становится владельцем");
		check(JournalHelper.readJournal(player).entry(SiteKind.BARROW).discovered(),
			"дневник: открытие храма записано");

		// 7 из 9 = 77.8% — порог строго больше 80% ещё не пройден.
		for (int i = 0; i < 7; i++) {
			level.setBlock(corePos.offset(SiteKind.BARROW.digOffsets().get(i)), Blocks.AIR.defaultBlockState(), 3);
		}
		check(!SiteCoreBlockEntity.isClearedEnough(level, corePos), "порог 80%: 7 из 9 ещё не очищен");
		if (level.getBlockEntity(corePos) instanceof SiteCoreBlockEntity core) {
			core.refreshReady(level, corePos, level.getBlockState(corePos), null);
		}
		check(!level.getBlockState(corePos).getValue(SiteCoreBlock.READY), "порог 80%: 7 из 9 камера ещё закрыта");

		// 8 из 9 = 88.9% > 80% — храм считается очищенным, даже если 1 пласт остался.
		level.setBlock(corePos.offset(SiteKind.BARROW.digOffsets().get(7)), Blocks.AIR.defaultBlockState(), 3);
		check(SiteCoreBlockEntity.remainingDigSites(level, corePos) == 1, "порог 80%: остался 1 пласт");
		check(SiteCoreBlockEntity.isClearedEnough(level, corePos), "порог 80%: 8 из 9 — очищено");
		if (level.getBlockEntity(corePos) instanceof SiteCoreBlockEntity core) {
			core.refreshReady(level, corePos, level.getBlockState(corePos), player);
		}
		check(level.getBlockState(corePos).getValue(SiteCoreBlock.READY), "порог 80%: камера открывается при 8 из 9");
		check(JournalHelper.readJournal(player).entry(SiteKind.BARROW).cleared(),
			"дневник: очистка >80% записана");
		check(level.getServer().getAdvancements().get(Identifier.fromNamespaceAndPath("antiquarium", "clear_site")) != null,
			"ачивка clear_site загружена");

		// Испытание печати: кисть запускает узор, ошибка сбрасывает, верный порядок открывает камеру.
		SiteCoreBlockEntity coreBe = (SiteCoreBlockEntity) level.getBlockEntity(corePos);
		useOn(player, level, corePos, new ItemStack(ModItems.BRUSH.get()));
		check(coreBe.isTrialActive() && !coreBe.trialSequence().isEmpty(), "испытание: кисть запускает узор печати");
		check(!level.getBlockState(corePos).isAir(), "испытание: камера ещё закрыта до прохождения");
		String first = coreBe.trialSequence().split(",")[0];
		String wrong = first.equals("probe") ? "brush" : "probe";
		useOn(player, level, corePos, toolStack(wrong));
		check(!coreBe.isTrialActive() && !level.getBlockState(corePos).isAir(), "испытание: ошибка сбрасывает печать");
		useOn(player, level, corePos, new ItemStack(ModItems.TROWEL.get()));
		String sequence = coreBe.trialSequence();
		for (String symbol : sequence.split(",")) {
			useOn(player, level, corePos, toolStack(symbol));
		}
		check(level.getBlockState(corePos).isAir(), "храм: пройденная печать открывает камеру");
		boolean crown = level.getEntitiesOfClass(ItemEntity.class, new AABB(corePos).inflate(2.0))
			.stream().anyMatch(entity -> entity.getItem().getItem() == ModItems.artifact(ArtifactKind.BARROW_CROWN));
		check(crown, "храм: выпал Венец кургана");
		boolean hintInside = level.getEntitiesOfClass(ItemEntity.class, new AABB(corePos).inflate(2.0))
			.stream().anyMatch(entity -> entity.getItem().is(ModItems.HINT_FRAGMENT.get()));
		check(hintInside, "храм: внутри лежит обрывок страницы-подсказки");
		boolean mapInside = level.getEntitiesOfClass(ItemEntity.class, new AABB(corePos).inflate(2.0))
			.stream().anyMatch(entity -> entity.getItem().is(ModItems.DIG_MAP.get()));
		check(mapInside, "храм: внутри лежит карта раскопок");
		check(JournalHelper.readJournal(player).entry(SiteKind.BARROW).opened(),
			"дневник: вскрытие храма записано");
		level.getEntitiesOfClass(ItemEntity.class, new AABB(corePos).inflate(3.0)).forEach(ItemEntity::discard);
		// добираем оставшийся пласт, чтобы не оставлять мусор в тестовом мире
		level.setBlock(corePos.offset(SiteKind.BARROW.digOffsets().get(8)), Blocks.AIR.defaultBlockState(), 3);
		clearInventory(player);
	}

	private static void journalAndHints(ServerLevel level) {
		FakePlayer player = FakePlayerFactory.getMinecraft(level);
		clearInventory(player);
		ItemStack journal = new ItemStack(ModItems.EXPEDITION_JOURNAL.get());
		player.getInventory().setItem(20, journal);
		BlockPos corePos = player.blockPosition().above(14);
		level.setBlock(corePos, ModBlocks.SUN_CORE.get().defaultBlockState(), 3);
		SiteIndex.add(level, corePos, SiteKind.SUN);
		// Устаревшая запись (блока нет) не должна ломать обход индекса (CME) и обязана вычищаться.
		BlockPos stalePos = corePos.offset(5, 0, 0);
		level.setBlock(stalePos, Blocks.AIR.defaultBlockState(), 3);
		SiteIndex.add(level, stalePos, SiteKind.SUN);
		SiteIndex.Target nearest = SiteIndex.nearest(level, null, Vec3.atCenterOf(corePos), 24.0);
		check(nearest != null && nearest.pos().equals(corePos), "индекс: устаревшие записи чистятся без CME");
		ItemStack tier5 = ModItems.hintFragment(5);
		check(tier5.getOrDefault(ModDataComponents.HINT_TIER.get(), 0) == 5, "обрывок: уровень 5 в компоненте");
		boolean applied = JournalHelper.applyHintFragment(player, tier5);
		JournalData.TempleEntry sun = JournalHelper.readJournal(player).entry(SiteKind.SUN);
		check(applied && sun.hintLevel() == 5, "дневник: подсказка 5-го уровня вклеена");
		check(sun.hintTarget().isPresent() && sun.hintTarget().get().equals(corePos),
			"дневник: на 5-м уровне известны координаты храма");
		int totalBefore = JournalHelper.readJournal(player).totalHintLevels();
		boolean appliedLow = JournalHelper.applyHintFragment(player, ModItems.hintFragment(1));
		check(appliedLow && JournalHelper.readJournal(player).totalHintLevels() == totalBefore + 1,
			"дневник: подсказка 1-го уровня вклеивается в следующий храм");
		// прямое обнаружение щупом: ставим второй храм и вызываем серверную логику щупа
		BlockPos jadePos = corePos.offset(3, 0, 0);
		level.setBlock(jadePos, ModBlocks.JADE_CORE.get().defaultBlockState(), 3);
		SiteIndex.add(level, jadePos, SiteKind.JADE);
		JournalHelper.discoverNearbyWithProbe(player, jadePos.above(2));
		check(level.getBlockEntity(jadePos) instanceof SiteCoreBlockEntity jadeCore && jadeCore.isDiscovered(),
			"щуп: прямое обнаружение открывает храм");
		check(JournalHelper.readJournal(player).entry(SiteKind.JADE).discovered(),
			"дневник: храм, найденный щупом, записан");
		level.setBlock(corePos, Blocks.AIR.defaultBlockState(), 3);
		level.setBlock(jadePos, Blocks.AIR.defaultBlockState(), 3);
		SiteIndex.remove(level, corePos);
		SiteIndex.remove(level, jadePos);
		clearInventory(player);
	}

	private static void museumAndQuality(ServerLevel level) {
		// Уровни славы
		check(MuseumFame.levelFor(0) == 0 && MuseumFame.levelFor(149) == 0, "музей: 0..149 — первый уровень славы");
		check(MuseumFame.levelFor(150) == 1 && MuseumFame.levelFor(399) == 1, "музей: 150..399 — собиратель");
		check(MuseumFame.levelFor(400) == 2 && MuseumFame.levelFor(800) == 3, "музей: пороги 400 и 800");
		check(MuseumFame.levelFor(1400) == 4 && MuseumFame.levelFor(2200) == 5, "музей: пороги 1400 и 2200");
		check(MuseumFame.isMax(5) && !MuseumFame.isMax(4), "музей: высшее звание определено");

		// Качество реликвий
		ItemStack blessed = new ItemStack(ModItems.artifact(ArtifactKind.CLAY_IDOL));
		ArtifactQuality.applyState(blessed, ArtifactQuality.BLESSED);
		check(ArtifactQuality.isBlessed(blessed), "качество: освящённая помечена");
		check(ArtifactQuality.qualityBonus(blessed, Attributes.LUCK) == 1.0
			&& ArtifactQuality.qualityBonus(blessed, Attributes.ARMOR) == 1.0, "качество: освящённая даёт +1 удачи и +1 брони");
		check(ArtifactQuality.value(blessed, ArtifactKind.CLAY_IDOL) == Math.round(ArtifactKind.CLAY_IDOL.value() * 1.5f),
			"качество: освящённая ценнее в 1.5 раза");
		ItemStack cursed = new ItemStack(ModItems.artifact(ArtifactKind.CLAY_IDOL));
		ArtifactQuality.applyState(cursed, ArtifactQuality.CURSED);
		check(ArtifactQuality.isCursed(cursed), "качество: проклятая помечена");
		check(ArtifactQuality.qualityBonus(cursed, Attributes.ATTACK_DAMAGE) == 3.0
			&& ArtifactQuality.qualityBonus(cursed, Attributes.MAX_HEALTH) == -3.0,
			"качество: проклятая даёт +3 урона и −3 к максимуму здоровья");
		check(ArtifactQuality.hasModifier(cursed, "quality/cursed_might"), "качество: id модификатора проклятия");
		ArtifactQuality.applyState(cursed, ArtifactQuality.NORMAL);
		check(ArtifactQuality.state(cursed) == ArtifactQuality.NORMAL
			&& !ArtifactQuality.hasModifier(cursed, "quality/cursed_might"), "качество: очищение снимает модификаторы");

		// Очищение проклятого трофея аметистом в витрине и снимок каталога
		FakePlayer player = FakePlayerFactory.getMinecraft(level);
		clearInventory(player);
		BlockPos pos = player.blockPosition().above(6);
		level.setBlock(pos, ModBlocks.DISPLAY_CASE.get().defaultBlockState(), 3);
		MuseumData.PlayerMuseum museum = MuseumData.get(level).player(player.getUUID());
		int before = museum.displayedValue();
		ItemStack cursedEgg = ModItems.artifactStack(ArtifactKind.GOLDEN_EGG, "dig_site");
		ArtifactQuality.applyState(cursedEgg, ArtifactQuality.CURSED);
		useOn(player, level, pos, cursedEgg);
		check(museum.displayedValue() == before + Math.round(ArtifactKind.GOLDEN_EGG.value() * 0.75f),
			"музей: проклятый трофей ценится в 0.75 от базовой цены");
		useOn(player, level, pos, new ItemStack(Items.AMETHYST_SHARD));
		ItemStack shown = level.getBlockEntity(pos) instanceof DisplayCaseBlockEntity dc ? dc.getDisplay() : ItemStack.EMPTY;
		check(!shown.isEmpty() && ArtifactQuality.state(shown) == ArtifactQuality.NORMAL,
			"витрина: аметист снимает проклятие с выставленного трофея");
		check(museum.displayedValue() == before + ArtifactKind.GOLDEN_EGG.value(),
			"музей: после очищения ценность выросла до полной");
		MuseumSyncPayload snapshot = MuseumHelper.snapshot(level, player);
		check(snapshot.found().contains(ArtifactKind.GOLDEN_EGG.id()) && snapshot.displayedValue() == museum.displayedValue(),
			"музей: снимок каталога содержит найденное и славу витрин");
		int visitorBefore = museum.visitorFame();
		MuseumHelper.addVisitorFame(level, player.getUUID(), 5);
		check(museum.visitorFame() == Math.min(MuseumData.VISITOR_FAME_CAP, visitorBefore + 5),
			"музей: посетители добавляют славу (с потолком)");
		useOn(player, level, pos, ItemStack.EMPTY);
		check(museum.displayedValue() == before, "музей: после возврата трофея слава витрин прежняя");
		clearInventory(player);
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
	}

	private static void relicSets() {
		check(RelicSets.activeSets(List.of()).isEmpty(), "сеты: без реликвий ничего не активно");
		Set<RelicSets.SetKind> voidKeeper = RelicSets.activeSets(List.of(
			ModItems.artifact(ArtifactKind.TIDE_PEARL), ModItems.artifact(ArtifactKind.VOID_EYE)));
		check(voidKeeper.equals(Set.of(RelicSets.SetKind.VOID_KEEPER)), "сеты: Хранитель пустоты (жемчужина + око)");
		Set<RelicSets.SetKind> ash = RelicSets.activeSets(List.of(
			ModItems.artifact(ArtifactKind.EMBER_SIGIL), ModItems.artifact(ArtifactKind.FROST_TEAR)));
		check(ash.equals(Set.of(RelicSets.SetKind.ASH_AND_ICE)), "сеты: Пепел и лёд (печать + слеза)");
		java.util.List<Item> all = new java.util.ArrayList<>();
		for (ArtifactKind kind : ArtifactKind.values()) {
			if (!kind.rollable()) {
				all.add(ModItems.artifact(kind));
			}
		}
		Set<RelicSets.SetKind> lord = RelicSets.activeSets(all);
		check(lord.contains(RelicSets.SetKind.TEMPLE_LORD), "сеты: Владыка храмов (все 7 реликвий)");
		check(lord.size() == 3, "сеты: все 7 реликвий дают сразу три сета");
		check(RelicSets.activeSets(List.of(ModItems.artifact(ArtifactKind.TIDE_PEARL))).isEmpty(),
			"сеты: одна реликвия без пары не даёт бонуса");
	}

	private static void restoration(ServerLevel level) {
		FakePlayer player = FakePlayerFactory.getMinecraft(level);
		clearInventory(player);
		check(RestorationRecipes.all().size() == 8, "реставрация: 8 рецептов из осколков");
		RestorationRecipes.Recipe clay = RestorationRecipes.byKind(ArtifactKind.CLAY_IDOL);
		check(clay != null && clay.totalShards() == 3, "реставрация: идол — 3 осколка керамики");
		int ordinal = RestorationRecipes.all().indexOf(clay);
		player.getInventory().add(new ItemStack(ModItems.POTTERY_SHARD.get(), 3));
		check(RestorationHelper.canAfford(player, clay), "реставрация: осколков хватает");
		RestorationHelper.complete(player, ordinal, 0);
		int shardLeft = RestorationHelper.count(player, ModItems.POTTERY_SHARD.get());
		boolean restored = false;
		boolean source = false;
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack stack = player.getInventory().getItem(i);
			if (stack.is(ModItems.artifact(ArtifactKind.CLAY_IDOL))) {
				restored = true;
				source = "restoration".equals(stack.getOrDefault(ModDataComponents.FOUND_SOURCE.get(), ""));
			}
		}
		check(shardLeft == 0 && restored, "реставрация: успех списывает осколки и выдаёт трофей");
		check(source, "реставрация: трофей помечен «восстановлен»");
		// Провал: 3 ошибки тратят один осколок и не дают трофей
		clearInventory(player);
		player.getInventory().add(new ItemStack(ModItems.POTTERY_SHARD.get(), 2));
		RestorationHelper.complete(player, ordinal, RestorationHelper.MAX_MISTAKES);
		boolean noNewIdol = true;
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			if (player.getInventory().getItem(i).is(ModItems.artifact(ArtifactKind.CLAY_IDOL))) {
				noNewIdol = false;
			}
		}
		check(RestorationHelper.count(player, ModItems.POTTERY_SHARD.get()) == 1 && noNewIdol,
			"реставрация: провал тратит один осколок и не даёт трофей");
		RestorationHelper.complete(player, ordinal, 0);
		check(RestorationHelper.count(player, ModItems.POTTERY_SHARD.get()) == 1,
			"реставрация: без нужного числа осколков трофей не выдаётся");
		// Успех с 4 ошибками: у маски шамана 3 жизни на раунд, суммарно их может быть больше 3
		clearInventory(player);
		player.getInventory().add(new ItemStack(ModItems.POTTERY_SHARD.get(), 3));
		RestorationHelper.complete(player, ordinal, 4, true);
		boolean successByRounds = false;
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			if (player.getInventory().getItem(i).is(ModItems.artifact(ArtifactKind.CLAY_IDOL))) {
				successByRounds = true;
			}
		}
		check(RestorationHelper.count(player, ModItems.POTTERY_SHARD.get()) == 0 && successByRounds,
			"реставрация: успех с ошибками по раундам (4) засчитывается");
		clearInventory(player);
	}

	private static void georadarAndMap(ServerLevel level) {
		FakePlayer player = FakePlayerFactory.getMinecraft(level);
		clearInventory(player);
		ItemStack journal = new ItemStack(ModItems.EXPEDITION_JOURNAL.get());
		player.getInventory().setItem(20, journal);
		BlockPos p1 = player.blockPosition().offset(12, 28, 10);
		BlockPos p2 = player.blockPosition().offset(-14, 28, 6);
		level.setBlock(p1, ModBlocks.BURIAL_CORE.get().defaultBlockState(), 3);
		level.setBlock(p2, ModBlocks.FROST_CORE.get().defaultBlockState(), 3);
		SiteIndex.add(level, p1, SiteKind.BARROW);
		SiteIndex.add(level, p2, SiteKind.FROST);
		ItemStack radar = new ItemStack(ModItems.GEORADAR.get());
		player.setItemInHand(InteractionHand.MAIN_HAND, radar);
		radar.getItem().use(level, player, InteractionHand.MAIN_HAND);
		boolean d1 = level.getBlockEntity(p1) instanceof SiteCoreBlockEntity c1 && c1.isDiscovered();
		boolean d2 = level.getBlockEntity(p2) instanceof SiteCoreBlockEntity c2 && c2.isDiscovered();
		check(d1 && d2, "георадар: находит все храмы в радиусе 48");
		check(player.getCooldowns().isOnCooldown(radar), "георадар: уходит на перезарядку");
		level.setBlock(p1, Blocks.AIR.defaultBlockState(), 3);
		level.setBlock(p2, Blocks.AIR.defaultBlockState(), 3);
		SiteIndex.remove(level, p1);
		SiteIndex.remove(level, p2);

		// Карта раскопок
		BlockPos p3 = player.blockPosition().offset(8, 30, -8);
		level.setBlock(p3, ModBlocks.TIDE_CORE.get().defaultBlockState(), 3);
		SiteIndex.add(level, p3, SiteKind.TIDE);
		ItemStack map = new ItemStack(ModItems.DIG_MAP.get());
		player.setItemInHand(InteractionHand.MAIN_HAND, map);
		JournalData before = JournalHelper.readJournal(player);
		map.getItem().use(level, player, InteractionHand.MAIN_HAND);
		check(level.getBlockEntity(p3) instanceof SiteCoreBlockEntity c3 && c3.isDiscovered(),
			"карта раскопок: открывает ближайший храм");
		check(JournalHelper.readJournal(player).entry(SiteKind.TIDE).discovered(),
			"карта раскопок: храм записан в дневник");
		check(player.getMainHandItem().isEmpty(), "карта раскопок: расходуется при срабатывании");
		level.setBlock(p3, Blocks.AIR.defaultBlockState(), 3);
		SiteIndex.remove(level, p3);
		// пустая карта не тратится
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.DIG_MAP.get()));
		ItemStack emptyMap = player.getMainHandItem();
		ItemStack map2 = emptyMap.copy();
		player.setItemInHand(InteractionHand.MAIN_HAND, map2);
		map2.getItem().use(level, player, InteractionHand.MAIN_HAND);
		check(player.getMainHandItem().getCount() == 1, "карта раскопок: без цели не расходуется");
		clearInventory(player);
	}

	private static void coop(ServerLevel level) {
		FakePlayer player = FakePlayerFactory.getMinecraft(level);
		clearInventory(player);
		player.getInventory().setItem(20, new ItemStack(ModItems.EXPEDITION_JOURNAL.get()));
		BlockPos corePos = player.blockPosition().offset(-10, 32, -10);
		level.setBlock(corePos, ModBlocks.JADE_CORE.get().defaultBlockState(), 3);
		BlockPos digPos = corePos.offset(1, 0, 0);
		level.setBlock(digPos, ModBlocks.DIG_SITE.get().defaultBlockState()
			.setValue(DigSiteBlock.LAYER, 0).setValue(DigSiteBlock.SEALED, true).setValue(DigSiteBlock.BRUSH, 3), 3);
		useOn(player, level, digPos, new ItemStack(ModItems.BRUSH.get()));
		SiteCoreBlockEntity core = level.getBlockEntity(corePos) instanceof SiteCoreBlockEntity be ? be : null;
		check(core != null && core.contributionCount(player.getUUID()) == 1, "кооп: вклад участника записан в ядро");
		check(core != null && player.getUUID().equals(core.owner()), "кооп: владелец храма — первый исследователь");
		check(core != null && core.isDiscovered(), "кооп: первое касание пласта открывает храм");
		// сериализация вклада переживает сохранение
		if (core != null) {
			var tag = core.saveCustomOnly(level.registryAccess());
			check(tag.contains("contributions") && tag.contains("owner"), "кооп: вклад и владелец сохраняются в NBT");
		}
		level.getEntitiesOfClass(ItemEntity.class, new AABB(digPos).inflate(3.0)).forEach(ItemEntity::discard);
		level.setBlock(corePos, Blocks.AIR.defaultBlockState(), 3);
		SiteIndex.remove(level, corePos);
		clearInventory(player);
	}

	private static void villagerTrades(ServerLevel level) {
		var registryAccess = level.registryAccess();
		boolean profession = registryAccess.lookupOrThrow(Registries.VILLAGER_PROFESSION)
			.get(ResourceKey.create(Registries.VILLAGER_PROFESSION, Identifier.fromNamespaceAndPath("antiquarium", "archaeologist")))
			.isPresent();
		boolean tradeSet = registryAccess.lookupOrThrow(Registries.TRADE_SET)
			.get(ResourceKey.create(Registries.TRADE_SET, Identifier.fromNamespaceAndPath("antiquarium", "archaeologist/level_1")))
			.isPresent();
		boolean trade = registryAccess.lookupOrThrow(Registries.VILLAGER_TRADE)
			.get(ResourceKey.create(Registries.VILLAGER_TRADE, Identifier.fromNamespaceAndPath("antiquarium", "archaeologist/hint_level_1")))
			.isPresent();
		check(profession, "житель: профессия археолога загружена");
		check(tradeSet, "житель: набор торгов уровня 1 загружен");
		check(trade, "житель: торговля подсказкой уровня 1 загружена");
		boolean poi = registryAccess.lookupOrThrow(Registries.POINT_OF_INTEREST_TYPE)
			.get(ModVillagers.CURATOR_DESK_POI_KEY).isPresent();
		check(poi, "житель: POI стола хранителя зарегистрирован");
		boolean buyTrade = registryAccess.lookupOrThrow(Registries.VILLAGER_TRADE)
			.get(ResourceKey.create(Registries.VILLAGER_TRADE, Identifier.fromNamespaceAndPath("antiquarium", "archaeologist/buy_clay_idol")))
			.isPresent();
		boolean mapTrade = registryAccess.lookupOrThrow(Registries.VILLAGER_TRADE)
			.get(ResourceKey.create(Registries.VILLAGER_TRADE, Identifier.fromNamespaceAndPath("antiquarium", "archaeologist/sell_dig_map")))
			.isPresent();
		check(buyTrade, "житель: скупка лишних трофеев загружена");
		check(mapTrade, "житель: продажа карты раскопок загружена");
		check(ModVillagers.ARCHAEOLOGIST.get().tradeSetsByLevel().size() == 5, "житель: 5 уровней торгов");
	}

	private static void siteFeatures(ServerLevel level) {
		String[] ids = {"burial_mound", "sun_temple", "tide_shrine", "jade_altar", "frost_tomb", "ember_altar", "void_sanctum"};
		int loaded = 0;
		for (String id : ids) {
			var holder = feature(level, id);
			if (holder.isPresent() && holder.get().value() instanceof RelicSiteFeature site
					&& site.kind().coreBlockId() != null) {
				loaded++;
			}
		}
		check(loaded == ids.length, "worldgen: все 7 фич-храмов загружены");
		for (SiteKind kind : SiteKind.values()) {
			for (TempleStructures.Variant variant : TempleStructures.Variant.values()) {
				TempleStructures.Template template = TempleStructures.get(kind, variant);
				int min = switch (variant) {
					case SMALL -> 200;
					case MEDIUM -> 1100;
					case LARGE -> 5000;
				};
				check(template.solidBlocks() >= min,
					"worldgen: шаблон " + kind.id() + "/" + variant.id() + " — блоков " + template.solidBlocks());
				check(template.expectedPostRuin() >= min,
					"worldgen: " + kind.id() + "/" + variant.id() + " после руин ~"
						+ Math.round(template.expectedPostRuin()));
				check(template.outerChance() > template.innerChance() && template.innerChance() > 0f,
					"worldgen: " + kind.id() + "/" + variant.id() + " шанс внешних выше внутренних");
				check(template.exteriorCells() > 0 && template.interiorCells() > 0,
					"worldgen: " + kind.id() + "/" + variant.id() + " есть внешние и внутренние клетки");
			}
		}
		// Веса случайного размера: small ~60%, medium ~30%, large ~10%
		int[] rolls = new int[TempleStructures.Variant.values().length];
		net.minecraft.util.RandomSource rollRandom = net.minecraft.util.RandomSource.create(424242L);
		for (int i = 0; i < 1000; i++) {
			rolls[TempleStructures.Variant.roll(rollRandom).ordinal()]++;
		}
		check(rolls[TempleStructures.Variant.SMALL.ordinal()] > 500
			&& rolls[TempleStructures.Variant.MEDIUM.ordinal()] > 200
			&& rolls[TempleStructures.Variant.LARGE.ordinal()] > 50,
			"worldgen: веса размеров small/medium/large работают (" + rolls[0] + "/" + rolls[1] + "/" + rolls[2] + ")");

		FakePlayer player = FakePlayerFactory.getMinecraft(level);
		BlockPos origin = player.blockPosition().above(20);
		for (SiteKind kind : SiteKind.values()) {
			String featureId = switch (kind) {
				case BARROW -> "burial_mound";
				case SUN -> "sun_temple";
				case TIDE -> "tide_shrine";
				case JADE -> "jade_altar";
				case FROST -> "frost_tomb";
				case EMBER -> "ember_altar";
				case VOID -> "void_sanctum";
			};
			Block host = switch (kind) {
				case EMBER -> Blocks.NETHERRACK;
				case VOID -> Blocks.END_STONE;
				default -> Blocks.STONE;
			};
			var holder = feature(level, featureId);
			boolean present = holder.isPresent() && holder.get().value() instanceof RelicSiteFeature;
			check(present, "worldgen: фича " + featureId + " загружена");
			if (!present) {
				continue;
			}
			RelicSiteFeature site = (RelicSiteFeature) holder.get().value();
			for (TempleStructures.Variant variant : TempleStructures.Variant.values()) {
				String label = kind.id() + "/" + variant.id();
				TempleStructures.Template template = TempleStructures.get(kind, variant);
				fillTemplateBox(level, origin, template, Blocks.DIRT);
				fillHostBox(level, origin, host);
				boolean placed = site.placeVariant(level, level.getRandom(), origin, variant);
				check(placed, "worldgen: " + label + " фича срабатывает");
				if (!placed) {
					clearTemplateBox(level, origin, template);
					continue;
				}
				check(level.getBlockState(origin).is(ModBlocks.core(kind)),
					"worldgen: " + label + " строит своё ядро");
				long digs = SiteProfiles.offsets(kind).stream()
					.filter(offset -> level.getBlockState(origin.offset(offset)).getBlock() instanceof DigSiteBlock).count();
				check(digs == SiteProfiles.offsets(kind).size(),
					"worldgen: " + label + " выкладывает все пласты (" + digs + ")");
				boolean cellsOk = true;
				int intact = 0;
				int broken = 0;
				int deep = 0;
				outer:
				for (int ly = 0; ly < template.height(); ly++) {
					for (int z = 0; z < template.length(); z++) {
						for (int x = 0; x < template.width(); x++) {
							int dx = x - template.anchorX();
							int dy = ly - template.anchorY();
							int dz = z - template.anchorZ();
							BlockPos pos = origin.offset(dx, dy, dz);
							char c = template.cell(x, ly, z);
							if (c == '.' || c == 'R') {
								if (Math.abs(dx) <= 2 && Math.abs(dz) <= 2 && dy >= 0 && dy <= 2) {
									continue;
								}
								if (!level.getBlockState(pos).isAir()) {
									cellsOk = false;
									break outer;
								}
								continue;
							}
							BlockState actual = level.getBlockState(pos);
							boolean matches = actual.equals(template.stateAt(x, ly, z));
							byte cls = template.damageClassAt(x, ly, z);
							boolean environment = actual.is(Blocks.DIRT) || actual.is(host);
							if (matches) {
								intact++;
							} else if (environment && (cls == 1 || cls == 2)) {
								broken++;
							} else {
								cellsOk = false;
								break outer;
							}
							if (cls == 3) {
								if (!matches) {
									cellsOk = false;
									break outer;
								}
								deep++;
							}
						}
					}
				}
				check(cellsOk && intact > 0 && deep > 0,
					"worldgen: " + label + " ставит блоки шаблона (целых " + intact + ", руин " + broken + ")");
				check(broken > 0, "worldgen: " + label + " руины повреждают блоки (" + broken + ")");
				SiteIndex.remove(level, origin);
				clearTemplateBox(level, origin, template);
			}
		}

		Set<Item> rewards = new HashSet<>();
		for (SiteKind kind : SiteKind.values()) {
			rewards.add(ModItems.artifact(kind.reward()));
		}
		check(rewards.size() == SiteKind.values().length, "у каждого из 7 храмов свой предмет-награда");
	}

	private static void profilesAndShapes() {
		SiteProfiles.reload();
		boolean configFile = Files.isRegularFile(FMLPaths.CONFIGDIR.get().resolve("antiquarium-temples.json"));
		check(configFile, "профили: config/antiquarium-temples.json создан");
		check(SiteShapes.NAMES.size() == 7, "профили: 7 форм храмов");
		check(SiteProfiles.offsets(SiteKind.BARROW).size() == 9
			&& SiteProfiles.offsets(SiteKind.SUN).size() == 13, "профили: курган 9 пластов, солнце 13");
		check(SiteProfiles.offsets(SiteKind.TIDE).size() == 17
			&& SiteProfiles.offsets(SiteKind.JADE).size() == 13, "профили: прилив 17 пластов, нефрит 13");
		check(SiteProfiles.offsets(SiteKind.FROST).size() == 14
			&& SiteProfiles.offsets(SiteKind.EMBER).size() == 17, "профили: мороз 14 пластов, пепел 17");
		check(SiteProfiles.offsets(SiteKind.VOID).size() == 25, "профили: пустота — пирамида 25 пластов");
		Set<String> signatures = new HashSet<>();
		boolean distinct = true;
		boolean bounds = true;
		for (SiteKind kind : SiteKind.values()) {
			List<BlockPos> offsets = SiteProfiles.offsets(kind);
			if (!signatures.add(offsets.toString())) {
				distinct = false;
			}
			for (BlockPos offset : offsets) {
				if (Math.abs(offset.getX()) > 2 || Math.abs(offset.getZ()) > 2 || offset.getY() < 0 || offset.getY() > 2
						|| (offset.getX() == 0 && offset.getY() == 0 && offset.getZ() == 0)) {
					bounds = false;
				}
			}
		}
		check(distinct, "профили: все 7 форм различаются");
		check(bounds, "профили: все пласты в пределах объёма 5×3×5");
		check(SiteProfiles.shellBlock(SiteKind.BARROW) == null
			&& SiteProfiles.shellBlock(SiteKind.SUN) == Blocks.SANDSTONE, "профили: рубашки по умолчанию");
		// Неизвестное имя формы откатывается к форме по умолчанию
		check(SiteShapes.isKnown("pyramid") && !SiteShapes.isKnown("nonsense"), "профили: проверка имён форм");
	}

	private static java.util.Optional<? extends net.minecraft.core.Holder<? extends Feature>> feature(ServerLevel level, String id) {
		return level.registryAccess().lookupOrThrow(Registries.FEATURE)
			.get(ResourceKey.create(Registries.FEATURE, Identifier.fromNamespaceAndPath("antiquarium", id)));
	}

	private static void fillTemplateBox(ServerLevel level, BlockPos origin, TempleStructures.Template template, Block block) {
		BlockState state = block.defaultBlockState();
		for (int dy = -template.anchorY(); dy < template.height() - template.anchorY(); dy++) {
			for (int dz = -template.anchorZ(); dz < template.length() - template.anchorZ(); dz++) {
				for (int dx = -template.anchorX(); dx < template.width() - template.anchorX(); dx++) {
					level.setBlock(origin.offset(dx, dy, dz), state, 2);
				}
			}
		}
	}

	private static void clearTemplateBox(ServerLevel level, BlockPos origin, TempleStructures.Template template) {
		for (int dy = -template.anchorY(); dy < template.height() - template.anchorY(); dy++) {
			for (int dz = -template.anchorZ(); dz < template.length() - template.anchorZ(); dz++) {
				for (int dx = -template.anchorX(); dx < template.width() - template.anchorX(); dx++) {
					level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 2);
				}
			}
		}
	}

	private static void fillHostBox(ServerLevel level, BlockPos origin, Block block) {
		BlockState state = block.defaultBlockState();
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				for (int dy = -1; dy <= 2; dy++) {
					level.setBlock(origin.offset(dx, dy, dz), state, 2);
				}
			}
		}
	}

	private static void advancements(MinecraftServer server) {
		String[] ids = {"root", "clear_site", "collect_all", "coop_help",
			"open_barrow", "open_sun", "open_tide", "open_jade", "open_frost", "open_ember", "open_void"};
		int loaded = 0;
		for (String id : ids) {
			if (server.getAdvancements().get(Antiquarium.id(id)) != null) {
				loaded++;
			}
		}
		check(loaded == ids.length, "ачивки: все 11 (включая цепочку храмов и помощь) загружены");
	}

	private static void curiosTags() {
		TagKey<Item> necklace = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("curios", "necklace"));
		TagKey<Item> charm = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("curios", "charm"));
		TagKey<Item> head = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("curios", "head"));
		var necklaceSet = BuiltInRegistries.ITEM.get(necklace);
		var charmSet = BuiltInRegistries.ITEM.get(charm);
		var headSet = BuiltInRegistries.ITEM.get(head);
		check(necklaceSet.isPresent() && necklaceSet.get().stream()
			.anyMatch(holder -> holder.value() == ModItems.artifact(ArtifactKind.BRONZE_CROW)), "ворон в слоте necklace");
		check(charmSet.isPresent() && charmSet.get().stream()
			.anyMatch(holder -> holder.value() == ModItems.artifact(ArtifactKind.GOLDEN_EGG)), "золотое яйцо в слоте charm");
		check(headSet.isPresent() && headSet.get().stream()
			.anyMatch(holder -> holder.value() == ModItems.SURVEY_GOGGLES.get()), "очки разведчика в слоте head");

		Set<Item> curiosItems = new HashSet<>();
		necklaceSet.ifPresent(holders -> holders.forEach(holder -> curiosItems.add(holder.value())));
		charmSet.ifPresent(holders -> holders.forEach(holder -> curiosItems.add(holder.value())));
		boolean allRewardsEquippable = true;
		for (ArtifactKind kind : ArtifactKind.values()) {
			if (!kind.rollable() && !curiosItems.contains(ModItems.artifact(kind))) {
				allRewardsEquippable = false;
				Antiquarium.LOGGER.error("SELFTEST: награда {} не в слотах Curios", kind.id());
			}
		}
		check(allRewardsEquippable, "все 7 реликвий-наград в слотах Curios");
	}

	private static void curiosEquip(ServerLevel level) {
		FakePlayer player = FakePlayerFactory.getMinecraft(level);
		var inventory = top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(player).orElse(null);
		if (inventory == null) {
			skip("у FakePlayer нет Curios-инвентаря (проверяется на клиенте)");
			return;
		}
		// data/antiquarium/curios/entities/player_relics.json выдаёт игроку слоты head/necklace/charm;
		// FakePlayer создаётся до синхронизации слотов, поэтому пересобираем его инвентарь вручную.
		inventory.reset();
		var playerSlots = top.theillusivec4.curios.api.CuriosSlotTypes.getDefaultPlayerSlotTypes(false).keySet();
		check(playerSlots.containsAll(java.util.Set.of("head", "necklace", "charm")),
			"игроку выданы слоты Curios head, necklace, charm (сейчас " + playerSlots + ")");
		check(inventory.getStacksHandler("head").isPresent() && inventory.getStacksHandler("head").get().getSlots() >= 1,
			"слот head существует и вмещает очки");
		check(inventory.getStacksHandler("necklace").isPresent() && inventory.getStacksHandler("necklace").get().getSlots() >= 1,
			"слот necklace существует");
		check(inventory.getStacksHandler("charm").isPresent() && inventory.getStacksHandler("charm").get().getSlots() >= 1,
			"слот charm существует");
		double before = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
		inventory.setEquippedCurio("charm", 0, new ItemStack(ModItems.artifact(ArtifactKind.CLAY_IDOL)));
		// в реальной игре Curios применяет модификаторы в EntityTickEvent.Post; FakePlayer сам не тикает
		tickCurios(player);
		double after = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
		check(after == before + 2.0, "надетый в Curios идол даёт +1 сердце");
		// очки разведчика работают и в слоте головы Curios, и в обычном слоте шлема
		check(!com.wiliel.antiquarium.item.SurveyGogglesItem.isWorn(player), "без очков обзор выключен");
		inventory.setEquippedCurio("head", 0, new ItemStack(ModItems.SURVEY_GOGGLES.get()));
		check(com.wiliel.antiquarium.item.SurveyGogglesItem.isWorn(player), "очки в слоте head Curios работают");
		inventory.setEquippedCurio("head", 0, ItemStack.EMPTY);
		check(!com.wiliel.antiquarium.item.SurveyGogglesItem.isWorn(player), "снятие очков из Curios выключает обзор");
		ItemStack goggles = new ItemStack(ModItems.SURVEY_GOGGLES.get());
		var equippable = goggles.get(DataComponents.EQUIPPABLE);
		check(equippable != null && equippable.slot() == net.minecraft.world.entity.EquipmentSlot.HEAD,
			"очки разведчика надеваются в слот шлема (EQUIPPABLE=HEAD)");
		player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, goggles);
		check(com.wiliel.antiquarium.item.SurveyGogglesItem.isWorn(player), "очки в слоте шлема работают");
		player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, ItemStack.EMPTY);
		check(!com.wiliel.antiquarium.item.SurveyGogglesItem.isWorn(player), "снятие шлема-очков выключает обзор");
		inventory.setEquippedCurio("charm", 0, ItemStack.EMPTY);
		tickCurios(player);
		check(player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH) == before,
			"снятие трофея убирает бонус");
	}

	private static void tickCurios(net.minecraft.world.entity.LivingEntity entity) {
		new top.theillusivec4.curios.common.CuriosCommonEvents()
			.tick(new net.neoforged.neoforge.event.tick.EntityTickEvent.Post(entity));
	}

	private static void bonuses() {
		for (ArtifactKind kind : ArtifactKind.values()) {
			ItemStack stack = new ItemStack(ModItems.artifact(kind));
			var modifiers = stack.get(DataComponents.ATTRIBUTE_MODIFIERS);
			check(modifiers != null && !modifiers.modifiers().isEmpty(), "бонус у трофея " + kind.id());
		}
	}
}
