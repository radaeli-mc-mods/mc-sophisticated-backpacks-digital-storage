package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.client;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.p3pp3rf1y.sophisticatedcore.client.gui.StorageScreenBase;

/**
 * Horizontal offset of a storage screen while its Remote Terminal is open. A new screen always starts centered;
 * changing the offset re-runs the native screen layout on the next frame, never inside the click that toggled the
 * tab, so Sophisticated recreates its widgets with the new left position.
 */
public final class RemoteTerminalScreenShift {
    private static final Map<Screen, Integer> APPLIED = new WeakHashMap<>();

    private RemoteTerminalScreenShift() {
    }

    public static int appliedShift(Screen screen) {
        return APPLIED.getOrDefault(screen, 0);
    }

    /** The storage GUI's centered left position, independent of the current shift. */
    static int baseLeftPos(StorageScreenBase<?> screen) {
        return screen.getGuiLeft() + appliedShift(screen);
    }

    static void request(StorageScreenBase<?> screen, int shift) {
        if (appliedShift(screen) == shift) return;
        if (shift == 0) {
            APPLIED.remove(screen);
        } else {
            APPLIED.put(screen, shift);
        }
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.tell(() -> {
            if (minecraft.screen == screen) screen.resize(minecraft, screen.width, screen.height);
        });
    }
}
