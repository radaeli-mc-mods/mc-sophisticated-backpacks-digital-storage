package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.testsupport.TestTank;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.fluids.FluidStack;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PumpTransferServiceTest extends MinecraftStorageTest {
    @Test
    void fillFailureKeepsOnlyTheLastKnownRemainderAndPersistsInFlight() {
        for (boolean networkFirst : new boolean[]{true, false}) {
            TestTank first = tank(400, 0);
            var upgrade = new ItemStack(Items.PAPER);
            var registries = net.minecraft.core.RegistryAccess.fromRegistryOfRegistries(net.minecraft.core.registries.BuiltInRegistries.REGISTRY);
            var reservation = com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.PumpReservation.class;
            TestTank second = new TestTank(1_000) {
                @Override public int fill(FluidStack offered, Action action) {
                    if (action.execute()) {
                        assertEquals(600, com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.PumpReservation.fluid(upgrade, registries).getAmount());
                        assertEquals(com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.PumpReservation.State.IN_FLIGHT,
                                com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.PumpReservation.state(upgrade).orElseThrow());
                        throw new IllegalStateException("injected second fill failure");
                    }
                    return offered.getAmount();
                }
            };
            var source = tank(1_000, 1_000);
            var router = new PumpStorageRouter(networkFirst ? first : second, networkFirst ? second : first, networkFirst);
            assertTrue(PumpTransferService.transfer(source, router, 1_000, 1, stack -> true,
                    remaining -> {
                        if (remaining.isEmpty()) com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.PumpReservation.clear(upgrade);
                        else com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.PumpReservation.reserve(upgrade, remaining, true, registries);
                    }, true, () -> com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.PumpReservation.setState(upgrade,
                            com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.PumpReservation.State.IN_FLIGHT)));
            assertEquals(0, source.getFluidAmount());
            assertEquals(400, first.getFluidAmount());
            var restored = upgrade.copy();
            assertEquals(600, com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.PumpReservation.fluid(restored, registries).getAmount());
            assertEquals(com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.PumpReservation.State.IN_FLIGHT,
                    com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.PumpReservation.state(restored).orElseThrow());
        }
    }

    @Test
    void realNeoForgeBucketCapabilitiesWorkInBothDirectionsWithNoBackpackTank() {
        var full = HeldFluidContainer.of(new ItemStack(Items.WATER_BUCKET)).orElseThrow();
        TestTank network = tank(2_000, 0);
        assertTrue(transfer(full.tanks(), new PumpStorageRouter(network, null, true), new ArrayList<>()));
        assertTrue(full.container().is(Items.BUCKET));
        assertEquals(1_000, network.getFluidAmount());
        ItemStack stackedEmpty = new ItemStack(Items.BUCKET, 16);
        var empty = HeldFluidContainer.of(stackedEmpty).orElseThrow();
        assertTrue(transfer(new PumpStorageRouter(network, null, true), empty.tanks(), new ArrayList<>()));
        assertTrue(empty.container().is(Items.WATER_BUCKET));
        assertEquals(16, stackedEmpty.getCount());
        assertEquals(0, network.getFluidAmount());
    }

    @Test
    void splitExtractionPersistsFirstSourceBeforeCallingTheSecond() {
        TestTank first = tank(1_000, 400);
        AtomicReference<FluidStack> pending = new AtomicReference<>(FluidStack.EMPTY);
        TestTank second = new TestTank(1_000) {
            @Override public FluidStack drain(FluidStack resource, Action action) {
                if (action.execute()) {
                    assertEquals(400, pending.get().getAmount());
                    throw new IllegalStateException("Second source failed");
                }
                return super.drain(resource, action);
            }
        };
        second.fill(water(600), FluidTanks.Action.EXECUTE);
        var sources = new PumpStorageRouter(first, second, true);
        sources.onExtraction(pending::set);
        assertThrows(IllegalStateException.class, () -> sources.drain(water(1_000), FluidTanks.Action.EXECUTE));
        assertEquals(400, pending.get().getAmount());
        assertEquals(0, first.getFluidAmount());
        assertEquals(600, second.getFluidAmount());
    }

    @Test
    void inputSplitsOneBucketBetweenNetworkAndBackpackInPriorityOrder() {
        TestTank source = tank(1_000, 1_000);
        TestTank network = tank(600, 0);
        TestTank backpack = tank(2_000, 0);
        var router = new PumpStorageRouter(network, backpack, true);
        List<FluidStack> persisted = new ArrayList<>();
        assertTrue(transfer(source, router, persisted));
        assertEquals(0, source.getFluidAmount());
        assertEquals(600, network.getFluidAmount());
        assertEquals(400, backpack.getFluidAmount());
        assertEquals(1_000, persisted.getFirst().getAmount());
        assertTrue(persisted.getLast().isEmpty());
    }

    @Test
    void outputCombinesMatchingFluidFromBothSourcesWithoutRequiringLocalTank() {
        TestTank network = tank(1_000, 400);
        TestTank backpack = tank(1_000, 600);
        TestTank external = tank(1_000, 0);
        var router = new PumpStorageRouter(network, backpack, true);
        assertTrue(transfer(router, external, new ArrayList<>()));
        assertEquals(1_000, external.getFluidAmount());
        assertEquals(0, network.getFluidAmount());
        assertEquals(0, backpack.getFluidAmount());
        assertTrue(router.usedRemoteExtraction());
        external.drain(1_000, FluidTanks.Action.EXECUTE);
        network.fill(water(1_000), FluidTanks.Action.EXECUTE);
        assertTrue(transfer(new PumpStorageRouter(network, null, true), external, new ArrayList<>()));
        assertEquals(1_000, external.getFluidAmount());
    }

    @Test
    void backpackFirstAndNetworkUnavailableUseOnlyTheRequiredFallbackAmount() {
        TestTank backpack = tank(600, 0);
        TestTank network = tank(2_000, 0);
        assertTrue(transfer(tank(1_000, 1_000), new PumpStorageRouter(network, backpack, false), new ArrayList<>()));
        assertEquals(600, backpack.getFluidAmount());
        assertEquals(400, network.getFluidAmount());
        var localOnly = new PumpStorageRouter(null, tank(1_000, 0), true);
        assertTrue(transfer(tank(1_000, 1_000), localOnly, new ArrayList<>()));
        assertFalse(new PumpStorageRouter(null, null, true).isAvailable());
    }

    @Test
    void simulationsDoNotConsumeSourcesDestinationsOrRemoteOriginState() {
        TestTank network = tank(2_000, 1_000);
        TestTank backpack = tank(2_000, 1_000);
        var router = new PumpStorageRouter(network, backpack, true);
        assertEquals(1_000, router.drain(2_000, FluidTanks.Action.SIMULATE).getAmount());
        assertEquals(1_000, router.fill(water(2_000), FluidTanks.Action.SIMULATE));
        assertEquals(1_000, network.getFluidAmount());
        assertEquals(1_000, backpack.getFluidAmount());
        assertFalse(router.usedRemoteExtraction());
    }

    @Test
    void filteredOrRejectedFirstFluidDoesNotHideOtherNetworkFluids() {
        TestTank water = tank(1_000, 1_000);
        TestTank lava = new TestTank(1_000);
        lava.fill(new FluidStack(Fluids.LAVA, 1_000), FluidTanks.Action.EXECUTE);
        var sources = new PumpStorageRouter(water, lava, true);
        TestTank destination = new TestTank(1_000, stack -> stack.is(Fluids.LAVA));
        assertTrue(transfer(sources, destination, new ArrayList<>()));
        assertTrue(destination.getFluid().is(Fluids.LAVA));
        assertEquals(1_000, water.getFluidAmount());
        destination.drain(1_000, FluidTanks.Action.EXECUTE);
        lava.fill(new FluidStack(Fluids.LAVA, 1_000), FluidTanks.Action.EXECUTE);
        assertTrue(PumpTransferService.transfer(sources, destination, 1_000, 1,
                stack -> stack.is(Fluids.LAVA), ignored -> {}, false));
    }

    @Test
    void wholeBucketSelectionCanCombineLaterFluidEvenWhenEachSourceHasLessThanABucket() {
        TestTank networkLava = new TestTank(1_000);
        networkLava.fill(new FluidStack(Fluids.LAVA, 300), FluidTanks.Action.EXECUTE);
        TestTank backpackLava = new TestTank(1_000);
        backpackLava.fill(new FluidStack(Fluids.LAVA, 700), FluidTanks.Action.EXECUTE);
        var network = new PumpStorageRouter(tank(1_000, 100), networkLava, true);
        var sources = new PumpStorageRouter(network, backpackLava, true);
        var candidates = PumpTransferService.candidates(sources, 1_000, stack -> stack.getAmount() == 1_000);
        assertEquals(1, candidates.size());
        assertTrue(candidates.getFirst().is(Fluids.LAVA));
        assertEquals(1_000, candidates.getFirst().getAmount());
        assertEquals(300, networkLava.getFluidAmount());
        assertEquals(700, backpackLava.getFluidAmount());
    }

    @Test
    void wholeWorldBucketIsNotRemovedWhenCombinedDestinationHasInsufficientSpace() {
        TestTank source = tank(1_000, 1_000);
        var storage = new PumpStorageRouter(tank(400, 0), tank(500, 0), true);
        assertFalse(PumpTransferService.transfer(source, storage, 1_000, 1_000,
                stack -> true, ignored -> fail("Must not reserve or extract a partial world bucket"), true));
        assertEquals(1_000, source.getFluidAmount());
        assertTrue(PumpTransferService.transfer(source,
                new PumpStorageRouter(tank(400, 0), tank(600, 0), true), 1_000, 1_000,
                stack -> true, ignored -> {}, true));
        assertEquals(0, source.getFluidAmount());
    }

    @Test
    void destinationChangesAfterSimulationAndRemainderReturnsToSource() {
        TestTank source = tank(1_000, 1_000);
        TestTank destination = new TestTank(1_000) {
            @Override public int fill(FluidStack resource, Action action) {
                return super.fill(resource.copyWithAmount(action.simulate() ? resource.getAmount() : 300), action);
            }
        };
        List<FluidStack> persisted = new ArrayList<>();
        assertTrue(transfer(source, destination, persisted));
        assertEquals(300, destination.getFluidAmount());
        assertEquals(700, source.getFluidAmount());
        assertEquals(1_000, persisted.getFirst().getAmount());
        assertEquals(700, persisted.get(1).getAmount());
        assertTrue(persisted.getLast().isEmpty());
    }

    @Test
    void nonReturnableRemainderStaysReservedAndStopsAfterOneInteraction() {
        TestTank source = tank(1_000, 1_000);
        TestTank destination = new TestTank(1_000) {
            @Override public int fill(FluidStack resource, Action action) {
                return action.simulate() ? resource.getAmount() : 0;
            }
        };
        AtomicReference<FluidStack> pending = new AtomicReference<>(FluidStack.EMPTY);
        assertTrue(PumpTransferService.transfer(source, destination, 1_000, 1,
                stack -> true, pending::set, false));
        assertEquals(0, source.getFluidAmount());
        assertEquals(0, destination.getFluidAmount());
        assertEquals(1_000, pending.get().getAmount());
    }

    @Test
    void componentsRemainDistinctAndArePreservedByRouting() {
        FluidStack named = water(600);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Special water"));
        TestTank first = tank(1_000, 400);
        TestTank second = new TestTank(1_000);
        second.fill(named, FluidTanks.Action.EXECUTE);
        var router = new PumpStorageRouter(first, second, true);
        FluidStack plain = router.drain(water(1_000), FluidTanks.Action.EXECUTE);
        assertEquals(400, plain.getAmount());
        assertEquals(600, second.getFluidAmount());
        FluidStack extracted = router.drain(named, FluidTanks.Action.EXECUTE);
        assertTrue(FluidStack.isSameFluidSameComponents(named, extracted));
        assertEquals(600, extracted.getAmount());
    }

    @Test
    void drainOnlyCapabilitiesWorkWithoutTankEnumeration() {
        TestTank actual = tank(1_000, 1_000);
        TestTank drainOnly = new TestTank(1_000) {
            @Override public int getTanks() { return 0; }
            @Override public FluidStack drain(int amount, Action action) { return actual.drain(amount, action); }
            @Override public FluidStack drain(FluidStack resource, Action action) {
                return actual.drain(resource, action);
            }
        };
        TestTank destination = tank(1_000, 0);
        assertTrue(transfer(drainOnly, destination, new ArrayList<>()));
        assertEquals(1_000, destination.getFluidAmount());
    }

    @Test
    void emptyOrRejectedStorageNeverExtractsOrPersists() {
        TestTank source = tank(1_000, 1_000);
        assertFalse(PumpTransferService.transfer(source, tank(0, 0), 1_000, 1,
                stack -> true, ignored -> fail("No extraction expected"), true));
        assertEquals(1_000, source.getFluidAmount());
    }

    private static boolean transfer(FluidTanks source, FluidTanks destination, List<FluidStack> persisted) {
        return PumpTransferService.transfer(source, destination, 1_000, 1,
                stack -> true, stack -> persisted.add(stack.copy()), true);
    }

    private static TestTank tank(int capacity, int amount) {
        TestTank tank = new TestTank(capacity);
        if (amount > 0) tank.fill(water(amount), FluidTanks.Action.EXECUTE);
        return tank;
    }

    private static FluidStack water(int amount) { return new FluidStack(Fluids.WATER, amount); }
}
