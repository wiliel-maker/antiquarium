package com.wiliel.antiquarium.restoration;

import com.wiliel.antiquarium.ModItems;
import com.wiliel.antiquarium.artifact.ArtifactKind;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.Item;
import org.jspecify.annotations.Nullable;

/**
 * Рецепты реставрационного стола: трофей собирается только из осколков
 * (без катализаторов вроде клея, золота или яиц). 8 трофеев.
 */
public final class RestorationRecipes {
	public record Recipe(ArtifactKind kind, Map<Item, Integer> cost) {
		public int totalShards() {
			return cost.values().stream().mapToInt(Integer::intValue).sum();
		}
	}

	private static final List<Recipe> RECIPES = List.of(
		recipe(ArtifactKind.CLAY_IDOL, ModItems.POTTERY_SHARD.get(), 3),
		recipe(ArtifactKind.BRONZE_CROW, ModItems.METAL_FRAGMENT.get(), 3),
		recipe(ArtifactKind.BONE_HARP, ModItems.BONE_FRAGMENT.get(), 2),
		recipe(ArtifactKind.GLASS_PRISM, ModItems.GLASS_SHARD.get(), 3),
		recipe(ArtifactKind.SHAMAN_MASK, ModItems.BONE_FRAGMENT.get(), 3),
		recipe(ArtifactKind.OBSIDIAN_TEAR, ModItems.GLASS_SHARD.get(), 2),
		recipe(ArtifactKind.ASTROLABE, ModItems.METAL_FRAGMENT.get(), 4),
		recipe(ArtifactKind.GOLDEN_EGG, ModItems.METAL_FRAGMENT.get(), 4)
	);

	private RestorationRecipes() {
	}

	private static Recipe recipe(ArtifactKind kind, Item item, int count) {
		Map<Item, Integer> cost = new LinkedHashMap<>();
		cost.put(item, count);
		return new Recipe(kind, cost);
	}

	public static List<Recipe> all() {
		return RECIPES;
	}

	@Nullable
	public static Recipe byOrdinal(int ordinal) {
		if (ordinal < 0 || ordinal >= RECIPES.size()) {
			return null;
		}
		return RECIPES.get(ordinal);
	}

	@Nullable
	public static Recipe byKind(ArtifactKind kind) {
		for (Recipe recipe : RECIPES) {
			if (recipe.kind() == kind) {
				return recipe;
			}
		}
		return null;
	}
}
