package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.xp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.xp.XpTransferPlanner.FluidCandidate;

class XpTransferPlannerTest {
    @Test
    void matchesVanillaExperiencePerLevelAndHandlesHighLevels() {
        assertEquals(0L, XpTransferPlanner.experienceForLevel(0));
        assertEquals(7L, XpTransferPlanner.experienceForLevel(1));
        assertEquals(315L, XpTransferPlanner.experienceForLevel(15));
        assertEquals(1395L, XpTransferPlanner.experienceForLevel(30));
        assertEquals(5345L, XpTransferPlanner.experienceForLevel(50));
        assertEquals(2920L, XpTransferPlanner.pointsToTakeForTargetLevel(2425L, 50));
        assertEquals(3950L, XpTransferPlanner.pointsToStoreForTargetLevel(5345L, 30));
        assertEquals(0L, XpTransferPlanner.pointsToStoreForTargetLevel(100L, 30));
        assertTrue(XpTransferPlanner.experienceForLevel(1_000_000) > Integer.MAX_VALUE);
    }

    @Test
    void convertsAndAlignsMultiplesOfTwentyWithoutLoss() {
        assertEquals(200L, XpTransferPlanner.pointsToMb(10L));
        assertEquals(0L, XpTransferPlanner.mbToWholePoints(19L));
        assertEquals(2L, XpTransferPlanner.mbToWholePoints(59L));
        assertEquals(40L, XpTransferPlanner.alignDownToPointMb(59L));
        assertEquals(40, XpTransferPlanner.alignDownToPointMb(59));
        assertEquals(0, XpTransferPlanner.alignDownToPointMb(19));
        long saturated = XpTransferPlanner.pointsToMb(Long.MAX_VALUE);
        assertEquals(0L, saturated % XpTransferPlanner.MB_PER_XP);
    }

    @Test
    void chunksUncappedRequestsSafelyInMultiplesOfTwenty() {
        long hugeMb = 2_500_000_040L;
        assertEquals(XpTransferPlanner.MAX_CHUNK_MB, XpTransferPlanner.nextChunkMb(hugeMb));
        long second = hugeMb - XpTransferPlanner.nextChunkMb(hugeMb);
        assertEquals(XpTransferPlanner.MAX_CHUNK_MB, XpTransferPlanner.nextChunkMb(second));
        long third = second - XpTransferPlanner.nextChunkMb(second);
        assertEquals(500_000_040, XpTransferPlanner.nextChunkMb(third));
        assertEquals(0, XpTransferPlanner.nextChunkMb(19L));
    }

    @Test
    void ordersExistingXpFluidsByAmountDescendingWithStableTieBreak() {
        var ordered = XpTransferPlanner.orderExistingXpFluidsForCombine(List.of(
                new FluidCandidate<>("mob_grinding:xp", 1_000L, 0),
                new FluidCandidate<>("sophisticatedcore:xp_still", 50_000L, 1),
                new FluidCandidate<>("create:experience", 50_000L, 2),
                new FluidCandidate<>("empty", 0L, 3)));
        assertEquals(List.of("sophisticatedcore:xp_still", "create:experience", "mob_grinding:xp"),
                ordered.stream().map(FluidCandidate::key).toList());
    }

    @Test
    void calculatesMendingNeedsAndRepairedDurability() {
        assertEquals(0, XpTransferPlanner.mendingPointsNeeded(0, 2.0F, 10));
        assertEquals(5, XpTransferPlanner.mendingPointsNeeded(10, 2.0F, 10));
        assertEquals(1, XpTransferPlanner.mendingPointsNeeded(1, 2.0F, 10));
        assertEquals(10, XpTransferPlanner.mendingPointsNeeded(100, 2.0F, 10));
        assertEquals(10, XpTransferPlanner.mendingDamageRepaired(100, 2.0F));
    }
}
