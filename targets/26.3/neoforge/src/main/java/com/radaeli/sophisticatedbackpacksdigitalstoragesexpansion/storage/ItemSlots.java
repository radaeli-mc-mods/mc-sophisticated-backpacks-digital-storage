package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import net.minecraft.world.item.ItemStack;

/**
 * Immediate, slot-based item access between this addon's own services (P08). NeoForge 26.3 only publishes
 * transactional handlers; each call here opens and closes its own transaction, so none encloses a backend call.
 */
public interface ItemSlots {
    int getSlots();

    ItemStack getStackInSlot(int slot);

    /** Returns what was not accepted. Simulating never changes the contents. */
    ItemStack insertItem(int slot, ItemStack stack, boolean simulate);

    /** Returns what was taken. Simulating never changes the contents. */
    ItemStack extractItem(int slot, int amount, boolean simulate);

    int getSlotLimit(int slot);

    boolean isItemValid(int slot, ItemStack stack);
}
