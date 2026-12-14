package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import java.util.Optional;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.implementations.blockentities.IWirelessAccessPoint;
import appeng.api.networking.IGrid;
import appeng.api.networking.energy.IEnergyService;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.IActionSource;
import net.minecraftforge.fml.ModList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.energy.EnergyTransferPlanner;

/**
 * AE2 energy through the linked access point. With Applied Flux, FE kept in the ME storage (FE cells and storage buses
 * on external energy blocks) is the stored pool; the grid's own power, converted at 1 AE = 2 FE, is the network pool (D3).
 */
public final class Ae2EnergyStorageAdapter implements EnergyStorageAdapter {
    private static final boolean APPLIED_FLUX = ModList.get() != null && ModList.get().isLoaded("appflux");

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
            if (!source.dimension().equals(endpoint.dimension()) || !accessPoint.isActive()
                    || accessPoint.getActionableNode() == null || !accessPoint.getActionableNode().isActive()) {
                return false;
            }
            if (energy().isEmpty()) {
                return false;
            }
            double range = accessPoint.getRange();
            Vec3 target = Vec3.atCenterOf(accessPoint.getLocation().getPos());
            return source.position().distanceToSqr(target) <= range * range;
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

        @Override
        public long extractStored(long amountFe, boolean simulate, ServerPlayer player) {
            if (!APPLIED_FLUX || amountFe <= 0L || energy().isEmpty()) {
                return 0L;
            }
            return Math.min(amountFe, AppliedFluxEnergyAccess.extract(accessPoint.getGrid().getStorageService().getInventory(),
                    amountFe, simulate, actionSource(player)));
        }

        @Override
        public long insertStored(long amountFe, boolean simulate, ServerPlayer player) {
            if (!APPLIED_FLUX || amountFe <= 0L || energy().isEmpty()) {
                return 0L;
            }
            return Math.min(amountFe, AppliedFluxEnergyAccess.insert(accessPoint.getGrid().getStorageService().getInventory(),
                    amountFe, simulate, actionSource(player)));
        }

        private IActionSource actionSource(ServerPlayer player) {
            return IActionSource.ofPlayer(player, (IActionHost) accessPoint);
        }
    }
}
