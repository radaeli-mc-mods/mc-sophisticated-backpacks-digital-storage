package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.mixin.client;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.p3pp3rf1y.sophisticatedcore.client.gui.StorageScreenBase;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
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

    // Sophisticated centers the two backgrounds on the screen width, not on leftPos, so they need the same shift.
    @ModifyArg(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/p3pp3rf1y/sophisticatedcore/client/gui/StorageScreenBase;drawInventoryBg(Lnet/minecraft/client/gui/GuiGraphics;IILnet/minecraft/resources/ResourceLocation;)V"), index = 1)
    private int sophisticatedBackpackIsAddon$shiftInventoryBackground(int x) {
        return x - RemoteTerminalScreenShift.appliedShift(this);
    }

    // renderBg draws the slots itself; with a scroll panel they are drawn through drawSlotBg(GuiGraphics, int).
    @ModifyArg(method = {"renderBg", "drawSlotBg(Lnet/minecraft/client/gui/GuiGraphics;I)V"}, at = @At(value = "INVOKE",
            target = "Lnet/p3pp3rf1y/sophisticatedcore/client/gui/StorageScreenBase;drawSlotBg(Lnet/minecraft/client/gui/GuiGraphics;III)V"),
            index = 1, require = 2)
    private int sophisticatedBackpackIsAddon$shiftSlotBackground(int x) {
        return x - RemoteTerminalScreenShift.appliedShift(this);
    }

    @Inject(method = "mouseClicked", at = @At("RETURN"))
    private void sophisticatedBackpackIsAddon$focusTerminalSearch(double mouseX, double mouseY, int button,
            CallbackInfoReturnable<Boolean> cir) {
        TerminalSearchFocus.afterClick(this);
    }
}
