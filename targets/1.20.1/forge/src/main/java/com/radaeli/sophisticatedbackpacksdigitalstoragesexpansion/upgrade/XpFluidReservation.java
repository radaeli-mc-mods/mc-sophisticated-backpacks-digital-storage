package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade;

import java.util.Optional;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.FluidStacks;

/**
 * Persisted XP fluid custody without a 1,000 mB cap for Forge 1.20.1. Stores a unit
 * FluidStack alongside a separate {@code amount_mb} long so large uncapped transfers
 * avoid NBT/int stack limits.
 */
public final class XpFluidReservation {
    private static final String ROOT = "remote_xp_pump_reservation";
    private static final String STATE = "state";
    private static final String FLUID = "fluid";
    private static final String AMOUNT_MB = "amount_mb";
    private static final String REMOTE_ORIGIN = "remote_origin";

    public enum State {
        RESERVED,
        RECOVERING,
        IN_FLIGHT
    }

    private XpFluidReservation() {
    }

    public static boolean hasPending(ItemStack upgrade) {
        CompoundTag root = readRoot(upgrade);
        return root != null && root.contains(STATE, Tag.TAG_STRING);
    }

    public static Optional<State> state(ItemStack upgrade) {
        CompoundTag root = readRoot(upgrade);
        if (root == null || !root.contains(STATE, Tag.TAG_STRING)) {
            return Optional.empty();
        }
        try {
            return Optional.of(State.valueOf(root.getString(STATE)));
        } catch (IllegalArgumentException ignored) {
            return Optional.of(State.RECOVERING);
        }
    }

    public static FluidStack fluidUnit(ItemStack upgrade, HolderLookup.Provider registries) {
        CompoundTag root = readRoot(upgrade);
        if (root == null || !root.contains(FLUID, Tag.TAG_COMPOUND)) {
            return FluidStack.EMPTY;
        }
        FluidStack unit = FluidStack.loadFluidStackFromNBT(root.getCompound(FLUID));
        return unit.isEmpty() ? FluidStack.EMPTY : FluidStacks.copyWithAmount(unit, 1);
    }

    public static long amountMb(ItemStack upgrade) {
        CompoundTag root = readRoot(upgrade);
        if (root == null) {
            return 0L;
        }
        return Math.max(0L, root.getLong(AMOUNT_MB));
    }

    public static boolean hasRemoteOrigin(ItemStack upgrade) {
        CompoundTag root = readRoot(upgrade);
        return root != null && root.getBoolean(REMOTE_ORIGIN);
    }

    public static boolean canEncode(FluidStack fluid, HolderLookup.Provider registries) {
        if (fluid.isEmpty()) {
            return false;
        }
        FluidStack unit = FluidStacks.copyWithAmount(fluid, 1);
        CompoundTag encoded = unit.writeToNBT(new CompoundTag());
        FluidStack decoded = FluidStack.loadFluidStackFromNBT(encoded);
        return encoded.contains("FluidName", Tag.TAG_STRING) && !decoded.isEmpty()
                && decoded.isFluidEqual(unit) && decoded.getAmount() == 1;
    }

    public static void reserve(ItemStack upgrade, FluidStack fluid, long amountMb, boolean remoteOrigin,
            HolderLookup.Provider registries) {
        if (fluid.isEmpty() || amountMb <= 0L) {
            throw new IllegalArgumentException("XP fluid reservation must contain a positive amount");
        }
        CompoundTag reservation = new CompoundTag();
        reservation.putString(STATE, State.RESERVED.name());
        reservation.putBoolean(REMOTE_ORIGIN, remoteOrigin);
        reservation.putLong(AMOUNT_MB, amountMb);
        reservation.put(FLUID, FluidStacks.copyWithAmount(fluid, 1).writeToNBT(new CompoundTag()));
        ForgeUpgradeNbt.write(upgrade, ROOT, reservation);
    }

    public static void updateAmount(ItemStack upgrade, long amountMb) {
        if (amountMb <= 0L) {
            clear(upgrade);
            return;
        }
        CompoundTag reservation = readRoot(upgrade);
        if (reservation == null) {
            return;
        }
        reservation.putLong(AMOUNT_MB, amountMb);
        ForgeUpgradeNbt.write(upgrade, ROOT, reservation);
    }

    public static void setState(ItemStack upgrade, State state) {
        CompoundTag reservation = readRoot(upgrade);
        if (reservation != null) {
            reservation.putString(STATE, state.name());
            ForgeUpgradeNbt.write(upgrade, ROOT, reservation);
        }
    }

    public static void clear(ItemStack upgrade) {
        ForgeUpgradeNbt.clear(upgrade, ROOT);
    }

    private static CompoundTag readRoot(ItemStack upgrade) {
        return ForgeUpgradeNbt.read(upgrade, ROOT);
    }
}
