package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionHealthResolver.Op;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionHealthResolver.OperationCheck;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionHealthResolver.Result;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionHealthResolver.*;
import static com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionHealthState.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ConnectionHealthResolverTest {
    private static OperationCheck check(Op op, ConnectionHealthState state) {
        return new OperationCheck(op, state);
    }

    @Test
    void noChecksWithoutALinkMeansUnlinked() {
        assertEquals(new Result(UNLINKED, 0), resolve(List.of(), false));
    }

    @Test
    void aSingleSuccessfulCheckConnectsAndFlagsItsDirection() {
        assertEquals(new Result(CONNECTED, FLAG_INSERT_OK), resolve(List.of(check(Op.INSERT, CONNECTED)), false));
        assertEquals(new Result(CONNECTED, FLAG_EXTRACT_OK), resolve(List.of(check(Op.EXTRACT, CONNECTED)), false));
        assertEquals(new Result(CONNECTED, 0), resolve(List.of(check(Op.ACCESS, CONNECTED)), false));
    }

    @Test
    void oneRefusedDirectionIsPartial() {
        assertEquals(new Result(PARTIAL, FLAG_EXTRACT_OK),
                resolve(List.of(check(Op.EXTRACT, CONNECTED), check(Op.INSERT, ACCESS_DENIED)), false));
    }

    @Test
    void whenEveryCheckFailsTheFirstReasonWins() {
        assertEquals(new Result(OUT_OF_RANGE, 0),
                resolve(List.of(check(Op.EXTRACT, OUT_OF_RANGE), check(Op.INSERT, ACCESS_DENIED)), false));
    }

    @Test
    void pendingWorkOnAHealthyLinkIsQuarantined() {
        assertEquals(new Result(QUARANTINED, FLAG_PENDING | FLAG_INSERT_OK),
                resolve(List.of(check(Op.INSERT, CONNECTED)), true));
    }

    @Test
    void anErrorBeatsQuarantineAndKeepsThePendingFlag() {
        assertEquals(new Result(NO_POWER, FLAG_PENDING), resolve(List.of(check(Op.INSERT, NO_POWER)), true));
    }

    @Test
    void disablingOnlyAddsItsFlag() {
        Result connected = resolve(List.of(check(Op.INSERT, CONNECTED)), false);
        assertEquals(new Result(CONNECTED, FLAG_INSERT_OK | FLAG_DISABLED), connected.withDisabled(true));
        assertEquals(connected, connected.withDisabled(false));
    }
}
