package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import java.util.Optional;

import net.minecraft.network.chat.Component;
import net.minecraft.util.Prediction;
import net.p3pp3rf1y.sophisticatedbackpacks.upgrades.deposit.DepositFilterLogic;
import net.p3pp3rf1y.sophisticatedbackpacks.upgrades.deposit.DepositFilterType;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.UpgradeOperationContext;

/** Applies the Sophisticated deposit filter to a validated upgrade operation. */
public final class DepositService {
    private DepositService() {
    }

    public static void deposit(UpgradeOperationContext context, com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteDepositUpgradeWrapper wrapper) {
        if (wrapper.hasPendingDelivery()) return;
        var endpoint = wrapper.getEndpoint();
        var filters = wrapper.getFilterLogic();
        try (StorageTransferGuard operationGuard = StorageTransferGuard.blockExternalInsertion(context.storage())) {
            StorageConnection connection = StorageAdapterRegistry.connect(context.player(), endpoint, context.source());
            if (connection.target().isEmpty()) {
                context.player().sendSystemMessage(Component.translatable(connection.status().messageKey()), true);
                return;
            }

            StorageTarget target = connection.target().get();
            if (filters.getDepositFilterType() == DepositFilterType.INVENTORY) {
                // A potentially large network snapshot is needed only for the native inventory matching mode.
                filters.setInventory(new ResourceSnapshots(target.getAvailableItems(context.player())));
            }

            ItemTransferService.TransferResult result = ItemTransferService.deposit(wrapper.deliveryJournal(context.player().level()), com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.LocalItemAccess.of(context.storage().getInventoryForUpgradeProcessing()),
                        target.insertionFor(context.player()), filters::matchesFilter,
                        stack -> context.player().getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY));
            context.player().sendSystemMessage(Component.translatable(result.movedAnything()
                    ? "message.sophisticated_backpacks_digital_storages_expansion.deposited"
                    : "message.sophisticated_backpacks_digital_storages_expansion.nothing_to_deposit", result.movedStacks()), true);
        }
    }
}
