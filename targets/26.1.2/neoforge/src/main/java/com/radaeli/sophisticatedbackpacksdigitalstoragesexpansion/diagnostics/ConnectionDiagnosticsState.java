package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics;

/** Transient diagnostics memory of one upgrade container; each side only uses its own half. */
public final class ConnectionDiagnosticsState {
    public static final int INTERVAL_TICKS = 20;
    private static final long NEVER = Long.MIN_VALUE;

    private ConnectionDiagnosticsView view = ConnectionDiagnosticsView.PENDING;
    private ConnectionHealthResolver.Result lastSent;
    private long lastOpenTick = NEVER;
    private int countdown;

    ConnectionDiagnosticsView view() {
        return view;
    }

    void receive(ConnectionHealthState state, int flags) {
        view = new ConnectionDiagnosticsView(state, flags, true);
    }

    /** Whether to check now: on the first tick after the tab (re)opens, then once per interval. */
    boolean due(long tick) {
        if (lastOpenTick == NEVER || tick - lastOpenTick > 1) reset();
        lastOpenTick = tick;
        if (--countdown > 0) return false;
        countdown = INTERVAL_TICKS;
        return true;
    }

    /** Records the result and reports whether the client still has to hear about it. */
    boolean changed(ConnectionHealthResolver.Result result) {
        if (result.equals(lastSent)) return false;
        lastSent = result;
        return true;
    }

    void reset() {
        lastSent = null;
        lastOpenTick = NEVER;
        countdown = 0;
    }
}
