package com.wiliel.antiquarium.artifact;

import com.wiliel.antiquarium.Antiquarium;
import com.wiliel.antiquarium.ModItems;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import top.theillusivec4.curios.api.CuriosApi;

/**
 * Сеты реликвий (работают, когда нужные трофеи одновременно надеты в Curios):
 * «Хранитель пустоты» (Жемчужина прилива + Око пустоты) — медленное падение;
 * «Пепел и лёд» (Пепельная печать + Ледяная слеза) — огнестойкость;
 * «Владыка храмов» (все 7 реликвий-наград) — +2 удачи.
 */
public final class RelicSets {
	public enum SetKind {
		VOID_KEEPER("void_keeper", List.of(ArtifactKind.TIDE_PEARL, ArtifactKind.VOID_EYE)),
		ASH_AND_ICE("ash_and_ice", List.of(ArtifactKind.EMBER_SIGIL, ArtifactKind.FROST_TEAR)),
		TEMPLE_LORD("temple_lord", List.of(ArtifactKind.BARROW_CROWN, ArtifactKind.SUN_SCARAB,
			ArtifactKind.TIDE_PEARL, ArtifactKind.JADE_MASK, ArtifactKind.FROST_TEAR,
			ArtifactKind.EMBER_SIGIL, ArtifactKind.VOID_EYE));

		private final String id;
		private final List<ArtifactKind> required;

		SetKind(String id, List<ArtifactKind> required) {
			this.id = id;
			this.required = required;
		}

		public String id() {
			return id;
		}

		public List<ArtifactKind> required() {
			return required;
		}

		public String nameKey() {
			return "set.antiquarium." + id + ".name";
		}

		public String descriptionKey() {
			return "set.antiquarium." + id + ".desc";
		}
	}

	private static final Map<UUID, Set<SetKind>> LAST_ACTIVE = new java.util.concurrent.ConcurrentHashMap<>();
	private static final net.minecraft.resources.Identifier LUCK_ID = Antiquarium.id("set/temple_lord_luck");

	private RelicSets() {
	}

	/** Чистая функция для тестов: какие сеты активны при данном наборе надетых предметов. */
	public static Set<SetKind> activeSets(Collection<Item> wornItems) {
		List<Item> items = new ArrayList<>(wornItems);
		Set<SetKind> active = EnumSet.noneOf(SetKind.class);
		for (SetKind set : SetKind.values()) {
			boolean complete = true;
			for (ArtifactKind kind : set.required) {
				Item needed = ModItems.artifact(kind);
				boolean has = items.stream().anyMatch(item -> item == needed);
				if (!has) {
					complete = false;
					break;
				}
			}
			if (complete) {
				active.add(set);
			}
		}
		return active;
	}

	public static void onPlayerTick(PlayerTickEvent.Post event) {
		if (!(event.getEntity() instanceof ServerPlayer player)) {
			return;
		}
		if (player.tickCount % 20 != 0) {
			return;
		}
		apply(player);
	}

	private static List<Item> wornCurios(ServerPlayer player) {
		List<Item> items = new ArrayList<>();
		try {
			CuriosApi.getCuriosInventory(player).ifPresent(inventory -> inventory.getCurios().values().forEach(handler -> {
				var stacks = handler.getStacks();
				for (int i = 0; i < stacks.getSlots(); i++) {
					var stack = stacks.getStackInSlot(i);
					if (!stack.isEmpty()) {
						items.add(stack.getItem());
					}
				}
			}));
		} catch (RuntimeException ignored) {
		}
		return items;
	}

	public static void apply(ServerPlayer player) {
		Set<SetKind> active = activeSets(wornCurios(player));
		UUID id = player.getUUID();
		Set<SetKind> previous = LAST_ACTIVE.getOrDefault(id, EnumSet.noneOf(SetKind.class));
		if (!previous.equals(active)) {
			for (SetKind set : active) {
				if (!previous.contains(set)) {
					player.sendOverlayMessage(Component.translatable("message.antiquarium.set_active",
						Component.translatable(set.nameKey())));
					player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
						SoundSource.PLAYERS, 0.9f, 1.25f);
				}
			}
			if (active.isEmpty()) {
				LAST_ACTIVE.remove(id);
			} else {
				LAST_ACTIVE.put(id, EnumSet.copyOf(active));
			}
		}
		// Эффекты обновляются, пока сет надет; после снятия сами истекают за 2.5 секунды.
		if (active.contains(SetKind.VOID_KEEPER)) {
			refresh(player, MobEffects.SLOW_FALLING);
		}
		if (active.contains(SetKind.ASH_AND_ICE)) {
			refresh(player, MobEffects.FIRE_RESISTANCE);
		}
		boolean lord = active.contains(SetKind.TEMPLE_LORD);
		AttributeInstance luck = player.getAttribute(Attributes.LUCK);
		if (luck != null) {
			luck.removeModifier(LUCK_ID);
			if (lord) {
				luck.addTransientModifier(new AttributeModifier(LUCK_ID, 2.0, AttributeModifier.Operation.ADD_VALUE));
			}
		}
	}

	private static void refresh(ServerPlayer player, Holder<MobEffect> effect) {
		MobEffectInstance current = player.getEffect(effect);
		if (current == null || current.getDuration() < 25) {
			player.addEffect(new MobEffectInstance(effect, 50, 0, true, false, true));
		}
	}

	public static int luckBonus(ServerPlayer player) {
		AttributeInstance luck = player.getAttribute(Attributes.LUCK);
		if (luck == null) {
			return 0;
		}
		AttributeModifier modifier = luck.getModifier(LUCK_ID);
		return modifier == null ? 0 : (int) Math.round(modifier.amount());
	}

	public static void clearCache(UUID playerId) {
		LAST_ACTIVE.remove(playerId);
	}

	/** Для тестов: сбросить кэш активных сетов. */
	public static void clearAll() {
		LAST_ACTIVE.clear();
	}
}
