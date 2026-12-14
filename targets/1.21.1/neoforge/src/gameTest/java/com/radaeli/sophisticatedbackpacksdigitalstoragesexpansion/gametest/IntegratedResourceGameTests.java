package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.gametest;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.cyclops.commoncapabilities.api.ingredient.IngredientComponent;
import org.cyclops.integrateddynamics.api.part.IPartType;
import org.cyclops.integrateddynamics.api.part.IPartState;
import org.cyclops.integrateddynamics.api.part.PartPos;
import org.cyclops.integrateddynamics.api.network.PositionedAddonsNetworkIngredientsFilter;
import org.cyclops.integrateddynamics.core.helper.NetworkHelpers;
import org.cyclops.integrateddynamics.core.helper.PartHelpers;
import org.cyclops.integrateddynamics.core.network.IIngredientChannelInsertPreConsumer;
import org.cyclops.integratedtunnels.part.PartTypes;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.*;

@PrefixGameTestTemplate(false)
public final class IntegratedResourceGameTests {
    private record Fixture(GameTestHelper helper, BlockPos omni, BlockPos itemPos, BlockPos fluidPos,
            BlockPos otherPos, IntegratedResourceFixture.Store items, IntegratedResourceFixture.Store fluids,
            IntegratedResourceFixture.Store other, ServerPlayer player) {
        StorageEndpoint endpoint() { return new StorageEndpoint("integrateddynamics", helper.getLevel().dimension(), omni); }
        StorageTarget target() { return StorageAdapterRegistry.connect(player, endpoint(), SourceLocation.carriedBy(player)).target().orElseThrow(); }
        FluidStorageTarget fluidTarget() { return FluidStorageAdapterRegistry.connect(player, endpoint(), SourceLocation.carriedBy(player), FluidStorageAccess.QUERY).target().orElseThrow(); }
        org.cyclops.integratedtunnels.api.network.IItemNetwork nativeItems() {
            return NetworkHelpers.getNetwork(helper.getLevel(), omni, null).orElseThrow().getCapability(org.cyclops.integratedtunnels.Capabilities.ItemNetwork.NETWORK).orElseThrow();
        }
        org.cyclops.integratedtunnels.api.network.IFluidNetwork nativeFluids() {
            return NetworkHelpers.getNetwork(helper.getLevel(), omni, null).orElseThrow().getCapability(org.cyclops.integratedtunnels.Capabilities.FluidNetwork.NETWORK).orElseThrow();
        }
        void run(Runnable action) { IntegratedAccessGameTests.whenReady(helper, omni, player, action); }
    }
    private static <P extends IPartType<P, S>, S extends IPartState<P>> void part(GameTestHelper h, BlockPos pos, P type, int channel) {
        S state = type.defaultBlockState();
        state.generateId();
        state.setChannel(channel);
        h.assertTrue(PartHelpers.addPart(h.getLevel(), pos, Direction.DOWN, type, state), "Native interface placement failed");
    }
    private static IntegratedResourceFixture.Store store(GameTestHelper h, BlockPos pos) {
        h.getLevel().setBlockAndUpdate(pos.below(), IntegratedResourceFixture.BLOCK.get().defaultBlockState());
        return (IntegratedResourceFixture.Store) h.getLevel().getBlockEntity(pos.below());
    }
    private static Fixture fixture(GameTestHelper h) {
        return fixture(h, store -> {});
    }
    private static Fixture fixture(GameTestHelper h, java.util.function.Consumer<IntegratedResourceFixture.Store> initialize) {
        BlockPos omni = IntegratedAccessGameTests.network(h, 1);
        BlockPos item = omni.east();
        BlockPos fluid = omni.east(2);
        BlockPos other = omni.south();
        for (BlockPos pos : List.of(fluid, other)) h.getLevel().setBlockAndUpdate(pos, org.cyclops.integrateddynamics.RegistryEntries.BLOCK_CABLE.get().defaultBlockState());
        var a = store(h, item); var b = store(h, fluid); var c = store(h, other);
        initialize.accept(a);
        part(h, item, PartTypes.INTERFACE_ITEM, 0);
        part(h, fluid, PartTypes.INTERFACE_FLUID, 0);
        part(h, other, PartTypes.INTERFACE_ITEM, 7);
        return new Fixture(h, omni, item, fluid, other, a, b, c, IntegratedAccessGameTests.player(h));
    }
    private static long amount(IntegratedResourceFixture.Store store) {
        long result = 0;
        for (int i = 0; i < store.items.getSlots(); i++) result += store.items.getStackInSlot(i).getCount();
        return result;
    }
    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests", timeoutTicks = 300)
    public static void cachedbackpackguard(GameTestHelper h) {
        var bag = net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper.fromStack(
                new ItemStack(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.NETHERITE_BACKPACK.get()));
        bag.onInit(h.getLevel());
        bag.getUpgradeHandler().setStackInSlot(0, new ItemStack(com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.ModItems.REMOTE_DEPOSIT_UPGRADE.get()));
        bag.getInventoryHandler().setStackInSlot(0, new ItemStack(Items.EMERALD, 32));
        var f = fixture(h, store -> store.externalItems = bag.getInventoryForInputOutput());
        for (int i = 0; i < 4; i++) f.other.items.setStackInSlot(i, new ItemStack(Items.STONE, 64));
        f.run(() -> {
            var t = f.target();
            h.assertTrue(t.hasStoredMatching(f.player, stack -> stack.is(Items.EMERALD), Optional.of(Items.EMERALD)), "Backpack not exposed to its own network");
            try (var input = StorageTransferGuard.blockExternalInsertion(bag); var output = StorageTransferGuard.blockExternalExtraction(bag)) {
                h.assertTrue(t.simulateExtract(new ItemStack(Items.EMERALD), 1, f.player) == 0, "Cached backpack simulation bypassed guard");
                h.assertTrue(t.extract(new ItemStack(Items.EMERALD), 1, f.player).isEmpty(), "Cached backpack extraction bypassed guard");
                h.assertTrue(t.insert(new ItemStack(Items.EMERALD), f.player).getCount() == 1, "Cached backpack insertion bypassed guard");
                h.assertTrue(bag.getInventoryHandler().getStackInSlot(0).getCount() == 32, "Self-transfer changed backpack contents");
            }
            h.assertTrue(t.extract(new ItemStack(Items.EMERALD), 1, f.player).getCount() == 1, "Backpack guard did not release immediately");
            h.succeed();
        });
    }
    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests", timeoutTicks = 300)
    public static void items(GameTestHelper h) {
        var f = fixture(h);
        ItemStack named = new ItemStack(Items.STONE, 120);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Exact components"));
        f.items.items.setStackInSlot(0, named);
        f.run(() -> {
            var t = f.target();
            h.assertTrue(t.getAvailableItemAmounts(f.player).stream().mapToLong(StoredItemAmount::amount).sum() == 120, "Initial native observation lost quantity");
            var snapshot = t.getAvailableItems(f.player);
            h.assertTrue(snapshot.extractItem(0, 1, false).isEmpty(), "Snapshot allowed extraction");
            snapshot.getStackInSlot(0).setCount(0);
            h.assertTrue(amount(f.items) == 120, "Snapshot mutated native contents");
            h.assertTrue(t.hasStoredMatching(f.player, stack -> ItemStack.isSameItemSameComponents(stack, named), Optional.of(Items.STONE)), "Presence lost components");
            h.assertTrue(t.simulateExtract(named, 20, f.player) == 20 && amount(f.items) == 120, "Extraction simulation mutated storage");
            h.assertTrue(t.extract(new ItemStack(Items.STONE), 20, f.player).isEmpty(), "Extraction ignored components");
            ItemStack extracted = t.extract(named, 20, f.player);
            h.assertTrue(extracted.getCount() == 20 && ItemStack.isSameItemSameComponents(extracted, named) && amount(f.items) == 100, "Wrong real extraction");
            h.assertTrue(t.simulateInsert(extracted, f.player) == 20 && amount(f.items) == 100, "Insertion simulation mutated storage");
            h.assertTrue(t.insert(extracted, f.player).isEmpty() && amount(f.items) + amount(f.other) == 120, "Round trip lost items");
            // Occupy every slot after a successful estimate; execute must report the real remainder.
            var offer = new ItemStack(Items.DIAMOND, 10);
            h.assertTrue(t.simulateInsert(offer, f.player) == 10, "Expected simulated capacity");
            for (var store : List.of(f.items, f.other)) for (int i = 0; i < 4; i++) store.items.setStackInSlot(i, new ItemStack(Items.STONE, 64));
            f.items.items.setStackInSlot(3, new ItemStack(Items.DIAMOND, 61));
            var rest = t.insert(offer, f.player);
            h.assertTrue(rest.getCount() == 7 && offer.getCount() == 10 && f.items.items.getStackInSlot(3).getCount() == 64, "Partial insert lost remainder or mutated input");
            h.getLevel().destroyBlock(f.omni, false);
            h.assertTrue(t.insert(new ItemStack(Items.DIAMOND), f.player).getCount() == 1 && t.getAvailableItems(f.player).getSlots() == 0, "Retained target bypassed endpoint removal");
            h.succeed();
        });
    }
    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests", timeoutTicks = 300)
    public static void channelsandlongcounts(GameTestHelper h) {
        var f = fixture(h);
        f.items.items.setStackInSlot(0, new ItemStack(Items.STONE, Integer.MAX_VALUE));
        f.other.items.setStackInSlot(0, new ItemStack(Items.STONE, Integer.MAX_VALUE));
        f.run(() -> {
            var query = f.target().queryItems(f.player, stack -> stack.is(Items.STONE), Optional.of(Items.STONE), 1);
            h.assertTrue(query.size() == 1 && query.getFirst().amount() == 2L * Integer.MAX_VALUE, "Wildcard channels duplicated, truncated or overflowed counts");
            h.assertTrue(f.target().extract(new ItemStack(Items.STONE), Integer.MAX_VALUE, f.player).getCount() == 64, "Extraction exceeded a real stack");
            h.succeed();
        });
    }
    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests", timeoutTicks = 300)
    public static void nativefilters(GameTestHelper h) {
        var f = fixture(h);
        f.items.items.setStackInSlot(0, new ItemStack(Items.STONE, 20));
        f.run(() -> {
            var t = f.target();
            h.assertTrue(t.hasStoredMatching(f.player, stack -> stack.is(Items.STONE), Optional.of(Items.STONE)), "Presence requires an extraction");
            var network = f.nativeItems();
            var pos = PartPos.of(h.getLevel(), f.itemPos.below(), Direction.UP);
            // The same native filter contract installed by filtering interfaces, applied independently.
            network.setPositionedStorageFilter(pos, new PositionedAddonsNetworkIngredientsFilter<>(stack -> false, false, true, true));
            h.assertTrue(t.extract(new ItemStack(Items.STONE), 1, f.player).isEmpty(), "Native extraction filter bypassed");
            h.assertTrue(t.insert(new ItemStack(Items.STONE, 1), f.player).isEmpty(), "Extraction refusal blocked insertion");
            network.setPositionedStorageFilter(pos, new PositionedAddonsNetworkIngredientsFilter<>(stack -> false, true, false, true));
            network.setPositionedStorageFilter(PartPos.of(h.getLevel(), f.otherPos.below(), Direction.UP), new PositionedAddonsNetworkIngredientsFilter<>(stack -> false, true, false, true));
            h.assertTrue(t.insert(new ItemStack(Items.STONE, 1), f.player).getCount() == 1, "Native insertion filter bypassed");
            h.assertTrue(t.extract(new ItemStack(Items.STONE), 1, f.player).getCount() == 1, "Insertion refusal blocked extraction");
            h.succeed();
        });
    }
    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests", timeoutTicks = 300)
    public static void fluidsandcachedguard(GameTestHelper h) {
        var f = fixture(h);
        var water = new FluidStack(Fluids.WATER, 1500);
        water.set(DataComponents.CUSTOM_NAME, Component.literal("Exact fluid"));
        f.fluids.fluids.setFluid(water.copy());
        f.run(() -> {
            var t = f.fluidTarget(); var key = FluidStorageKey.of(water);
            h.assertTrue(t.getAvailableFluids(f.player).getFirst().amountMb() == 1500, "Initial fluid quantity lost");
            h.assertTrue(t.simulateExtract(key, 1000, f.player) == 1000 && f.fluids.fluids.getFluidAmount() == 1500, "Fluid simulation mutated tank");
            h.assertTrue(t.extract(FluidStorageKey.of(new FluidStack(Fluids.WATER, 1)), 1000, f.player).isEmpty(), "Fluid extraction ignored components");
            var bucket = t.extract(key, 1000, f.player);
            h.assertTrue(bucket.getAmount() == 1000 && FluidStorageKey.of(bucket).equals(key) && f.fluids.fluids.getFluidAmount() == 500, "1000 mB extraction incorrect");
            h.assertTrue(t.simulateInsert(bucket, f.player) == 1000 && f.fluids.fluids.getFluidAmount() == 500, "Fluid insert simulation mutated tank");
            h.assertTrue(t.insert(bucket, f.player).isEmpty() && f.fluids.fluids.getFluidAmount() == 1500, "1000 mB round trip incorrect");
            var overflow = key.toStack(1000);
            h.assertTrue(t.insert(overflow, f.player).getAmount() == 500 && overflow.getAmount() == 1000, "Partial fluid capacity lost remainder");
            // Native Tunnels has already cached the external handler before the guard opens.
            try (var ignored = FluidTransferGuard.blockExternalAccess(f.fluids.contentsId)) {
                h.assertTrue(t.extract(key, 1000, f.player).isEmpty(), "Cached fluid capability bypassed extraction guard");
                h.assertTrue(t.insert(key.toStack(1000), f.player).getAmount() == 1000, "Cached fluid capability bypassed insertion guard");
            }
            h.assertTrue(t.extract(key, 1000, f.player).getAmount() == 1000, "Guard did not release immediately");
            var pos = PartPos.of(h.getLevel(), f.fluidPos.below(), Direction.UP);
            f.nativeFluids().setPositionedStorageFilter(pos, new PositionedAddonsNetworkIngredientsFilter<>(stack -> false, true, false, true));
            h.assertTrue(t.insert(key.toStack(1), f.player).getAmount() == 1 && t.extract(key, 1, f.player).getAmount() == 1, "Fluid permissions were coupled");
            h.succeed();
        });
    }
    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests", timeoutTicks = 300)
    public static void nativeinterceptors(GameTestHelper h) {
        var f = fixture(h);
        f.run(() -> {
            var committed = new AtomicInteger();
            IIngredientChannelInsertPreConsumer<ItemStack> consumer = new IIngredientChannelInsertPreConsumer<>() {
                public Result<ItemStack> insert(int channel, ItemStack remaining, ItemStack unclaimed, boolean simulate) {
                    int consumed = Math.min(2, remaining.getCount());
                    if (!simulate) committed.addAndGet(consumed);
                    return new Result<>(remaining.copyWithCount(remaining.getCount() - consumed), unclaimed.copyWithCount(unclaimed.getCount() - consumed));
                }
            };
            var network = f.nativeItems(); network.registerInsertPreConsumer(consumer);
            var t = f.target(); var offer = new ItemStack(Items.DIAMOND, 5);
            try {
                h.assertTrue(t.simulateInsert(offer, f.player) == 5 && committed.get() == 0 && amount(f.items) == 0, "Simulation advanced native interceptor");
                h.assertTrue(t.insert(offer, f.player).isEmpty() && committed.get() == 2 && amount(f.items) + amount(f.other) == 3, "Insertion bypassed or double counted native interceptor");
            } finally { network.unregisterInsertPreConsumer(consumer); }
            IIngredientChannelInsertPreConsumer<ItemStack> uncertain = new IIngredientChannelInsertPreConsumer<>() {
                public Result<ItemStack> insert(int channel, ItemStack remaining, ItemStack unclaimed, boolean simulate) {
                    committed.incrementAndGet(); throw new IllegalStateException("Native result unknown");
                }
            };
            network.registerInsertPreConsumer(uncertain);
            try {
                try { t.insert(offer, f.player); throw new AssertionError("Remote failure was swallowed"); }
                catch (IllegalStateException expected) { h.assertTrue(committed.get() == 3, "Uncertain insertion was retried"); }
            } finally { network.unregisterInsertPreConsumer(uncertain); }
            h.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests", timeoutTicks = 300)
    public static void serviceconservation(GameTestHelper h) {
        var f = fixture(h);
        f.run(() -> {
            IIngredientChannelInsertPreConsumer<ItemStack> failure = new IIngredientChannelInsertPreConsumer<>() {
                public Result<ItemStack> insert(int channel, ItemStack remaining, ItemStack unclaimed, boolean simulate) {
                    if (simulate) return new Result<>(remaining, unclaimed);
                    throw new IllegalStateException("Injected native delivery failure");
                }
            };
            var network = f.nativeItems();
            network.registerInsertPreConsumer(failure);
            try {
                var upgrade = new ItemStack(Items.PAPER);
                var journal = new ItemDeliveryJournal(upgrade, h.getLevel().registryAccess(), () -> {});
                var local = new net.neoforged.neoforge.items.ItemStackHandler(1) {
                    @Override public int getSlotLimit(int slot) { return 16; }
                };
                var target = f.target();
                var remainder = com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.DestinationItemFilter.routeDelivery(
                        com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.SourcePriority.BACKPACK_FIRST,
                        new ItemStack(Items.STONE, 64), offer -> target.insert(offer, f.player),
                        offer -> local.insertItem(0, offer, false), journal);
                h.assertTrue(remainder.isEmpty() && local.getStackInSlot(0).getCount() == 16
                        && journal.pending().getCount() == 48 && journal.uncertain(), "Collection lost known progress");
                var encoded = ItemStack.CODEC.encodeStart(net.minecraft.resources.RegistryOps.create(
                        net.minecraft.nbt.NbtOps.INSTANCE, h.getLevel().registryAccess()), upgrade).getOrThrow();
                var restored = ItemStack.CODEC.parse(net.minecraft.resources.RegistryOps.create(
                        net.minecraft.nbt.NbtOps.INSTANCE, h.getLevel().registryAccess()), encoded).getOrThrow();
                var reloaded = new ItemDeliveryJournal(restored, h.getLevel().registryAccess(), () -> {});
                h.assertTrue(reloaded.uncertain() && reloaded.pending().getCount() == 48, "Reload lost collection custody");
                var source = new net.neoforged.neoforge.items.ItemStackHandler(1);
                source.setStackInSlot(0, new ItemStack(Items.STONE, 32));
                var depositJournal = new ItemDeliveryJournal(new ItemStack(Items.PAPER), h.getLevel().registryAccess(), () -> {});
                ItemTransferService.deposit(depositJournal, source, new ItemInsertion() {
                    public int simulateInsert(ItemStack stack) { return stack.getCount(); }
                    public ItemStack insert(ItemStack stack) { return target.insert(stack, f.player); }
                }, stack -> true,
                        stack -> { throw new AssertionError("Unknown delivery must not be refunded"); });
                h.assertTrue(source.getStackInSlot(0).isEmpty() && depositJournal.uncertain()
                        && depositJournal.pending().getCount() == 32, "Deposit lost extracted custody");
            } finally { network.unregisterInsertPreConsumer(failure); }
            var fluidNetwork = f.nativeFluids();
            IIngredientChannelInsertPreConsumer<FluidStack> fluidFailure = new IIngredientChannelInsertPreConsumer<>() {
                public Result<FluidStack> insert(int channel, FluidStack remaining, FluidStack unclaimed,
                        boolean simulate) {
                    throw new IllegalStateException("Injected native fluid delivery failure");
                }
            };
            fluidNetwork.registerInsertPreConsumer(fluidFailure);
            try {
                var upgrade = new ItemStack(Items.PAPER);
                var local = new net.neoforged.neoforge.fluids.capability.templates.FluidTank(400);
                var remote = new PumpFluidHandlerFacade(f.fluidTarget(), f.player, PumpFluidHandlerFacade.Direction.HANDLER_TO_NETWORK);
                var result = FluidDelivery.fill(new PumpStorageRouter(remote, local, false), new FluidStack(Fluids.WATER, 1000),
                        remaining -> {
                            if (remaining.isEmpty()) com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.PumpReservation.clear(upgrade);
                            else com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.PumpReservation.reserve(upgrade, remaining, true, h.getLevel().registryAccess());
                        }, () -> com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.PumpReservation.setState(upgrade, com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.PumpReservation.State.IN_FLIGHT));
                h.assertTrue(result.uncertain() && local.getFluidAmount() == 400
                        && com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.PumpReservation.fluid(upgrade.copy(), h.getLevel().registryAccess()).getAmount() == 600,
                        "Pump did not checkpoint its native fill before failing fallback");
            } finally { fluidNetwork.unregisterInsertPreConsumer(fluidFailure); }

            h.succeed();
        });
    }
    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests", timeoutTicks = 300)
    public static void restockbatches(GameTestHelper h) {
        var f = fixture(h, store -> { for (int slot = 0; slot < 4; slot++) store.items.setStackInSlot(slot, new ItemStack(Items.STONE, 64)); });
        f.run(() -> {
            var backpack = new net.neoforged.neoforge.items.ItemStackHandler(4);
            var target = f.target();
            var result = RestockTransferService.transfer(backpack, target, f.player, target.getAvailableItemAmounts(f.player),
                    stack -> true, () -> target.canAccess(f.player, SourceLocation.carriedBy(f.player), StorageOperation.EXTRACT),
                    stack -> { throw new AssertionError("Unexpected restock remainder"); },
                    new ItemDeliveryJournal(new ItemStack(Items.PAPER), h.getLevel().registryAccess(), () -> {}));
            h.assertTrue(result.moved() == 256 && amount(f.items) == 0, "Native Restock stopped after one stack");
            h.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests", timeoutTicks = 300)
    public static void selectivequeries(GameTestHelper h) {
        var f = fixture(h, store -> {
            var large = new net.neoforged.neoforge.items.ItemStackHandler(4096);
            large.setStackInSlot(0, new ItemStack(Items.DIAMOND, 7));
            for (int slot = 1; slot < 4096; slot++) {
                var stack = new ItemStack(Items.STONE, 64);
                stack.set(DataComponents.CUSTOM_NAME, Component.literal("variant-" + slot));
                large.setStackInSlot(slot, stack);
            }
            store.externalItems = large;
        });
        f.run(() -> {
            var target = f.target();
            target.queryItems(f.player, stack -> stack.is(Items.DIAMOND), Optional.of(Items.DIAMOND), 1);
            long start = System.nanoTime();
            var full = target.getAvailableItemAmounts(f.player);
            long fullNanos = System.nanoTime() - start;
            start = System.nanoTime();
            var selected = target.queryItems(f.player, stack -> stack.is(Items.DIAMOND), Optional.of(Items.DIAMOND), 1);
            long selectiveNanos = System.nanoTime() - start;
            h.assertTrue(full.size() == 4096 && selected.size() == 1 && selected.getFirst().amount() == 7,
                    "Selective query truncated quantities or lost alternatives");
            System.out.println("Integrated query sample: variants=" + full.size() + ", fullNanos=" + fullNanos + ", selectiveNanos=" + selectiveNanos);
            h.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests", timeoutTicks = 300)
    public static void positionfailurecleanup(GameTestHelper h) {
        var fail = new java.util.concurrent.atomic.AtomicBoolean(true);
        var f = fixture(h, store -> store.externalItems = new net.neoforged.neoforge.items.ItemStackHandler(4) {
            @Override public ItemStack insertItem(int slot, ItemStack offered, boolean simulate) {
                if (!simulate && fail.get()) throw new IllegalStateException("Injected positioned storage failure");
                return super.insertItem(slot, offered, simulate);
            }
        });
        f.run(() -> {
            var network = f.nativeItems();
            var own = PartPos.of(h.getLevel(), f.itemPos.below(), Direction.UP);
            var unrelated = PartPos.of(h.getLevel(), f.otherPos.below(), Direction.UP);
            network.disablePosition(unrelated);
            try {
                try { f.target().insert(new ItemStack(Items.DIAMOND), f.player); throw new AssertionError("Failure not reached"); }
                catch (IllegalStateException expected) { /* inspect native cleanup below */ }
                h.assertTrue(!network.isPositionDisabled(own), "Storage exception left the native position disabled");
                h.assertTrue(network.isPositionDisabled(unrelated), "Cleanup released a foreign position lock");
                fail.set(false);
                h.assertTrue(f.target().insert(new ItemStack(Items.DIAMOND), f.player).isEmpty(), "Storage did not recover after exception");
                h.assertTrue(network.isPositionDisabled(unrelated), "A later operation released a foreign position lock");
            } finally { network.enablePosition(unrelated); }
            h.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests", timeoutTicks = 300)
    public static void feedingcontainerfallback(GameTestHelper h) {
        var f = fixture(h, store -> store.items.setStackInSlot(0, new ItemStack(Items.BEETROOT_SOUP)));
        f.run(() -> {
            var bagStack = new ItemStack(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.NETHERITE_BACKPACK.get());
            var bag = net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper.fromStack(bagStack);
            bag.onInit(h.getLevel());
            var upgrade = new ItemStack(com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.ModItems.REMOTE_FEEDING_UPGRADE.get());
            EndpointBinding.write(upgrade, f.endpoint());
            bag.getUpgradeHandler().setStackInSlot(0, upgrade);
            var inventory = bag.getInventoryHandler();
            for (int slot = 0; slot < inventory.getSlots(); slot++) {
                inventory.setStackInSlot(slot, new ItemStack(Items.STONE, 64));
            }
            for (int slot = 0; slot < 36; slot++) f.player.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
            f.player.getInventory().setItem(1, bagStack);
            f.player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.BOWL, 63));
            var network = f.nativeItems();
            var denyContainers = new PositionedAddonsNetworkIngredientsFilter<ItemStack>(stack -> !stack.is(Items.BOWL), true, false, true);
            network.setPositionedStorageFilter(PartPos.of(h.getLevel(), f.itemPos.below(), Direction.UP), denyContainers);
            network.setPositionedStorageFilter(PartPos.of(h.getLevel(), f.otherPos.below(), Direction.UP), denyContainers);
            var wrapper = (com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteFeedingUpgradeWrapper) bag.getUpgradeHandler().getSlotWrappers().get(0);
            wrapper.getFilterLogic().setAllowList(true);
            wrapper.getFilterLogic().getFilterHandler().setStackInSlot(0, new ItemStack(Items.BEETROOT_SOUP));
            f.player.getFoodData().setFoodLevel(1);
            wrapper.tick(f.player, h.getLevel(), f.player.blockPosition());
            h.assertTrue(f.player.getFoodData().getFoodLevel() > 1, "Remote soup was not consumed");
            h.assertTrue(f.player.getMainHandItem().is(Items.BOWL) && f.player.getMainHandItem().getCount() == 64,
                    "Restoring the temporary Feeding hand overwrote its returned container");
            h.assertTrue(!wrapper.hasPendingReservation(), "Known container return did not settle");
            h.succeed();
        });
    }
    /** A partly charged battery (below the 20% reserve) is stored energy and must charge items (BATTERY.md §3). */
    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests", timeoutTicks = 200)
    public static void energystoredbattery(GameTestHelper h) {
        BlockPos omni = IntegratedAccessGameTests.network(h, 1);
        h.getLevel().setBlockAndUpdate(omni.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        BlockPos batteryPos = omni.east().below();
        h.getLevel().setBlockAndUpdate(batteryPos, ((net.minecraft.world.level.block.Block)
                org.cyclops.integrateddynamics.RegistryEntries.BLOCK_ENERGY_BATTERY.get()).defaultBlockState());
        var battery = (org.cyclops.integrateddynamics.blockentity.BlockEntityEnergyBattery) h.getLevel().getBlockEntity(batteryPos);
        battery.setEnergyStored(100_000);
        var player = IntegratedAccessGameTests.player(h);
        IntegratedAccessGameTests.whenReady(h, omni, player, () -> {
            var endpoint = new StorageEndpoint("integrateddynamics", h.getLevel().dimension(), omni);
            var connection = EnergyStorageAdapterRegistry.connect(player, endpoint, SourceLocation.carriedBy(player));
            h.assertTrue(connection.status() == EnergyStorageConnection.Status.CONNECTED, "Energy endpoint not connected");
            var target = connection.target().orElseThrow();
            h.assertTrue(target.capacity(player) == 0L && target.extract(1_000, true, player) == 0L,
                    "Integrated energy must not count as reserve-protected network power");
            long before = battery.getEnergyStored();
            h.assertTrue(target.extractStored(1_000, true, player) == 1_000L, "Stored battery energy not visible");
            h.assertTrue(target.extractStored(1_000, false, player) == 1_000L, "Stored battery energy not drawn");
            h.assertTrue(battery.getEnergyStored() <= before - 1_000L, "Battery did not lose the drawn energy");
            h.assertTrue(target.insertStored(1_000, false, player) == 1_000L, "Surplus did not return to the battery");
            h.succeed();
        });
    }
}
