package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics;

/** Geometry of the connection label, relative to its top left corner. */
public final class ConnectionBadgeLayout {
    public static final int WIDTH = 86;
    public static final int HEIGHT = 10;
    public static final int DOT_X = 0;
    public static final int DOT_Y = 1;
    public static final int DOT_SIZE = 5;
    private static final int TEXT_X_WITH_BADGE = 8;

    private ConnectionBadgeLayout() {
    }

    public static int textX(boolean badge) {
        return badge ? TEXT_X_WITH_BADGE : 0;
    }

    public static int textWidth(boolean badge) {
        return WIDTH - textX(badge);
    }
}
