package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.ItemStackHandler;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.IBackpackWrapper;
import net.p3pp3rf1y.sophisticatedcore.init.ModFluids;
import net.p3pp3rf1y.sophisticatedcore.upgrades.crafting.CraftingItemHandler;
import net.p3pp3rf1y.sophisticatedcore.upgrades.xppump.AutomationDirection;
import net.p3pp3rf1y.sophisticatedcore.upgrades.xppump.XpPumpUpgradeWrapper;
import net.p3pp3rf1y.sophisticatedcore.util.NBTHelper;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.ModItems;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.SophisticatedBackpacksDigitalStoragesExpansion;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.EndpointBinding;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.FluidStorageAccess;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.FluidStorageAmount;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.FluidStorageKey;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.FluidStorageTarget;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.FluidTransferGuard;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.GuardedFluidHandler;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.SourceLocation;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageEndpoint;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.xp.XpTransferPlanner;

import static org.junit.jupiter.api.Assertions.*;

public class RemoteXpPumpUpgradeTest {
    private static IBackpackWrapper backpackWithUpgrades(net.minecraft.world.item.Item item) {
        ItemStack backpack = new ItemStack(item);
        NBTHelper.setUniqueId(backpack, "contentsUuid", UUID.randomUUID());
        var wrapper = new BackpackWrapper(backpack);
        wrapper.setSlotNumbers(27, 4);
        return wrapper;
    }

    public void runAll(ServerLevel level) {
        packagedRecipePreservesNativeXpPumpSettings(level);
        conflictsBidirectionallyWithNativeXpPumpUpgrade();
        uncappedReservationSurvivesCopyAndBlocksUnlinking();
        storeAndTakeSupportUncappedVolumesPrioritiesAndPartialFallback();
        storeCombinesIntoExistingXpFluidBeforeFallingBackToXpStill();
        mendItemRepairsWithoutLocalTankAndRecoveryQuarantinesFailures();
        fluidTransferGuardBlocksOwnBackpackTankDuringOperation();
        nativeDefaultsAndZeroLocalTankArePreserved();
    }

    public void packagedRecipePreservesNativeXpPumpSettings(ServerLevel level) {
        var id = ResourceLocation.tryParse(SophisticatedBackpacksDigitalStoragesExpansion.MOD_ID + ":remote_xp_pump_upgrade");
        CraftingRecipe recipe = (CraftingRecipe) level.getRecipeManager().byKey(id).orElseThrow();
        var inventory = new ItemStackHandler(9);
        var grid = new CraftingItemHandler(() -> inventory, ignored -> {});

        ItemStack original = new ItemStack(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.XP_PUMP_UPGRADE.get());
        original.setHoverName(Component.literal("Field XP Pump"));
        var nativeWrapper = new XpPumpUpgradeWrapper(null, original, ignored -> {}) {};
        nativeWrapper.setDirection(AutomationDirection.KEEP);
        nativeWrapper.setLevel(42);
        nativeWrapper.setLevelsToStore(5);
        nativeWrapper.setLevelsToTake(3);
        nativeWrapper.setMendItems(false);

        grid.setItem(0, new ItemStack(Items.ENDER_PEARL));
        grid.setItem(1, new ItemStack(Items.DIAMOND));
        grid.setItem(2, new ItemStack(Items.ENDER_PEARL));
        grid.setItem(3, new ItemStack(Items.DIAMOND));
        grid.setItem(4, original);
        grid.setItem(5, new ItemStack(Items.DIAMOND));
        grid.setItem(6, new ItemStack(Items.REDSTONE));
        grid.setItem(8, new ItemStack(Items.REDSTONE));

        assertTrue(recipe.matches(grid, level), "Recipe must match XP Pump pattern");
        ItemStack result = recipe.assemble(grid, level.registryAccess());
        assertTrue(result.is(ModItems.REMOTE_XP_PUMP_UPGRADE.get()), "Recipe must produce Remote XP Pump");
        assertEquals(original.getHoverName(), result.getHoverName(), "Recipe must preserve custom name");

        var converted = new RemoteXpPumpUpgradeWrapper(null, result, ignored -> {});
        assertEquals(AutomationDirection.KEEP, converted.getDirection(), "Converted direction mismatch");
        assertEquals(42, converted.getLevel(), "Converted target level mismatch");
        assertEquals(5, converted.getLevelsToStore(), "Converted levelsToStore mismatch");
        assertEquals(3, converted.getLevelsToTake(), "Converted levelsToTake mismatch");
        assertFalse(converted.shouldMendItems(), "Converted mendItems should stay false");
    }

    public void conflictsBidirectionallyWithNativeXpPumpUpgrade() {
        var remoteItem = ModItems.REMOTE_XP_PUMP_UPGRADE.get();
        var nativeItem = net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.XP_PUMP_UPGRADE.get();
        assertTrue(remoteItem.getUpgradeConflicts().stream()
                .anyMatch(conflict -> conflict.isConflictingItem().test(nativeItem)),
                "Remote XP Pump must declare conflict with native XP Pump");

        var storage = backpackWithUpgrades(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.NETHERITE_BACKPACK.get());
        var handler = storage.getUpgradeHandler();
        handler.setStackInSlot(0, new ItemStack(nativeItem));
        assertTrue(handler.getSlotWrappers().get(0) instanceof XpPumpUpgradeWrapper, "Native XP Pump wrapper expected");
        assertFalse(remoteItem.canAddUpgradeTo(storage, new ItemStack(remoteItem), true, false).isSuccessful(),
                "Remote XP Pump must be rejected when native XP Pump is installed");

        var storage2 = backpackWithUpgrades(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.NETHERITE_BACKPACK.get());
        storage2.getUpgradeHandler().setStackInSlot(0, new ItemStack(remoteItem));
        assertFalse(nativeItem.canAddUpgradeTo(storage2, new ItemStack(nativeItem), true, false).isSuccessful(),
                "Native XP Pump must be rejected when Remote XP Pump is installed");
    }

    public void uncappedReservationSurvivesCopyAndBlocksUnlinking() {
        var registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        ItemStack upgrade = new ItemStack(ModItems.REMOTE_XP_PUMP_UPGRADE.get());
        FluidStack xpFluid = new FluidStack(ModFluids.XP_STILL.get(), 1);
        long largeAmount = 250_000L;
        XpFluidReservation.reserve(upgrade, xpFluid, largeAmount, true, registries);

        ItemStack copy = upgrade.copy();
        assertTrue(XpFluidReservation.hasPending(copy), "Copied upgrade must keep reservation");
        assertTrue(XpFluidReservation.hasRemoteOrigin(copy), "Copied upgrade must keep remote origin flag");
        assertEquals(largeAmount, XpFluidReservation.amountMb(copy), "Copied upgrade must keep uncapped amount");
        assertFalse(((RemoteXpPumpUpgradeItem) copy.getItem()).canChangeBinding(copy), "Reserved upgrade must block rebinding");

        XpFluidReservation.setState(copy, XpFluidReservation.State.IN_FLIGHT);
        assertEquals(XpFluidReservation.State.IN_FLIGHT, XpFluidReservation.state(copy).orElseThrow());
        assertFalse(((RemoteXpPumpUpgradeItem) copy.getItem()).canChangeBinding(copy), "IN_FLIGHT upgrade must block rebinding");

        XpFluidReservation.clear(copy);
        assertTrue(((RemoteXpPumpUpgradeItem) copy.getItem()).canChangeBinding(copy), "Cleared copy must allow rebinding");
        assertTrue(XpFluidReservation.hasPending(upgrade), "Clearing copy must not clear original");
    }

    public void storeAndTakeSupportUncappedVolumesPrioritiesAndPartialFallback() {
        var registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        var storage = backpackWithUpgrades(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.NETHERITE_BACKPACK.get());
        storage.getUpgradeHandler().setStackInSlot(0, new ItemStack(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.TANK_UPGRADE.get()));
        var localTank = storage.getFluidHandler().orElseThrow();
        ItemStack stack = new ItemStack(ModItems.REMOTE_XP_PUMP_UPGRADE.get());
        var wrapper = new RemoteXpPumpUpgradeWrapper(storage, stack, ignored -> {});

        Map<FluidStorageKey, Long> network = new LinkedHashMap<>();
        FluidStorageKey xpStillKey = FluidStorageKey.of(new FluidStack(ModFluids.XP_STILL.get(), 1));
        long networkCapacityMb = 30_000L;
        FluidStorageTarget remote = fakeTarget(network, networkCapacityMb);

        AtomicLong deducted = new AtomicLong();
        long stored = XpPumpService.storePoints(wrapper, null, remote, localTank, 2_500L, deducted::addAndGet);
        assertEquals(30_000L, network.get(xpStillKey), "Network should receive 30,000 mB first");
        assertTrue(localTank.getFluidInTank(0).getAmount() > 0, "Overflow should go to local tank");
        assertEquals(stored, deducted.get(), "Deducted points must match stored points");
        assertTrue(stored > 1_500L, "Combined store should exceed 1,500 XP (30,000 mB)");

        wrapper.setSourcePriority(SourcePriority.BACKPACK_FIRST);
        int tankBefore = localTank.getFluidInTank(0).getAmount();
        long expectedFromTankMb = Math.min(4_000L, XpTransferPlanner.alignDownToPointMb(tankBefore));
        long expectedFromRemoteMb = 4_000L - expectedFromTankMb;
        AtomicLong granted = new AtomicLong();
        long taken = XpPumpService.takePoints(wrapper, null, registries,
                new SourceLocation(Level.OVERWORLD, Vec3.ZERO),
                remote, localTank, 200L, granted::addAndGet);
        assertEquals(200L, taken, "Should take full 200 XP");
        assertEquals(200L, granted.get(), "Granted XP callback mismatch");
        assertEquals(tankBefore - expectedFromTankMb, localTank.getFluidInTank(0).getAmount(), "Local tank drain mismatch");
        assertEquals(30_000L - expectedFromRemoteMb, network.get(xpStillKey), "Remote fallback drain mismatch");
        assertFalse(wrapper.hasPendingReservation(), "Reservation should be cleared after take");
    }

    public void storeCombinesIntoExistingXpFluidBeforeFallingBackToXpStill() {
        var storage = backpackWithUpgrades(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.BACKPACK.get());
        var wrapper = new RemoteXpPumpUpgradeWrapper(storage, new ItemStack(ModItems.REMOTE_XP_PUMP_UPGRADE.get()), ignored -> {});
        Fluid taggedFluid = ModFluids.XP_STILL.get();
        FluidStorageKey namedXpKey = FluidStorageKey.of(namedXpStack(taggedFluid));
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
        assertEquals(900L, network.get(namedXpKey), "Existing XP variant should fill to cap first");
        assertEquals(600L, network.get(plainXpKey), "Remainder should fall back to XP_STILL");
    }

    public void mendItemRepairsWithoutLocalTankAndRecoveryQuarantinesFailures() {
        var registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        var storage = backpackWithUpgrades(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.BACKPACK.get());
        assertTrue(storage.getFluidHandler().isEmpty(), "Backpack should have no local tank");
        var wrapper = new RemoteXpPumpUpgradeWrapper(storage, new ItemStack(ModItems.REMOTE_XP_PUMP_UPGRADE.get()), ignored -> {});

        Map<FluidStorageKey, Long> network = new LinkedHashMap<>();
        FluidStorageKey xpStillKey = FluidStorageKey.of(new FluidStack(ModFluids.XP_STILL.get(), 1));
        network.put(xpStillKey, 2_000L);
        FluidStorageTarget remote = fakeTarget(network, 100_000L);

        ItemStack damagedPick = new ItemStack(Items.DIAMOND_PICKAXE);
        damagedPick.enchant(Enchantments.MENDING, 1);
        damagedPick.setDamageValue(20);
        boolean repaired = XpPumpService.mendItem(wrapper, null, registries,
                new SourceLocation(Level.OVERWORLD, Vec3.ZERO),
                damagedPick, 10, remote, null);
        assertTrue(repaired, "Mending should repair item using network XP without local tank");
        int expectedRemainingDamage = 20 - XpTransferPlanner.mendingDamageRepaired(200, damagedPick.getXpRepairRatio());
        assertEquals(expectedRemainingDamage, damagedPick.getDamageValue());
        assertEquals(1_800L, network.get(xpStillKey));
        assertFalse(wrapper.hasPendingReservation(), "Reservation should clear after mending");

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
        assertFalse(((RemoteXpPumpUpgradeItem) wrapper.getUpgradeStack().getItem()).canChangeBinding(wrapper.getUpgradeStack()),
                "Quarantined upgrade must block rebinding");
    }

    public void fluidTransferGuardBlocksOwnBackpackTankDuringOperation() {
        var storage = backpackWithUpgrades(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.BACKPACK.get());
        storage.getUpgradeHandler().setStackInSlot(0, new ItemStack(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.TANK_UPGRADE.get()));
        var uuid = storage.getContentsUuid().orElseThrow();
        IFluidHandler external = new GuardedFluidHandler(storage.getFluidHandler().orElseThrow(), () -> uuid);
        try (var ignored = FluidTransferGuard.blockExternalAccess(uuid)) {
            assertEquals(0, external.fill(new FluidStack(ModFluids.XP_STILL.get(), 100), IFluidHandler.FluidAction.SIMULATE));
        }
        assertEquals(100, external.fill(new FluidStack(ModFluids.XP_STILL.get(), 100), IFluidHandler.FluidAction.SIMULATE));
    }

    public void nativeDefaultsAndZeroLocalTankArePreserved() {
        var storage = backpackWithUpgrades(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.BACKPACK.get());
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
        stack.getOrCreateTag().putString("OtherModXp", "test");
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
