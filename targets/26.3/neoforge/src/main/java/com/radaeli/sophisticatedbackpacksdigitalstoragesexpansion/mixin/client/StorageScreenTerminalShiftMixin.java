package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.mixin.client;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.p3pp3rf1y.sophisticatedcore.client.gui.StorageScreenBase;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.client.RemoteTerminalScreenShift;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.client.TerminalSearchFocus;

/**
 * Lets the open Remote Terminal move the storage GUI left when the screen lacks room on the right. Sophisticated
 * centers the GUI again after vanilla does, so the shift is applied right after that assignment and before the slots,
 * tabs and buttons are placed: every native widget follows the same left position. Without an open terminal the shift
 * is zero.
 *
 * <p>It also re-applies the Remote Terminal search focus once a click has finished bubbling through the screen; see
 * {@link TerminalSearchFocus}.
 */
@Mixin(value = StorageScreenBase.class, remap = false)
public abstract class StorageScreenTerminalShiftMixin<S extends StorageContainerMenuBase<?>> extends AbstractContainerScreen<S> {
    private StorageScreenTerminalShiftMixin(S menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Inject(method = "updateDimensionsAndSlotPositions", at = @At(value = "FIELD",
            target = "Lnet/p3pp3rf1y/sophisticatedcore/client/gui/StorageScreenBase;leftPos:I",
            opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER))
    private void sophisticatedBackpackIsAddon$shiftForTerminal(int screenHeight, CallbackInfo ci) {
        leftPos -= RemoteTerminalScreenShift.appliedShift(this);
    }

    /** Sophisticated centers the backgrounds from the screen width, ignoring {@code leftPos}. */
    @ModifyArg(method = "extractBg", at = @At(value = "INVOKE",
            target = "Lnet/p3pp3rf1y/sophisticatedcore/client/gui/StorageScreenBase;drawInventoryBg(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IILnet/minecraft/resources/Identifier;)V"),
            index = 1)
    private int sophisticatedBackpackIsAddon$shiftBackground(int x) {
        return x - RemoteTerminalScreenShift.appliedShift(this);
    }

    /** The two-argument overload also serves the scroll panel of large backpacks. */
    @ModifyArg(method = "drawSlotBg(Lnet/minecraft/client/gui/GuiGraphicsExtractor;I)V", at = @At(value = "INVOKE",
            target = "Lnet/p3pp3rf1y/sophisticatedcore/client/gui/StorageScreenBase;drawSlotBg(Lnet/minecraft/client/gui/GuiGraphicsExtractor;III)V"),
            index = 1)
    private int sophisticatedBackpackIsAddon$shiftSlotBackground(int x) {
        return x - RemoteTerminalScreenShift.appliedShift(this);
    }

    @Inject(method = "mouseClicked", at = @At("RETURN"))
    private void sophisticatedBackpackIsAddon$focusTerminalSearch(MouseButtonEvent event, boolean doubleClick,
            CallbackInfoReturnable<Boolean> cir) {
        TerminalSearchFocus.afterClick(this);
    }
}
