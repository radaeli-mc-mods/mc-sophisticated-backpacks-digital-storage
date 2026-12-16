package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class InfinityBoosterCoverageTest {
    private static final InfinityBoosterCoverage.Card NONE = InfinityBoosterCoverage.Card.NONE;
    private static final InfinityBoosterCoverage.Card INFINITY = InfinityBoosterCoverage.Card.INFINITY;
    private static final InfinityBoosterCoverage.Card DIMENSION = InfinityBoosterCoverage.Card.DIMENSION;

    @Test
    void withoutACardTheNativeRangeAndDimensionApply() {
        assertTrue(InfinityBoosterCoverage.covers(NONE, true, true));
        assertFalse(InfinityBoosterCoverage.covers(NONE, true, false));
        assertFalse(InfinityBoosterCoverage.covers(NONE, false, true));
        assertFalse(InfinityBoosterCoverage.covers(NONE, false, false));
    }

    @Test
    void infinityCardIgnoresDistanceOnlyInTheSameDimension() {
        assertTrue(InfinityBoosterCoverage.covers(INFINITY, true, false));
        assertTrue(InfinityBoosterCoverage.covers(INFINITY, true, true));
        assertFalse(InfinityBoosterCoverage.covers(INFINITY, false, false));
        assertFalse(InfinityBoosterCoverage.covers(INFINITY, false, true));
    }

    @Test
    void dimensionCardIgnoresDistanceAndDimension() {
        assertTrue(InfinityBoosterCoverage.covers(DIMENSION, true, true));
        assertTrue(InfinityBoosterCoverage.covers(DIMENSION, true, false));
        assertTrue(InfinityBoosterCoverage.covers(DIMENSION, false, true));
        assertTrue(InfinityBoosterCoverage.covers(DIMENSION, false, false));
    }
}
