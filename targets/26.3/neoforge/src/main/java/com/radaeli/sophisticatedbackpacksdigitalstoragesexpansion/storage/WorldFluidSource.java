package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import com.mojang.logging.LogUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BucketPickup;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;

/** A world block picked up as one whole bucket through its own {@link BucketPickup} rule. Never drained partially. */
public record WorldFluidSource(Player player, BucketPickup pickup, Level level, BlockPos pos) implements FluidTanks {
    @Override public int getTanks() { return 1; }

    @Override public FluidStack getFluidInTank(int tank) {
        var state = level.getFluidState(pos);
        return tank != 0 || state.isEmpty() ? FluidStack.EMPTY : new FluidStack(state.getType(), FluidType.BUCKET_VOLUME);
    }

    @Override public int getTankCapacity(int tank) { return FluidType.BUCKET_VOLUME; }
    @Override public boolean isFluidValid(int tank, FluidStack stack) { return false; }
    @Override public int fill(FluidStack resource, Action action) { return 0; }

    @Override public FluidStack drain(FluidStack resource, Action action) {
        FluidStack available = getFluidInTank(0);
        return available.isEmpty() || !FluidStack.isSameFluidSameComponents(resource, available)
                ? FluidStack.EMPTY : drain(resource.getAmount(), action);
    }

    @Override public FluidStack drain(int maxDrain, Action action) {
        FluidStack available = getFluidInTank(0);
        if (available.isEmpty() || maxDrain < FluidType.BUCKET_VOLUME) return FluidStack.EMPTY;
        if (action.simulate()) return available;
        var picked = pickup.pickupBlock(player, level, pos, level.getBlockState(pos));
        if (!(picked.getItem() instanceof BucketItem bucket)) return FluidStack.EMPTY;
        FluidStack collected = new FluidStack(bucket.content, FluidType.BUCKET_VOLUME);
        if (!FluidStack.isSameFluidSameComponents(available, collected)) {
            LogUtils.getLogger().error("Picked up {} at {} but the block reported {}", collected, pos, available);
            return FluidStack.EMPTY;
        }
        return collected;
    }
}
