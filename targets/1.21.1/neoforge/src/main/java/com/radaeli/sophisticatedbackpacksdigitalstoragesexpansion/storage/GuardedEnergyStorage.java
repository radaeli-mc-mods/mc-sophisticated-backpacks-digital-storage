package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import java.util.UUID;
import java.util.function.Supplier;

import net.neoforged.neoforge.energy.IEnergyStorage;

/** Checks {@link EnergyTransferGuard} on use, including references cached by cables and acceptors. */
public final class GuardedEnergyStorage implements IEnergyStorage {
    private final IEnergyStorage delegate;
    private final Supplier<UUID> contentsId;

    public GuardedEnergyStorage(IEnergyStorage delegate, Supplier<UUID> contentsId) {
        this.delegate = delegate;
        this.contentsId = contentsId;
    }

    private boolean blocked() { return EnergyTransferGuard.isBlocked(contentsId.get()); }

    @Override public int receiveEnergy(int maxReceive, boolean simulate) {
        return blocked() ? 0 : delegate.receiveEnergy(maxReceive, simulate);
    }
    @Override public int extractEnergy(int maxExtract, boolean simulate) {
        return blocked() ? 0 : delegate.extractEnergy(maxExtract, simulate);
    }
    @Override public int getEnergyStored() { return blocked() ? 0 : delegate.getEnergyStored(); }
    @Override public int getMaxEnergyStored() { return blocked() ? 0 : delegate.getMaxEnergyStored(); }
    @Override public boolean canExtract() { return !blocked() && delegate.canExtract(); }
    @Override public boolean canReceive() { return !blocked() && delegate.canReceive(); }
}
