package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.xp;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Pure XP <-> mB conversion, chunking, Mending math, and combine-first fluid ordering. */
public final class XpTransferPlanner {
    public static final int MB_PER_XP = 20;
    /** Largest multiple of 20 mB safely below Integer.MAX_VALUE for a single fluid call. */
    public static final int MAX_CHUNK_MB = 1_000_000_000;

    private XpTransferPlanner() {
    }

    /** Candidate fluid identity already present in storage, used to combine before falling back. */
    public record FluidCandidate<K>(K key, long amountMb, int originalIndex) {
    }

    /** Exact cumulative vanilla XP points required to reach {@code level} (saturates at Long.MAX_VALUE). */
    public static long experienceForLevel(int level) {
        if (level <= 0) {
            return 0L;
        }
        if (level < 16) {
            long l = level;
            return l * (12L + 2L * l) / 2L;
        }
        if (level < 31) {
            long delta = level - 15L;
            return delta * (69L + 5L * delta) / 2L + 315L;
        }
        long delta = level - 30L;
        // (215 + 9 * delta) * delta / 2 + 1395, guarded against signed 64-bit overflow.
        long term = 215L + 9L * delta;
        if (delta > 0 && term > (Long.MAX_VALUE - 2800L) / delta) {
            return Long.MAX_VALUE;
        }
        long product = delta * term;
        return product / 2L + 1395L;
    }

    /** Converts whole XP points to mB (20 mB per point), saturating at Long.MAX_VALUE. */
    public static long pointsToMb(long points) {
        if (points <= 0L) {
            return 0L;
        }
        if (points > Long.MAX_VALUE / MB_PER_XP) {
            return (Long.MAX_VALUE / MB_PER_XP) * MB_PER_XP;
        }
        return points * MB_PER_XP;
    }

    /** Whole XP points represented by {@code mb} (drops sub-point remainder < 20 mB). */
    public static long mbToWholePoints(long mb) {
        if (mb <= 0L) {
            return 0L;
        }
        return mb / MB_PER_XP;
    }

    /** Aligns {@code mb} down to the largest exact multiple of 20 mB. */
    public static long alignDownToPointMb(long mb) {
        if (mb < MB_PER_XP) {
            return 0L;
        }
        return (mb / MB_PER_XP) * MB_PER_XP;
    }

    /** Aligns an int mB amount down to the largest exact multiple of 20 mB. */
    public static int alignDownToPointMb(int mb) {
        if (mb < MB_PER_XP) {
            return 0;
        }
        return (mb / MB_PER_XP) * MB_PER_XP;
    }

    /** Points eligible to store from the player down to {@code targetLevel}. */
    public static long pointsToStoreForTargetLevel(long currentTotalXp, int targetLevel) {
        long targetXp = experienceForLevel(Math.max(0, targetLevel));
        return Math.max(0L, currentTotalXp - targetXp);
    }

    /** Points eligible to grant to the player up to {@code targetLevel}. */
    public static long pointsToTakeForTargetLevel(long currentTotalXp, int targetLevel) {
        long targetXp = experienceForLevel(Math.max(0, targetLevel));
        return Math.max(0L, targetXp - currentTotalXp);
    }

    /** Next aligned mB batch for uncapped transfers, bounded only by MAX_CHUNK_MB. */
    public static int nextChunkMb(long remainingMb) {
        long aligned = alignDownToPointMb(remainingMb);
        if (aligned <= 0L) {
            return 0;
        }
        return (int) Math.min(MAX_CHUNK_MB, aligned);
    }

    /**
     * Exact XP points (rounded up only when partial damage cannot be covered by fewer points,
     * bounded by {@code maxXpPointsPerMending}) needed to mend {@code damageValue}.
     */
    public static int mendingPointsNeeded(int damageValue, float xpRepairRatio, int maxXpPointsPerMending) {
        if (damageValue <= 0 || xpRepairRatio <= 0.0F || maxXpPointsPerMending <= 0) {
            return 0;
        }
        double needed = Math.min((double) maxXpPointsPerMending, (double) damageValue / (double) xpRepairRatio);
        int points = (int) Math.ceil(needed);
        return Math.max(0, Math.min(maxXpPointsPerMending, points));
    }

    /** Durability repaired from {@code extractedMb} fluid. */
    public static int mendingDamageRepaired(int extractedMb, float xpRepairRatio) {
        if (extractedMb <= 0 || xpRepairRatio <= 0.0F) {
            return 0;
        }
        float points = (float) extractedMb / (float) MB_PER_XP;
        return Math.max(0, (int) (points * xpRepairRatio));
    }

    /**
     * Orders existing XP fluid candidates by highest stored amount descending (ties broken by
     * original index) so deposits combine into the primary existing XP fluid first.
     */
    public static <K> List<FluidCandidate<K>> orderExistingXpFluidsForCombine(List<FluidCandidate<K>> candidates) {
        if (candidates == null || candidates.isEmpty()) {
            return List.of();
        }
        List<FluidCandidate<K>> ordered = new ArrayList<>();
        for (FluidCandidate<K> candidate : candidates) {
            if (candidate != null && candidate.key() != null && candidate.amountMb() > 0L) {
                ordered.add(candidate);
            }
        }
        ordered.sort(Comparator.<FluidCandidate<K>>comparingLong(FluidCandidate::amountMb).reversed()
                .thenComparingInt(FluidCandidate::originalIndex));
        return List.copyOf(ordered);
    }
}
