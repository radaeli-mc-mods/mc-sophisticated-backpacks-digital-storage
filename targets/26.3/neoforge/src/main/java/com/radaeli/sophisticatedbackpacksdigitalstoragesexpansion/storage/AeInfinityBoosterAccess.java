package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import appeng.api.implementations.blockentities.IWirelessAccessPoint;
import appeng.blockentity.networking.WirelessAccessPointBlockEntity;
import net.minecraft.world.item.Item;
import uk.co.hexeption.aeinfinitybooster.item.DimensionCard;
import uk.co.hexeption.aeinfinitybooster.item.InfinityCard;

/** The only class that touches AE Infinity Booster types; call it only when that mod is loaded. */
final class AeInfinityBoosterAccess {
    private AeInfinityBoosterAccess() {
    }

    static InfinityBoosterCoverage.Card card(IWirelessAccessPoint accessPoint) {
        if (!accessPoint.isActive() || !(accessPoint instanceof WirelessAccessPointBlockEntity blockEntity)) {
            return InfinityBoosterCoverage.Card.NONE;
        }
        try {
            Item item = blockEntity.getInternalInventory().getStackInSlot(0).getItem();
            if (item instanceof DimensionCard) return InfinityBoosterCoverage.Card.DIMENSION;
            return item instanceof InfinityCard ? InfinityBoosterCoverage.Card.INFINITY : InfinityBoosterCoverage.Card.NONE;
        } catch (LinkageError incompatibleBooster) {
            return InfinityBoosterCoverage.Card.NONE;
        }
    }
}
