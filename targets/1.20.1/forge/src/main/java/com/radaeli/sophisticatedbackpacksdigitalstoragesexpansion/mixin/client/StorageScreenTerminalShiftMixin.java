package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.mixin.client;

import net.minecraft.client.gui.screens.Screen;
import net.p3pp3rf1y.sophisticatedcore.client.gui.StorageScreenBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.client.RemoteTerminalScreenShift;

/**
 * Moves the storage backgrounds with the Remote Terminal shift. Sophisticated centers them on the screen width, not on
 * {@code leftPos}, which {@link AbstractContainerScreenTerminalShiftMixin} shifts.
 */
@Mixin(value = StorageScreenBase.class, remap = false)
public abstract class StorageScreenTerminalShiftMixin {
    // Sophisticated 1.20.1 is compiled against SRG names, so the inherited vanilla method is `m_7286_` in production
    // and `renderBg` once the dev environment remaps the mod. Exactly one of them exists at runtime.
    @ModifyArg(method = {"renderBg", "m_7286_"}, at = @At(value = "INVOKE",
            target = "Lnet/p3pp3rf1y/sophisticatedcore/client/gui/StorageScreenBase;drawInventoryBg(Lnet/minecraft/client/gui/GuiGraphics;IILnet/minecraft/resources/ResourceLocation;)V"),
            index = 1, require = 1)
    private int sophisticatedBackpackIsAddon$shiftInventoryBackground(int x) {
        return x - RemoteTerminalScreenShift.appliedShift((Screen) (Object) this);
    }

    // renderBg draws the slots itself; with a scroll panel they are drawn through drawSlotBg(GuiGraphics, int).
    @ModifyArg(method = {"renderBg", "m_7286_", "drawSlotBg(Lnet/minecraft/client/gui/GuiGraphics;I)V"}, at = @At(value = "INVOKE",
            target = "Lnet/p3pp3rf1y/sophisticatedcore/client/gui/StorageScreenBase;drawSlotBg(Lnet/minecraft/client/gui/GuiGraphics;III)V"),
            index = 1, require = 2)
    private int sophisticatedBackpackIsAddon$shiftSlotBackground(int x) {
        return x - RemoteTerminalScreenShift.appliedShift((Screen) (Object) this);
    }
}
