package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade;

import java.util.function.Consumer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.p3pp3rf1y.sophisticatedcore.api.IStorageWrapper;
import net.p3pp3rf1y.sophisticatedcore.upgrades.ITickableUpgrade;

/** Remote Battery settings: charge targets persist in the upgrade's custom data next to the source priority. */
public final class RemoteBatteryUpgradeWrapper extends PriorityLinkedStorageUpgradeWrapper<RemoteBatteryUpgradeWrapper,
        RemoteBatteryUpgradeItem> implements ITickableUpgrade {
    /** Charge targets of the tab toggles (D6), with their defaults. */
    public enum Target {
        EQUIPMENT("charge_equipment", true),
        INVENTORY("charge_inventory", true),
        BACKPACK("charge_backpack", false);

        private final String key;
        private final boolean defaultValue;

        Target(String key, boolean defaultValue) {
            this.key = key;
            this.defaultValue = defaultValue;
        }

        public String key() {
            return key;
        }
    }

    public RemoteBatteryUpgradeWrapper(IStorageWrapper storageWrapper, ItemStack upgrade,
            Consumer<ItemStack> saveHandler) {
        super(storageWrapper, upgrade, saveHandler);
    }

    public int getMaxInputOutput() {
        return upgradeItem.getBatteryUpgradeConfig().maxInputOutput.get();
    }

    public boolean shouldCharge(Target target) {
        return readTarget(upgrade, target);
    }

    static boolean readTarget(ItemStack upgrade, Target target) {
        CustomData data = upgrade.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return target.defaultValue;
        }
        var tag = data.copyTag();
        return tag.contains(target.key) ? tag.getBoolean(target.key) : target.defaultValue;
    }

    public void setCharge(Target target, boolean charge) {
        CustomData.update(DataComponents.CUSTOM_DATA, upgrade, tag -> tag.putBoolean(target.key, charge));
        save();
    }

    public void setOperationCooldown(Level level, int ticks) {
        setCooldown(level, ticks);
    }

    @Override
    public void tick(Entity entity, Level level, BlockPos pos) {
        if (level.isClientSide || isInCooldown(level) || !isEnabled()) {
            return;
        }
        RemoteBatteryService.tick(this, entity, level);
    }
}
