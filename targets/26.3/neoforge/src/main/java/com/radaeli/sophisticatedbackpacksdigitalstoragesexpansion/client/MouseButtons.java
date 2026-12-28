package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.client;

import com.mojang.blaze3d.platform.InputConstants;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.terminal.TerminalAction;

/**
 * The only place that knows mouse button numbers. Minecraft 26.3 reports SDL values (left 1, right 3), while the
 * shared {@link TerminalAction} keeps the 0/1 convention of the older targets; comparing raw numbers still compiles.
 */
public final class MouseButtons {
    private MouseButtons() {}

    public static boolean isPrimary(int button) { return button == InputConstants.MOUSE_BUTTON_LEFT; }

    public static boolean isSecondary(int button) { return button == InputConstants.MOUSE_BUTTON_RIGHT; }

    /** Callers must have checked that the button is the primary or the secondary one. */
    static TerminalAction terminalAction(int button, boolean shift, boolean cursorEmpty) {
        return TerminalAction.fromClick(isSecondary(button) ? 1 : 0, shift, cursorEmpty);
    }
}
