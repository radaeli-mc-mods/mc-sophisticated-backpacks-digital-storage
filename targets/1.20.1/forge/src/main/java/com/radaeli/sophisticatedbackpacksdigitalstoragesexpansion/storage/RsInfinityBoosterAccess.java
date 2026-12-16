package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import com.refinedmods.refinedstorage.api.network.INetwork;
import uk.co.hexeption.rsinfinitybooster.init.ICardHolder;

/** The only class that touches RS Infinity Booster types; call it only when that mod is loaded. */
final class RsInfinityBoosterAccess {
    private RsInfinityBoosterAccess() {
    }

    /** Mirrors the booster's own check for opening a wireless item from another dimension. */
    static boolean hasActiveDimensionCard(INetwork network) {
        if (!network.canRun()) return false;
        try {
            for (var entry : network.getNodeGraph().all()) {
                if (entry.getNode().isActive() && entry.getNode() instanceof ICardHolder holder
                        && holder.rsib$hasDimensionCard()) {
                    return true;
                }
            }
            return false;
        } catch (LinkageError incompatibleBooster) {
            return false;
        }
    }
}
