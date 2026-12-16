package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics;

import org.junit.jupiter.api.Test;

import static com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionBadgeLayout.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConnectionBadgeLayoutTest {
    @Test
    void badgeSitsLeftOfTheNarrowedText() {
        assertEquals(0, DOT_X);
        assertEquals(1, DOT_Y);
        assertEquals(5, DOT_SIZE);
        assertEquals(8, textX(true));
        assertEquals(78, textWidth(true));
    }

    @Test
    void hidingTheBadgeRestoresTheOriginalLabel() {
        assertEquals(0, textX(false));
        assertEquals(86, textWidth(false));
    }

    @Test
    void nothingLeavesTheLabelFootprint() {
        assertEquals(86, WIDTH);
        assertEquals(10, HEIGHT);
        assertTrue(DOT_X + DOT_SIZE <= textX(true));
        assertTrue(DOT_Y + DOT_SIZE <= HEIGHT);
        assertEquals(WIDTH, textX(true) + textWidth(true));
        assertEquals(WIDTH, textX(false) + textWidth(false));
    }
}
