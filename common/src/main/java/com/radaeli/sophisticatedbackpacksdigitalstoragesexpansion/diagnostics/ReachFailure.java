package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics;

/** Why an already resolved storage target refuses an operation. */
public enum ReachFailure {
    NONE,
    WRONG_DIMENSION,
    OUT_OF_RANGE,
    NO_POWER,
    NETWORK_OFFLINE,
    ACCESS_DENIED,
    INCOMPATIBLE,
    UNKNOWN
}
