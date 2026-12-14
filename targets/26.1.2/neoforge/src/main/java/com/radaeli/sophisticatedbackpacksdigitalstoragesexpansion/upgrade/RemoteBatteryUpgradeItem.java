package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade;

import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

import net.minecraft.world.item.Item;

import net.p3pp3rf1y.sophisticatedcore.upgrades.IUpgradeItem;
import net.p3pp3rf1y.sophisticatedcore.upgrades.UpgradeType;
import net.p3pp3rf1y.sophisticatedcore.upgrades.battery.BatteryUpgradeConfig;

/**
 * Remote Battery (docs/upgrades/BATTERY.md): charges the carrier's FE items from the linked network and the
 * backpack's native battery. It coexists with Sophisticated's Battery Upgrade (D1) and takes no inventory columns (D2).
 */
public final class RemoteBatteryUpgradeItem extends LinkedStorageUpgradeItem<RemoteBatteryUpgradeWrapper> {
    private static final UpgradeType<RemoteBatteryUpgradeWrapper> TYPE = new UpgradeType<>(RemoteBatteryUpgradeWrapper::new);
    private final Supplier<BatteryUpgradeConfig> batteryConfig;

    public RemoteBatteryUpgradeItem(Supplier<BatteryUpgradeConfig> batteryConfig, Item.Properties properties) {
        super(1, properties);
        this.batteryConfig = Objects.requireNonNull(batteryConfig, "batteryConfig");
    }

    public BatteryUpgradeConfig getBatteryUpgradeConfig() {
        return batteryConfig.get();
    }

    @Override
    public List<IUpgradeItem.UpgradeConflictDefinition> getUpgradeConflicts() {
        return List.of();
    }

    @Override
    public UpgradeType<RemoteBatteryUpgradeWrapper> getType() {
        return TYPE;
    }
}
