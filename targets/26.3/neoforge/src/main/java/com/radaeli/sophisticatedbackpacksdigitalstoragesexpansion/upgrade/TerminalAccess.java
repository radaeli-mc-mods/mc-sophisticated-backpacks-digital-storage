package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade;

import java.util.Optional;

import net.minecraft.server.level.ServerPlayer;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.SourceLocation;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageAdapterRegistry;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageConnection;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageEndpoint;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageOperation;

/**
 * How a Remote Terminal session reaches its linked storage. Gameplay always uses {@link #NATIVE}; GameTests supply an
 * in-memory network so permissions, capacity and failure cases are deterministic.
 */
@FunctionalInterface
public interface TerminalAccess {
    TerminalAccess NATIVE = StorageAdapterRegistry::connect;

    StorageConnection connect(ServerPlayer player, Optional<StorageEndpoint> endpoint, SourceLocation source,
            StorageOperation operation);
}
