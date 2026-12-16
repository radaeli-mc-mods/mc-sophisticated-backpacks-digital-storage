package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

/** Reach granted by an infinity booster card on top of a backend's own wireless range. */
final class InfinityBoosterCoverage {
    enum Card { NONE, INFINITY, DIMENSION }

    private InfinityBoosterCoverage() {
    }

    /** {@code withinNativeRange} is computed by the caller, which keeps each backend's own range boundary. */
    static boolean covers(Card card, boolean sameDimension, boolean withinNativeRange) {
        return card == Card.DIMENSION || (sameDimension && (card == Card.INFINITY || withinNativeRange));
    }
}
