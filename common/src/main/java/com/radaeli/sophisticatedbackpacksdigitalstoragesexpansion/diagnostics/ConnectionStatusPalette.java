package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics;

/** Status dot colors shared by the tab badge and the Remote Terminal footer. */
public final class ConnectionStatusPalette {
    public static final int ONLINE = 0xFF4FAE3F;
    public static final int PENDING = 0xFFF5CB4B;
    public static final int OFFLINE = 0xFFC8433A;
    public static final int NONE = 0xFF8B8B8B;
    public static final int OUTLINE = 0xFF373737;

    private ConnectionStatusPalette() {
    }

    public static int color(ConnectionHealthState.Severity severity) {
        return switch (severity) {
            case NONE -> NONE;
            case OK -> ONLINE;
            case WARN -> PENDING;
            case ERROR -> OFFLINE;
        };
    }
}
