package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionHealthState.*;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ConnectionHealthStateTest {
    private static final ConnectionHealthState[] BY_WIRE_ID = {UNLINKED, CONNECTED, PARTIAL, QUARANTINED, OUT_OF_RANGE,
            WRONG_DIMENSION, NO_POWER, NETWORK_OFFLINE, CHUNK_UNLOADED, DIMENSION_UNAVAILABLE, ENDPOINT_MISSING,
            ACCESS_DENIED, BACKEND_MISSING, INCOMPATIBLE, UNREACHABLE};

    @Test
    void wireIdsAreStableAndUnique() {
        assertEquals(BY_WIRE_ID.length, values().length);
        for (int id = 0; id < BY_WIRE_ID.length; id++) {
            assertEquals(id, BY_WIRE_ID[id].id());
            assertEquals(BY_WIRE_ID[id], fromId(id));
        }
    }

    @Test
    void unknownWireIdsReadAsUnreachable() {
        assertEquals(UNREACHABLE, fromId(-1));
        assertEquals(UNREACHABLE, fromId(15));
    }

    @Test
    void everyStateHasItsPlannedSeverity() {
        Severity[] expected = new Severity[BY_WIRE_ID.length];
        Arrays.fill(expected, Severity.ERROR);
        expected[0] = Severity.NONE;
        expected[1] = Severity.OK;
        expected[2] = Severity.WARN;
        expected[3] = Severity.WARN;
        assertArrayEquals(expected, Arrays.stream(BY_WIRE_ID).map(ConnectionHealthState::severity)
                .toArray(Severity[]::new));
    }
}
