package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics;

/** What the client last heard about the open tab; not synced until the server sends its first state. */
public record ConnectionDiagnosticsView(ConnectionHealthState state, int flags, boolean synced) {
    public static final ConnectionDiagnosticsView PENDING = new ConnectionDiagnosticsView(ConnectionHealthState.UNLINKED, 0, false);

    public boolean has(int flag) {
        return (flags & flag) != 0;
    }

    /** Neutral without a link and while the first state is on its way. */
    public ConnectionHealthState.Severity severity(boolean linked) {
        return linked && synced ? state.severity() : ConnectionHealthState.Severity.NONE;
    }
}
