package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.energy;

import java.util.ArrayList;
import java.util.List;

/**
 * Minecraft-independent arithmetic for Remote Battery (docs/upgrades/BATTERY.md): per-operation budget,
 * energy above the anti-blackout reserve, AE/FE conversion and splitting one request across sources
 * in priority order. Every amount is FE in saturating {@code long} arithmetic.
 */
public final class EnergyTransferPlanner {
    /** Ticks between two charging operations; the budget covers the whole interval (P11). */
    public static final int OPERATION_INTERVAL_TICKS = 10;
    /** Default fraction of a network's capacity that charging never drains (D5). */
    public static final double DEFAULT_NETWORK_RESERVE_RATIO = 0.2D;
    /** Applied Energistics converts one AE into two FE. */
    public static final long FE_PER_AE = 2L;

    private EnergyTransferPlanner() {
    }

    /** Native Battery Upgrade rate without its stack multiplier: {@code maxInputOutput × slot rows}. */
    public static long fePerTick(long maxInputOutput, long slotRows) {
        if (maxInputOutput <= 0L || slotRows <= 0L) {
            return 0L;
        }
        return saturatingMultiply(maxInputOutput, slotRows);
    }

    /** FE that one operation may move after {@code ticks} ticks at {@code fePerTick}. */
    public static long operationBudget(long fePerTick, int ticks) {
        if (fePerTick <= 0L || ticks <= 0) {
            return 0L;
        }
        return saturatingMultiply(fePerTick, ticks);
    }

    /** Clamps a configured reserve ratio into {@code [0, 1]}; NaN disables the reserve. */
    public static double clampReserveRatio(double ratio) {
        if (Double.isNaN(ratio) || ratio <= 0.0D) {
            return 0.0D;
        }
        return Math.min(1.0D, ratio);
    }

    /** Smallest stored amount the reserve keeps in a network of the given capacity. */
    public static long reserveFloor(long capacity, double reserveRatio) {
        double ratio = clampReserveRatio(reserveRatio);
        if (capacity <= 0L || ratio == 0.0D) {
            return 0L;
        }
        double floor = Math.ceil(capacity * ratio);
        return floor >= Long.MAX_VALUE ? Long.MAX_VALUE : (long) floor;
    }

    /** FE that may leave a network without crossing its reserve floor. */
    public static long availableAboveReserve(long stored, long capacity, double reserveRatio) {
        if (stored <= 0L) {
            return 0L;
        }
        return Math.max(0L, stored - reserveFloor(capacity, reserveRatio));
    }

    /** Whole FE represented by an AE amount, rounded down so no fraction is ever promised. */
    public static long aeToFe(double ae) {
        if (Double.isNaN(ae) || ae <= 0.0D) {
            return 0L;
        }
        double fe = Math.floor(ae * FE_PER_AE);
        return fe >= Long.MAX_VALUE ? Long.MAX_VALUE : (long) fe;
    }

    /** AE needed for an FE amount. */
    public static double feToAe(long fe) {
        return fe <= 0L ? 0.0D : (double) fe / FE_PER_AE;
    }

    /**
     * Splits a request across sources in the given order. Each source covers only the remaining deficit,
     * never more than it has available (P05). The result has one entry per source.
     */
    public static List<Long> split(long request, List<Long> available) {
        List<Long> shares = new ArrayList<>(available.size());
        long remaining = Math.max(0L, request);
        for (Long amount : available) {
            long share = Math.min(remaining, amount == null ? 0L : Math.max(0L, amount));
            shares.add(share);
            remaining -= share;
        }
        return List.copyOf(shares);
    }

    /** Sum of the shares returned by {@link #split}. */
    public static long total(List<Long> amounts) {
        long sum = 0L;
        for (Long amount : amounts) {
            if (amount != null && amount > 0L) {
                sum = sum > Long.MAX_VALUE - amount ? Long.MAX_VALUE : sum + amount;
            }
        }
        return sum;
    }

    private static long saturatingMultiply(long a, long b) {
        long high = Math.multiplyHigh(a, b);
        long low = a * b;
        return high != 0L || low < 0L ? Long.MAX_VALUE : low;
    }
}
