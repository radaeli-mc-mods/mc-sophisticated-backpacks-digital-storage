package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;

/**
 * Lazy optional energy adapter registry for Remote Battery. Absent backends never load their API classes;
 * Tom's Simple Storage can be linked but reports {@link EnergyStorageConnection.Status#UNSUPPORTED_ENERGY}.
 */
public final class EnergyStorageAdapterRegistry {
    public static final String TOMS_BACKEND_ID = "toms_storage";

    private EnergyStorageAdapterRegistry() {
    }

    private static final class InstalledAdapters {
        private static final Map<String, EnergyStorageAdapter> ALL = create();

        private static Map<String, EnergyStorageAdapter> create() {
            Map<String, EnergyStorageAdapter> adapters = new LinkedHashMap<>();
            if (ModList.get().isLoaded("ae2")) {
                register(adapters, new Ae2EnergyStorageAdapter());
            }
            if (ModList.get().isLoaded("refinedstorage")) {
                register(adapters, new RefinedStorageEnergyStorageAdapter());
            }
            if (ModList.get().isLoaded("scc")) {
                register(adapters, new SccEnergyStorageAdapter());
            }
            if (ModList.get().isLoaded("integrateddynamics") && ModList.get().isLoaded("integratedtunnels")) {
                register(adapters, new IntegratedDynamicsEnergyStorageAdapter());
            }
            return Collections.unmodifiableMap(adapters);
        }

        private static void register(Map<String, EnergyStorageAdapter> adapters, EnergyStorageAdapter adapter) {
            if (adapters.putIfAbsent(adapter.backendId(), adapter) != null) {
                throw new IllegalStateException("Duplicate energy storage backend: " + adapter.backendId());
            }
        }
    }

    public static boolean supportsEnergy(String backendId) {
        return !TOMS_BACKEND_ID.equals(backendId);
    }

    public static EnergyStorageConnection connect(ServerPlayer player, Optional<StorageEndpoint> endpoint,
            SourceLocation source) {
        return endpoint.map(value -> connect(player, value, source))
                .orElseGet(() -> EnergyStorageConnection.unavailable(EnergyStorageConnection.Status.NOT_LINKED));
    }

    public static EnergyStorageConnection connect(ServerPlayer player, StorageEndpoint endpoint, SourceLocation source) {
        if (!supportsEnergy(endpoint.backendId())) {
            return EnergyStorageConnection.unavailable(EnergyStorageConnection.Status.UNSUPPORTED_ENERGY);
        }
        EnergyStorageAdapter adapter = InstalledAdapters.ALL.get(endpoint.backendId());
        if (adapter == null) {
            return EnergyStorageConnection.unavailable(EnergyStorageConnection.Status.BACKEND_MISSING);
        }
        ServerLevel level = player.level().getServer().getLevel(endpoint.dimension());
        if (level == null) {
            return EnergyStorageConnection.unavailable(EnergyStorageConnection.Status.DIMENSION_UNAVAILABLE);
        }
        if (!level.isLoaded(endpoint.pos())) {
            return EnergyStorageConnection.unavailable(EnergyStorageConnection.Status.ENDPOINT_UNLOADED);
        }
        if (!level.mayInteract(player, endpoint.pos())) {
            return EnergyStorageConnection.unavailable(EnergyStorageConnection.Status.ACCESS_DENIED);
        }
        Optional<EnergyStorageTarget> target = adapter.resolve(level, endpoint, source);
        if (target.isEmpty()) {
            return EnergyStorageConnection.unavailable(EnergyStorageConnection.Status.ENDPOINT_MISSING);
        }
        return target.filter(value -> value.isReachable(player, source))
                .map(EnergyStorageConnection::connected)
                .orElseGet(() -> EnergyStorageConnection.unavailable(EnergyStorageConnection.Status.UNAVAILABLE));
    }
}
