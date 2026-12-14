package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.mojang.logging.LogUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.energy.IEnergyStorage;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackItem;
import net.p3pp3rf1y.sophisticatedcore.inventory.InventoryHandler;
import org.slf4j.Logger;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.config.RemoteBatteryConfig;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.energy.EnergyTransferPlanner;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.EnergyStorageAdapterRegistry;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.EnergyStorageConnection;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.EnergyStorageTarget;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.EnergyTransferGuard;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.SourceLocation;

/**
 * Server-side charging coordinator for Remote Battery (docs/upgrades/BATTERY.md §6). Each operation asks every
 * eligible item how much it accepts, extracts exactly that from the sources in priority order (P05/P08) and
 * delivers it in the same call; nothing is reserved between ticks.
 */
public final class RemoteBatteryService {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int PAUSED_COOLDOWN_TICKS = 40;
    private static final EquipmentSlot[] EQUIPMENT = {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND,
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private RemoteBatteryService() {
    }

    static void tick(RemoteBatteryUpgradeWrapper wrapper, Entity entity, Level level) {
        if (!isInstalled(wrapper)) {
            return;
        }
        if (!(entity instanceof ServerPlayer player) || !validPlayer(player)) {
            // P04: placed backpacks and fake players pause; only the carrier is charged.
            wrapper.setOperationCooldown(level, PAUSED_COOLDOWN_TICKS);
            return;
        }
        wrapper.setOperationCooldown(level, EnergyTransferPlanner.OPERATION_INTERVAL_TICKS);
        List<ChargeTarget> targets = collectTargets(wrapper, player);
        if (targets.isEmpty()) {
            return;
        }
        long budget = EnergyTransferPlanner.operationBudget(
                EnergyTransferPlanner.fePerTick(wrapper.getMaxInputOutput(),
                        wrapper.getStorageWrapper().getNumberOfSlotRows()),
                EnergyTransferPlanner.OPERATION_INTERVAL_TICKS);
        if (budget <= 0L) {
            return;
        }
        UUID contents = wrapper.getStorageWrapper().getContentsUuid().orElse(null);
        try (EnergyTransferGuard ignored = contents == null ? null : EnergyTransferGuard.blockExternalAccess(contents)) {
            EnergyStorageConnection connection = EnergyStorageAdapterRegistry.connect(player, wrapper.getEndpoint(),
                    SourceLocation.carriedBy(player));
            if (connection.status() == EnergyStorageConnection.Status.UNSUPPORTED_ENERGY) {
                // Same policy as Pump: an endpoint without energy pauses the function, even with a local battery.
                wrapper.setOperationCooldown(level, PAUSED_COOLDOWN_TICKS);
                return;
            }
            List<Source> sources = orderedSources(wrapper.getSourcePriority(), connection.target().orElse(null), player,
                    RemoteBatteryConfig.networkReserveRatio(), wrapper.getStorageWrapper().getEnergyStorage().orElse(null));
            chargeAll(targets, budget, sources);
        }
    }

    /** Charges targets in order until the budget runs out; returns the FE delivered. */
    static long chargeAll(List<ChargeTarget> targets, long budget, List<Source> sources) {
        long total = 0L;
        if (sources.isEmpty()) {
            return total;
        }
        for (ChargeTarget target : targets) {
            if (budget - total <= 0L) {
                break;
            }
            long delivered = charge(target, budget - total, sources);
            total += delivered;
            if (delivered > 0L) {
                target.commit().run();
            }
        }
        return total;
    }

    private static long charge(ChargeTarget target, long budget, List<Source> sources) {
        long wanted = target.energy().receiveEnergy(clampToInt(budget), true);
        if (wanted <= 0L) {
            return 0L;
        }
        List<Long> available = new ArrayList<>(sources.size());
        for (Source source : sources) {
            available.add(source.available());
        }
        List<Long> shares = EnergyTransferPlanner.split(wanted, available);
        long delivered = 0L;
        for (int i = 0; i < sources.size(); i++) {
            long share = shares.get(i);
            if (share <= 0L) {
                continue;
            }
            Source source = sources.get(i);
            long extracted = source.extract(share);
            if (extracted <= 0L) {
                continue;
            }
            long accepted = Math.max(0L, target.energy().receiveEnergy(clampToInt(extracted), false));
            delivered += accepted;
            if (accepted < extracted) {
                long surplus = extracted - accepted;
                long returned = source.giveBack(surplus);
                if (returned < surplus) {
                    LOGGER.warn("Remote Battery: an item accepted {} FE of the {} FE it simulated; {} FE could not "
                            + "return to its source.", accepted, extracted, surplus - returned);
                }
            }
        }
        return delivered;
    }

    /**
     * Network and local battery in priority order (P05); either may be absent. Within the network, energy kept in its
     * storage (cells, disks, batteries, external storage) is always drawn before the network's own power, which alone
     * keeps the reserve floor (D3/D5).
     */
    static List<Source> orderedSources(SourcePriority priority, EnergyStorageTarget networkTarget, ServerPlayer player,
            double reserveRatio, IEnergyStorage localBattery) {
        List<Source> network = networkTarget == null ? List.of()
                : List.of(new StoredSource(networkTarget, player), new NetworkSource(networkTarget, player, reserveRatio));
        List<Source> local = localBattery == null ? List.of() : List.of(new LocalSource(localBattery));
        List<Source> sources = new ArrayList<>(3);
        boolean networkFirst = priority == SourcePriority.NETWORK_FIRST;
        sources.addAll(networkFirst ? network : local);
        sources.addAll(networkFirst ? local : network);
        return sources;
    }

    private static List<ChargeTarget> collectTargets(RemoteBatteryUpgradeWrapper wrapper, ServerPlayer player) {
        List<ChargeTarget> targets = new ArrayList<>();
        Set<ItemStack> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        Runnable none = () -> { };
        if (wrapper.shouldCharge(RemoteBatteryUpgradeWrapper.Target.EQUIPMENT)) {
            for (EquipmentSlot slot : EQUIPMENT) {
                addLive(targets, seen, player.getItemBySlot(slot), none);
            }
        }
        if (wrapper.shouldCharge(RemoteBatteryUpgradeWrapper.Target.INVENTORY)) {
            for (ItemStack stack : player.getInventory().items) {
                addLive(targets, seen, stack, none);
            }
        }
        if (wrapper.shouldCharge(RemoteBatteryUpgradeWrapper.Target.BACKPACK)) {
            InventoryHandler inventory = wrapper.getStorageWrapper().getInventoryHandler();
            for (int slot = 0; slot < inventory.getSlots(); slot++) {
                ItemStack stored = inventory.getStackInSlot(slot);
                if (!isEligible(stored)) {
                    continue;
                }
                // Charge a copy and write it back so Sophisticated persists the change through its handler.
                ItemStack copy = stored.copy();
                IEnergyStorage energy = chargeable(copy);
                if (energy != null) {
                    int target = slot;
                    targets.add(new ChargeTarget(energy, () -> inventory.setStackInSlot(target, copy)));
                }
            }
        }
        return targets;
    }

    private static void addLive(List<ChargeTarget> targets, Set<ItemStack> seen, ItemStack stack, Runnable commit) {
        if (!isEligible(stack) || !seen.add(stack)) {
            return;
        }
        IEnergyStorage energy = chargeable(stack);
        if (energy != null) {
            targets.add(new ChargeTarget(energy, commit));
        }
    }

    /** Single items only (NBT energy would apply to the whole stack) and never a backpack (BATTERY.md §1). */
    static boolean isEligible(ItemStack stack) {
        return !stack.isEmpty() && stack.getCount() == 1 && !(stack.getItem() instanceof BackpackItem);
    }

    private static IEnergyStorage chargeable(ItemStack stack) {
        IEnergyStorage energy = stack.getCapability(ForgeCapabilities.ENERGY).orElse(null);
        return energy != null && energy.canReceive() && energy.getEnergyStored() < energy.getMaxEnergyStored()
                ? energy : null;
    }

    private static int clampToInt(long value) {
        return (int) Math.min(Integer.MAX_VALUE, Math.max(0L, value));
    }

    private static boolean validPlayer(ServerPlayer player) {
        return !(player instanceof FakePlayer) && player.isAlive() && !player.isSpectator();
    }

    private static boolean isInstalled(RemoteBatteryUpgradeWrapper wrapper) {
        return wrapper.getStorageWrapper().getUpgradeHandler().getSlotWrappers().containsValue(wrapper);
    }

    record ChargeTarget(IEnergyStorage energy, Runnable commit) {
        static ChargeTarget live(IEnergyStorage energy) {
            return new ChargeTarget(energy, () -> { });
        }
    }

    interface Source {
        long available();

        long extract(long amount);

        long giveBack(long amount);
    }

    /** Energy kept in the network's storage; it has no reserve floor because the network does not run on it. */
    private record StoredSource(EnergyStorageTarget target, ServerPlayer player) implements Source {
        @Override
        public long available() {
            return Math.max(0L, target.extractStored(Integer.MAX_VALUE, true, player));
        }

        @Override
        public long extract(long amount) {
            return Math.max(0L, Math.min(amount, target.extractStored(amount, false, player)));
        }

        @Override
        public long giveBack(long amount) {
            return Math.max(0L, Math.min(amount, target.insertStored(amount, false, player)));
        }
    }

    /** The network's own power above the configured reserve floor (D5); the allowance shrinks as the operation draws. */
    private static final class NetworkSource implements Source {
        private final EnergyStorageTarget target;
        private final ServerPlayer player;
        private long allowance;

        private NetworkSource(EnergyStorageTarget target, ServerPlayer player, double reserveRatio) {
            this.target = target;
            this.player = player;
            this.allowance = EnergyTransferPlanner.availableAboveReserve(target.stored(player),
                    target.capacity(player), reserveRatio);
        }

        @Override
        public long available() {
            return allowance <= 0L ? 0L : Math.min(allowance, target.extract(allowance, true, player));
        }

        @Override
        public long extract(long amount) {
            long extracted = Math.max(0L, Math.min(amount, target.extract(Math.min(amount, allowance), false, player)));
            allowance -= extracted;
            return extracted;
        }

        @Override
        public long giveBack(long amount) {
            long returned = Math.max(0L, Math.min(amount, target.insert(amount, false, player)));
            allowance += returned;
            return returned;
        }
    }

    /**
     * The backpack's native Battery Upgrade, read through Sophisticated's storage wrapper (D1). The battery caps each
     * call at its per-tick rate, so one operation may draw up to one call per tick of the interval.
     */
    private record LocalSource(IEnergyStorage battery) implements Source {
        @Override
        public long available() {
            if (!battery.canExtract()) {
                return 0L;
            }
            long perCall = Math.max(0, battery.extractEnergy(Integer.MAX_VALUE, true));
            return Math.min(Math.max(0, battery.getEnergyStored()),
                    EnergyTransferPlanner.operationBudget(perCall, EnergyTransferPlanner.OPERATION_INTERVAL_TICKS));
        }

        @Override
        public long extract(long amount) {
            long extracted = 0L;
            for (int call = 0; call < EnergyTransferPlanner.OPERATION_INTERVAL_TICKS && extracted < amount; call++) {
                int moved = battery.extractEnergy(clampToInt(amount - extracted), false);
                if (moved <= 0) {
                    break;
                }
                extracted += moved;
            }
            return extracted;
        }

        @Override
        public long giveBack(long amount) {
            long returned = 0L;
            for (int call = 0; call < EnergyTransferPlanner.OPERATION_INTERVAL_TICKS && returned < amount; call++) {
                int moved = battery.receiveEnergy(clampToInt(amount - returned), false);
                if (moved <= 0) {
                    break;
                }
                returned += moved;
            }
            return returned;
        }
    }
}
