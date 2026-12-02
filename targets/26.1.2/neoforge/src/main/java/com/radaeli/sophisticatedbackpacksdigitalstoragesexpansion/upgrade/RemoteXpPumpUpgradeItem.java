package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade;

import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedcore.upgrades.IUpgradeItem;
import net.p3pp3rf1y.sophisticatedcore.upgrades.UpgradeType;
import net.p3pp3rf1y.sophisticatedcore.upgrades.xppump.XpPumpUpgradeConfig;
import net.p3pp3rf1y.sophisticatedcore.upgrades.xppump.XpPumpUpgradeItem;

/** Universal linked version of Sophisticated Core's XP Pump upgrade. */
public final class RemoteXpPumpUpgradeItem extends LinkedStorageUpgradeItem<RemoteXpPumpUpgradeWrapper> {
    private static final UpgradeType<RemoteXpPumpUpgradeWrapper> TYPE = new UpgradeType<>(RemoteXpPumpUpgradeWrapper::new);
    private final Supplier<XpPumpUpgradeConfig> xpPumpConfig;

    public RemoteXpPumpUpgradeItem(Supplier<XpPumpUpgradeConfig> xpPumpConfig, Item.Properties properties) {
        super(1, properties);
        this.xpPumpConfig = Objects.requireNonNull(xpPumpConfig, "xpPumpConfig");
    }

    public XpPumpUpgradeConfig getXpPumpUpgradeConfig() {
        return xpPumpConfig.get();
    }

    @Override
    public List<IUpgradeItem.UpgradeConflictDefinition> getUpgradeConflicts() {
        Component message = Component.translatable("message.sophisticated_backpacks_digital_storages_expansion.xp_pump_conflict");
        return List.of(new IUpgradeItem.UpgradeConflictDefinition(XpPumpUpgradeItem.class::isInstance, 0, message, message));
    }

    @Override
    public UpgradeType<RemoteXpPumpUpgradeWrapper> getType() {
        return TYPE;
    }

    @Override
    public boolean canChangeBinding(ItemStack stack) {
        return super.canChangeBinding(stack) && !XpFluidReservation.hasPending(stack);
    }

    @Override
    protected Component getLinkStatus(ItemStack stack) {
        var status = super.getLinkStatus(stack).copy();
        if (XpFluidReservation.hasPending(stack)) {
            status.append(" · ").append(Component.translatable(
                    "upgrade.sophisticated_backpacks_digital_storages_expansion.xp_pump.pending"));
        }
        return status;
    }
}
