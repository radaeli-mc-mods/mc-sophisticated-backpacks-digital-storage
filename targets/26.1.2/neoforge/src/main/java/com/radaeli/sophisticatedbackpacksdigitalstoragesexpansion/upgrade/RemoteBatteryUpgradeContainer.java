package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade;

import java.util.List;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionDiagnosticsSource.RequiredCheck;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.p3pp3rf1y.sophisticatedcore.common.gui.UpgradeContainerType;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.EnergyStorageAdapterRegistry;

/** Remote Battery tab settings; values travel through Sophisticated's container channel (P06). */
public final class RemoteBatteryUpgradeContainer
        extends PriorityLinkedStorageUpgradeContainer<RemoteBatteryUpgradeWrapper, RemoteBatteryUpgradeContainer> {
    private static final String DATA_PREFIX = "remoteBattery_";

    public RemoteBatteryUpgradeContainer(Player player, int containerId, RemoteBatteryUpgradeWrapper wrapper,
            UpgradeContainerType<RemoteBatteryUpgradeWrapper, RemoteBatteryUpgradeContainer> type) {
        super(player, containerId, wrapper, type);
    }

    public boolean shouldCharge(RemoteBatteryUpgradeWrapper.Target target) {
        return upgradeWrapper.shouldCharge(target);
    }

    public void toggleCharge(RemoteBatteryUpgradeWrapper.Target target) {
        boolean charge = !shouldCharge(target);
        // Follow native controls: update the client wrapper before sending the selected value.
        upgradeWrapper.setCharge(target, charge);
        sendDataToServer(() -> {
            CompoundTag data = new CompoundTag();
            data.putBoolean(DATA_PREFIX + target.key(), charge);
            return data;
        });
    }

    /** Short tab status; empty when nothing needs the player's attention. */
    public Component getBatteryStatus() {
        return getEndpoint().filter(endpoint -> !EnergyStorageAdapterRegistry.supportsEnergy(endpoint.backendId()))
                .map(ignored -> (Component) Component.translatable(
                        "message.sophisticated_backpacks_digital_storages_expansion.unsupported_energy"))
                .orElseGet(Component::empty);
    }

    @Override
    protected void handleSettingsPacket(CompoundTag data) {
        super.handleSettingsPacket(data);
        for (RemoteBatteryUpgradeWrapper.Target target : RemoteBatteryUpgradeWrapper.Target.values()) {
            String key = DATA_PREFIX + target.key();
            if (data.contains(key)) {
                upgradeWrapper.setCharge(target, data.getBooleanOr(key, false));
            }
        }
    }

    @Override
    protected void handleAction(String action, UpgradeOperationContext context) {
        // Remote Battery has no manual actions; charging runs in the carrier's tick.
    }

    @Override
    public List<RequiredCheck> requiredChecks() {
        return List.of(RequiredCheck.USE_ENERGY);
    }
}
