package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import java.util.Optional;

import com.refinedmods.refinedstorage.api.network.Network;
import com.refinedmods.refinedstorage.api.network.energy.EnergyNetworkComponent;
import com.refinedmods.refinedstorage.api.network.node.GraphNetworkComponent;
import com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.common.api.security.PlatformSecurityNetworkComponent;
import com.refinedmods.refinedstorage.common.api.support.network.item.NetworkItemPlayerValidator;
import com.refinedmods.refinedstorage.common.controller.ControllerBlockEntity;
import com.refinedmods.refinedstorage.common.security.BuiltinPermission;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;

/**
 * Refined Storage energy. With Refined Types, FE kept in the network storage (energy disks, storage blocks and external
 * storage on energy blocks) is the stored pool. The controller energy is the network pool: the pinned API only extracts
 * for real and cannot receive, so a simulation is bounded by the stored amount and surplus cannot return (BATTERY.md §3).
 */
public final class RefinedStorageEnergyStorageAdapter implements EnergyStorageAdapter {
    private static final boolean REFINED_TYPES = ModList.get() != null && ModList.get().isLoaded("refinedtypes");

    @Override
    public String backendId() {
        return RefinedStorageAdapter.BACKEND_ID;
    }

    @Override
    public Optional<EnergyStorageTarget> resolve(ServerLevel level, StorageEndpoint endpoint, SourceLocation source) {
        if (level.getBlockEntity(endpoint.pos()) instanceof ControllerBlockEntity controller) {
            return Optional.of(new Target(endpoint, controller));
        }
        return Optional.empty();
    }

    private record Target(StorageEndpoint endpoint, ControllerBlockEntity controller) implements EnergyStorageTarget {
        private Optional<EnergyNetworkComponent> energy() {
            return Optional.ofNullable(controller.getNetworkForItem())
                    .map(network -> network.getComponent(EnergyNetworkComponent.class));
        }

        @Override
        public boolean isReachable(ServerPlayer player, SourceLocation source) {
            Network network = controller.getNetworkForItem();
            if (network == null || network.getComponent(EnergyNetworkComponent.class) == null) {
                return false;
            }
            PlatformSecurityNetworkComponent security = network.getComponent(PlatformSecurityNetworkComponent.class);
            if (security != null && !security.isAllowed(BuiltinPermission.EXTRACT, player)) {
                return false;
            }
            GraphNetworkComponent graph = network.getComponent(GraphNetworkComponent.class);
            if (graph == null) {
                return false;
            }
            NetworkItemPlayerValidator.PlayerCoordinates coordinates =
                    new NetworkItemPlayerValidator.PlayerCoordinates(source.dimension(), source.position());
            return graph.getContainers(NetworkItemPlayerValidator.class).stream()
                    .anyMatch(validator -> validator.isValid(coordinates));
        }

        @Override
        public long stored(ServerPlayer player) {
            return energy().map(EnergyNetworkComponent::getStored).orElse(0L);
        }

        @Override
        public long capacity(ServerPlayer player) {
            return energy().map(EnergyNetworkComponent::getCapacity).orElse(0L);
        }

        @Override
        public long extract(long amountFe, boolean simulate, ServerPlayer player) {
            if (amountFe <= 0L) {
                return 0L;
            }
            return energy().map(component -> simulate
                    ? Math.min(amountFe, Math.max(0L, component.getStored()))
                    : Math.max(0L, component.extract(amountFe))).orElse(0L);
        }

        @Override
        public long extractStored(long amountFe, boolean simulate, ServerPlayer player) {
            if (!REFINED_TYPES || amountFe <= 0L) {
                return 0L;
            }
            return storage().map(storage -> Math.min(amountFe,
                    RefinedTypesEnergyAccess.extract(storage, amountFe, simulate, actor(player)))).orElse(0L);
        }

        @Override
        public long insertStored(long amountFe, boolean simulate, ServerPlayer player) {
            if (!REFINED_TYPES || amountFe <= 0L) {
                return 0L;
            }
            return storage().map(storage -> Math.min(amountFe,
                    RefinedTypesEnergyAccess.insert(storage, amountFe, simulate, actor(player)))).orElse(0L);
        }

        private Optional<StorageNetworkComponent> storage() {
            return Optional.ofNullable(controller.getNetworkForItem())
                    .map(network -> network.getComponent(StorageNetworkComponent.class));
        }

        private static Actor actor(ServerPlayer player) {
            return () -> player.getGameProfile().getName();
        }
    }
}
