package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import java.util.Optional;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.implementations.blockentities.IWirelessAccessPoint;
import appeng.api.networking.IGrid;
import appeng.api.networking.energy.IEnergyService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.energy.EnergyTransferPlanner;

/**
 * AE2 energy through the linked access point: the grid's own power, converted at 1 AE = 2 FE, is the network pool (D3).
 * There is no stored pool here because Applied Flux, which keeps FE in the ME storage, has no 26.3 release (D8).
 */
public final class Ae2EnergyStorageAdapter implements EnergyStorageAdapter {
    @Override
    public String backendId() {
        return Ae2StorageAdapter.BACKEND_ID;
    }

    @Override
    public Optional<EnergyStorageTarget> resolve(ServerLevel level, StorageEndpoint endpoint, SourceLocation source) {
        if (level.getBlockEntity(endpoint.pos()) instanceof IWirelessAccessPoint accessPoint) {
            return Optional.of(new Target(endpoint, accessPoint));
        }
        return Optional.empty();
    }

    private record Target(StorageEndpoint endpoint, IWirelessAccessPoint accessPoint) implements EnergyStorageTarget {
        private Optional<IEnergyService> energy() {
            IGrid grid = accessPoint.getGrid();
            return accessPoint.isActive() && grid != null && grid.getEnergyService().isNetworkPowered()
                    ? Optional.of(grid.getEnergyService())
                    : Optional.empty();
        }

        @Override
        public boolean isReachable(ServerPlayer player, SourceLocation source) {
            return Ae2WirelessReach.reachable(accessPoint, source);
        }

        @Override
        public long stored(ServerPlayer player) {
            return energy().map(service -> EnergyTransferPlanner.aeToFe(service.getStoredPower())).orElse(0L);
        }

        @Override
        public long capacity(ServerPlayer player) {
            return energy().map(service -> EnergyTransferPlanner.aeToFe(service.getMaxStoredPower())).orElse(0L);
        }

        @Override
        public long extract(long amountFe, boolean simulate, ServerPlayer player) {
            if (amountFe <= 0L) {
                return 0L;
            }
            return energy().map(service -> EnergyTransferPlanner.aeToFe(service.extractAEPower(
                    EnergyTransferPlanner.feToAe(amountFe), simulate ? Actionable.SIMULATE : Actionable.MODULATE,
                    PowerMultiplier.ONE))).map(fe -> Math.min(fe, amountFe)).orElse(0L);
        }

        @Override
        public long insert(long amountFe, boolean simulate, ServerPlayer player) {
            if (amountFe <= 0L) {
                return 0L;
            }
            return energy().map(service -> {
                double ae = EnergyTransferPlanner.feToAe(amountFe);
                double rejected = service.injectPower(ae, simulate ? Actionable.SIMULATE : Actionable.MODULATE);
                return Math.min(amountFe, EnergyTransferPlanner.aeToFe(Math.max(0.0D, ae - rejected)));
            }).orElse(0L);
        }
    }
}
