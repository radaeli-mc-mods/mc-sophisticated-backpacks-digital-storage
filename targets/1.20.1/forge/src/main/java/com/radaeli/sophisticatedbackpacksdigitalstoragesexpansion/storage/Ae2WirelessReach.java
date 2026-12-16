package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import appeng.api.implementations.blockentities.IWirelessAccessPoint;
import appeng.api.networking.IGrid;
import appeng.api.util.DimensionalBlockPos;
import appeng.blockentity.networking.WirelessAccessPointBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;

/** Wireless reach shared by the AE2 adapters: the linked access point, then any boosted one of its grid. */
final class Ae2WirelessReach {
    private static final boolean BOOSTER = ModList.get() != null && ModList.get().isLoaded("aeinfinitybooster");

    private Ae2WirelessReach() {
    }

    static boolean reachable(IWirelessAccessPoint linked, SourceLocation source) {
        if (!linked.isActive() || linked.getActionableNode() == null || !linked.getActionableNode().isActive()) {
            return false;
        }
        IGrid grid = linked.getGrid();
        if (grid == null || !grid.getEnergyService().isNetworkPowered()) {
            return false;
        }
        if (covers(linked, card(linked), source, true)) {
            return true;
        }
        if (!BOOSTER) {
            return false;
        }
        // Finite range stays with the linked access point; the others only count through their card.
        for (WirelessAccessPointBlockEntity accessPoint : grid.getMachines(WirelessAccessPointBlockEntity.class)) {
            InfinityBoosterCoverage.Card card = card(accessPoint);
            if (card != InfinityBoosterCoverage.Card.NONE && covers(accessPoint, card, source, false)) {
                return true;
            }
        }
        return false;
    }

    private static InfinityBoosterCoverage.Card card(IWirelessAccessPoint accessPoint) {
        return BOOSTER ? AeInfinityBoosterAccess.card(accessPoint) : InfinityBoosterCoverage.Card.NONE;
    }

    private static boolean covers(IWirelessAccessPoint accessPoint, InfinityBoosterCoverage.Card card,
            SourceLocation source, boolean nativeRange) {
        DimensionalBlockPos location = accessPoint.getLocation();
        if (location == null || location.getLevel() == null) {
            return false;
        }
        boolean withinRange = false;
        if (nativeRange) {
            double range = accessPoint.getRange();
            withinRange = source.position().distanceToSqr(Vec3.atCenterOf(location.getPos())) <= range * range;
        }
        return InfinityBoosterCoverage.covers(card,
                source.dimension().equals(location.getLevel().dimension()), withinRange);
    }
}
