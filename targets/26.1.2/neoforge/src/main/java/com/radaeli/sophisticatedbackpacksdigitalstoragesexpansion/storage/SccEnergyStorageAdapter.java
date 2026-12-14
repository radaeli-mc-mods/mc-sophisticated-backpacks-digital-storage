package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import java.util.Optional;

import de.scc.calculator.api.SccNetwork;
import de.scc.calculator.network.NetworkAntennaBlockEntity;
import de.scc.calculator.network.NetworkView;
import de.scc.calculator.network.SccSecurity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** SCC network power through the linked antenna, using SCC's public {@code drawPower} API (FE). */
public final class SccEnergyStorageAdapter implements EnergyStorageAdapter {
    @Override
    public String backendId() {
        return "scc";
    }

    @Override
    public Optional<EnergyStorageTarget> resolve(ServerLevel level, StorageEndpoint endpoint, SourceLocation source) {
        return level.isLoaded(endpoint.pos()) && level.getBlockEntity(endpoint.pos()) instanceof NetworkAntennaBlockEntity
                ? Optional.of(new Target(endpoint, source)) : Optional.empty();
    }

    private record Target(StorageEndpoint endpoint, SourceLocation source) implements EnergyStorageTarget {
        private Optional<NetworkView> view(ServerPlayer player, SccSecurity.Right right) {
            return SccAccessPolicy.resolve(player, endpoint, source, right);
        }

        @Override
        public boolean isReachable(ServerPlayer player, SourceLocation origin) {
            return SccAccessPolicy.resolve(player, endpoint, origin, SccSecurity.Right.TAKE).isPresent();
        }

        @Override
        public long stored(ServerPlayer player) {
            return view(player, SccSecurity.Right.TAKE).map(NetworkView::powerStored).orElse(0L);
        }

        @Override
        public long capacity(ServerPlayer player) {
            return view(player, SccSecurity.Right.TAKE).map(NetworkView::powerCapacity).orElse(0L);
        }

        @Override
        public long extract(long amountFe, boolean simulate, ServerPlayer player) {
            if (amountFe <= 0L) {
                return 0L;
            }
            return view(player, SccSecurity.Right.TAKE)
                    .map(network -> Math.max(0L, Math.min(amountFe, SccNetwork.drawPower(network, amountFe, simulate))))
                    .orElse(0L);
        }

        @Override
        public long insert(long amountFe, boolean simulate, ServerPlayer player) {
            if (amountFe <= 0L) {
                return 0L;
            }
            return view(player, SccSecurity.Right.PUT)
                    .map(network -> Math.max(0L, Math.min(amountFe, network.giveEnergy(amountFe, simulate))))
                    .orElse(0L);
        }
    }
}
