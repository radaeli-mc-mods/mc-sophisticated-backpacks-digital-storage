package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade;

import net.p3pp3rf1y.sophisticatedcore.upgrades.UpgradeType;

/** Universal Remote Terminal: one per storage, linked manually like the other remote upgrades (P02/P06). */
public final class RemoteTerminalUpgradeItem extends LinkedStorageUpgradeItem<RemoteTerminalUpgradeWrapper> {
    private static final UpgradeType<RemoteTerminalUpgradeWrapper> TYPE = new UpgradeType<>(RemoteTerminalUpgradeWrapper::new);

    public RemoteTerminalUpgradeItem(net.minecraft.world.item.Item.Properties properties) {
        super(1, properties);
    }

    @Override
    public UpgradeType<RemoteTerminalUpgradeWrapper> getType() {
        return TYPE;
    }
}
