package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion;

import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteDepositUpgradeItem;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteCraftingUpgradeItem;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteAlchemyUpgradeItem;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteAutoSmeltingUpgradeItem;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteFeedingUpgradeItem;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteMagnetUpgradeItem;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemotePickupUpgradeItem;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemotePumpUpgradeItem;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteRefillUpgradeItem;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteRestockUpgradeItem;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteXpPumpUpgradeItem;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(
            SophisticatedBackpacksDigitalStoragesExpansion.MOD_ID);

    public static final DeferredItem<RemoteDepositUpgradeItem> REMOTE_DEPOSIT_UPGRADE = ITEMS.registerItem(
            "remote_deposit_upgrade", RemoteDepositUpgradeItem::new);
    public static final DeferredItem<RemoteRestockUpgradeItem> REMOTE_RESTOCK_UPGRADE = ITEMS.registerItem(
            "remote_restock_upgrade", RemoteRestockUpgradeItem::new);
    public static final DeferredItem<RemotePickupUpgradeItem> REMOTE_PICKUP_UPGRADE = ITEMS.registerItem(
            "remote_pickup_upgrade", RemotePickupUpgradeItem::new);
    public static final DeferredItem<RemoteMagnetUpgradeItem> REMOTE_MAGNET_UPGRADE = ITEMS.registerItem(
            "remote_magnet_upgrade", properties -> new RemoteMagnetUpgradeItem(
                    () -> net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.ADVANCED_MAGNET_UPGRADE.get().getRadius(), properties));
    public static final DeferredItem<RemoteRefillUpgradeItem> REMOTE_REFILL_UPGRADE = ITEMS.registerItem(
            "remote_refill_upgrade", RemoteRefillUpgradeItem::new);
    public static final DeferredItem<RemoteFeedingUpgradeItem> REMOTE_FEEDING_UPGRADE = ITEMS.registerItem(
            "remote_feeding_upgrade", RemoteFeedingUpgradeItem::new);
    public static final DeferredItem<RemoteAlchemyUpgradeItem> REMOTE_ALCHEMY_UPGRADE = ITEMS.registerItem(
            "remote_alchemy_upgrade", RemoteAlchemyUpgradeItem::new);
    public static final DeferredItem<RemotePumpUpgradeItem> REMOTE_PUMP_UPGRADE = ITEMS.registerItem(
            "remote_pump_upgrade", RemotePumpUpgradeItem::new);
    public static final DeferredItem<RemoteXpPumpUpgradeItem> REMOTE_XP_PUMP_UPGRADE = ITEMS.registerItem(
            "remote_xp_pump_upgrade", properties -> new RemoteXpPumpUpgradeItem(
                    () -> net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.XP_PUMP_UPGRADE.get().getXpPumpUpgradeConfig(),
                    properties));
    public static final DeferredItem<com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteBatteryUpgradeItem>
            REMOTE_BATTERY_UPGRADE = ITEMS.registerItem("remote_battery_upgrade", properties ->
                    new com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteBatteryUpgradeItem(
                    () -> net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.BATTERY_UPGRADE.get().getBatteryUpgradeConfig(),
                    properties));
    public static final DeferredItem<RemoteAutoSmeltingUpgradeItem> REMOTE_AUTO_SMELTING_UPGRADE = ITEMS.registerItem(
            "remote_auto_smelting_upgrade", properties -> new RemoteAutoSmeltingUpgradeItem(
                    () -> net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.AUTO_SMELTING_UPGRADE.get().getAutoCookingUpgradeConfig(),
                    properties));
    public static final DeferredItem<RemoteCraftingUpgradeItem> REMOTE_CRAFTING_UPGRADE = ITEMS.registerItem(
            "remote_crafting_upgrade", RemoteCraftingUpgradeItem::new);
    public static final DeferredItem<com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteTerminalUpgradeItem>
            REMOTE_TERMINAL_UPGRADE = ITEMS.registerItem("remote_terminal_upgrade",
                    com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteTerminalUpgradeItem::new);

    private ModItems() {
    }
}
