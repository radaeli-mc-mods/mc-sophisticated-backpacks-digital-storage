package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade;

import java.util.List;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionDiagnosticsSource.RequiredCheck;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.p3pp3rf1y.sophisticatedcore.common.gui.UpgradeContainerType;
import net.p3pp3rf1y.sophisticatedcore.upgrades.xppump.AutomationDirection;

/** GUI settings and server-validated manual XP actions for Remote XP Pump (NeoForge 26.1.2). */
public final class RemoteXpPumpUpgradeContainer
        extends PriorityLinkedStorageUpgradeContainer<RemoteXpPumpUpgradeWrapper, RemoteXpPumpUpgradeContainer> {
    private static final String DATA_DIRECTION = "xpPumpDirection";
    private static final String DATA_LEVEL = "xpPumpLevel";
    private static final String DATA_LEVELS_TO_STORE = "xpPumpLevelsToStore";
    private static final String DATA_LEVELS_TO_TAKE = "xpPumpLevelsToTake";
    private static final String DATA_MEND_ITEMS = "xpPumpMendItems";
    private static final String ACTION_STORE_LEVELS = "storeLevels";
    private static final String ACTION_STORE_ALL = "storeAll";
    private static final String ACTION_TAKE_LEVELS = "takeLevels";
    private static final String ACTION_TAKE_ALL = "takeAll";

    public RemoteXpPumpUpgradeContainer(Player player, int containerId, RemoteXpPumpUpgradeWrapper wrapper,
            UpgradeContainerType<RemoteXpPumpUpgradeWrapper, RemoteXpPumpUpgradeContainer> type) {
        super(player, containerId, wrapper, type);
    }

    public AutomationDirection getDirection() {
        return upgradeWrapper.getDirection();
    }

    public void setDirection(AutomationDirection direction) {
        upgradeWrapper.setDirection(direction);
        sendDataToServer(() -> {
            CompoundTag data = new CompoundTag();
            data.putString(DATA_DIRECTION, direction.getSerializedName());
            return data;
        });
    }

    public int getLevel() {
        return upgradeWrapper.getLevel();
    }

    public void setLevel(int level) {
        if (level < 0) {
            return;
        }
        upgradeWrapper.setLevel(level);
        sendInt(DATA_LEVEL, level);
    }

    public int getLevelsToStore() {
        return upgradeWrapper.getLevelsToStore();
    }

    public void setLevelsToStore(int levelsToStore) {
        if (levelsToStore < 1) {
            return;
        }
        upgradeWrapper.setLevelsToStore(levelsToStore);
        sendInt(DATA_LEVELS_TO_STORE, levelsToStore);
    }

    public int getLevelsToTake() {
        return upgradeWrapper.getLevelsToTake();
    }

    public void setLevelsToTake(int levelsToTake) {
        if (levelsToTake < 1) {
            return;
        }
        upgradeWrapper.setLevelsToTake(levelsToTake);
        sendInt(DATA_LEVELS_TO_TAKE, levelsToTake);
    }

    public boolean shouldMendItems() {
        return upgradeWrapper.shouldMendItems();
    }

    public void setMendItems(boolean mendItems) {
        upgradeWrapper.setMendItems(mendItems);
        sendDataToServer(() -> {
            CompoundTag data = new CompoundTag();
            data.putBoolean(DATA_MEND_ITEMS, mendItems);
            return data;
        });
    }

    public boolean isMendingConfigEnabled() {
        return Boolean.TRUE.equals(upgradeWrapper.getXpPumpUpgradeConfig().mendingOn.get());
    }

    public void storeLevels() {
        sendAction(ACTION_STORE_LEVELS);
    }

    public void storeAllExperience() {
        sendAction(ACTION_STORE_ALL);
    }

    public void takeLevels() {
        sendAction(ACTION_TAKE_LEVELS);
    }

    public void takeAllExperience() {
        sendAction(ACTION_TAKE_ALL);
    }

    public Component getXpPumpStatus() {
        if (upgradeWrapper.getPendingState().orElse(null) == XpFluidReservation.State.IN_FLIGHT) {
            return Component.translatable("gui.sophisticated_backpacks_digital_storages_expansion.delivery_pending");
        }
        if (upgradeWrapper.hasPendingReservation()) {
            return Component.translatable("upgrade.sophisticated_backpacks_digital_storages_expansion.xp_pump.pending");
        }
        return getEndpoint().filter(endpoint -> "toms_storage".equals(endpoint.backendId()))
                .map(ignored -> Component.translatable(
                        "message.sophisticated_backpacks_digital_storages_expansion.unsupported_fluids"))
                .orElseGet(Component::empty);
    }

    private void sendInt(String key, int value) {
        sendDataToServer(() -> {
            CompoundTag data = new CompoundTag();
            data.putInt(key, value);
            return data;
        });
    }

    @Override
    protected void handleSettingsPacket(CompoundTag data) {
        super.handleSettingsPacket(data);
        if (data.contains(DATA_DIRECTION)) {
            upgradeWrapper.setDirection(AutomationDirection.fromName(data.getStringOr(DATA_DIRECTION, "")));
        }
        if (data.contains(DATA_LEVEL)) {
            upgradeWrapper.setLevel(data.getIntOr(DATA_LEVEL, RemoteXpPumpUpgradeWrapper.DEFAULT_LEVEL));
        }
        if (data.contains(DATA_LEVELS_TO_STORE)) {
            upgradeWrapper.setLevelsToStore(data.getIntOr(DATA_LEVELS_TO_STORE, 1));
        }
        if (data.contains(DATA_LEVELS_TO_TAKE)) {
            upgradeWrapper.setLevelsToTake(data.getIntOr(DATA_LEVELS_TO_TAKE, 1));
        }
        if (data.contains(DATA_MEND_ITEMS)) {
            upgradeWrapper.setMendItems(data.getBooleanOr(DATA_MEND_ITEMS, true));
        }
    }

    @Override
    protected void handleAction(String action, UpgradeOperationContext context) {
        switch (action) {
            case ACTION_STORE_LEVELS -> XpPumpService.storeLevels(upgradeWrapper, context);
            case ACTION_STORE_ALL -> XpPumpService.storeAll(upgradeWrapper, context);
            case ACTION_TAKE_LEVELS -> XpPumpService.takeLevels(upgradeWrapper, context);
            case ACTION_TAKE_ALL -> XpPumpService.takeAll(upgradeWrapper, context);
            default -> { }
        }
    }

    @Override
    public List<RequiredCheck> requiredChecks() {
        return List.of(RequiredCheck.STORE_FLUIDS, RequiredCheck.TAKE_FLUIDS);
    }
}
