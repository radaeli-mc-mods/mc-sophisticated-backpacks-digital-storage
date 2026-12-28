package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade;

import java.util.Optional;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.LocalItemAccess;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageConnection;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageOperation;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageTarget;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageTransferGuard;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.TerminalKey;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.terminal.TerminalAction;

/**
 * Server-side Remote Terminal interactions (P03/P04/P08/P10). The cursor and destinations are read from the live
 * menu; every transfer connects again with the permission it needs, plans capacity before extracting, and accounts
 * with the quantity the adapter really moved. Anything that cannot stay where it was delivered goes back to the
 * network and then to the player's native inventory recovery.
 */
final class RemoteTerminalService {
    private static final String TEXT = "message.sophisticated_backpacks_digital_storages_expansion.terminal.";

    private RemoteTerminalService() {
    }

    static void click(TerminalAccess access, UpgradeOperationContext context, RemoteTerminalUpgradeWrapper wrapper,
            TerminalAction action, Optional<TerminalKey> key, long knownAmount) {
        if (action.extracts()) {
            key.ifPresent(value -> extract(access, context, wrapper, action, value.exemplar(), knownAmount));
        } else {
            insertCursor(access, context, wrapper, action == TerminalAction.INSERT_ONE);
        }
    }

    private static void insertCursor(TerminalAccess access, UpgradeOperationContext context, RemoteTerminalUpgradeWrapper wrapper, boolean single) {
        ServerPlayer player = context.player();
        AbstractContainerMenu menu = player.containerMenu;
        ItemStack carried = menu.getCarried();
        if (carried.isEmpty()) return;
        Optional<StorageTarget> target = connect(access, context, wrapper, StorageOperation.INSERT);
        if (target.isEmpty()) return;
        ItemStack offer = single ? carried.copyWithCount(1) : carried.copy();
        ItemStack remainder;
        try (StorageTransferGuard ignored = StorageTransferGuard.blockExternalInsertion(context.storage())) {
            remainder = target.get().insert(offer, player);
        }
        int accepted = Math.max(0, offer.getCount() - (remainder.isEmpty() ? 0 : remainder.getCount()));
        if (accepted == 0) {
            player.sendSystemMessage(Component.translatable(TEXT + "network_full"), true);
            return;
        }
        // Only what the network accepted leaves the cursor; the rest stays exactly where it was.
        carried.shrink(accepted);
        menu.setCarried(carried.isEmpty() ? ItemStack.EMPTY : carried);
    }

    private static void extract(TerminalAccess access, UpgradeOperationContext context, RemoteTerminalUpgradeWrapper wrapper, TerminalAction action,
            ItemStack exemplar, long knownAmount) {
        ServerPlayer player = context.player();
        AbstractContainerMenu menu = player.containerMenu;
        int maxStack = exemplar.getMaxStackSize();
        int request;
        if (action == TerminalAction.SHIFT_TAKE) {
            request = Math.min(maxStack, destinationRoom(context, wrapper.getSettings().destination(), exemplar));
            if (request <= 0) {
                player.sendSystemMessage(Component.translatable(TEXT + "destination_full"), true);
                return;
            }
        } else {
            ItemStack carried = menu.getCarried();
            if (!carried.isEmpty() && !ItemStack.isSameItemSameComponents(carried, exemplar)) return;
            request = action.cursorRequest(maxStack, carried.getCount(), knownAmount);
            if (request <= 0) return;
        }
        Optional<StorageTarget> target = connect(access, context, wrapper, StorageOperation.EXTRACT);
        if (target.isEmpty()) return;
        ItemStack extracted;
        try (StorageTransferGuard ignored = StorageTransferGuard.blockExternalExtraction(context.storage())) {
            extracted = target.get().extract(exemplar, request, player);
        }
        if (extracted.isEmpty()) return;
        if (!ItemStack.isSameItemSameComponents(extracted, exemplar)) {
            recover(access, context, target.get(), extracted);
            return;
        }
        ItemStack leftover = action == TerminalAction.SHIFT_TAKE
                ? deliver(context, wrapper.getSettings().destination(), extracted)
                : toCursor(menu, extracted, maxStack);
        recover(access, context, target.get(), leftover);
    }

    private static ItemStack toCursor(AbstractContainerMenu menu, ItemStack extracted, int maxStack) {
        ItemStack carried = menu.getCarried();
        if (!carried.isEmpty() && !ItemStack.isSameItemSameComponents(carried, extracted)) return extracted;
        int room = Math.max(0, maxStack - carried.getCount());
        int moved = Math.min(room, extracted.getCount());
        if (moved > 0) {
            if (carried.isEmpty()) {
                menu.setCarried(extracted.copyWithCount(moved));
            } else {
                carried.grow(moved);
                menu.setCarried(carried);
            }
        }
        return moved == extracted.getCount() ? ItemStack.EMPTY : extracted.copyWithCount(extracted.getCount() - moved);
    }

    private static int destinationRoom(UpgradeOperationContext context, RemoteTerminalSettings.Destination destination,
            ItemStack exemplar) {
        int maxStack = exemplar.getMaxStackSize();
        if (destination == RemoteTerminalSettings.Destination.BACKPACK) {
            ItemStack remainder = LocalItemAccess.of(context.storage().getInventoryForUpgradeProcessing())
                    .insertItem(exemplar.copyWithCount(maxStack), true);
            return maxStack - remainder.getCount();
        }
        Inventory inventory = context.player().getInventory();
        int room = 0;
        for (int slot = 0; slot < inventory.getNonEquipmentItems().size() && room < maxStack; slot++) {
            ItemStack stack = inventory.getNonEquipmentItems().get(slot);
            if (stack.isEmpty()) {
                room += maxStack;
            } else if (ItemStack.isSameItemSameComponents(stack, exemplar)) {
                room += Math.max(0, Math.min(maxStack, inventory.getMaxStackSize(stack)) - stack.getCount());
            }
        }
        return Math.min(room, maxStack);
    }

    private static ItemStack deliver(UpgradeOperationContext context, RemoteTerminalSettings.Destination destination,
            ItemStack extracted) {
        if (destination == RemoteTerminalSettings.Destination.BACKPACK) {
            return LocalItemAccess.of(context.storage().getInventoryForUpgradeProcessing()).insertItem(extracted, false);
        }
        ItemStack remainder = extracted.copy();
        context.player().getInventory().add(remainder);
        return remainder;
    }

    /** P08: back to the network when insertion is allowed, then the player's native recovery. */
    private static void recover(TerminalAccess access, UpgradeOperationContext context, StorageTarget source, ItemStack remainder) {
        if (remainder.isEmpty()) return;
        StorageConnection insert = access.connect(context.player(), Optional.of(source.endpoint()), context.source(),
                StorageOperation.INSERT);
        if (insert.target().isPresent()) {
            try (StorageTransferGuard ignored = StorageTransferGuard.blockExternalInsertion(context.storage())) {
                remainder = insert.target().get().insert(remainder, context.player());
            }
        }
        if (!remainder.isEmpty()) context.player().getInventory().placeItemBackInInventory(remainder, Prediction.SERVER_ONLY);
    }

    private static Optional<StorageTarget> connect(TerminalAccess access, UpgradeOperationContext context, RemoteTerminalUpgradeWrapper wrapper,
            StorageOperation operation) {
        StorageConnection connection = access.connect(context.player(), wrapper.getEndpoint(), context.source(),
                operation);
        if (connection.target().isEmpty()) {
            context.player().sendSystemMessage(Component.translatable(connection.status() == StorageConnection.Status.UNAVAILABLE
                    ? TEXT + (operation == StorageOperation.INSERT ? "no_insert" : "no_extract")
                    : connection.status().messageKey()), true);
        }
        return connection.target();
    }
}
