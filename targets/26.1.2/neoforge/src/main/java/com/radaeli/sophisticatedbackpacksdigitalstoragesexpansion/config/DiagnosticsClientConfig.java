package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.config;

/** Read access to the client's {@code [diagnostics]} options, stored in the same file as the crafting ones. */
public final class DiagnosticsClientConfig {
    private DiagnosticsClientConfig() {
    }

    public static boolean showTabStatusBadge() {
        return CraftingClientConfig.SHOW_TAB_STATUS_BADGE.get();
    }
}
