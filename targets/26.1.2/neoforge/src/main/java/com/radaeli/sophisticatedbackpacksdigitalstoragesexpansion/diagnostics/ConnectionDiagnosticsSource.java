package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics;

import java.util.List;
import java.util.Optional;

import net.minecraft.world.item.ItemStack;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageEndpoint;

/** An upgrade container whose open tab shows the live state of its link. */
public interface ConnectionDiagnosticsSource {
    enum Resource { ITEMS, FLUIDS, ENERGY }

    record RequiredCheck(Resource resource, ConnectionHealthResolver.Op op) {
        public static final RequiredCheck STORE_ITEMS = new RequiredCheck(Resource.ITEMS, ConnectionHealthResolver.Op.INSERT);
        public static final RequiredCheck TAKE_ITEMS = new RequiredCheck(Resource.ITEMS, ConnectionHealthResolver.Op.EXTRACT);
        public static final RequiredCheck STORE_FLUIDS = new RequiredCheck(Resource.FLUIDS, ConnectionHealthResolver.Op.INSERT);
        public static final RequiredCheck TAKE_FLUIDS = new RequiredCheck(Resource.FLUIDS, ConnectionHealthResolver.Op.EXTRACT);
        public static final RequiredCheck USE_ENERGY = new RequiredCheck(Resource.ENERGY, ConnectionHealthResolver.Op.ACCESS);
    }

    /** Operations the upgrade needs, in the order that decides the reason when all of them fail. */
    List<RequiredCheck> requiredChecks();

    Optional<StorageEndpoint> getEndpoint();

    ItemStack upgradeStack();

    boolean isUpgradeEnabled();

    ConnectionDiagnosticsState diagnosticsState();

    default ConnectionDiagnosticsView clientDiagnostics() {
        return diagnosticsState().view();
    }

    default void receiveDiagnostics(ConnectionHealthState state, int flags) {
        diagnosticsState().receive(state, flags);
    }
}
