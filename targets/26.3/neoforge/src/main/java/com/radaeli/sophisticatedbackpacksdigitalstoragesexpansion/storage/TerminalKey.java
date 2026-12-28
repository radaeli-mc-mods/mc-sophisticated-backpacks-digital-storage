package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import net.minecraft.world.item.ItemStack;

/**
 * One item identity of a Remote Terminal listing. Backends wrap their own native key (AE2 {@code AEItemKey}, RS
 * {@code ItemResource}, Tom's {@code StoredItemStack}, SCC {@code StackKey}) so a refresh compares native values and
 * only materializes an {@link ItemStack} for identities the client has not seen yet. Implementations need value
 * equality and must return a new single-item stack with all components on every {@link #exemplar()} call.
 */
public interface TerminalKey {
    ItemStack exemplar();

    static TerminalKey of(ItemStack stack) {
        return new StackKey(stack.copyWithCount(1));
    }

    /** Fallback identity for backends without a native key: item plus all data components. */
    final class StackKey implements TerminalKey {
        private final ItemStack stack;
        private final int hash;

        private StackKey(ItemStack stack) {
            this.stack = stack;
            this.hash = ItemStack.hashItemAndComponents(stack);
        }

        @Override
        public ItemStack exemplar() {
            return stack.copy();
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof StackKey key && hash == key.hash && ItemStack.isSameItemSameComponents(stack, key.stack);
        }

        @Override
        public int hashCode() {
            return hash;
        }
    }
}
