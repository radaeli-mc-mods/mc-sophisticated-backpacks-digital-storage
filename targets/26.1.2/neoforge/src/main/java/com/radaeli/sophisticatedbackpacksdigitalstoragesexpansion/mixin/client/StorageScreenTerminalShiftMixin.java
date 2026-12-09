package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.mixin.client;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.p3pp3rf1y.sophisticatedcore.client.gui.StorageScreenBase;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.client.RemoteTerminalScreenShift;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.client.TerminalSearchFocus;

/**
 * Lets the open Remote Terminal move the storage GUI left when the screen lacks room on the right. The shift is
 * applied right after vanilla centers the GUI and before Sophisticated places its slots, tabs and buttons, so every
 * native widget follows the same left position. Without an open terminal the shift is zero.
 *
 * <p>It also re-applies the Remote Terminal search focus once a click has finished bubbling through the screen; see
 * {@link TerminalSearchFocus}.
 */
@Mixin(value = StorageScreenBase.class, remap = false)
public abstract class StorageScreenTerminalShiftMixin<S extends StorageContainerMenuBase<?>> extends AbstractContainerScreen<S> {
    private StorageScreenTerminalShiftMixin(S menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Inject(method = "init", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;init()V", shift = At.Shift.AFTER))
    private void sophisticatedBackpackIsAddon$shiftForTerminal(CallbackInfo ci) {
        leftPos -= RemoteTerminalScreenShift.appliedShift(this);
    }

    @Inject(method = "mouseClicked", at = @At("RETURN"))
    private void sophisticatedBackpackIsAddon$focusTerminalSearch(MouseButtonEvent event, boolean doubleClick,
            CallbackInfoReturnable<Boolean> cir) {
        TerminalSearchFocus.afterClick(this);
    }
}
