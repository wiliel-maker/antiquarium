package com.wiliel.antiquarium.artifact;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ArtifactKindTest {
	@Test
	void idsAreUnique() {
		Set<String> ids = new HashSet<>();
		for (ArtifactKind kind : ArtifactKind.values()) {
			assertTrue(ids.add(kind.id()), () -> "duplicate id: " + kind.id());
		}
	}

	@Test
	void weightsAndValuesArePositive() {
		for (ArtifactKind kind : ArtifactKind.values()) {
			assertTrue(kind.value() > 0, () -> kind + " must have a positive value");
			if (kind.rollable()) {
				assertTrue(kind.weight() > 0, () -> kind + " must have a positive weight");
			} else {
				assertEquals(0, kind.weight(), () -> kind + " is a structure-only reward and must have weight 0");
			}
		}
	}

	@Test
	void everyRollableKindIsReachableAndTreasureIsNotRolled() {
		Set<ArtifactKind> seen = new HashSet<>();
		for (int roll = 0; roll < ArtifactKind.totalWeight(); roll++) {
			seen.add(ArtifactKind.pick(roll));
		}
		for (ArtifactKind kind : ArtifactKind.values()) {
			if (kind.rollable()) {
				assertTrue(seen.contains(kind), () -> kind + " must be rolled from regular dig sites");
			} else {
				assertTrue(!seen.contains(kind), () -> kind + " must not be rolled from regular dig sites");
			}
		}
	}

	@Test
	void commonFindingsAreMoreFrequentThanEpicOnes() {
		int common = 0;
		int epic = 0;
		for (int roll = 0; roll < ArtifactKind.totalWeight(); roll++) {
			ArtifactKind kind = ArtifactKind.pick(roll);
			if (kind == ArtifactKind.CLAY_IDOL || kind == ArtifactKind.BRONZE_CROW) {
				common++;
			} else if (kind == ArtifactKind.OBSIDIAN_TEAR || kind == ArtifactKind.GOLDEN_EGG) {
				epic++;
			}
		}
		int finalCommon = common;
		int finalEpic = epic;
		assertTrue(common > epic * 2, () -> "common=" + finalCommon + " epic=" + finalEpic);
	}
}
