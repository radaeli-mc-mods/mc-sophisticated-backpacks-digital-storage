package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionBadgeLayout;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionStatusPalette;

/** A 5 px dot with clipped corners and a dark rim reads as a small lamp at any GUI scale. */
final class StatusDot {
    private StatusDot() {
    }

    static void draw(GuiGraphicsExtractor graphics, int left, int top, int color) {
        int size = ConnectionBadgeLayout.DOT_SIZE;
        graphics.fill(left + 1, top, left + size - 1, top + size, ConnectionStatusPalette.OUTLINE);
        graphics.fill(left, top + 1, left + size, top + size - 1, ConnectionStatusPalette.OUTLINE);
        graphics.fill(left + 1, top + 1, left + size - 1, top + size - 1, color);
    }
}
