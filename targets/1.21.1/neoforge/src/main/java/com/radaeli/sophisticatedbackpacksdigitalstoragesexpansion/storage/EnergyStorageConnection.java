package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import java.util.Objects;
import java.util.Optional;

/** Explicit result of validating an energy-capable linked endpoint for one operation. */
public record EnergyStorageConnection(Status status, Optional<EnergyStorageTarget> target) {
    public EnergyStorageConnection {
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(target, "target");
        if ((status == Status.CONNECTED) != target.isPresent()) {
            throw new IllegalArgumentException("Only a connected energy result may contain a target");
        }
    }

    public static EnergyStorageConnection connected(EnergyStorageTarget target) {
        return new EnergyStorageConnection(Status.CONNECTED, Optional.of(target));
    }

    public static EnergyStorageConnection unavailable(Status status) {
        return new EnergyStorageConnection(status, Optional.empty());
    }

    public enum Status {
        CONNECTED,
        NOT_LINKED,
        BACKEND_MISSING,
        UNSUPPORTED_ENERGY,
        DIMENSION_UNAVAILABLE,
        ENDPOINT_UNLOADED,
        ENDPOINT_MISSING,
        ACCESS_DENIED,
        UNAVAILABLE
    }
}
