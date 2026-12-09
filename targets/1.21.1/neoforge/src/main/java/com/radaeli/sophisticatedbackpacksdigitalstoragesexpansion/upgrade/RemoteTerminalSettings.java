package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade;

import java.util.Locale;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.terminal.TerminalViewPlanner.Sort;

/**
 * View preferences of a Remote Terminal upgrade. Only these settings are persisted on the item (P11); the network
 * listing, search text and scroll position are transient session state.
 */
public record RemoteTerminalSettings(Sort sort, boolean descending, Destination destination,
        BackpackShift backpackShift, InventoryShift inventoryShift) {
    public static final RemoteTerminalSettings DEFAULT = new RemoteTerminalSettings(Sort.AMOUNT, true, Destination.PLAYER,
            BackpackShift.PLAYER, InventoryShift.BACKPACK);
    private static final String TAG = "remote_terminal";

    public RemoteTerminalSettings withSort(Sort value) {
        // A new sort key starts in its natural direction, as the native Sophisticated sort toggle does.
        return new RemoteTerminalSettings(value, value.defaultDescending(), destination, backpackShift,
                inventoryShift);
    }

    public RemoteTerminalSettings withDescending(boolean value) {
        return new RemoteTerminalSettings(sort, value, destination, backpackShift, inventoryShift);
    }

    public RemoteTerminalSettings withDestination(Destination value) {
        return new RemoteTerminalSettings(sort, descending, value, backpackShift, inventoryShift);
    }

    public RemoteTerminalSettings withBackpackShift(BackpackShift value) {
        return new RemoteTerminalSettings(sort, descending, destination, value, inventoryShift);
    }

    public RemoteTerminalSettings withInventoryShift(InventoryShift value) {
        return new RemoteTerminalSettings(sort, descending, destination, backpackShift, value);
    }

    public static RemoteTerminalSettings read(ItemStack upgrade) {
        CustomData data = upgrade.get(DataComponents.CUSTOM_DATA);
        if (data == null) return DEFAULT;
        CompoundTag root = data.copyTag();
        return root.contains(TAG, CompoundTag.TAG_COMPOUND) ? fromTag(root.getCompound(TAG)) : DEFAULT;
    }

    public static void write(ItemStack upgrade, RemoteTerminalSettings settings) {
        CustomData.update(DataComponents.CUSTOM_DATA, upgrade, tag -> tag.put(TAG, settings.toTag()));
    }

    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putString("sort", sort.name().toLowerCase(Locale.ROOT));
        tag.putBoolean("descending", descending);
        tag.putString("destination", destination.name().toLowerCase(Locale.ROOT));
        tag.putString("backpack_shift", backpackShift.name().toLowerCase(Locale.ROOT));
        tag.putString("inventory_shift", inventoryShift.name().toLowerCase(Locale.ROOT));
        return tag;
    }

    /** Unknown or malformed values fall back field by field; they never reset other settings or the link. */
    public static RemoteTerminalSettings fromTag(CompoundTag tag) {
        Sort sort = parse(Sort.class, tag.getString("sort"), DEFAULT.sort());
        boolean descending = tag.contains("descending") ? tag.getBoolean("descending") : sort.defaultDescending();
        Destination destination = parse(Destination.class, tag.getString("destination"), DEFAULT.destination());
        BackpackShift backpackShift = parse(BackpackShift.class, tag.getString("backpack_shift"), DEFAULT.backpackShift());
        InventoryShift inventoryShift = parse(InventoryShift.class, tag.getString("inventory_shift"), DEFAULT.inventoryShift());
        return new RemoteTerminalSettings(sort, descending, destination, backpackShift, inventoryShift);
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String value, E fallback) {
        try {
            return value.isEmpty() ? fallback : Enum.valueOf(type, value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return fallback;
        }
    }

    /** Where Shift + click on a grid entry delivers the extracted stack. */
    public enum Destination {
        PLAYER, BACKPACK;

        public Destination next() {
            return this == PLAYER ? BACKPACK : PLAYER;
        }
    }

    /** Where Shift + click on a backpack storage slot sends the stack while the terminal tab is open. */
    public enum BackpackShift {
        PLAYER, NETWORK;

        public BackpackShift next() {
            return this == PLAYER ? NETWORK : PLAYER;
        }
    }

    /** Where Shift + click on a player inventory slot sends the stack while the terminal tab is open. */
    public enum InventoryShift {
        BACKPACK, NETWORK;

        public InventoryShift next() {
            return this == BACKPACK ? NETWORK : BACKPACK;
        }
    }
}
