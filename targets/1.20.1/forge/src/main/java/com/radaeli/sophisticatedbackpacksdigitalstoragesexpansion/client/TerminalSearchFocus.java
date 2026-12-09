package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.client;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.client.gui.screens.Screen;
import net.p3pp3rf1y.sophisticatedcore.client.gui.StorageScreenBase;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.TextBox;

/**
 * Keeps the Remote Terminal search box focused after the click that selected it.
 *
 * <p>The panel lives inside a Sophisticated tab, so the click bubbles up through the tab control. Vanilla's
 * {@code ContainerEventHandler.mouseClicked} then focuses the tab control, which unfocuses whatever the screen had
 * focused, including the search box selected during the same click. The panel therefore only requests focus here and
 * the screen applies it once its own click handling has finished ({@code ScreenEvent.MouseButtonPressed.Post}). The box
 * becomes the screen's focused element, exactly like Sophisticated's own {@code SearchBox}: keys and characters go
 * straight to it, the inventory key does not close the screen, and Escape or a click elsewhere clears it natively.
 *
 * <p>The search text is also remembered per screen, so re-laying out the screen (opening the panel may shift the
 * GUI, which rebuilds every widget) or reopening the tab keeps the query.
 */
public final class TerminalSearchFocus {
    private static final Map<Screen, TextBox> PENDING = new WeakHashMap<>();
    private static final Map<Screen, String> QUERIES = new WeakHashMap<>();

    private TerminalSearchFocus() {
    }

    static void request(StorageScreenBase<?> screen, TextBox search) {
        PENDING.put(screen, search);
    }

    static void cancel(StorageScreenBase<?> screen) {
        PENDING.remove(screen);
    }

    /** Called after the screen's {@code mouseClicked} has returned. */
    public static void afterClick(Screen screen) {
        TextBox search = PENDING.remove(screen);
        if (search != null) screen.setFocused(search);
    }

    static String query(Screen screen) {
        return QUERIES.getOrDefault(screen, "");
    }

    static void rememberQuery(Screen screen, String value) {
        if (value.isEmpty()) {
            QUERIES.remove(screen);
        } else {
            QUERIES.put(screen, value);
        }
    }
}
