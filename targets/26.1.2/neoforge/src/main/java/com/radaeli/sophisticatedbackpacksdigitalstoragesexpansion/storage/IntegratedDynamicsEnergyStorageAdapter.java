package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import java.util.Optional;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.cyclops.commoncapabilities.api.ingredient.IngredientComponent;
import org.cyclops.integrateddynamics.api.network.INetworkIngredientsChannel;
import org.cyclops.integrateddynamics.api.network.IPositionedAddonsNetworkIngredients;

/**
 * Integrated Dynamics energy channel (D4): batteries and Integrated Tunnels energy interfaces of the linked
 * network, revalidated through the Omni access policy on every call (P03/P04). The channel counts FE (RF) 1:1 and all of
 * it is stored energy, drawn without the network reserve (BATTERY.md §3).
 */
public final class IntegratedDynamicsEnergyStorageAdapter implements EnergyStorageAdapter {
    @Override
    public String backendId() {
        return "integrateddynamics";
    }

    @Override
    public Optional<EnergyStorageTarget> resolve(ServerLevel level, StorageEndpoint endpoint, SourceLocation source) {
        if (!backendId().equals(endpoint.backendId()) || !level.dimension().equals(endpoint.dimension())
                || !level.isLoaded(endpoint.pos())) {
            return Optional.empty();
        }
        return Optional.of(new Target(endpoint, source));
    }

    private record Target(StorageEndpoint endpoint, SourceLocation source) implements EnergyStorageTarget {
        private Optional<IPositionedAddonsNetworkIngredients<Long, Boolean>> network(ServerPlayer player,
                SourceLocation origin) {
            return IntegratedDynamicsAccessPolicy.ingredients(player, endpoint, origin, IngredientComponent.ENERGY);
        }

        private Optional<INetworkIngredientsChannel<Long, Boolean>> channel(ServerPlayer player) {
            return network(player, source).map(IntegratedDynamicsAccessPolicy::liveChannel);
        }

        @Override
        public boolean isReachable(ServerPlayer player, SourceLocation origin) {
            return network(player, origin).isPresent();
        }

        /** Integrated Dynamics has no network power apart from its batteries: everything is the stored pool. */
        @Override
        public long stored(ServerPlayer player) {
            return 0L;
        }

        @Override
        public long capacity(ServerPlayer player) {
            return 0L;
        }

        @Override
        public long extract(long amountFe, boolean simulate, ServerPlayer player) {
            return 0L;
        }

        @Override
        public long extractStored(long amountFe, boolean simulate, ServerPlayer player) {
            if (amountFe <= 0L) {
                return 0L;
            }
            try (var positionScope = IntegratedPositionScope.open()) {
                // A non-exact condition extracts up to the requested amount.
                var resolved = channel(player);
                if (resolved.isEmpty()) {
                    return 0L;
                }
                try (Transaction tx = Transaction.openRoot()) {
                    Long extracted = resolved.get().extract(amountFe,
                            IngredientComponent.ENERGY.getMatcher().getExactMatchNoQuantityCondition(), tx);
                    if (!simulate) {
                        tx.commit();
                    }
                    return extracted == null ? 0L : Math.max(0L, Math.min(amountFe, extracted));
                }
            }
        }

        @Override
        public long insertStored(long amountFe, boolean simulate, ServerPlayer player) {
            if (amountFe <= 0L) {
                return 0L;
            }
            try (var positionScope = IntegratedPositionScope.open()) {
                var resolved = channel(player);
                if (resolved.isEmpty()) {
                    return 0L;
                }
                try (Transaction tx = Transaction.openRoot()) {
                    Long remainder = resolved.get().insert(amountFe, tx);
                    if (!simulate) {
                        tx.commit();
                    }
                    long accepted = amountFe - Math.max(0L, remainder == null ? 0L : remainder);
                    return Math.max(0L, Math.min(amountFe, accepted));
                }
            }
        }
    }
}
