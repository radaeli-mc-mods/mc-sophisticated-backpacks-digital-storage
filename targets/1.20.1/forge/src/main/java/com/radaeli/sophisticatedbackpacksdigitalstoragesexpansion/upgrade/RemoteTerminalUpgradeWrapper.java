package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade;

import java.util.function.Consumer;

import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedcore.api.IStorageWrapper;

/**
 * Persists only the link (inherited) and the terminal's view settings. It does not tick: the network is read only
 * while the terminal tab is open (P11).
 */
public final class RemoteTerminalUpgradeWrapper extends LinkedStorageUpgradeWrapper<RemoteTerminalUpgradeWrapper,
        RemoteTerminalUpgradeItem> {
    public RemoteTerminalUpgradeWrapper(IStorageWrapper storage, ItemStack upgrade, Consumer<ItemStack> saveHandler) {
        super(storage, upgrade, saveHandler);
    }

    public RemoteTerminalSettings getSettings() {
        return RemoteTerminalSettings.read(upgrade);
    }

    public void setSettings(RemoteTerminalSettings settings) {
        RemoteTerminalSettings.write(upgrade, settings);
        save();
    }
}
