package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade;

import java.util.List;
import net.minecraft.world.item.ItemStack;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionDiagnosticsSource;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionDiagnosticsSource.RequiredCheck;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionDiagnosticsState;
import java.util.Optional;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.p3pp3rf1y.sophisticatedcore.common.gui.UpgradeContainerType;
import net.p3pp3rf1y.sophisticatedcore.upgrades.cooking.AutoCookingUpgradeContainer;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.cooking.RemoteCookingPlanner;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageEndpoint;

/** Native auto-cooking container plus the linked-network settings. */
public final class RemoteAutoSmeltingUpgradeContainer
        extends AutoCookingUpgradeContainer<SmeltingRecipe, RemoteAutoSmeltingUpgradeWrapper> implements ConnectionDiagnosticsSource {
    private final ConnectionDiagnosticsState diagnosticsState = new ConnectionDiagnosticsState();
    private static final String DATA_SOURCE_PRIORITY = "sourcePriority";
    private static final String DATA_FUEL_BATCH = "fuelBatch";

    public RemoteAutoSmeltingUpgradeContainer(Player player, int containerId, RemoteAutoSmeltingUpgradeWrapper wrapper,
            UpgradeContainerType<RemoteAutoSmeltingUpgradeWrapper,
                    AutoCookingUpgradeContainer<SmeltingRecipe, RemoteAutoSmeltingUpgradeWrapper>> type) {
        super(player, containerId, wrapper, type);
    }

    @Override
    public void handlePacket(CompoundTag data) {
        if (!(player instanceof ServerPlayer serverPlayer)
                || UpgradeOperationContext.fromCurrentMenu(serverPlayer, this).isEmpty()) {
            return;
        }
        super.handlePacket(data);
        if (data.contains(DATA_SOURCE_PRIORITY)) {
            upgradeWrapper.setSourcePriority(data.getBooleanOr(DATA_SOURCE_PRIORITY, false)
                    ? SourcePriority.BACKPACK_FIRST : SourcePriority.NETWORK_FIRST);
        }
        if (data.contains(DATA_FUEL_BATCH)) {
            upgradeWrapper.setFuelBatch(data.getIntOr(DATA_FUEL_BATCH, 0));
        }
    }

    @Override
    public Optional<StorageEndpoint> getEndpoint() {
        return upgradeWrapper.getEndpoint();
    }

    public SourcePriority getSourcePriority() {
        return upgradeWrapper.getSourcePriority();
    }

    public void toggleSourcePriority() {
        SourcePriority priority = getSourcePriority().next();
        // Follow native controls: update the client wrapper before sending the selected value.
        upgradeWrapper.setSourcePriority(priority);
        sendDataToServer(() -> {
            CompoundTag data = new CompoundTag();
            data.putBoolean(DATA_SOURCE_PRIORITY, priority == SourcePriority.BACKPACK_FIRST);
            return data;
        });
    }

    public int getFuelBatch() {
        return upgradeWrapper.getFuelBatch();
    }

    public void cycleFuelBatch() {
        int batch = RemoteCookingPlanner.nextBatch(getFuelBatch());
        upgradeWrapper.setFuelBatch(batch);
        sendDataToServer(() -> {
            CompoundTag data = new CompoundTag();
            data.putInt(DATA_FUEL_BATCH, batch);
            return data;
        });
    }

    public boolean hasPendingDelivery() {
        return upgradeWrapper.hasPendingDelivery();
    }

    @Override
    public List<RequiredCheck> requiredChecks() {
        return List.of(RequiredCheck.TAKE_ITEMS, RequiredCheck.STORE_ITEMS);
    }

    @Override
    public ItemStack upgradeStack() {
        return upgradeWrapper.getUpgradeStack();
    }

    @Override
    public boolean isUpgradeEnabled() {
        return upgradeWrapper.isEnabled();
    }

    @Override
    public ConnectionDiagnosticsState diagnosticsState() {
        return diagnosticsState;
    }
}
