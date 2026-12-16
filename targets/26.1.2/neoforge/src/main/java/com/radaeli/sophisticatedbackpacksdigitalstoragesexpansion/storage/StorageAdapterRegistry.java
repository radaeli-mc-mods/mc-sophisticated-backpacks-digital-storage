package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ReachFailure;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageConnection.Status;

public final class StorageAdapterRegistry {
    private StorageAdapterRegistry() {
    }

    private static final class InstalledAdapters {
        private static final Map<String, StorageAdapter> ALL = create();

        private static Map<String, StorageAdapter> create() {
            Map<String, StorageAdapter> adapters = new LinkedHashMap<>();
            // Keep construction inside each loaded-mod branch: optional classes must not load eagerly.
            // SCC's AE2-compatible antenna also implements IWirelessAccessPoint.
            // Identify its native backend before the generic AE2 interface matches it.
            if (ModList.get().isLoaded("scc")) {
                register(adapters, new SccStorageAdapter());
            }
            if (ModList.get().isLoaded("ae2")) {
                register(adapters, new Ae2StorageAdapter());
            }
            if (ModList.get().isLoaded("refinedstorage")) {
                register(adapters, new RefinedStorageAdapter());
            }
            if (ModList.get().isLoaded("toms_storage")) {
                register(adapters, new TomsStorageAdapter());
            }
            if (ModList.get().isLoaded("integrateddynamics") && ModList.get().isLoaded("integratedtunnels")) {
                register(adapters, new IntegratedDynamicsStorageAdapter());
            }
            return Collections.unmodifiableMap(adapters);
        }

        private static void register(Map<String, StorageAdapter> adapters, StorageAdapter adapter) {
            if (adapters.putIfAbsent(adapter.backendId(), adapter) != null) {
                throw new IllegalStateException("Duplicate storage backend: " + adapter.backendId());
            }
        }
    }

    public static Set<String> installedBackendIds() {
        return InstalledAdapters.ALL.keySet();
    }

    public static Optional<StorageEndpoint> identify(Level level, BlockPos pos) {
        if (level.isClientSide() || !level.isLoaded(pos)) {
            return Optional.empty();
        }
        for (StorageAdapter adapter : InstalledAdapters.ALL.values()) {
            Optional<StorageEndpoint> endpoint = adapter.identify(level, pos);
            if (endpoint.isPresent()) {
                return endpoint;
            }
        }
        return Optional.empty();
    }

    public static StorageConnection connect(ServerPlayer player, Optional<StorageEndpoint> endpoint, SourceLocation source) {
        return endpoint.map(value -> connect(player, value, source))
                .orElseGet(() -> StorageConnection.unavailable(Status.NOT_LINKED));
    }

    public static StorageConnection connect(ServerPlayer player, Optional<StorageEndpoint> endpoint, SourceLocation source,
            StorageOperation operation) {
        return endpoint.map(value -> connect(player, value, source, operation))
                .orElseGet(() -> StorageConnection.unavailable(Status.NOT_LINKED));
    }

    public static StorageConnection connect(ServerPlayer player, StorageEndpoint endpoint, SourceLocation source) {
        return connect(player, endpoint, source, StorageOperation.INSERT);
    }

    public static StorageConnection connect(ServerPlayer player, StorageEndpoint endpoint, SourceLocation source,
            StorageOperation operation) {
        return connect(player, endpoint, source, operation, false);
    }

    public static StorageConnection connectForBinding(ServerPlayer player, StorageEndpoint endpoint, SourceLocation source) {
        return connect(player, endpoint, source, StorageOperation.INSERT, true);
    }

    private static StorageConnection connect(ServerPlayer player, StorageEndpoint endpoint, SourceLocation source, StorageOperation operation, boolean binding) {
        Guarded guarded = guard(player, endpoint, source);
        if (guarded.failure() != null) {
            return StorageConnection.unavailable(guarded.failure());
        }
        StorageTarget target = guarded.target();
        return (binding ? target.canBind(player, source) : target.canAccess(player, source, operation))
                ? StorageConnection.connected(target)
                : StorageConnection.unavailable(Status.UNAVAILABLE);
    }

    /** Same guards and order as {@code connect}, reporting why the target refuses instead of exposing it. */
    public static StorageDiagnosis diagnose(ServerPlayer player, StorageEndpoint endpoint, SourceLocation source,
            StorageOperation operation) {
        Guarded guarded = guard(player, endpoint, source);
        if (guarded.failure() != null) {
            return new StorageDiagnosis(guarded.failure(), ReachFailure.UNKNOWN);
        }
        ReachFailure reach = guarded.target().diagnose(player, source, operation);
        return new StorageDiagnosis(reach == ReachFailure.NONE ? Status.CONNECTED : Status.UNAVAILABLE, reach);
    }

    public record StorageDiagnosis(Status status, ReachFailure reach) {
    }

    private record Guarded(Status failure, StorageTarget target) {
    }

    private static Guarded guard(ServerPlayer player, StorageEndpoint endpoint, SourceLocation source) {
        StorageAdapter adapter = InstalledAdapters.ALL.get(endpoint.backendId());
        if (adapter == null) {
            return new Guarded(Status.BACKEND_MISSING, null);
        }
        ServerLevel level = player.level().getServer().getLevel(endpoint.dimension());
        if (level == null) {
            return new Guarded(Status.DIMENSION_UNAVAILABLE, null);
        }
        if (!level.isLoaded(endpoint.pos())) {
            return new Guarded(Status.ENDPOINT_UNLOADED, null);
        }
        // Check protection in the endpoint's dimension, including native cross-dimension networks.
        if (!level.mayInteract(player, endpoint.pos())) {
            return new Guarded(Status.ACCESS_DENIED, null);
        }
        return adapter.resolve(level, endpoint, source)
                .map(target -> new Guarded(null, target))
                .orElseGet(() -> new Guarded(Status.ENDPOINT_MISSING, null));
    }
}
