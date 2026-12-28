package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.testsupport;

import java.util.function.Predicate;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.FluidTanks;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.LocalFluidAccess;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;

/** NeoForge's own fluid handler seen through {@link LocalFluidAccess}; the fluid counterpart of {@link TestSlots}. */
public class TestTank implements FluidTanks {
    private final LocalFluidAccess access;

    public TestTank(int capacity) { this(capacity, stack -> true); }

    public TestTank(int capacity, Predicate<FluidStack> validator) {
        access = LocalFluidAccess.of(new FluidStacksResourceHandler(1, capacity) {
            @Override public boolean isValid(int index, FluidResource resource) { return validator.test(resource.toStack(1)); }
        });
    }

    public FluidStack getFluid() { return getFluidInTank(0); }
    public int getFluidAmount() { return getFluid().getAmount(); }

    @Override public int getTanks() { return access.getTanks(); }
    @Override public FluidStack getFluidInTank(int tank) { return access.getFluidInTank(tank); }
    @Override public int getTankCapacity(int tank) { return access.getTankCapacity(tank); }
    @Override public boolean isFluidValid(int tank, FluidStack stack) { return access.isFluidValid(tank, stack); }
    @Override public int fill(FluidStack resource, Action action) { return access.fill(resource, action); }
    @Override public FluidStack drain(FluidStack resource, Action action) { return access.drain(resource, action); }
    @Override public FluidStack drain(int maxDrain, Action action) { return access.drain(maxDrain, action); }
}
