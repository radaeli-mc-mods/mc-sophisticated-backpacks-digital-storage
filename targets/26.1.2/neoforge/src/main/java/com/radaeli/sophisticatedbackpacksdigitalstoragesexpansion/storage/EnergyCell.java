package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * Simulate-or-commit view of a transactional {@link EnergyHandler} (NeoForge 26.1.2). Each call runs in its own root
 * transaction, which keeps Remote Battery's per-call flow identical to the targets that still use simulate flags.
 */
public interface EnergyCell {
    int receive(int amount, boolean simulate);

    int extract(int amount, boolean simulate);

    long stored();

    long capacity();

    static EnergyCell of(EnergyHandler handler) {
        return new EnergyCell() {
            @Override
            public int receive(int amount, boolean simulate) {
                if (amount <= 0) {
                    return 0;
                }
                try (Transaction tx = Transaction.openRoot()) {
                    int inserted = handler.insert(amount, tx);
                    if (!simulate) {
                        tx.commit();
                    }
                    return Math.max(0, inserted);
                }
            }

            @Override
            public int extract(int amount, boolean simulate) {
                if (amount <= 0) {
                    return 0;
                }
                try (Transaction tx = Transaction.openRoot()) {
                    int extracted = handler.extract(amount, tx);
                    if (!simulate) {
                        tx.commit();
                    }
                    return Math.max(0, extracted);
                }
            }

            @Override
            public long stored() {
                return Math.max(0L, handler.getAmountAsLong());
            }

            @Override
            public long capacity() {
                return Math.max(0L, handler.getCapacityAsLong());
            }
        };
    }
}
