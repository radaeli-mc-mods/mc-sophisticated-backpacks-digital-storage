package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.ultramega.refinedtypes.type.energy.EnergyResource;

/**
 * Refined Types stores FE as a Refined Storage resource: energy disks, storage blocks and external storage on energy
 * blocks all answer through the network's storage. Loaded only when the {@code refinedtypes} mod is present.
 */
final class RefinedTypesEnergyAccess {
    private RefinedTypesEnergyAccess() {
    }

    static long extract(StorageNetworkComponent storage, long amountFe, boolean simulate, Actor actor) {
        return Math.max(0L, storage.extract(EnergyResource.ENERGY_RESOURCE, amountFe,
                simulate ? Action.SIMULATE : Action.EXECUTE, actor));
    }

    static long insert(StorageNetworkComponent storage, long amountFe, boolean simulate, Actor actor) {
        return Math.max(0L, storage.insert(EnergyResource.ENERGY_RESOURCE, amountFe,
                simulate ? Action.SIMULATE : Action.EXECUTE, actor));
    }
}
