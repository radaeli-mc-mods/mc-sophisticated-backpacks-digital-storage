package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.mixin.client;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.p3pp3rf1y.sophisticatedcore.client.gui.StorageScreenBase;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.client.RemoteTerminalScreenShift;

/**
 * Lets the open Remote Terminal move the storage GUI left when the screen lacks room on the right. The shift is
 * applied right after vanilla centers the GUI and before Sophisticated places its slots, tabs and buttons, so every
 * native widget follows the same left position. Without an open terminal the shift is zero.
 *
 * <p>The hook sits on the vanilla container screen, whose {@code init} Sophisticated's screen calls first, so the
 * regular Minecraft remapping applies and nothing depends on obfuscated names of the Sophisticated classes.
 */
@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenTerminalShiftMixin {
    // An accessor, not a shadow: the refmap then carries the obfuscated field name for production.
    @Accessor("leftPos")
    abstract int sophisticatedBackpackIsAddon$leftPos();

    @Accessor("leftPos")
    abstract void sophisticatedBackpackIsAddon$leftPos(int value);

    @Inject(method = "init", at = @At("TAIL"))
    private void sophisticatedBackpackIsAddon$shiftForTerminal(CallbackInfo ci) {
        if ((Object) this instanceof StorageScreenBase<?> screen) {
            sophisticatedBackpackIsAddon$leftPos(sophisticatedBackpackIsAddon$leftPos() - RemoteTerminalScreenShift.appliedShift(screen));
        }
    }
}
