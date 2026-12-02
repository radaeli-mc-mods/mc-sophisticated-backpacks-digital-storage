package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade;

import java.util.Optional;
import java.util.function.Consumer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.p3pp3rf1y.sophisticatedcore.api.IStorageWrapper;
import net.p3pp3rf1y.sophisticatedcore.init.ModCoreDataComponents;
import net.p3pp3rf1y.sophisticatedcore.upgrades.ITickableUpgrade;
import net.p3pp3rf1y.sophisticatedcore.upgrades.xppump.AutomationDirection;
import net.p3pp3rf1y.sophisticatedcore.upgrades.xppump.XpPumpUpgradeConfig;

/** XP Pump settings reuse Sophisticated's native DataComponents so conversion preserves state. */
public final class RemoteXpPumpUpgradeWrapper extends PriorityLinkedStorageUpgradeWrapper<RemoteXpPumpUpgradeWrapper,
        RemoteXpPumpUpgradeItem> implements ITickableUpgrade {
    public static final int DEFAULT_LEVEL = 10;

    public RemoteXpPumpUpgradeWrapper(IStorageWrapper storageWrapper, ItemStack upgrade,
            Consumer<ItemStack> saveHandler) {
        super(storageWrapper, upgrade, saveHandler);
    }

    public XpPumpUpgradeConfig getXpPumpUpgradeConfig() {
        return upgradeItem.getXpPumpUpgradeConfig();
    }

    public AutomationDirection getDirection() {
        return upgrade.getOrDefault(ModCoreDataComponents.AUTOMATION_DIRECTION, AutomationDirection.INPUT);
    }

    public void setDirection(AutomationDirection direction) {
        upgrade.set(ModCoreDataComponents.AUTOMATION_DIRECTION, direction);
        save();
    }

    public int getLevel() {
        return upgrade.getOrDefault(ModCoreDataComponents.LEVEL, DEFAULT_LEVEL);
    }

    public void setLevel(int level) {
        if (level < 0) {
            return;
        }
        upgrade.set(ModCoreDataComponents.LEVEL, level);
        save();
    }

    public int getLevelsToStore() {
        return upgrade.getOrDefault(ModCoreDataComponents.LEVELS_TO_STORE, 1);
    }

    public void setLevelsToStore(int levelsToStore) {
        if (levelsToStore < 1) {
            return;
        }
        upgrade.set(ModCoreDataComponents.LEVELS_TO_STORE, levelsToStore);
        save();
    }

    public int getLevelsToTake() {
        return upgrade.getOrDefault(ModCoreDataComponents.LEVELS_TO_TAKE, 1);
    }

    public void setLevelsToTake(int levelsToTake) {
        if (levelsToTake < 1) {
            return;
        }
        upgrade.set(ModCoreDataComponents.LEVELS_TO_TAKE, levelsToTake);
        save();
    }

    public boolean shouldMendItems() {
        return upgrade.getOrDefault(ModCoreDataComponents.MEND_ITEMS, true);
    }

    public void setMendItems(boolean mendItems) {
        upgrade.set(ModCoreDataComponents.MEND_ITEMS, mendItems);
        save();
    }

    public boolean hasPendingReservation() {
        return XpFluidReservation.hasPending(upgrade);
    }

    public Optional<XpFluidReservation.State> getPendingState() {
        return XpFluidReservation.state(upgrade);
    }

    public FluidStack getPendingFluidUnit(HolderLookup.Provider registries) {
        return XpFluidReservation.fluidUnit(upgrade, registries);
    }

    public long getPendingAmountMb() {
        return XpFluidReservation.amountMb(upgrade);
    }

    public boolean pendingFluidHasRemoteOrigin() {
        return XpFluidReservation.hasRemoteOrigin(upgrade);
    }

    public void reserveFluid(FluidStack fluid, long amountMb, boolean remoteOrigin, HolderLookup.Provider registries) {
        XpFluidReservation.reserve(upgrade, fluid, amountMb, remoteOrigin, registries);
        save();
    }

    public void updatePendingAmount(long amountMb) {
        XpFluidReservation.updateAmount(upgrade, amountMb);
        save();
    }

    public void setPendingState(XpFluidReservation.State state) {
        XpFluidReservation.setState(upgrade, state);
        save();
    }

    public void clearPendingFluid() {
        XpFluidReservation.clear(upgrade);
        save();
    }

    public void setOperationCooldown(Level level, int ticks) {
        setCooldown(level, ticks);
    }

    @Override
    public void tick(Entity entity, Level level, BlockPos pos) {
        if (level.isClientSide() || isInCooldown(level) || (!isEnabled() && !hasPendingReservation())) {
            return;
        }
        XpPumpService.tick(this, entity, level, pos);
    }
}
