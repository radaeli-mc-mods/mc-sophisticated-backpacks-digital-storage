package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.mixin;

import net.minecraft.core.Direction;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.GuardedEnergyStorage;

/** P10: guards the placed backpack's exposed energy, even when a cable has cached the returned storage. */
@Mixin(value = BackpackBlockEntity.class, remap = false)
public abstract class BackpackEnergyCapabilityMixin {
    @Shadow(remap = false) public abstract net.p3pp3rf1y.sophisticatedcore.api.IStorageWrapper getStorageWrapper();

    @Inject(method = "getCapability", at = @At("RETURN"), cancellable = true, remap = false)
    @SuppressWarnings("unchecked")
    private <T> void digitalStoragesExpansion$guardEnergyCapability(Capability<T> capability, Direction side,
            CallbackInfoReturnable<LazyOptional<T>> cir) {
        if (capability == ForgeCapabilities.ENERGY && cir.getReturnValue().isPresent()) {
            LazyOptional<IEnergyStorage> mapped = ((LazyOptional<IEnergyStorage>) (LazyOptional<?>) cir.getReturnValue())
                    .lazyMap(storage -> storage instanceof GuardedEnergyStorage ? storage
                            : new GuardedEnergyStorage(storage,
                                    () -> getStorageWrapper().getContentsUuid().orElse(null)));
            cir.setReturnValue((LazyOptional<T>) (LazyOptional<?>) mapped);
        }
    }
}
