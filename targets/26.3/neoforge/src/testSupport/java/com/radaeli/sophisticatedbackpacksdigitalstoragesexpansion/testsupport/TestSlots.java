package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.testsupport;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.ItemSlots;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.LocalItemAccess;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;

/** NeoForge's own item handler seen through {@link LocalItemAccess}, with the hooks tests override to inject faults. */
public class TestSlots implements ItemSlots {
    private final ItemStacksResourceHandler contents;
    private final LocalItemAccess access;

    public TestSlots(int slots) {
        contents = new ItemStacksResourceHandler(slots) {
            @Override protected int getCapacity(int slot, ItemResource resource) {
                return resource.isEmpty() ? getSlotLimit(slot) : getStackLimit(slot, resource.toStack());
            }
        };
        access = LocalItemAccess.of(contents);
    }

    protected int getStackLimit(int slot, ItemStack stack) { return Math.min(getSlotLimit(slot), stack.getMaxStackSize()); }

    public void setStackInSlot(int slot, ItemStack stack) { contents.set(slot, ItemResource.of(stack), stack.getCount()); }

    @Override public int getSlots() { return access.getSlots(); }
    @Override public ItemStack getStackInSlot(int slot) { return access.getStackInSlot(slot); }
    @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return access.insertItem(slot, stack, simulate); }
    @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return access.extractItem(slot, amount, simulate); }
    @Override public int getSlotLimit(int slot) { return Item.ABSOLUTE_MAX_STACK_SIZE; }
    @Override public boolean isItemValid(int slot, ItemStack stack) { return access.isItemValid(slot, stack); }
}
