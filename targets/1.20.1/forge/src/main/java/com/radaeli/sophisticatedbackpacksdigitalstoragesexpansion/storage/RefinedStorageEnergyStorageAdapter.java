package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import java.util.Optional;

import com.refinedmods.refinedstorage.api.network.INetwork;
import com.refinedmods.refinedstorage.api.network.IWirelessTransmitter;
import com.refinedmods.refinedstorage.api.network.node.INetworkNode;
import com.refinedmods.refinedstorage.api.network.security.Permission;
import com.refinedmods.refinedstorage.blockentity.ControllerBlockEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.energy.IEnergyStorage;

/**
 * Refined Storage 1.x controller energy, in FE, through the network's Forge {@link IEnergyStorage}
 * (BATTERY.md §3). Reachability mirrors the fluid adapter: an active wireless transmitter in range.
 */
public final class RefinedStorageEnergyStorageAdapter implements EnergyStorageAdapter {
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
        private INetwork network() {
            INetwork network = controller.getNetwork();
            return network != null && network.canRun() ? network : null;
        }

        private Optional<IEnergyStorage> energy() {
            INetwork network = network();
            return network == null ? Optional.empty() : Optional.ofNullable(network.getEnergyStorage());
        }

        @Override
        public boolean isReachable(ServerPlayer player, SourceLocation source) {
            INetwork network = network();
            if (network == null || !source.dimension().equals(endpoint.dimension())
                    || !network.getSecurityManager().hasPermission(Permission.EXTRACT, player)) {
                return false;
            }
            for (var entry : network.getNodeGraph().all()) {
                INetworkNode node = entry.getNode();
                if (node instanceof IWirelessTransmitter transmitter && node.isActive()
                        && transmitter.getDimension().equals(source.dimension())) {
                    long range = transmitter.getRange();
                    if (transmitter.getOrigin().distToCenterSqr(source.position().x(), source.position().y(),
                            source.position().z()) < range * range) {
                        return true;
                    }
                }
            }
            return false;
        }

        @Override
        public long stored(ServerPlayer player) {
            return energy().map(storage -> (long) Math.max(0, storage.getEnergyStored())).orElse(0L);
        }

        @Override
        public long capacity(ServerPlayer player) {
            return energy().map(storage -> (long) Math.max(0, storage.getMaxEnergyStored())).orElse(0L);
        }

        @Override
        public long extract(long amountFe, boolean simulate, ServerPlayer player) {
            if (amountFe <= 0L) {
                return 0L;
            }
            int request = (int) Math.min(Integer.MAX_VALUE, amountFe);
            return energy().map(storage -> (long) Math.max(0, storage.extractEnergy(request, simulate))).orElse(0L);
        }

        @Override
        public long insert(long amountFe, boolean simulate, ServerPlayer player) {
            if (amountFe <= 0L) {
                return 0L;
            }
            int offer = (int) Math.min(Integer.MAX_VALUE, amountFe);
            return energy().map(storage -> (long) Math.max(0, storage.receiveEnergy(offer, simulate))).orElse(0L);
        }
    }
}
