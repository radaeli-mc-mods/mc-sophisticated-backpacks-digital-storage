package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.EnergyStorageConnection;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.FluidStorageConnection;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageConnection;

/** Translates connection results into the state shown on a tab. */
public final class ConnectionDiagnosticsMapping {
    private ConnectionDiagnosticsMapping() {
    }

    public static ConnectionHealthState reach(ReachFailure failure) {
        return switch (failure) {
            case NONE -> ConnectionHealthState.CONNECTED;
            case WRONG_DIMENSION -> ConnectionHealthState.WRONG_DIMENSION;
            case OUT_OF_RANGE -> ConnectionHealthState.OUT_OF_RANGE;
            case NO_POWER -> ConnectionHealthState.NO_POWER;
            case NETWORK_OFFLINE -> ConnectionHealthState.NETWORK_OFFLINE;
            case ACCESS_DENIED -> ConnectionHealthState.ACCESS_DENIED;
            case INCOMPATIBLE -> ConnectionHealthState.INCOMPATIBLE;
            case UNKNOWN -> ConnectionHealthState.UNREACHABLE;
        };
    }

    public static ConnectionHealthState item(StorageConnection.Status status, ReachFailure reach) {
        return switch (status) {
            case CONNECTED -> ConnectionHealthState.CONNECTED;
            case NOT_LINKED -> ConnectionHealthState.UNLINKED;
            case BACKEND_MISSING -> ConnectionHealthState.BACKEND_MISSING;
            case DIMENSION_UNAVAILABLE -> ConnectionHealthState.DIMENSION_UNAVAILABLE;
            case ENDPOINT_UNLOADED -> ConnectionHealthState.CHUNK_UNLOADED;
            case ENDPOINT_MISSING -> ConnectionHealthState.ENDPOINT_MISSING;
            case ACCESS_DENIED -> ConnectionHealthState.ACCESS_DENIED;
            case UNAVAILABLE -> reach == ReachFailure.NONE ? ConnectionHealthState.UNREACHABLE : reach(reach);
        };
    }

    /** @param itemReach what the item side of the same endpoint reports; only read when the fluid side is unavailable */
    public static ConnectionHealthState fluid(FluidStorageConnection.Status status, ReachFailure itemReach) {
        return switch (status) {
            case CONNECTED -> ConnectionHealthState.CONNECTED;
            case NOT_LINKED -> ConnectionHealthState.UNLINKED;
            case BACKEND_MISSING -> ConnectionHealthState.BACKEND_MISSING;
            case UNSUPPORTED_FLUIDS -> ConnectionHealthState.INCOMPATIBLE;
            case DIMENSION_UNAVAILABLE -> ConnectionHealthState.DIMENSION_UNAVAILABLE;
            case ENDPOINT_UNLOADED -> ConnectionHealthState.CHUNK_UNLOADED;
            case ENDPOINT_MISSING -> ConnectionHealthState.ENDPOINT_MISSING;
            case ACCESS_DENIED -> ConnectionHealthState.ACCESS_DENIED;
            case UNAVAILABLE -> resourceRefusal(itemReach);
        };
    }

    public static ConnectionHealthState energy(EnergyStorageConnection.Status status, ReachFailure itemReach) {
        return switch (status) {
            case CONNECTED -> ConnectionHealthState.CONNECTED;
            case NOT_LINKED -> ConnectionHealthState.UNLINKED;
            case BACKEND_MISSING -> ConnectionHealthState.BACKEND_MISSING;
            case UNSUPPORTED_ENERGY -> ConnectionHealthState.INCOMPATIBLE;
            case DIMENSION_UNAVAILABLE -> ConnectionHealthState.DIMENSION_UNAVAILABLE;
            case ENDPOINT_UNLOADED -> ConnectionHealthState.CHUNK_UNLOADED;
            case ENDPOINT_MISSING -> ConnectionHealthState.ENDPOINT_MISSING;
            case ACCESS_DENIED -> ConnectionHealthState.ACCESS_DENIED;
            case UNAVAILABLE -> resourceRefusal(itemReach);
        };
    }

    /** A healthy item side does not explain a fluid or energy refusal, so no reason is invented. */
    private static ConnectionHealthState resourceRefusal(ReachFailure itemReach) {
        return itemReach == ReachFailure.NONE || itemReach == ReachFailure.INCOMPATIBLE
                ? ConnectionHealthState.UNREACHABLE : reach(itemReach);
    }
}
