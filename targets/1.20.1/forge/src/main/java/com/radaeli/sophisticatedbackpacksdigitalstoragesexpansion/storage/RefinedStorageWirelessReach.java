package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import com.refinedmods.refinedstorage.api.network.INetwork;
import com.refinedmods.refinedstorage.api.network.IWirelessTransmitter;
import com.refinedmods.refinedstorage.api.network.node.INetworkNode;
import net.minecraftforge.fml.ModList;

/** Wireless reach shared by the Refined Storage adapters; permissions stay with each adapter. */
final class RefinedStorageWirelessReach {
    private static final boolean BOOSTER = ModList.get() != null && ModList.get().isLoaded("rsinfinitybooster");

    private RefinedStorageWirelessReach() {
    }

    static boolean reachable(INetwork network, SourceLocation source) {
        if (BOOSTER && RsInfinityBoosterAccess.hasActiveDimensionCard(network)) {
            return true;
        }
        for (var entry : network.getNodeGraph().all()) {
            INetworkNode node = entry.getNode();
            if (node instanceof IWirelessTransmitter transmitter && node.isActive()
                    && transmitter.getDimension().equals(source.dimension())) {
                long range = transmitter.getRange();
                if (transmitter.getOrigin().distToCenterSqr(source.position().x(), source.position().y(),
                        source.position().z()) < range * range) {
                    return true;
                }
            }
        }
        return false;
    }
}
