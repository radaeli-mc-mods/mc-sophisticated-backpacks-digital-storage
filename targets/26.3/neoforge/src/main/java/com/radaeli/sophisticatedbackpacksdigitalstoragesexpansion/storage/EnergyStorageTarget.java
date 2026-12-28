package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import net.minecraft.server.level.ServerPlayer;

/**
 * A transient, operation-scoped view of a backend's energy, in FE, split in two pools: energy kept in the
 * network's storage (cells and external storage, drawn first and without reserve) and the network's own power
 * ({@link #stored}, {@link #capacity}, {@link #extract}), protected by the reserve floor. Implementations resolve the live
 * network on every call and must not be persisted by an upgrade (P03/P11).
 */
public interface EnergyStorageTarget {
    StorageEndpoint endpoint();

    /** Native reach, power and extraction permission for the player at {@code source}. */
    boolean isReachable(ServerPlayer player, SourceLocation source);

    /** The network's own power currently stored, in FE. */
    long stored(ServerPlayer player);

    /** The network's own power capacity in FE; zero when the backend cannot report one. */
    long capacity(ServerPlayer player);

    /** Extracts up to {@code amountFe} and returns the FE moved (or that would move when simulating). */
    long extract(long amountFe, boolean simulate, ServerPlayer player);

    /** Returns energy to the network when the backend supports it; the default accepts nothing. */
    default long insert(long amountFe, boolean simulate, ServerPlayer player) {
        return 0L;
    }

    /**
     * Extracts up to {@code amountFe} from energy kept in the network's storage (Applied Flux cells, Refined Types
     * disks, Integrated Tunnels energy interfaces and external storage they expose). The default holds none.
     */
    default long extractStored(long amountFe, boolean simulate, ServerPlayer player) {
        return 0L;
    }

    /** Returns energy to the network's storage when the backend supports it; the default accepts nothing. */
    default long insertStored(long amountFe, boolean simulate, ServerPlayer player) {
        return 0L;
    }
}
