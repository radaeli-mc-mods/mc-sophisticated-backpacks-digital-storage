package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import java.util.Optional;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;

/**
 * One fluid container taken out of a held stack. The capability works on this isolated unit, so the original stack is
 * only replaced by the caller after a transfer really happened.
 */
public final class HeldFluidContainer {
    private final ItemStacksResourceHandler unit;
    private final FluidTanks tanks;

    private HeldFluidContainer(ItemStacksResourceHandler unit, FluidTanks tanks) {
        this.unit = unit;
        this.tanks = tanks;
    }

    public static Optional<HeldFluidContainer> of(ItemStack held) {
        if (held.isEmpty()) return Optional.empty();
        var unit = new ItemStacksResourceHandler(NonNullList.of(ItemStack.EMPTY, held.copyWithCount(1)));
        var handler = ItemAccess.forHandlerIndexStrict(unit, 0).getCapability(Capabilities.Fluid.ITEM);
        return handler == null ? Optional.empty() : Optional.of(new HeldFluidContainer(unit, LocalFluidAccess.of(handler)));
    }

    public FluidTanks tanks() { return tanks; }

    /** The container after the transfer, for example the empty bucket. */
    public ItemStack container() { return unit.getResource(0).toStack(unit.getAmountAsInt(0)); }
}
