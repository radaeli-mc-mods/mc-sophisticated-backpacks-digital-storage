package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.energy;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

class EnergyTransferPlannerTest {
    @Test
    void followsNativeRateAndScalesItToTheOperationInterval() {
        assertEquals(200L, EnergyTransferPlanner.fePerTick(20, 10));
        assertEquals(0L, EnergyTransferPlanner.fePerTick(0, 10));
        assertEquals(0L, EnergyTransferPlanner.fePerTick(20, 0));
        assertEquals(2_000L, EnergyTransferPlanner.operationBudget(200L,
                EnergyTransferPlanner.OPERATION_INTERVAL_TICKS));
        assertEquals(0L, EnergyTransferPlanner.operationBudget(200L, 0));
        assertEquals(Long.MAX_VALUE, EnergyTransferPlanner.operationBudget(Long.MAX_VALUE / 2, 10));
        assertEquals(Long.MAX_VALUE, EnergyTransferPlanner.fePerTick(Long.MAX_VALUE, 3));
    }

    @Test
    void keepsTheReserveFloorOfTheNetwork() {
        assertEquals(800L, EnergyTransferPlanner.availableAboveReserve(1_000L, 1_000L, 0.2D));
        assertEquals(0L, EnergyTransferPlanner.availableAboveReserve(200L, 1_000L, 0.2D));
        assertEquals(0L, EnergyTransferPlanner.availableAboveReserve(150L, 1_000L, 0.2D));
        assertEquals(1_000L, EnergyTransferPlanner.availableAboveReserve(1_000L, 1_000L, 0.0D));
        assertEquals(0L, EnergyTransferPlanner.availableAboveReserve(1_000L, 1_000L, 1.0D));
        // Rounding the floor up never lets the reserve be undercut by a fraction.
        assertEquals(1L, EnergyTransferPlanner.reserveFloor(3L, 0.2D));
        assertEquals(2L, EnergyTransferPlanner.availableAboveReserve(3L, 3L, 0.2D));
        // Unknown capacity keeps no reserve; invalid ratios are clamped.
        assertEquals(500L, EnergyTransferPlanner.availableAboveReserve(500L, 0L, 0.2D));
        assertEquals(0L, EnergyTransferPlanner.availableAboveReserve(500L, 500L, 7.0D));
        assertEquals(500L, EnergyTransferPlanner.availableAboveReserve(500L, 500L, Double.NaN));
        assertEquals(0L, EnergyTransferPlanner.availableAboveReserve(-5L, 500L, 0.2D));
        assertEquals(Long.MAX_VALUE - EnergyTransferPlanner.reserveFloor(Long.MAX_VALUE, 0.2D),
                EnergyTransferPlanner.availableAboveReserve(Long.MAX_VALUE, Long.MAX_VALUE, 0.2D));
    }

    @Test
    void convertsAppliedEnergisticsPowerWithoutPromisingFractions() {
        assertEquals(10L, EnergyTransferPlanner.aeToFe(5.0D));
        assertEquals(3L, EnergyTransferPlanner.aeToFe(1.9D));
        assertEquals(0L, EnergyTransferPlanner.aeToFe(-1.0D));
        assertEquals(0L, EnergyTransferPlanner.aeToFe(Double.NaN));
        assertEquals(2.5D, EnergyTransferPlanner.feToAe(5L));
        assertEquals(0.0D, EnergyTransferPlanner.feToAe(0L));
    }

    @Test
    void splitsOnlyTheDeficitInPriorityOrder() {
        assertEquals(List.of(300L, 0L), EnergyTransferPlanner.split(300L, List.of(500L, 900L)));
        assertEquals(List.of(500L, 250L), EnergyTransferPlanner.split(750L, List.of(500L, 900L)));
        assertEquals(List.of(500L, 900L), EnergyTransferPlanner.split(5_000L, List.of(500L, 900L)));
        assertEquals(List.of(0L, 400L), EnergyTransferPlanner.split(400L, List.of(0L, 900L)));
        assertEquals(List.of(0L, 0L), EnergyTransferPlanner.split(-1L, List.of(500L, 900L)));
        assertEquals(List.of(0L, 10L), EnergyTransferPlanner.split(10L, Arrays.asList(null, 900L)));
        assertEquals(750L, EnergyTransferPlanner.total(List.of(500L, 250L)));
        assertEquals(Long.MAX_VALUE, EnergyTransferPlanner.total(List.of(Long.MAX_VALUE, 5L)));
    }
}
