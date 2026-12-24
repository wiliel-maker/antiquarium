package com.wiliel.antiquarium.dev;

import com.wiliel.antiquarium.Antiquarium;
import com.wiliel.antiquarium.ModItems;
import com.wiliel.antiquarium.block.entity.DisplayCaseBlockEntity;
import com.wiliel.antiquarium.client.ExpeditionJournalScreen;
import com.wiliel.antiquarium.client.FieldJournalScreen;
import com.wiliel.antiquarium.client.MuseumCatalogueScreen;
import com.wiliel.antiquarium.client.RestorationScreen;
import com.wiliel.antiquarium.journal.JournalData;
import com.wiliel.antiquarium.journal.JournalHelper;
import com.wiliel.antiquarium.museum.MuseumSyncPayload;
import com.wiliel.antiquarium.worldgen.SiteKind;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Клиентский смоук с автоскриншотами: журнал, витрина с трофеем, инвентарь с Curios.
 * Запускается только с -Dantiquarium.clientsmoke=1, затем сам закрывает игру.
 * Фазы ждут фактического появления предмета в руке, а не фиксированные тики.
 */
public final class ClientSmoke {
	private static final String WORLD = "smoke";
	private static int ticks;
	private static int phase;
	private static int phaseTicks;
	private static boolean worldRequested;
	private static BlockPos casePos;
	private static BlockPos showcasePos;
	private static BlockPos moundCorePos;
	private static ExpeditionJournalScreen journalScreen;
	private static MuseumCatalogueScreen museumScreen;
	private static RestorationScreen restorationScreen;
	private static int tourStep;
	private static int tourTimer;

	private ClientSmoke() {
	}

	public static void onClientTick(ClientTickEvent.Post event) {
		Minecraft client = Minecraft.getInstance();
		ticks++;

		if (!worldRequested && ticks >= 5) {
			worldRequested = true;
			try {
				client.options.tutorialStep = net.minecraft.client.tutorial.TutorialSteps.NONE;
			} catch (RuntimeException ignored) {
			}
			Antiquarium.LOGGER.info("SMOKE: открываю мир {}", WORLD);
			client.createWorldOpenFlows().openWorld(WORLD, () -> Antiquarium.LOGGER.error("SMOKE: не удалось открыть мир"));
		}

		if (ticks >= 1200 && client.level == null) {
			Antiquarium.LOGGER.error("SMOKE: мир не загрузился, выхожу");
			client.stop();
			return;
		}
		if (client.level == null || client.player == null || client.gameMode == null) {
			return;
		}

		phaseTicks++;
		switch (phase) {
			case 0 -> {
				if (phaseTicks >= 20) {
					Direction view = client.player.getDirection();
					casePos = client.player.blockPosition().relative(view, 3);
					BlockPos sitePos = client.player.blockPosition().relative(view.getClockWise(), 4).relative(view, 2).below();
					serverCommand(client, "item replace entity @a weapon.mainhand with antiquarium:field_probe");
					serverCommand(client, "setblock " + casePos.getX() + " " + casePos.getY() + " " + casePos.getZ()
						+ " antiquarium:display_case");
					serverCommand(client, "setblock " + sitePos.getX() + " " + sitePos.getY() + " " + sitePos.getZ()
						+ " antiquarium:dig_site");
					nextPhase();
				}
			}
			case 1 -> {
				if (held(client, ModItems.FIELD_PROBE.get())) {
					interact(client, casePos);
					nextPhase();
				} else if (phaseTicks > 100) {
					Antiquarium.LOGGER.error("SMOKE: щуп так и не оказался в руке");
					nextPhase();
				}
			}
			case 2 -> {
				if (phaseTicks >= 20) {
					screenshot();
					nextPhase();
				}
			}
			case 3 -> {
				if (phaseTicks >= 10) {
					client.setScreenAndShow(null);
					MinecraftServer server = client.getSingleplayerServer();
					if (server != null) {
						server.execute(() -> {
							var level = server.overworld();
							level.setBlock(casePos, com.wiliel.antiquarium.ModBlocks.DISPLAY_CASE.get().defaultBlockState(), 3);
							if (level.getBlockEntity(casePos) instanceof DisplayCaseBlockEntity displayCase) {
								var kinds = com.wiliel.antiquarium.artifact.ArtifactKind.values();
								int next = 0;
								if (displayCase.getDisplay().getItem() instanceof com.wiliel.antiquarium.artifact.ArtifactItem artifact) {
									next = (artifact.kind().ordinal() + 1) % kinds.length;
								}
								displayCase.setDisplay(new net.minecraft.world.item.ItemStack(
									ModItems.artifact(kinds[next])));
							}
							Antiquarium.LOGGER.info("SMOKE: серверная витрина {}", level.getBlockEntity(casePos));
						});
					}
					nextPhase();
				}
			}
			case 4 -> {
				// кадр в момент вспышки установки и спокойный кадр после неё
				if (phaseTicks == 1 && casePos != null) {
					lookAt(client, casePos);
				}
				if (phaseTicks == 10) {
					screenshot();
				}
				if (phaseTicks >= 70) {
					var clientEntity = client.level.getBlockEntity(casePos);
					var serverEntity = client.getSingleplayerServer() == null ? null
						: client.getSingleplayerServer().overworld().getBlockEntity(casePos);
					boolean displayed = clientEntity instanceof DisplayCaseBlockEntity displayCase
						&& !displayCase.getDisplay().isEmpty();
					Antiquarium.LOGGER.info("SMOKE: трофей в витрине={} client={} server={}", displayed, clientEntity, serverEntity);
					screenshot();
					nextPhase();
				}
			}
			case 5 -> {
				if (phaseTicks >= 5) {
					Direction facing = client.player.getDirection();
					BlockPos corePos = client.player.blockPosition().relative(facing, 6)
						.relative(facing.getClockWise(), 3).below(3);
					moundCorePos = corePos;
					MinecraftServer server = client.getSingleplayerServer();
					if (server != null) {
						server.execute(() -> buildBurialMound(server, corePos));
					}
					serverCommand(client, "item replace entity @a weapon.mainhand with antiquarium:survey_goggles");
					nextPhase();
				}
			}
			case 6 -> {
				// до прямого обнаружения очки не должны показывать храм
				if (phaseTicks >= 30) {
					screenshot();
					MinecraftServer server = client.getSingleplayerServer();
					if (server != null && moundCorePos != null) {
						BlockPos core = moundCorePos;
						server.execute(() -> {
							var serverPlayer = server.getPlayerList().getPlayers().get(0);
							JournalHelper.discoverCore(server.overworld(), core, serverPlayer);
						});
					}
					nextPhase();
				}
			}
			case 7 -> {
				// после обнаружения очки рисуют голубой силуэт
				if (phaseTicks >= 25) {
					screenshot();
					nextPhase();
				}
			}
			case 8 -> {
				if (phaseTicks >= 5) {
					ItemStack stack = new ItemStack(ModItems.EXPEDITION_JOURNAL.get());
					JournalData data = JournalData.empty()
						.discover(SiteKind.BARROW).markCleared(SiteKind.BARROW).markOpened(SiteKind.BARROW)
						.withHint(SiteKind.BARROW, 5, java.util.Optional.of(new BlockPos(21, 74, -53)))
						.discover(SiteKind.SUN).withHint(SiteKind.SUN, 2, java.util.Optional.empty())
						.withHint(SiteKind.TIDE, 5, java.util.Optional.of(new BlockPos(-128, 63, 47)))
						.discover(SiteKind.FROST).markCleared(SiteKind.FROST);
					stack.set(com.wiliel.antiquarium.ModDataComponents.JOURNAL_DATA.get(), data);
					journalScreen = new ExpeditionJournalScreen(stack);
					tourStep = 0;
					tourTimer = 0;
					client.setScreenAndShow(journalScreen);
					nextPhase();
				}
			}
			case 9 -> runJournalTour(client);
			case 10 -> {
				MinecraftServer server = client.getSingleplayerServer();
				if (server != null) {
					server.execute(() -> {
						var serverPlayer = server.getPlayerList().getPlayers().get(0);
						var curios = top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(serverPlayer).orElse(null);
						if (curios == null) {
							Antiquarium.LOGGER.error("SMOKE: Curios-инвентарь не найден у игрока");
							return;
						}
						double before = serverPlayer.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
						curios.setEquippedCurio("charm", 0, new net.minecraft.world.item.ItemStack(
							ModItems.artifact(com.wiliel.antiquarium.artifact.ArtifactKind.CLAY_IDOL)));
						double after = serverPlayer.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
						Antiquarium.LOGGER.info("SMOKE: Curios charm надет, здоровье {} -> {}", before, after);
					});
				}
				nextPhase();
			}
			case 11 -> {
				if (phaseTicks >= 20) {
					client.setScreenAndShow(new InventoryScreen(client.player));
					nextPhase();
				}
			}
			case 12 -> {
				if (phaseTicks >= 15) {
					screenshot();
					nextPhase();
				}
			}
			case 13 -> {
				// Музейный каталог: демонстрационный снимок с найденными трофеями и витринами
				MuseumSyncPayload payload = new MuseumSyncPayload(
					java.util.List.of("clay_idol", "bronze_crow", "golden_egg", "barrow_crown", "sun_scarab", "tide_pearl", "void_eye"),
					java.util.List.of("dig_site", "dig_site", "dig_site", "temple:barrow", "temple:sun", "restoration", "temple:void"),
					java.util.List.of("golden_egg:1", "void_eye:1", "sun_scarab:1"),
					180 + 230 + 200, 28, 2);
				com.wiliel.antiquarium.client.ClientMuseumData.setForDebug(payload);
				museumScreen = new MuseumCatalogueScreen();
				client.setScreenAndShow(museumScreen);
				nextPhase();
			}
			case 14 -> {
				if (phaseTicks == 8) {
					screenshot();
				}
				if (phaseTicks >= 40) {
					Antiquarium.LOGGER.info("SMOKE: FPS в музее={}", client.getFps());
					double[] c = museumScreen.debugRowCenter(9);
					boolean handled = museumScreen.mouseClicked(new MouseButtonEvent(c[0], c[1],
						new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
					Antiquarium.LOGGER.info("SMOKE: клик по строке музея handled={} selected={}", handled, museumScreen.debugSelected());
					nextPhase();
				}
			}
			case 15 -> {
				if (phaseTicks >= 8) {
					screenshot();
					client.setScreenAndShow(null);
					MinecraftServer server = client.getSingleplayerServer();
					if (server != null) {
						server.execute(() -> {
							var serverPlayer = server.getPlayerList().getPlayers().get(0);
							serverPlayer.getInventory().add(new ItemStack(ModItems.POTTERY_SHARD.get(), 5));
							Antiquarium.LOGGER.info("SMOKE: выданы осколки керамики для реставрации");
						});
					}
					nextPhase();
				}
			}
			case 16 -> {
				if (phaseTicks >= 10) {
					restorationScreen = new RestorationScreen();
					client.setScreenAndShow(restorationScreen);
					nextPhase();
				}
			}
			case 17 -> {
				if (phaseTicks == 8) {
					screenshot();
				}
				if (phaseTicks >= 40) {
					Antiquarium.LOGGER.info("SMOKE: FPS в реставрации={}", client.getFps());
					// настоящий клик ЛКМ по строке «Глиняная фигурка» (индекс 0)
					double[] c = restorationScreen.debugSelectRowCenter(0);
					boolean handled = restorationScreen.mouseClicked(new MouseButtonEvent(c[0], c[1],
						new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
					Antiquarium.LOGGER.info("SMOKE: клик по рецепту реставрации handled={} puzzle={} awaiting={}",
						handled, restorationScreen.debugPuzzleActive(), restorationScreen.debugAwaitingStart());
					nextPhase();
				}
			}
			case 18 -> {
				if (phaseTicks >= 8) {
					screenshot();
					// до кнопки «Начать» клик по полю не запускает игру и не тратит ошибки
					double[] pre = restorationScreen.debugTileCenter(0);
					restorationScreen.mouseClicked(new MouseButtonEvent(pre[0], pre[1],
						new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
					Antiquarium.LOGGER.info("SMOKE: до «Начать» awaiting={} ошибки={}",
						restorationScreen.debugAwaitingStart(), restorationScreen.debugMistakes());
					double[] sc = restorationScreen.debugStartButtonCenter();
					boolean started = restorationScreen.mouseClicked(new MouseButtonEvent(sc[0], sc[1],
						new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
					Antiquarium.LOGGER.info("SMOKE: кнопка «Начать» handled={} awaiting={} puzzle={}",
						started, restorationScreen.debugAwaitingStart(), restorationScreen.debugPuzzleActive());
					// ошибочный клик по плитке (соседней с правильной) настоящим mouseClicked
					int wrong = (restorationScreen.debugCorrectSlot() + 1) % 4;
					double[] c = restorationScreen.debugTileCenter(wrong);
					restorationScreen.mouseClicked(new MouseButtonEvent(c[0], c[1],
						new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
					nextPhase();
				}
			}
			case 19 -> {
				if (phaseTicks >= 8) {
					screenshot();
					clickCorrectTile();
					nextPhase();
				}
			}
			case 20 -> {
				if (phaseTicks >= 4) {
					clickCorrectTile();
					nextPhase();
				}
			}
			case 21 -> {
				if (phaseTicks >= 4) {
					clickCorrectTile();
					nextPhase();
				}
			}
			case 22 -> {
				if (phaseTicks >= 12) {
					screenshot();
					nextPhase();
				}
			}
			case 23 -> {
				// Проверка реального сетевого запроса каталога (клиент → сервер → клиент)
				if (phaseTicks >= 5) {
					com.wiliel.antiquarium.client.ClientMuseumData.request();
					nextPhase();
				}
			}
			case 24 -> {
				if (phaseTicks >= 20) {
					MuseumSyncPayload snap = com.wiliel.antiquarium.client.ClientMuseumData.snapshot();
					Antiquarium.LOGGER.info("SMOKE: музей по сети snapshot={} found={} fame={}",
						snap != null, snap == null ? -1 : snap.found().size(), snap == null ? -1 : snap.totalFame());
					nextPhase();
				}
			}
			case 25 -> {
				// Полевой журнал (щуп): проверка «атласного» шрифта AtlasFont на третьем экране
				if (phaseTicks == 2) {
					client.setScreenAndShow(new FieldJournalScreen(client.level, client.player.blockPosition(), Direction.UP));
				}
				if (phaseTicks >= 40) {
					Antiquarium.LOGGER.info("SMOKE: FPS в полевом журнале={}", client.getFps());
					screenshot();
					nextPhase();
				}
			}
			case 26 -> {
				// Витрина столов и житель-археолог (текстуры профессии)
				if (phaseTicks == 1) {
					client.setScreenAndShow(null);
				}
				if (phaseTicks == 2) {
					Direction view = client.player.getDirection();
					BlockPos base = client.player.blockPosition().relative(view, 2);
					BlockPos left = base.relative(view.getCounterClockWise(), 2);
					BlockPos right = base.relative(view.getClockWise(), 2);
					showcasePos = base;
					MinecraftServer server = client.getSingleplayerServer();
					if (server != null) {
						float yaw = client.player.getYRot() + 180f;
						server.execute(() -> {
							var level = server.overworld();
							level.setBlock(left, com.wiliel.antiquarium.ModBlocks.CURATOR_DESK.get().defaultBlockState(), 3);
							level.setBlock(right, com.wiliel.antiquarium.ModBlocks.RESTORATION_TABLE.get().defaultBlockState(), 3);
							level.setBlock(base, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
							// старые жители от прошлых прогонов в мире smoke не нужны
							var stale = level.getEntitiesOfClass(net.minecraft.world.entity.npc.villager.Villager.class,
								new net.minecraft.world.phys.AABB(base).inflate(12.0));
							stale.forEach(net.minecraft.world.entity.Entity::discard);
							var villager = new net.minecraft.world.entity.npc.villager.Villager(
								net.minecraft.world.entity.EntityTypes.VILLAGER, level);
							villager.setPos(base.getX() + 0.5, base.getY(), base.getZ() + 0.5);
							villager.setVillagerData(new net.minecraft.world.entity.npc.villager.VillagerData(
								villager.getVillagerData().type(),
								com.wiliel.antiquarium.ModVillagers.ARCHAEOLOGIST, 2));
							villager.setYRot(yaw);
							villager.setYHeadRot(yaw);
							villager.setPersistenceRequired();
							level.addFreshEntity(villager);
						});
					}
				}
				if (phaseTicks >= 4 && showcasePos != null) {
					lookAt(client, showcasePos);
				}
				if (phaseTicks >= 20) {
					screenshot();
					nextPhase();
				}
			}
			case 27 -> miniGameGallery(client, 0);
			case 28 -> miniGameGallery(client, 1);
			case 29 -> miniGameGallery(client, 2);
			case 30 -> miniGameGallery(client, 3);
			case 31 -> miniGameGallery(client, 4);
			case 32 -> miniGameGallery(client, 5);
			case 33 -> miniGameGallery(client, 6);
			case 34 -> miniGameGallery(client, 7);
			default -> {
				client.setScreenAndShow(null);
				client.stop();
			}
		}
	}

	/** Галерея мини-игр реставрации: кадр каждой игры + прохождение (где можно — настоящими кликами мыши). */
	private static void miniGameGallery(Minecraft client, int ordinal) {
		if (phaseTicks == 2) {
			restorationScreen = new RestorationScreen();
			client.setScreenAndShow(restorationScreen);
			restorationScreen.debugStart(ordinal);
		}
		if (phaseTicks == 14) {
			Antiquarium.LOGGER.info("SMOKE: мини-игра {} ({}) активна={}", ordinal,
				restorationScreen.debugGameName(), restorationScreen.debugPuzzleActive());
			screenshot();
		}
		boolean timingGame = ordinal == 1 || ordinal == 3;
		if (phaseTicks == 18 && !timingGame) {
			boolean realClicks = ordinal == 2 || ordinal == 4 || ordinal == 5 || ordinal == 6 || ordinal == 7;
			if (realClicks) {
				solveMiniGameWithClicks();
			} else {
				for (int i = 0; i < 3 && restorationScreen.debugPuzzleActive(); i++) {
					restorationScreen.debugSolveRound();
				}
			}
			Antiquarium.LOGGER.info("SMOKE: мини-игра {} пройдена={} раунд={} ошибки={}", ordinal,
				!restorationScreen.debugPuzzleActive(), restorationScreen.debugRound(),
				restorationScreen.debugMistakes());
		}
		if (timingGame && phaseTicks >= 18 && restorationScreen.debugPuzzleActive()) {
			boolean ready = ordinal == 1 ? restorationScreen.debugForgeReady() : restorationScreen.debugPrismReady();
			if (ready) {
				smokeClick(ordinal == 1 ? restorationScreen.debugForgeCenter() : restorationScreen.debugPrismCenter());
			}
			if (!restorationScreen.debugPuzzleActive() || phaseTicks > 220) {
				if (restorationScreen.debugPuzzleActive()) {
					for (int i = 0; i < 3; i++) {
						restorationScreen.debugSolveRound();
					}
				}
				Antiquarium.LOGGER.info("SMOKE: мини-игра {} пройдена={} раунд={} ошибки={}", ordinal,
					!restorationScreen.debugPuzzleActive(), restorationScreen.debugRound(),
					restorationScreen.debugMistakes());
				nextPhase();
			}
			return;
		}
		if (!timingGame && phaseTicks == 26) {
			nextPhase();
		}
	}

	private static void smokeClick(double[] c) {
		restorationScreen.mouseClicked(new MouseButtonEvent(c[0], c[1],
			new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
	}

	private static void solveMiniGameWithClicks() {
		switch (restorationScreen.debugGameName()) {
			case "bone_harp" -> {
				for (int r = 0; r < 3 && restorationScreen.debugPuzzleActive(); r++) {
					for (int guard = 0; guard < 12; guard++) {
						restorationScreen.debugMelodySkipPlayback();
						int key = restorationScreen.debugMelodyNextKey();
						if (key < 0) {
							break;
						}
						smokeClick(restorationScreen.debugMelodyKeyCenter(key));
						if (!restorationScreen.debugPuzzleActive()) {
							break;
						}
					}
				}
			}
			case "shaman_mask" -> {
				// 3 жизни на каждую доску: по 2 ошибки в первых двух раундах (всего 4) — успех
				for (int r = 0; r < 3 && restorationScreen.debugPuzzleActive(); r++) {
					int roundIndex = restorationScreen.debugRound();
					if (r < 2) {
						restorationScreen.debugMistake();
						restorationScreen.debugMistake();
						Antiquarium.LOGGER.info("SMOKE: маска шамана раунд {} ошибки на доске={} всего={} активна={}",
							r + 1, restorationScreen.debugMistakesShown(), restorationScreen.debugMistakes(),
							restorationScreen.debugPuzzleActive());
					}
					for (int guard = 0; guard < 12 && restorationScreen.debugPuzzleActive()
						&& restorationScreen.debugRound() == roundIndex; guard++) {
						int[] pair = restorationScreen.debugPairIndices();
						if (pair == null) {
							break;
						}
						smokeClick(restorationScreen.debugPairCardCenter(pair[0]));
						smokeClick(restorationScreen.debugPairCardCenter(pair[1]));
					}
				}
			}
			case "obsidian_tear" -> {
				int wrong = (restorationScreen.debugMirrorCorrectSlot() + 1) % 4;
				smokeClick(restorationScreen.debugMirrorSlotCenter(wrong));
				for (int r = 0; r < 4 && restorationScreen.debugPuzzleActive(); r++) {
					smokeClick(restorationScreen.debugMirrorSlotCenter(restorationScreen.debugMirrorCorrectSlot()));
				}
			}
			case "astrolabe" -> {
				for (int r = 0; r < 4 && restorationScreen.debugPuzzleActive(); r++) {
					for (int ring = 0; ring < 3; ring++) {
						int clicks = restorationScreen.debugRingClicks(ring);
						for (int k = 0; k < clicks; k++) {
							smokeClick(restorationScreen.debugRingCenter(ring));
						}
					}
				}
			}
			case "golden_egg" -> {
				for (int r = 0; r < 4 && restorationScreen.debugPuzzleActive(); r++) {
					restorationScreen.debugShellSkipToAnswer();
					smokeClick(restorationScreen.debugShellSlotCenter(restorationScreen.debugShellWinner()));
				}
			}
			default -> {
				for (int i = 0; i < 3 && restorationScreen.debugPuzzleActive(); i++) {
					restorationScreen.debugSolveRound();
				}
			}
		}
	}

	private static void buildBurialMound(MinecraftServer server, BlockPos corePos) {
		var level = server.overworld();
		var core = com.wiliel.antiquarium.ModBlocks.BURIAL_CORE.get();
		var dig = com.wiliel.antiquarium.ModBlocks.DIG_SITE.get();
		level.setBlock(corePos, core.defaultBlockState(), 3);
		for (BlockPos offset : SiteKind.BARROW.digOffsets()) {
			level.setBlock(corePos.offset(offset),
				dig.defaultBlockState().setValue(com.wiliel.antiquarium.block.DigSiteBlock.LAYER, 1), 3);
		}
		Antiquarium.LOGGER.info("SMOKE: курган заложен в {}", corePos);
	}

	/** Тур по дневнику: кадры открытия, все страницы, подсказки, перелистывание в обе стороны. */
	private static void runJournalTour(Minecraft client) {
		if (journalScreen == null) {
			nextPhase();
			return;
		}
		tourTimer++;
		try {
			client.gui.hud.getChat().clearMessages(true);
		} catch (RuntimeException ignored) {
		}
		switch (tourStep) {
			case 0 -> {
				if (tourTimer == 3) {
					screenshot();
				}
				if (tourTimer >= 6) {
					nextTourStep();
				}
			}
			case 1 -> {
				if (tourTimer == 3) {
					screenshot();
				}
				if (tourTimer >= 6) {
					nextTourStep();
				}
			}
			case 2 -> {
				if (tourTimer == 3) {
					screenshot();
				}
				if (tourTimer >= 5) {
					nextTourStep();
				}
			}
			case 3 -> {
				// разворот 0: форзац + титульная страница после завершения анимации открытия
				if (tourTimer >= 4) {
					screenshot();
					journalScreen.debugOpenSpread(1);
					nextTourStep();
				}
			}
			case 4 -> shotAndSpread(2);
			case 5 -> shotAndSpread(3);
			case 6 -> shotAndSpread(4);
			case 7 -> shotAndSpread(5);
			case 8 -> shotAndSpread(6);
			case 9 -> {
				if (tourTimer >= 6) {
					screenshot();
					journalScreen.debugOpenSpread(1);
					nextTourStep();
				}
			}
			case 10 -> {
				// перелистывание вперёд: разворот 1 -> 2 НАСТОЯЩИМ кликом ЛКМ по стрелке
				if (tourTimer == 1) {
					double[] c = journalScreen.debugArrowCenter(true);
					boolean handled = journalScreen.mouseClicked(new MouseButtonEvent(c[0], c[1],
						new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
					Antiquarium.LOGGER.info("SMOKE: клик по стрелке вперёд handled={} spread={}", handled, journalScreen.debugSpread());
				}
				if (tourTimer == 11) {
					screenshot();
				}
				if (tourTimer >= 26) {
					boolean ok = journalScreen.debugSpread() == 2;
					Antiquarium.LOGGER.info("SMOKE: после клика вперёд разворот 2={}", ok);
					screenshot();
					nextTourStep();
				}
			}
			case 11 -> {
				// перелистывание назад: разворот 2 -> 1 клавишей LEFT
				if (tourTimer == 1) {
					journalScreen.debugOpenSpread(2);
					boolean handled = journalScreen.keyPressed(new KeyEvent(InputConstants.KEY_LEFT, 0, 0));
					Antiquarium.LOGGER.info("SMOKE: клавиша LEFT handled={} target={}", handled, journalScreen.debugSpread());
				}
				if (tourTimer == 11) {
					screenshot();
				}
				if (tourTimer >= 26) {
					Antiquarium.LOGGER.info("SMOKE: после клавиши LEFT разворот 1={}", journalScreen.debugSpread() == 1);
					screenshot();
					nextTourStep();
				}
			}
			case 12 -> {
				// подсказка кургана (левый лист разворота 3): настоящий клик по полосе подсказки 5 -> 4
				if (tourTimer == 1) {
					journalScreen.debugOpenSpread(3);
				}
				if (tourTimer == 4) {
					double[] c = journalScreen.debugHintCenter(false);
					boolean handled = journalScreen.mouseClicked(new MouseButtonEvent(c[0], c[1],
						new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
					Antiquarium.LOGGER.info("SMOKE: клик по подсказке handled={}", handled);
				}
				if (tourTimer == 9) {
					screenshot();
					nextTourStep();
				}
			}
			case 13 -> {
				// прыжок по точке-индикатору через два разворота (0 -> 2)
				if (tourTimer == 1) {
					journalScreen.debugOpenSpread(0);
				}
				if (tourTimer == 3) {
					double[] c = journalScreen.debugDotCenter(2);
					boolean handled = journalScreen.mouseClicked(new MouseButtonEvent(c[0], c[1],
						new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
					Antiquarium.LOGGER.info("SMOKE: клик по точке 2 handled={}", handled);
				}
				if (tourTimer == 32) {
					screenshot();
				}
				if (tourTimer >= 52) {
					Antiquarium.LOGGER.info("SMOKE: прыжок на разворот 2={}", journalScreen.debugSpread() == 2);
					screenshot();
					nextTourStep();
				}
			}
			default -> {
				client.setScreenAndShow(null);
				nextPhase();
			}
		}
	}

	private static void shotAndSpread(int nextSpread) {
		if (tourTimer >= 6) {
			screenshot();
			journalScreen.debugOpenSpread(nextSpread);
			nextTourStep();
		}
	}

	/** Настоящий клик ЛКМ по правильной плитке головоломки (проверяет mouseClicked и button()==1). */
	private static void clickCorrectTile() {
		int slot = restorationScreen.debugCorrectSlot();
		double[] c = restorationScreen.debugTileCenter(slot);
		boolean handled = restorationScreen.mouseClicked(new MouseButtonEvent(c[0], c[1],
			new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
		Antiquarium.LOGGER.info("SMOKE: клик по плитке {} handled={} puzzle={}", slot, handled, restorationScreen.debugPuzzleActive());
	}

	private static void lookAt(Minecraft client, BlockPos pos) {
		if (client.player == null) {
			return;
		}
		Vec3 eye = client.player.getEyePosition();
		double dx = pos.getX() + 0.5 - eye.x;
		double dy = pos.getY() + 0.62 - eye.y;
		double dz = pos.getZ() + 0.5 - eye.z;
		float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
		float pitch = (float) (-Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))));
		client.player.setYRot(yaw);
		client.player.setYHeadRot(yaw);
		client.player.setXRot(pitch);
	}

	private static void nextTourStep() {
		tourStep++;
		tourTimer = 0;
	}

	private static void nextPhase() {
		phase++;
		phaseTicks = 0;
	}

	private static boolean held(Minecraft client, Item item) {
		return client.player != null && client.player.getMainHandItem().getItem() == item;
	}

	private static void serverCommand(Minecraft client, String command) {
		MinecraftServer server = client.getSingleplayerServer();
		if (server == null) {
			Antiquarium.LOGGER.error("SMOKE: нет встроенного сервера для команды {}", command);
			return;
		}
		server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
	}

	private static void interact(Minecraft client, BlockPos pos) {
		BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
		var result = client.gameMode.useItemOn(client.player, InteractionHand.MAIN_HAND, hit);
		Antiquarium.LOGGER.info("SMOKE interact {} -> {}, hand={}", pos, result, client.player.getMainHandItem());
	}

	private static void screenshot() {
		Screenshot.grab(Minecraft.getInstance(), false);
	}
}
