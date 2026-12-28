package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import net.neoforged.neoforge.fluids.FluidStack;

/** Immediate fluid access between this addon's own services, in mB; the fluid counterpart of {@link ItemSlots} (P08). */
public interface FluidTanks {
    enum Action {
        SIMULATE, EXECUTE;

        public boolean execute() { return this == EXECUTE; }
        public boolean simulate() { return this == SIMULATE; }
    }

    int getTanks();

    FluidStack getFluidInTank(int tank);

    int getTankCapacity(int tank);

    boolean isFluidValid(int tank, FluidStack stack);

    /** Returns the amount accepted. */
    int fill(FluidStack resource, Action action);

    /** Returns what was drained, never a different fluid or component set. */
    FluidStack drain(FluidStack resource, Action action);

    FluidStack drain(int maxDrain, Action action);
}
