package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade;

import static org.junit.jupiter.api.Assertions.*;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import net.neoforged.fml.config.ConfigTracker;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.p3pp3rf1y.sophisticatedbackpacks.Config;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.IBackpackWrapper;
import net.p3pp3rf1y.sophisticatedcore.init.ModCoreDataComponents;
import net.p3pp3rf1y.sophisticatedcore.upgrades.battery.BatteryUpgradeWrapper;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.ModItems;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.SophisticatedBackpacksDigitalStoragesExpansion;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.EnergyCell;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.EnergyStorageAdapterRegistry;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.EnergyStorageConnection;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.EnergyStorageTarget;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.EnergyTransferGuard;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.GuardedEnergyHandler;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.MinecraftStorageTest;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.SourceLocation;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageEndpoint;

class RemoteBatteryUpgradeTest {
    private static boolean loadedTestConfig;

    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        MinecraftStorageTest.bootstrapMinecraft();
        if (!Config.SERVER_SPEC.isLoaded()) {
            ConfigTracker.INSTANCE.loadDefaultSyncedConfigs();
            loadedTestConfig = true;
        }
    }

    @AfterAll
    static void unloadTestConfig() {
        if (loadedTestConfig) {
            ConfigTracker.INSTANCE.unloadConfigs(ModConfig.Type.SYNCED);
        }
    }

    private static IBackpackWrapper backpack() {
        ItemStack backpack = new ItemStack(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.NETHERITE_BACKPACK.get());
        backpack.set(ModCoreDataComponents.STORAGE_UUID, UUID.randomUUID());
        var wrapper = BackpackWrapper.fromStack(backpack);
        wrapper.setSlotNumbers(27, 4);
        return wrapper;
    }

    @Test
    void packagedRecipeUsesTheNativeBatteryAndTheUpgradeTag() throws Exception {
        var registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        String path = "/data/" + SophisticatedBackpacksDigitalStoragesExpansion.MOD_ID + "/recipe/remote_battery_upgrade.json";
        CraftingRecipe recipe;
        try (var input = getClass().getResourceAsStream(path);
                var reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
            recipe = (CraftingRecipe) Recipe.CODEC
                    .parse(RegistryOps.create(JsonOps.INSTANCE, registries), JsonParser.parseReader(reader)).getOrThrow().value();
        }
        CraftingInput input = CraftingInput.of(3, 3, List.of(
                new ItemStack(Items.ENDER_PEARL), new ItemStack(Items.DIAMOND), new ItemStack(Items.ENDER_PEARL),
                new ItemStack(Items.DIAMOND),
                new ItemStack(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.BATTERY_UPGRADE.get()),
                new ItemStack(Items.DIAMOND),
                new ItemStack(Items.REDSTONE), ItemStack.EMPTY, new ItemStack(Items.REDSTONE)));
        assertTrue(recipe.matches(input, null));
        ItemStack result = recipe.assemble(input);
        assertTrue(result.is(ModItems.REMOTE_BATTERY_UPGRADE.get()));
        assertEquals(1, result.getCount());

        try (var tag = getClass().getResourceAsStream("/data/sophisticatedbackpacks/tags/item/upgrade.json");
                var reader = new InputStreamReader(tag, StandardCharsets.UTF_8)) {
            assertTrue(JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("values").toString()
                    .contains(SophisticatedBackpacksDigitalStoragesExpansion.MOD_ID + ":remote_battery_upgrade"));
        }
    }

    @Test
    void coexistsWithTheNativeBatteryInBothInstallationOrders() {
        var remote = new ItemStack(ModItems.REMOTE_BATTERY_UPGRADE.get());
        var battery = new ItemStack(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.BATTERY_UPGRADE.get());
        assertTrue(ModItems.REMOTE_BATTERY_UPGRADE.get().getUpgradeConflicts().isEmpty());

        // The upgrade tag is not loaded in unit tests, so use Sophisticated's own insertion rules directly.
        var nativeFirst = backpack();
        nativeFirst.getUpgradeHandler().set(0, ItemResource.of(battery), 1);
        assertTrue(nativeFirst.getUpgradeHandler().getSlotWrappers().get(0) instanceof BatteryUpgradeWrapper);
        assertTrue(ModItems.REMOTE_BATTERY_UPGRADE.get().canAddUpgradeTo(nativeFirst, remote.copy(), true, false)
                .successful());

        var remoteFirst = backpack();
        remoteFirst.getUpgradeHandler().set(0, ItemResource.of(remote), 1);
        assertTrue(remoteFirst.getUpgradeHandler().getSlotWrappers().get(0) instanceof RemoteBatteryUpgradeWrapper);
        assertTrue(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.BATTERY_UPGRADE.get()
                .canAddUpgradeTo(remoteFirst, battery.copy(), true, false).successful());
        assertFalse(ModItems.REMOTE_BATTERY_UPGRADE.get().canAddUpgradeTo(remoteFirst, remote.copy(), true, false)
                .successful(), "one Remote Battery per backpack");
    }

    @Test
    void chargeTargetsAndPriorityPersistWithDefaults() {
        ItemStack stack = new ItemStack(ModItems.REMOTE_BATTERY_UPGRADE.get());
        var wrapper = new RemoteBatteryUpgradeWrapper(null, stack, ignored -> { });
        assertTrue(wrapper.shouldCharge(RemoteBatteryUpgradeWrapper.Target.EQUIPMENT));
        assertTrue(wrapper.shouldCharge(RemoteBatteryUpgradeWrapper.Target.INVENTORY));
        assertFalse(wrapper.shouldCharge(RemoteBatteryUpgradeWrapper.Target.BACKPACK));
        assertEquals(SourcePriority.NETWORK_FIRST, wrapper.getSourcePriority());

        wrapper.setCharge(RemoteBatteryUpgradeWrapper.Target.EQUIPMENT, false);
        wrapper.setCharge(RemoteBatteryUpgradeWrapper.Target.BACKPACK, true);
        wrapper.setSourcePriority(SourcePriority.BACKPACK_FIRST);

        var copy = new RemoteBatteryUpgradeWrapper(null, stack.copy(), ignored -> { });
        assertFalse(copy.shouldCharge(RemoteBatteryUpgradeWrapper.Target.EQUIPMENT));
        assertTrue(copy.shouldCharge(RemoteBatteryUpgradeWrapper.Target.INVENTORY));
        assertTrue(copy.shouldCharge(RemoteBatteryUpgradeWrapper.Target.BACKPACK));
        assertEquals(SourcePriority.BACKPACK_FIRST, copy.getSourcePriority());
    }

    @Test
    void networkFirstChargesInOrderAndKeepsTheReserveFloor() {
        FakeNetwork network = new FakeNetwork(1_000L, 1_000L, true);
        SimpleEnergyHandler first = new SimpleEnergyHandler(500);
        SimpleEnergyHandler second = new SimpleEnergyHandler(500);
        var sources = RemoteBatteryService.orderedSources(SourcePriority.NETWORK_FIRST, network, null, 0.2D, null);

        long delivered = RemoteBatteryService.chargeAll(List.of(
                RemoteBatteryService.ChargeTarget.live(EnergyCell.of(first)),
                RemoteBatteryService.ChargeTarget.live(EnergyCell.of(second))),
                2_000L, sources);

        assertEquals(800L, delivered);
        assertEquals(500L, first.getAmountAsLong());
        assertEquals(300L, second.getAmountAsLong());
        assertEquals(200L, network.stored, "20% of the capacity stays in the network");
    }

    @Test
    void budgetLimitsOneOperation() {
        FakeNetwork network = new FakeNetwork(10_000L, 10_000L, true);
        SimpleEnergyHandler item = new SimpleEnergyHandler(5_000);
        var sources = RemoteBatteryService.orderedSources(SourcePriority.NETWORK_FIRST, network, null, 0.0D, null);
        assertEquals(1_200L, RemoteBatteryService.chargeAll(List.of(RemoteBatteryService.ChargeTarget.live(EnergyCell.of(item))),
                1_200L, sources));
        assertEquals(1_200L, item.getAmountAsLong());
        assertEquals(8_800L, network.stored);
    }

    @Test
    void backpackFirstUsesTheNativeBatteryAndTheNetworkOnlyForTheDeficit() {
        var storage = backpack();
        storage.getUpgradeHandler().set(0,
                ItemResource.of(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.BATTERY_UPGRADE.get()), 1);
        EnergyHandler handler = storage.getEnergyHandler().orElseThrow();
        EnergyCell battery = EnergyCell.of(handler);
        int filled = 0;
        for (int i = 0; i < 1_000 && filled < 300; i++) {
            filled += battery.receive(300 - filled, false);
        }
        assertEquals(300L, battery.stored());

        FakeNetwork network = new FakeNetwork(1_000L, 1_000L, true);
        SimpleEnergyHandler item = new SimpleEnergyHandler(1_000);
        var sources = RemoteBatteryService.orderedSources(SourcePriority.BACKPACK_FIRST, network, null, 0.0D, battery);
        // One operation: the native battery's per-tick rate over the interval covers its 300 FE.
        long delivered = RemoteBatteryService.chargeAll(List.of(
                RemoteBatteryService.ChargeTarget.live(EnergyCell.of(item))), 500L, sources);
        assertEquals(500L, delivered);
        assertEquals(0L, battery.stored(), "the local battery is used first");
        assertEquals(800L, network.stored, "only the 200 FE deficit comes from the network");
    }

    @Test
    void surplusReturnsToTheNetworkWhenAnItemAcceptsLessThanSimulated() {
        FakeNetwork network = new FakeNetwork(1_000L, 1_000L, true);
        EnergyCell real = EnergyCell.of(new SimpleEnergyHandler(1_000));
        EnergyCell fickle = new EnergyCell() {
            @Override
            public int receive(int amount, boolean simulate) {
                return simulate ? real.receive(amount, true) : real.receive(amount / 2, false);
            }

            @Override
            public int extract(int amount, boolean simulate) {
                return real.extract(amount, simulate);
            }

            @Override
            public long stored() {
                return real.stored();
            }

            @Override
            public long capacity() {
                return real.capacity();
            }
        };
        var sources = RemoteBatteryService.orderedSources(SourcePriority.NETWORK_FIRST, network, null, 0.0D, null);
        assertEquals(200L, RemoteBatteryService.chargeAll(List.of(RemoteBatteryService.ChargeTarget.live(fickle)),
                400L, sources));
        assertEquals(800L, network.stored);
    }

    @Test
    void storedNetworkEnergyIsDrawnBeforeNetworkPowerAndWithoutReserve() {
        FakeNetwork network = new FakeNetwork(1_000L, 1_000L, true);
        network.cells = 300L;
        SimpleEnergyHandler item = new SimpleEnergyHandler(1_000);
        var sources = RemoteBatteryService.orderedSources(SourcePriority.NETWORK_FIRST, network, null, 0.2D, null);
        assertEquals(500L, RemoteBatteryService.chargeAll(List.of(RemoteBatteryService.ChargeTarget.live(EnergyCell.of(item))),
                500L, sources));
        assertEquals(0L, network.cells, "cells and external storage empty first, ignoring the reserve");
        assertEquals(800L, network.stored, "only the deficit comes from the network power");

        FakeNetwork storageOnly = new FakeNetwork(0L, 0L, true);
        storageOnly.cells = 400L;
        SimpleEnergyHandler other = new SimpleEnergyHandler(1_000);
        var onlyStored = RemoteBatteryService.orderedSources(SourcePriority.NETWORK_FIRST, storageOnly, null, 0.2D, null);
        assertEquals(400L, RemoteBatteryService.chargeAll(List.of(RemoteBatteryService.ChargeTarget.live(EnergyCell.of(other))),
                1_000L, onlyStored), "a network with only stored energy (Integrated Dynamics) is fully usable");
    }

    @Test
    void ignoresStacksAndBackpacksAndPausesOnTomsStorage() {
        ItemStack single = new ItemStack(Items.IRON_SWORD);
        ItemStack stacked = new ItemStack(Items.REDSTONE, 2);
        ItemStack backpackItem = new ItemStack(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.BACKPACK.get());
        assertTrue(RemoteBatteryService.isEligible(single));
        assertFalse(RemoteBatteryService.isEligible(stacked));
        assertFalse(RemoteBatteryService.isEligible(backpackItem));
        assertFalse(RemoteBatteryService.isEligible(ItemStack.EMPTY));

        StorageEndpoint toms = new StorageEndpoint("toms_storage", Level.OVERWORLD, BlockPos.ZERO);
        assertEquals(EnergyStorageConnection.Status.UNSUPPORTED_ENERGY, EnergyStorageAdapterRegistry.connect(
                (ServerPlayer) null, toms, new SourceLocation(Level.OVERWORLD, net.minecraft.world.phys.Vec3.ZERO))
                .status());
        assertFalse(EnergyStorageAdapterRegistry.supportsEnergy("toms_storage"));
        assertTrue(EnergyStorageAdapterRegistry.supportsEnergy("ae2"));
    }

    @Test
    void energyGuardBlocksTheOwnBackpackDuringAnOperation() {
        UUID contents = UUID.randomUUID();
        GuardedEnergyHandler guarded = new GuardedEnergyHandler(new SimpleEnergyHandler(1_000, 1_000, 1_000, 600),
                () -> contents);
        EnergyCell exposed = EnergyCell.of(guarded);
        assertEquals(600L, exposed.stored());
        try (EnergyTransferGuard ignored = EnergyTransferGuard.blockExternalAccess(contents)) {
            assertEquals(0L, exposed.stored());
            assertEquals(0, exposed.extract(100, false));
            assertEquals(0L, exposed.capacity());
            try (EnergyTransferGuard nested = EnergyTransferGuard.blockExternalAccess(contents)) {
                assertTrue(EnergyTransferGuard.isBlocked(contents));
            }
            assertTrue(EnergyTransferGuard.isBlocked(contents), "nested guards release only their own scope");
        }
        assertFalse(EnergyTransferGuard.isBlocked(contents));
        assertEquals(100, exposed.extract(100, false));
    }

    /** In-memory network power with optional surplus return, plus a stored pool (cells and external storage). */
    private static final class FakeNetwork implements EnergyStorageTarget {
        private long stored;
        private long cells;
        private final long capacity;
        private final boolean acceptsReturns;

        private FakeNetwork(long stored, long capacity, boolean acceptsReturns) {
            this.stored = stored;
            this.capacity = capacity;
            this.acceptsReturns = acceptsReturns;
        }

        @Override
        public StorageEndpoint endpoint() {
            return new StorageEndpoint("ae2", Level.OVERWORLD, BlockPos.ZERO);
        }

        @Override
        public boolean isReachable(ServerPlayer player, SourceLocation source) {
            return true;
        }

        @Override
        public long stored(ServerPlayer player) {
            return stored;
        }

        @Override
        public long capacity(ServerPlayer player) {
            return capacity;
        }

        @Override
        public long extract(long amountFe, boolean simulate, ServerPlayer player) {
            long moved = Math.min(amountFe, stored);
            if (!simulate) {
                stored -= moved;
            }
            return moved;
        }

        @Override
        public long insert(long amountFe, boolean simulate, ServerPlayer player) {
            if (!acceptsReturns) {
                return 0L;
            }
            long moved = Math.min(amountFe, capacity - stored);
            if (!simulate) {
                stored += moved;
            }
            return moved;
        }

        @Override
        public long extractStored(long amountFe, boolean simulate, ServerPlayer player) {
            long moved = Math.min(amountFe, cells);
            if (!simulate) {
                cells -= moved;
            }
            return moved;
        }

        @Override
        public long insertStored(long amountFe, boolean simulate, ServerPlayer player) {
            if (!simulate) {
                cells += amountFe;
            }
            return amountFe;
        }
    }
}
