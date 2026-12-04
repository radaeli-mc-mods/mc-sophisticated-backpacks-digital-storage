package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade;

import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.p3pp3rf1y.sophisticatedcore.upgrades.IUpgradeItem;
import net.p3pp3rf1y.sophisticatedcore.upgrades.UpgradeType;
import net.p3pp3rf1y.sophisticatedcore.upgrades.cooking.AutoCookingUpgradeConfig;
import net.p3pp3rf1y.sophisticatedcore.upgrades.cooking.AutoSmeltingUpgradeItem;
import net.p3pp3rf1y.sophisticatedcore.upgrades.cooking.IAutoCookingUpgradeItem;
import net.p3pp3rf1y.sophisticatedcore.upgrades.cooking.SmeltingUpgradeItem;

/** Universal linked version of Sophisticated Core's Auto-Smelting upgrade. */
public final class RemoteAutoSmeltingUpgradeItem extends LinkedStorageUpgradeItem<RemoteAutoSmeltingUpgradeWrapper>
        implements IAutoCookingUpgradeItem {
    private static final UpgradeType<RemoteAutoSmeltingUpgradeWrapper> TYPE =
            new UpgradeType<>(RemoteAutoSmeltingUpgradeWrapper::new);
    private final Supplier<AutoCookingUpgradeConfig> cookingConfig;

    public RemoteAutoSmeltingUpgradeItem(Supplier<AutoCookingUpgradeConfig> cookingConfig, Item.Properties properties) {
        super(1, properties);
        this.cookingConfig = Objects.requireNonNull(cookingConfig, "cookingConfig");
    }

    @Override
    public AutoCookingUpgradeConfig getAutoCookingUpgradeConfig() {
        return cookingConfig.get();
    }

    @Override
    public List<IUpgradeItem.UpgradeConflictDefinition> getUpgradeConflicts() {
        Component message = Component.translatable("message.sophisticated_backpacks_digital_storages_expansion.auto_smelting_conflict");
        return List.of(new IUpgradeItem.UpgradeConflictDefinition(
                item -> item instanceof SmeltingUpgradeItem || item instanceof AutoSmeltingUpgradeItem,
                0, message, message));
    }

    @Override
    public UpgradeType<RemoteAutoSmeltingUpgradeWrapper> getType() {
        return TYPE;
    }
}
