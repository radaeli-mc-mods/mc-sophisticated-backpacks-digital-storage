package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade;

import java.util.Optional;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.fluids.FluidStack;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.NbtChecks;

/** Uncapped XP fluid reservation persisted on the upgrade stack across save/reload boundaries. */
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
        return root != null && NbtChecks.has(root, STATE, Tag.TAG_STRING);
    }

    public static Optional<State> state(ItemStack upgrade) {
        CompoundTag root = readRoot(upgrade);
        if (root == null || !NbtChecks.has(root, STATE, Tag.TAG_STRING)) {
            return Optional.empty();
        }
        try {
            return Optional.of(State.valueOf(root.getStringOr(STATE, "")));
        } catch (IllegalArgumentException ignored) {
            return Optional.of(State.RECOVERING);
        }
    }

    public static long amountMb(ItemStack upgrade) {
        CompoundTag root = readRoot(upgrade);
        if (root == null) {
            return 0L;
        }
        return Math.max(0L, root.getLongOr(AMOUNT_MB, 0L));
    }

    public static FluidStack fluidUnit(ItemStack upgrade, HolderLookup.Provider registries) {
        CompoundTag root = readRoot(upgrade);
        if (root == null || !NbtChecks.has(root, FLUID, Tag.TAG_COMPOUND)) {
            return FluidStack.EMPTY;
        }
        return FluidStack.CODEC.parse(RegistryOps.create(NbtOps.INSTANCE, registries), root.get(FLUID))
                .result()
                .map(stack -> stack.isEmpty() ? FluidStack.EMPTY : stack.copyWithAmount(1))
                .orElse(FluidStack.EMPTY);
    }

    public static boolean canEncode(FluidStack fluid, HolderLookup.Provider registries) {
        return !fluid.isEmpty()
                && FluidStack.CODEC.encodeStart(RegistryOps.create(NbtOps.INSTANCE, registries), fluid.copyWithAmount(1))
                .result().isPresent();
    }

    public static boolean hasRemoteOrigin(ItemStack upgrade) {
        CompoundTag root = readRoot(upgrade);
        return root != null && root.getBooleanOr(REMOTE_ORIGIN, false);
    }

    public static void reserve(ItemStack upgrade, FluidStack fluid, long amountMb, boolean remoteOrigin,
            HolderLookup.Provider registries) {
        if (fluid.isEmpty() || amountMb <= 0L) {
            throw new IllegalArgumentException("XP Pump reservation must contain at least 1 mB");
        }
        Tag encodedFluid = FluidStack.CODEC
                .encodeStart(RegistryOps.create(NbtOps.INSTANCE, registries), fluid.copyWithAmount(1))
                .result().orElseThrow(() -> new IllegalStateException("Could not persist XP Pump fluid reservation"));
        CustomData.update(DataComponents.CUSTOM_DATA, upgrade, data -> {
            CompoundTag reservation = new CompoundTag();
            reservation.putString(STATE, State.RESERVED.name());
            reservation.putBoolean(REMOTE_ORIGIN, remoteOrigin);
            reservation.putLong(AMOUNT_MB, amountMb);
            reservation.put(FLUID, encodedFluid.copy());
            data.put(ROOT, reservation);
        });
    }

    public static void updateAmount(ItemStack upgrade, long amountMb) {
        if (amountMb <= 0L) {
            clear(upgrade);
            return;
        }
        CustomData.update(DataComponents.CUSTOM_DATA, upgrade, data -> {
            CompoundTag reservation = data.getCompoundOrEmpty(ROOT);
            if (reservation.isEmpty()) {
                return;
            }
            reservation.putLong(AMOUNT_MB, amountMb);
            data.put(ROOT, reservation);
        });
    }

    public static void setState(ItemStack upgrade, State state) {
        CustomData.update(DataComponents.CUSTOM_DATA, upgrade, data -> {
            CompoundTag reservation = data.getCompoundOrEmpty(ROOT);
            if (!reservation.isEmpty()) {
                reservation.putString(STATE, state.name());
                data.put(ROOT, reservation);
            }
        });
    }

    public static void clear(ItemStack upgrade) {
        CustomData.update(DataComponents.CUSTOM_DATA, upgrade, data -> data.remove(ROOT));
    }

    private static CompoundTag readRoot(ItemStack upgrade) {
        CustomData customData = upgrade.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag data = customData.copyTag();
        return NbtChecks.has(data, ROOT, Tag.TAG_COMPOUND) ? data.getCompoundOrEmpty(ROOT) : null;
    }
}
