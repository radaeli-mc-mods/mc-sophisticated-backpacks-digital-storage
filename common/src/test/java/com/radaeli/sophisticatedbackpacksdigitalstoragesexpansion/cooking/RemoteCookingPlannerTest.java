package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.cooking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.cooking.RemoteCookingPlanner.FuelPreference;

class RemoteCookingPlannerTest {
    @Test
    void coalVariationsComeBeforeOtherFuels() {
        assertEquals(FuelPreference.COAL, RemoteCookingPlanner.preference(true, false, true, "coal"));
        assertEquals(FuelPreference.CHARCOAL, RemoteCookingPlanner.preference(false, true, true, "charcoal"));
        assertEquals(FuelPreference.COAL_VARIANT, RemoteCookingPlanner.preference(false, false, true, "anthracite"));
        assertEquals(FuelPreference.COAL_NAMED, RemoteCookingPlanner.preference(false, false, false, "coal_block"));
        assertEquals(FuelPreference.COAL_NAMED, RemoteCookingPlanner.preference(false, false, false, "block/charcoal"));
        assertEquals(FuelPreference.OTHER, RemoteCookingPlanner.preference(false, false, false, "oak_planks"));
        assertEquals(FuelPreference.OTHER, RemoteCookingPlanner.preference(false, false, false, "charcoaled_sign"));
        assertTrue(FuelPreference.COAL.compareTo(FuelPreference.CHARCOAL) < 0);
        assertTrue(FuelPreference.COAL_NAMED.compareTo(FuelPreference.OTHER) < 0);
    }

    @Test
    void batchCyclesAndDefaultsToEight() {
        assertEquals(8, RemoteCookingPlanner.sanitizeBatch(0));
        assertEquals(8, RemoteCookingPlanner.sanitizeBatch(7));
        assertEquals(16, RemoteCookingPlanner.nextBatch(8));
        assertEquals(1, RemoteCookingPlanner.nextBatch(64));
        assertEquals(8, RemoteCookingPlanner.nextBatch(1));
    }

    @Test
    void requestRespectsBatchStackLimitAndAvailability() {
        assertEquals(8, RemoteCookingPlanner.fuelRequest(8, 64, 1_000));
        assertEquals(1, RemoteCookingPlanner.fuelRequest(8, 1, 1_000));
        assertEquals(3, RemoteCookingPlanner.fuelRequest(64, 64, 3));
        assertEquals(0, RemoteCookingPlanner.fuelRequest(8, 64, 0));
    }

    @Test
    void networkIsConsultedOnlyForARealNeed() {
        assertTrue(RemoteCookingPlanner.shouldPullRemoteFuel(true, true, true, true));
        assertTrue(RemoteCookingPlanner.shouldPullRemoteFuel(true, true, false, false));
        assertFalse(RemoteCookingPlanner.shouldPullRemoteFuel(true, true, false, true));
        assertFalse(RemoteCookingPlanner.shouldPullRemoteFuel(false, true, true, false));
        assertFalse(RemoteCookingPlanner.shouldPullRemoteFuel(true, false, true, false));
    }
}
