package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.mixin;

import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteTerminalUpgradeContainer;

/**
 * Routes Shift + click from backpack storage and player inventory slots to the linked network while the Remote
 * Terminal tab is open and the matching setting asks for it (TERMINAL plan, P08/P10/P11). Anything else keeps the
 * native routing.
 */
@Mixin(value = StorageContainerMenuBase.class, remap = false)
public abstract class StorageContainerQuickMoveMixin {
    @Shadow
    protected abstract boolean isUpgradeSlot(int index);

    @Shadow
    protected abstract boolean isUpgradeSettingsSlot(int index);

    @Shadow
    private boolean isExtraSlot(int index) {
        throw new AssertionError();
    }

    @Shadow
    public abstract boolean isStorageInventorySlot(int index);

    @Shadow
    public abstract java.util.Optional<net.p3pp3rf1y.sophisticatedcore.common.gui.UpgradeContainerBase<?, ?>> getOpenContainer();

    @Inject(method = "mergeSlotStack", at = @At("HEAD"), cancellable = true)
    private void sophisticatedBackpackIsAddon$terminalShift(Slot slot, int index, ItemStack slotStack,
            CallbackInfoReturnable<Boolean> cir) {
        if (!(getOpenContainer().orElse(null) instanceof RemoteTerminalUpgradeContainer terminal)) return;
        if (isUpgradeSlot(index) || isUpgradeSettingsSlot(index) || isExtraSlot(index)) return;
        int moved = terminal.interceptShiftMove(slotStack, isStorageInventorySlot(index));
        if (moved >= 0) cir.setReturnValue(moved > 0);
    }
}
