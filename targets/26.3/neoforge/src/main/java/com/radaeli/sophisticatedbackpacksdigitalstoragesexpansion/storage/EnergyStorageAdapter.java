package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import java.util.Optional;

import net.minecraft.server.level.ServerLevel;

/** Optional backend energy implementation. Keep imports of backend APIs inside implementations (P01). */
public interface EnergyStorageAdapter {
    String backendId();

    Optional<EnergyStorageTarget> resolve(ServerLevel level, StorageEndpoint endpoint, SourceLocation source);
}
