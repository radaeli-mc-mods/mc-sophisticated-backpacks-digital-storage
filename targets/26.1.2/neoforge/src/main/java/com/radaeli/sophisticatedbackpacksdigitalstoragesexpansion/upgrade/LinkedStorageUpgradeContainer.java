package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade;

import net.minecraft.world.item.ItemStack;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionDiagnosticsSource;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionDiagnosticsState;
import java.util.Optional;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.p3pp3rf1y.sophisticatedcore.common.gui.UpgradeContainerBase;
import net.p3pp3rf1y.sophisticatedcore.common.gui.UpgradeContainerType;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageEndpoint;

public abstract class LinkedStorageUpgradeContainer<W extends LinkedStorageUpgradeWrapper<?, ?>,
        C extends LinkedStorageUpgradeContainer<W, C>> extends UpgradeContainerBase<W, C> implements ConnectionDiagnosticsSource {
    private static final String ACTION = "remoteStorageAction";
    private long lastOperationTick = Long.MIN_VALUE;
    private final ConnectionDiagnosticsState diagnosticsState = new ConnectionDiagnosticsState();

    protected LinkedStorageUpgradeContainer(Player player, int containerId, W wrapper, UpgradeContainerType<W, C> type) {
        super(player, containerId, wrapper, type);
    }

    @Override
    public final void handlePacket(CompoundTag data) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        Optional<UpgradeOperationContext> context = UpgradeOperationContext.fromCurrentMenu(serverPlayer, this);
        if (context.isEmpty()) {
            return;
        }
        // Filters use Sophisticated's own packet and persistence implementation, with the same menu guard.
        handleSettingsPacket(data);
        if (handleSessionPacket(data, context.get())) {
            return;
        }
        if (!com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.NbtChecks.has(data, ACTION, net.minecraft.nbt.Tag.TAG_STRING)) {
            return;
        }
        String action = data.getStringOr(ACTION, "");
        if (!upgradeWrapper.isEnabled()) {
            serverPlayer.sendSystemMessage(Component.translatable("message.sophisticated_backpacks_digital_storages_expansion.disabled"), true);
            return;
        }
        long tick = serverPlayer.level().getGameTime();
        if (lastOperationTick == tick) {
            return;
        }
        lastOperationTick = tick;
        handleAction(action, context.get());
    }

    protected void handleSettingsPacket(CompoundTag data) {
    }

    /**
     * Messages carrying more than an action name, already validated against the live menu and open tab (P04).
     * Returns true when consumed; the enabled state and rate limits are the implementation's responsibility.
     */
    protected boolean handleSessionPacket(CompoundTag data, UpgradeOperationContext context) {
        return false;
    }

    protected abstract void handleAction(String action, UpgradeOperationContext context);

    protected final void sendAction(String action) {
        sendDataToServer(() -> {
            CompoundTag data = new CompoundTag();
            data.putString(ACTION, action);
            return data;
        });
    }

    @Override
    public final Optional<StorageEndpoint> getEndpoint() {
        return upgradeWrapper.getEndpoint();
    }

    @Override
    public final ItemStack upgradeStack() {
        return upgradeWrapper.getUpgradeStack();
    }

    @Override
    public final boolean isUpgradeEnabled() {
        return upgradeWrapper.isEnabled();
    }

    @Override
    public final ConnectionDiagnosticsState diagnosticsState() {
        return diagnosticsState;
    }
}
