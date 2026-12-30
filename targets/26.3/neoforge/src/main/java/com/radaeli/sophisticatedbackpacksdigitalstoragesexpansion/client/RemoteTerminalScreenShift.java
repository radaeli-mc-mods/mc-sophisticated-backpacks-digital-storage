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

    /**
     * The storage GUI's centered left position, independent of the current shift. It comes from the sizes instead of
     * adding the shift back to {@code getGuiLeft()}: if the shift is ever not applied, that sum grows on every rebuild
     * and freezes the game.
     */
    static int baseLeftPos(StorageScreenBase<?> screen) {
        return (screen.width - screen.getImageWidth()) / 2;
    }

    static void request(StorageScreenBase<?> screen, int shift) {
        if (appliedShift(screen) == shift) return;
        if (shift == 0) {
            APPLIED.remove(screen);
        } else {
            APPLIED.put(screen, shift);
        }
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.execute(() -> {
            if (minecraft.gui.screen() == screen) screen.resize(screen.width, screen.height);
        });
    }
}
