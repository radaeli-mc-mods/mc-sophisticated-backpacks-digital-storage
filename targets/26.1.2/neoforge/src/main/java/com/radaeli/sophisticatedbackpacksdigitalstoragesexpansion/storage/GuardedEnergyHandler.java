package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import java.util.UUID;
import java.util.function.Supplier;

import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/** Checks {@link EnergyTransferGuard} on use, including handlers cached by cables and acceptors. */
public record GuardedEnergyHandler(EnergyHandler delegate, Supplier<UUID> contentsId) implements EnergyHandler {
    private boolean blocked() { return EnergyTransferGuard.isBlocked(contentsId.get()); }

    @Override public long getAmountAsLong() { return blocked() ? 0L : delegate.getAmountAsLong(); }
    @Override public long getCapacityAsLong() { return blocked() ? 0L : delegate.getCapacityAsLong(); }
    @Override public int insert(int amount, TransactionContext tx) { return blocked() ? 0 : delegate.insert(amount, tx); }
    @Override public int extract(int amount, TransactionContext tx) { return blocked() ? 0 : delegate.extract(amount, tx); }
}
