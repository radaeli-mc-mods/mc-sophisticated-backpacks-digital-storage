package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.EnergyStorageConnection;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.FluidStorageConnection;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageConnection;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionHealthState.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ConnectionDiagnosticsMappingTest {
    @Test
    void everyItemStatusHasItsState() {
        var expected = Map.of(
                StorageConnection.Status.CONNECTED, CONNECTED,
                StorageConnection.Status.NOT_LINKED, UNLINKED,
                StorageConnection.Status.BACKEND_MISSING, BACKEND_MISSING,
                StorageConnection.Status.DIMENSION_UNAVAILABLE, DIMENSION_UNAVAILABLE,
                StorageConnection.Status.ENDPOINT_UNLOADED, CHUNK_UNLOADED,
                StorageConnection.Status.ENDPOINT_MISSING, ENDPOINT_MISSING,
                StorageConnection.Status.ACCESS_DENIED, ACCESS_DENIED,
                StorageConnection.Status.UNAVAILABLE, UNREACHABLE);
        for (var status : StorageConnection.Status.values()) {
            assertEquals(expected.get(status), ConnectionDiagnosticsMapping.item(status, ReachFailure.UNKNOWN), status.name());
        }
    }

    @Test
    void everyFluidStatusHasItsState() {
        var expected = Map.of(
                FluidStorageConnection.Status.CONNECTED, CONNECTED,
                FluidStorageConnection.Status.NOT_LINKED, UNLINKED,
                FluidStorageConnection.Status.BACKEND_MISSING, BACKEND_MISSING,
                FluidStorageConnection.Status.UNSUPPORTED_FLUIDS, INCOMPATIBLE,
                FluidStorageConnection.Status.DIMENSION_UNAVAILABLE, DIMENSION_UNAVAILABLE,
                FluidStorageConnection.Status.ENDPOINT_UNLOADED, CHUNK_UNLOADED,
                FluidStorageConnection.Status.ENDPOINT_MISSING, ENDPOINT_MISSING,
                FluidStorageConnection.Status.ACCESS_DENIED, ACCESS_DENIED,
                FluidStorageConnection.Status.UNAVAILABLE, UNREACHABLE);
        for (var status : FluidStorageConnection.Status.values()) {
            assertEquals(expected.get(status), ConnectionDiagnosticsMapping.fluid(status, ReachFailure.NONE), status.name());
        }
    }

    @Test
    void everyEnergyStatusHasItsState() {
        var expected = Map.of(
                EnergyStorageConnection.Status.CONNECTED, CONNECTED,
                EnergyStorageConnection.Status.NOT_LINKED, UNLINKED,
                EnergyStorageConnection.Status.BACKEND_MISSING, BACKEND_MISSING,
                EnergyStorageConnection.Status.UNSUPPORTED_ENERGY, INCOMPATIBLE,
                EnergyStorageConnection.Status.DIMENSION_UNAVAILABLE, DIMENSION_UNAVAILABLE,
                EnergyStorageConnection.Status.ENDPOINT_UNLOADED, CHUNK_UNLOADED,
                EnergyStorageConnection.Status.ENDPOINT_MISSING, ENDPOINT_MISSING,
                EnergyStorageConnection.Status.ACCESS_DENIED, ACCESS_DENIED,
                EnergyStorageConnection.Status.UNAVAILABLE, UNREACHABLE);
        for (var status : EnergyStorageConnection.Status.values()) {
            assertEquals(expected.get(status), ConnectionDiagnosticsMapping.energy(status, ReachFailure.NONE), status.name());
        }
    }

    @Test
    void everyReachFailureHasItsState() {
        var expected = Map.of(
                ReachFailure.NONE, CONNECTED,
                ReachFailure.WRONG_DIMENSION, WRONG_DIMENSION,
                ReachFailure.OUT_OF_RANGE, OUT_OF_RANGE,
                ReachFailure.NO_POWER, NO_POWER,
                ReachFailure.NETWORK_OFFLINE, NETWORK_OFFLINE,
                ReachFailure.ACCESS_DENIED, ACCESS_DENIED,
                ReachFailure.INCOMPATIBLE, INCOMPATIBLE,
                ReachFailure.UNKNOWN, UNREACHABLE);
        for (var reach : ReachFailure.values()) {
            assertEquals(expected.get(reach), ConnectionDiagnosticsMapping.reach(reach), reach.name());
        }
    }

    @Test
    void aRefusedResourceTakesTheItemReasonOnlyWhenItExplainsIt() {
        assertEquals(OUT_OF_RANGE, ConnectionDiagnosticsMapping.fluid(
                FluidStorageConnection.Status.UNAVAILABLE, ReachFailure.OUT_OF_RANGE));
        assertEquals(UNREACHABLE, ConnectionDiagnosticsMapping.energy(
                EnergyStorageConnection.Status.UNAVAILABLE, ReachFailure.INCOMPATIBLE));
        assertEquals(NO_POWER, ConnectionDiagnosticsMapping.item(
                StorageConnection.Status.UNAVAILABLE, ReachFailure.NO_POWER));
    }
}
