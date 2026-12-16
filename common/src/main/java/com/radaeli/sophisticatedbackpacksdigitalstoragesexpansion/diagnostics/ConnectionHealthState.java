package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics;

import java.util.HashMap;
import java.util.Map;

/** Live state of an upgrade's link. Wire ids are fixed and never derived from declaration order. */
public enum ConnectionHealthState {
    UNLINKED(0, Severity.NONE),
    CONNECTED(1, Severity.OK),
    PARTIAL(2, Severity.WARN),
    QUARANTINED(3, Severity.WARN),
    OUT_OF_RANGE(4, Severity.ERROR),
    WRONG_DIMENSION(5, Severity.ERROR),
    NO_POWER(6, Severity.ERROR),
    NETWORK_OFFLINE(7, Severity.ERROR),
    CHUNK_UNLOADED(8, Severity.ERROR),
    DIMENSION_UNAVAILABLE(9, Severity.ERROR),
    ENDPOINT_MISSING(10, Severity.ERROR),
    ACCESS_DENIED(11, Severity.ERROR),
    BACKEND_MISSING(12, Severity.ERROR),
    INCOMPATIBLE(13, Severity.ERROR),
    UNREACHABLE(14, Severity.ERROR);

    public enum Severity { NONE, OK, WARN, ERROR }

    private static final Map<Integer, ConnectionHealthState> BY_ID = new HashMap<>();

    static {
        for (ConnectionHealthState state : values()) BY_ID.put(state.id, state);
    }

    private final int id;
    private final Severity severity;

    ConnectionHealthState(int id, Severity severity) {
        this.id = id;
        this.severity = severity;
    }

    public int id() {
        return id;
    }

    public Severity severity() {
        return severity;
    }

    /** Ids this side does not know are shown as unreachable instead of being guessed. */
    public static ConnectionHealthState fromId(int id) {
        return BY_ID.getOrDefault(id, UNREACHABLE);
    }
}
