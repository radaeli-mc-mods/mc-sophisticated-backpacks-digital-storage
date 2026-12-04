package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.cooking;

/** Minecraft-independent decisions of the Remote Auto-Smelting upgrade. */
public final class RemoteCookingPlanner {
    /** Fuel pulled per refill when the player has not chosen another quantity. */
    public static final int DEFAULT_FUEL_BATCH = 8;
    private static final int[] FUEL_BATCHES = {1, 8, 16, 32, 64};

    private RemoteCookingPlanner() {
    }

    /** Preference among fuels while the fuel filter is empty; lower ordinals are taken first. */
    public enum FuelPreference {
        COAL, CHARCOAL, COAL_VARIANT, COAL_NAMED, OTHER
    }

    public static FuelPreference preference(boolean coal, boolean charcoal, boolean inCoalTag, String itemPath) {
        if (coal) {
            return FuelPreference.COAL;
        }
        if (charcoal) {
            return FuelPreference.CHARCOAL;
        }
        if (inCoalTag) {
            return FuelPreference.COAL_VARIANT;
        }
        for (String word : itemPath.split("[_/]")) {
            if (word.equals("coal") || word.equals("charcoal")) {
                return FuelPreference.COAL_NAMED;
            }
        }
        return FuelPreference.OTHER;
    }

    /** Unknown persisted values fall back to the default instead of creating a new quantity. */
    public static int sanitizeBatch(int batch) {
        for (int allowed : FUEL_BATCHES) {
            if (allowed == batch) {
                return batch;
            }
        }
        return DEFAULT_FUEL_BATCH;
    }

    public static int nextBatch(int batch) {
        int current = sanitizeBatch(batch);
        for (int index = 0; index < FUEL_BATCHES.length; index++) {
            if (FUEL_BATCHES[index] == current) {
                return FUEL_BATCHES[(index + 1) % FUEL_BATCHES.length];
            }
        }
        return DEFAULT_FUEL_BATCH;
    }

    /** Never request more than the chosen batch or what a single fuel slot stack can hold. */
    public static int fuelRequest(int batch, int maxStackSize, long available) {
        if (maxStackSize <= 0 || available <= 0) {
            return 0;
        }
        return (int) Math.min(available, Math.min(sanitizeBatch(batch), maxStackSize));
    }

    /**
     * The network is consulted only when the furnace actually needs fuel. With backpack priority,
     * approved local fuel is left for the native pull and the network covers only its absence.
     */
    public static boolean shouldPullRemoteFuel(boolean fuelSlotEmpty, boolean hasSmeltableWork,
            boolean networkFirst, boolean backpackHasFuel) {
        return fuelSlotEmpty && hasSmeltableWork && (networkFirst || !backpackHasFuel);
    }
}
