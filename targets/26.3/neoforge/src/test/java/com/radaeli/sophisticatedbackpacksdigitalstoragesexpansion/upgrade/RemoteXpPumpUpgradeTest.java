package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.FluidTanks;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.config.ConfigTracker;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.p3pp3rf1y.sophisticatedbackpacks.Config;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.IBackpackWrapper;
import net.p3pp3rf1y.sophisticatedcore.init.ModCoreDataComponents;
import net.p3pp3rf1y.sophisticatedcore.init.ModFluids;
import net.p3pp3rf1y.sophisticatedcore.upgrades.xppump.AutomationDirection;
import net.p3pp3rf1y.sophisticatedcore.upgrades.xppump.XpPumpUpgradeWrapper;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.ModItems;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.SophisticatedBackpacksDigitalStoragesExpansion;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.EndpointBinding;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.FluidStorageAccess;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.FluidStorageAmount;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.FluidStorageKey;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.FluidStorageTarget;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.FluidTransferGuard;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.GuardedFluidResourceHandler;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.LocalFluidAccess;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.MinecraftStorageTest;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.SourceLocation;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageEndpoint;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.xp.XpTransferPlanner;

import static org.junit.jupiter.api.Assertions.*;

class RemoteXpPumpUpgradeTest {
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

    private static IBackpackWrapper backpackWithUpgrades(net.minecraft.world.item.Item item, int upgradeSlots) {
        ItemStack backpack = new ItemStack(item);
        backpack.set(ModCoreDataComponents.STORAGE_UUID, UUID.randomUUID());
        var wrapper = BackpackWrapper.fromStack(backpack);
        wrapper.setSlotNumbers(27, upgradeSlots);
        return wrapper;
    }

    @Test
    void packagedRecipePreservesNativeXpPumpSettings() throws Exception {
        var registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        String path = "/data/" + SophisticatedBackpacksDigitalStoragesExpansion.MOD_ID + "/recipe/remote_xp_pump_upgrade.json";
        CraftingRecipe recipe;
        try (var input = getClass().getResourceAsStream(path);
                var reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
            recipe = (CraftingRecipe) Recipe.CODEC
                    .parse(RegistryOps.create(JsonOps.INSTANCE, registries), JsonParser.parseReader(reader)).getOrThrow().value();
        }
        ItemStack original = new ItemStack(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.XP_PUMP_UPGRADE.get());
        original.set(DataComponents.CUSTOM_NAME, Component.literal("Field XP Pump"));
        var nativeWrapper = new XpPumpUpgradeWrapper(null, original, ignored -> {}) {};
        nativeWrapper.setDirection(AutomationDirection.KEEP);
        nativeWrapper.setLevel(42);
        nativeWrapper.setLevelsToStore(5);
        nativeWrapper.setLevelsToTake(3);
        nativeWrapper.setMendItems(false);

        CraftingInput input = CraftingInput.of(3, 3, List.of(
                new ItemStack(Items.ENDER_PEARL), new ItemStack(Items.DIAMOND), new ItemStack(Items.ENDER_PEARL),
                new ItemStack(Items.DIAMOND), original, new ItemStack(Items.DIAMOND),
                new ItemStack(Items.REDSTONE), ItemStack.EMPTY, new ItemStack(Items.REDSTONE)));
        assertTrue(recipe.matches(input, null));
        ItemStack result = recipe.assemble(input);
        assertTrue(result.is(ModItems.REMOTE_XP_PUMP_UPGRADE.get()));
        assertEquals(original.getHoverName(), result.getHoverName());

        var converted = new RemoteXpPumpUpgradeWrapper(null, result, ignored -> {});
        assertEquals(AutomationDirection.KEEP, converted.getDirection());
        assertEquals(42, converted.getLevel());
        assertEquals(5, converted.getLevelsToStore());
        assertEquals(3, converted.getLevelsToTake());
        assertFalse(converted.shouldMendItems());
    }

    @Test
    void conflictsBidirectionallyWithNativeXpPumpUpgrade() {
        var remoteItem = ModItems.REMOTE_XP_PUMP_UPGRADE.get();
        var nativeItem = net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.XP_PUMP_UPGRADE.get();
        assertTrue(remoteItem.getUpgradeConflicts().stream()
                .anyMatch(conflict -> conflict.isConflictingItem().test(nativeItem)));

        var storage = backpackWithUpgrades(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.NETHERITE_BACKPACK.get(), 4);
        var handler = storage.getUpgradeHandler();
        handler.set(0, ItemResource.of(nativeItem), 1);
        assertTrue(handler.getSlotWrappers().get(0) instanceof XpPumpUpgradeWrapper);
        assertFalse(remoteItem.canAddUpgradeTo(storage, new ItemStack(remoteItem), true, false).successful());

        var storage2 = backpackWithUpgrades(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.NETHERITE_BACKPACK.get(), 4);
        storage2.getUpgradeHandler().set(0, ItemResource.of(remoteItem), 1);
        assertFalse(nativeItem.canAddUpgradeTo(storage2, new ItemStack(nativeItem), true, false).successful());
    }

    @Test
    void uncappedReservationSurvivesCopyAndBlocksUnlinking() {
        var registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        ItemStack upgrade = new ItemStack(ModItems.REMOTE_XP_PUMP_UPGRADE.get());
        FluidStack xpFluid = new FluidStack(ModFluids.XP_STILL.get(), 1);
        long largeAmount = 250_000L;
        XpFluidReservation.reserve(upgrade, xpFluid, largeAmount, true, registries);

        ItemStack copy = upgrade.copy();
        assertTrue(XpFluidReservation.hasPending(copy));
        assertTrue(XpFluidReservation.hasRemoteOrigin(copy));
        assertEquals(largeAmount, XpFluidReservation.amountMb(copy));
        assertFalse(((RemoteXpPumpUpgradeItem) copy.getItem()).canChangeBinding(copy));

        XpFluidReservation.setState(copy, XpFluidReservation.State.IN_FLIGHT);
        assertEquals(XpFluidReservation.State.IN_FLIGHT, XpFluidReservation.state(copy).orElseThrow());
        assertFalse(((RemoteXpPumpUpgradeItem) copy.getItem()).canChangeBinding(copy));

        XpFluidReservation.clear(copy);
        assertTrue(((RemoteXpPumpUpgradeItem) copy.getItem()).canChangeBinding(copy));
        assertTrue(XpFluidReservation.hasPending(upgrade));
    }

    @Test
    void storeAndTakeSupportUncappedVolumesPrioritiesAndPartialFallback() {
        var registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        var storage = backpackWithUpgrades(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.NETHERITE_BACKPACK.get(), 4);
        storage.getUpgradeHandler().set(0,
                ItemResource.of(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.TANK_UPGRADE.get()), 1);
        var localTank = LocalFluidAccess.of(storage.getFluidHandler().orElseThrow());
        ItemStack stack = new ItemStack(ModItems.REMOTE_XP_PUMP_UPGRADE.get());
        var wrapper = new RemoteXpPumpUpgradeWrapper(storage, stack, ignored -> {});

        Map<FluidStorageKey, Long> network = new LinkedHashMap<>();
        FluidStorageKey xpStillKey = FluidStorageKey.of(new FluidStack(ModFluids.XP_STILL.get(), 1));
        long networkCapacityMb = 30_000L;
        FluidStorageTarget remote = fakeTarget(network, networkCapacityMb);

        AtomicLong deducted = new AtomicLong();
        long stored = XpPumpService.storePoints(wrapper, null, remote, localTank, 2_500L, deducted::addAndGet);
        assertEquals(30_000L, network.get(xpStillKey));
        assertTrue(localTank.getFluidInTank(0).getAmount() > 0);
        assertEquals(stored, deducted.get());
        assertTrue(stored > 1_500L);

        wrapper.setSourcePriority(SourcePriority.BACKPACK_FIRST);
        int tankBefore = localTank.getFluidInTank(0).getAmount();
        long expectedFromTankMb = Math.min(4_000L, XpTransferPlanner.alignDownToPointMb(tankBefore));
        long expectedFromRemoteMb = 4_000L - expectedFromTankMb;
        AtomicLong granted = new AtomicLong();
        long taken = XpPumpService.takePoints(wrapper, null, registries,
                new SourceLocation(Level.OVERWORLD, Vec3.ZERO),
                remote, localTank, 200L, granted::addAndGet);
        assertEquals(200L, taken);
        assertEquals(200L, granted.get());
        assertEquals(tankBefore - expectedFromTankMb, localTank.getFluidInTank(0).getAmount());
        assertEquals(30_000L - expectedFromRemoteMb, network.get(xpStillKey));
        assertFalse(wrapper.hasPendingReservation());
    }

    @Test
    void storeCombinesIntoExistingXpFluidBeforeFallingBackToXpStill() {
        var storage = backpackWithUpgrades(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.BACKPACK.get(), 2);
        var wrapper = new RemoteXpPumpUpgradeWrapper(storage, new ItemStack(ModItems.REMOTE_XP_PUMP_UPGRADE.get()), ignored -> {});
        Fluid taggedFlowing = ModFluids.XP_STILL.get();
        FluidStorageKey namedXpKey = FluidStorageKey.of(namedXpStack(taggedFlowing));
        FluidStorageKey plainXpKey = FluidStorageKey.of(new FluidStack(ModFluids.XP_STILL.get(), 1));
        Map<FluidStorageKey, Long> network = new LinkedHashMap<>();
        network.put(namedXpKey, 500L);

        FluidStorageTarget remote = new FluidStorageTarget() {
            @Override public StorageEndpoint endpoint() { return new StorageEndpoint("ae2", Level.OVERWORLD, BlockPos.ZERO); }
            @Override public boolean isReachable(ServerPlayer p, SourceLocation s, FluidStorageAccess a) { return true; }
            @Override public List<FluidStorageAmount> getAvailableFluids(ServerPlayer p) {
                return network.entrySet().stream().map(e -> new FluidStorageAmount(e.getKey(), e.getValue())).toList();
            }
            @Override public long simulateInsert(FluidStack stack, ServerPlayer p) {
                if (FluidStorageKey.of(stack).equals(namedXpKey)) {
                    return Math.min(Math.max(0L, 900L - network.getOrDefault(namedXpKey, 0L)), stack.getAmount());
                }
                return stack.getAmount();
            }
            @Override public FluidStack insert(FluidStack stack, ServerPlayer p) {
                int accepted = (int) Math.min(stack.getAmount(), simulateInsert(stack, p));
                network.merge(FluidStorageKey.of(stack), (long) accepted, Long::sum);
                FluidStack rem = stack.copy();
                rem.shrink(accepted);
                return rem;
            }
            @Override public long simulateExtract(FluidStorageKey key, long amountMb, ServerPlayer p) { return 0; }
            @Override public FluidStack extract(FluidStorageKey key, long amountMb, ServerPlayer p) { return FluidStack.EMPTY; }
        };

        AtomicInteger deducted = new AtomicInteger();
        long stored = XpPumpService.storePoints(wrapper, null, remote, null, 50L, deducted::addAndGet);
        assertEquals(50L, stored);
        assertEquals(50, deducted.get());
        assertEquals(900L, network.get(namedXpKey));
        assertEquals(600L, network.get(plainXpKey));
    }

    @Test
    void mendItemRepairsWithoutLocalTankAndRecoveryQuarantinesFailures() {
        var registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        var storage = backpackWithUpgrades(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.BACKPACK.get(), 2);
        assertTrue(storage.getFluidHandler().isEmpty());
        var wrapper = new RemoteXpPumpUpgradeWrapper(storage, new ItemStack(ModItems.REMOTE_XP_PUMP_UPGRADE.get()), ignored -> {});

        Map<FluidStorageKey, Long> network = new LinkedHashMap<>();
        FluidStorageKey xpStillKey = FluidStorageKey.of(new FluidStack(ModFluids.XP_STILL.get(), 1));
        network.put(xpStillKey, 2_000L);
        FluidStorageTarget remote = fakeTarget(network, 100_000L);

        ItemStack damagedPick = new ItemStack(Items.DIAMOND_PICKAXE);
        damagedPick.setDamageValue(20);
        boolean repaired = XpPumpService.mendItem(wrapper, null, registries,
                new SourceLocation(Level.OVERWORLD, Vec3.ZERO),
                damagedPick, 10, remote, null);
        assertTrue(repaired);
        int expectedRemainingDamage = 20 - XpTransferPlanner.mendingDamageRepaired(200, damagedPick.getXpRepairRatio());
        assertEquals(expectedRemainingDamage, damagedPick.getDamageValue());
        assertEquals(1_800L, network.get(xpStillKey));
        assertFalse(wrapper.hasPendingReservation());

        XpFluidReservation.reserve(wrapper.getUpgradeStack(), new FluidStack(ModFluids.XP_STILL.get(), 1), 2_000L, true, registries);
        FluidStorageTarget failingRemote = new FluidStorageTarget() {
            @Override public StorageEndpoint endpoint() { return new StorageEndpoint("ae2", Level.OVERWORLD, BlockPos.ZERO); }
            @Override public boolean isReachable(ServerPlayer p, SourceLocation s, FluidStorageAccess a) { return true; }
            @Override public List<FluidStorageAmount> getAvailableFluids(ServerPlayer p) { return List.of(); }
            @Override public long simulateInsert(FluidStack stack, ServerPlayer p) { return stack.getAmount(); }
            @Override public FluidStack insert(FluidStack stack, ServerPlayer p) { throw new IllegalStateException("injected failure"); }
            @Override public long simulateExtract(FluidStorageKey key, long amountMb, ServerPlayer p) { return 0; }
            @Override public FluidStack extract(FluidStorageKey key, long amountMb, ServerPlayer p) { return FluidStack.EMPTY; }
        };
        XpPumpService.recoverInto(wrapper, null, new FluidStack(ModFluids.XP_STILL.get(), 1), 2_000L, failingRemote, null);
        assertEquals(XpFluidReservation.State.IN_FLIGHT, wrapper.getPendingState().orElseThrow());
        assertEquals(2_000L, wrapper.getPendingAmountMb());
        assertFalse(((RemoteXpPumpUpgradeItem) wrapper.getUpgradeStack().getItem()).canChangeBinding(wrapper.getUpgradeStack()));
    }

    @Test
    void fluidTransferGuardBlocksOwnBackpackTankDuringOperation() {
        var storage = backpackWithUpgrades(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.BACKPACK.get(), 2);
        storage.getUpgradeHandler().set(0,
                ItemResource.of(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.TANK_UPGRADE.get()), 1);
        var uuid = storage.getContentsUuid().orElseThrow();
        FluidTanks external = LocalFluidAccess.of(new GuardedFluidResourceHandler(storage.getFluidHandler().orElseThrow(), () -> uuid));
        try (var ignored = FluidTransferGuard.blockExternalAccess(uuid)) {
            assertEquals(0, external.fill(new FluidStack(ModFluids.XP_STILL.get(), 100), FluidTanks.Action.SIMULATE));
        }
        assertEquals(100, external.fill(new FluidStack(ModFluids.XP_STILL.get(), 100), FluidTanks.Action.SIMULATE));
    }

    @Test
    void nativeDefaultsAndZeroLocalTankArePreserved() {
        var storage = backpackWithUpgrades(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.BACKPACK.get(), 2);
        ItemStack stack = new ItemStack(ModItems.REMOTE_XP_PUMP_UPGRADE.get());
        EndpointBinding.write(stack, new StorageEndpoint("toms_storage", Level.OVERWORLD, BlockPos.ZERO));
        var wrapper = new RemoteXpPumpUpgradeWrapper(storage, stack, ignored -> {});
        assertEquals(AutomationDirection.INPUT, wrapper.getDirection());
        assertEquals(10, wrapper.getLevel());
        assertEquals(1, wrapper.getLevelsToStore());
        assertEquals(1, wrapper.getLevelsToTake());
        assertTrue(wrapper.shouldMendItems());
        assertEquals(SourcePriority.NETWORK_FIRST, wrapper.getSourcePriority());
        assertTrue(storage.getFluidHandler().isEmpty());
    }

    private static FluidStack namedXpStack(Fluid fluid) {
        FluidStack stack = new FluidStack(fluid, 1);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Other mod XP"));
        return stack;
    }

    private static FluidStorageTarget fakeTarget(Map<FluidStorageKey, Long> network, long maxPerFluidMb) {
        return new FluidStorageTarget() {
            @Override public StorageEndpoint endpoint() { return new StorageEndpoint("ae2", Level.OVERWORLD, BlockPos.ZERO); }
            @Override public boolean isReachable(ServerPlayer p, SourceLocation s, FluidStorageAccess a) { return true; }
            @Override public List<FluidStorageAmount> getAvailableFluids(ServerPlayer p) {
                return network.entrySet().stream().map(e -> new FluidStorageAmount(e.getKey(), e.getValue())).toList();
            }
            @Override public long simulateInsert(FluidStack stack, ServerPlayer p) {
                long stored = network.getOrDefault(FluidStorageKey.of(stack), 0L);
                return Math.min(stack.getAmount(), Math.max(0L, maxPerFluidMb - stored));
            }
            @Override public FluidStack insert(FluidStack stack, ServerPlayer p) {
                int accepted = (int) simulateInsert(stack, p);
                network.merge(FluidStorageKey.of(stack), (long) accepted, Long::sum);
                FluidStack rem = stack.copy();
                rem.shrink(accepted);
                return rem;
            }
            @Override public long simulateExtract(FluidStorageKey key, long amountMb, ServerPlayer p) {
                return Math.min(amountMb, network.getOrDefault(key, 0L));
            }
            @Override public FluidStack extract(FluidStorageKey key, long amountMb, ServerPlayer p) {
                long available = network.getOrDefault(key, 0L);
                int taken = (int) Math.min(amountMb, available);
                if (taken <= 0) return FluidStack.EMPTY;
                long left = available - taken;
                if (left <= 0) network.remove(key);
                else network.put(key, left);
                return key.toStack(taken);
            }
        };
    }
}
