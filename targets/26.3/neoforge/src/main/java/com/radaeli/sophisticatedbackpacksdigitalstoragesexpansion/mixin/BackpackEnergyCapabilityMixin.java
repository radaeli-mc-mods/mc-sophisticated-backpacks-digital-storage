package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.mixin;

import net.minecraft.core.Direction;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.GuardedEnergyHandler;

/** P10: guards the placed backpack's exposed energy, even when a cable has cached the returned handler. */
@Mixin(BackpackBlockEntity.class)
public abstract class BackpackEnergyCapabilityMixin {
    @Shadow public abstract net.p3pp3rf1y.sophisticatedcore.api.IStorageWrapper getStorageWrapper();

    @Inject(method = "getExternalEnergyHandler", at = @At("RETURN"), cancellable = true)
    private void digitalStoragesExpansion$guardEnergyCapability(Direction side,
            CallbackInfoReturnable<EnergyHandler> cir) {
        EnergyHandler handler = cir.getReturnValue();
        if (handler != null && !(handler instanceof GuardedEnergyHandler)) {
            cir.setReturnValue(new GuardedEnergyHandler(handler,
                    () -> getStorageWrapper().getContentsUuid().orElse(null)));
        }
    }
}
