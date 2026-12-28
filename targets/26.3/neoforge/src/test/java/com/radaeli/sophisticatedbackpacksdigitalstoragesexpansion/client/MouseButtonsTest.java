package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.terminal.TerminalAction;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Minecraft 26.3 reports SDL button numbers; the older 0/1 comparisons would compile and silently do nothing. */
class MouseButtonsTest {
    @Test
    void onlyTheNativeLeftAndRightButtonsAct() {
        assertEquals(1, InputConstants.MOUSE_BUTTON_LEFT);
        assertEquals(3, InputConstants.MOUSE_BUTTON_RIGHT);
        for (int button = 0; button <= 8; button++) {
            assertEquals(button == InputConstants.MOUSE_BUTTON_LEFT, MouseButtons.isPrimary(button), "primary " + button);
            assertEquals(button == InputConstants.MOUSE_BUTTON_RIGHT, MouseButtons.isSecondary(button), "secondary " + button);
        }
    }

    @Test
    void nativeButtonsReachTheTerminalActions() {
        int left = InputConstants.MOUSE_BUTTON_LEFT;
        int right = InputConstants.MOUSE_BUTTON_RIGHT;
        assertEquals(TerminalAction.TAKE_STACK, MouseButtons.terminalAction(left, false, true));
        assertEquals(TerminalAction.TAKE_HALF, MouseButtons.terminalAction(right, false, true));
        assertEquals(TerminalAction.SHIFT_TAKE, MouseButtons.terminalAction(left, true, true));
        assertEquals(TerminalAction.INSERT_CURSOR, MouseButtons.terminalAction(left, false, false));
        assertEquals(TerminalAction.INSERT_ONE, MouseButtons.terminalAction(right, false, false));
    }
}
