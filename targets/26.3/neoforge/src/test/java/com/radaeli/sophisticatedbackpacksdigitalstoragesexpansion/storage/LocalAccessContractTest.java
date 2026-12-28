package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.testsupport.TestSlots;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.testsupport.TestTank;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The immediate contracts that replaced the handler interfaces NeoForge 26.3 removed (P08). */
class LocalAccessContractTest extends MinecraftStorageTest {
    private static ItemStack named(int count) {
        var stack = new ItemStack(Items.STONE, count);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("contract"));
        return stack;
    }

    @Test
    void simulatedItemTransfersNeverChangeTheContents() {
        var slots = new TestSlots(1);
        assertTrue(slots.insertItem(0, named(40), true).isEmpty());
        assertTrue(slots.getStackInSlot(0).isEmpty());
        slots.insertItem(0, named(40), false);
        assertEquals(10, slots.extractItem(0, 10, true).getCount());
        assertEquals(40, slots.getStackInSlot(0).getCount());
    }

    @Test
    void itemTransfersReportTheExactRemainderAndKeepComponents() {
        var slots = new TestSlots(1);
        var offered = named(40);
        assertTrue(slots.insertItem(0, offered, false).isEmpty());
        var remainder = slots.insertItem(0, offered, false);
        assertEquals(16, remainder.getCount());
        assertTrue(ItemStack.isSameItemSameComponents(offered, remainder));
        assertEquals(40, offered.getCount(), "The caller's stack is not consumed");
        assertEquals(5, slots.insertItem(0, new ItemStack(Items.STONE, 5), false).getCount(), "Different components never merge");
        var taken = slots.extractItem(0, 100, false);
        assertEquals(64, taken.getCount());
        assertTrue(ItemStack.isSameItemSameComponents(offered, taken));
        assertTrue(slots.extractItem(0, 1, false).isEmpty());
    }

    @Test
    void emptyItemRequestsAreIgnored() {
        var slots = new TestSlots(1);
        assertTrue(slots.insertItem(0, ItemStack.EMPTY, false).isEmpty());
        assertTrue(slots.extractItem(0, 0, false).isEmpty());
        assertTrue(slots.extractItem(0, 5, false).isEmpty());
    }

    @Test
    void simulatedFluidTransfersNeverChangeTheContents() {
        var tank = new TestTank(1_000);
        assertEquals(1_000, tank.fill(new FluidStack(Fluids.WATER, 1_500), FluidTanks.Action.SIMULATE));
        assertTrue(tank.getFluid().isEmpty());
        tank.fill(new FluidStack(Fluids.WATER, 700), FluidTanks.Action.EXECUTE);
        assertEquals(300, tank.drain(300, FluidTanks.Action.SIMULATE).getAmount());
        assertEquals(700, tank.getFluidAmount());
    }

    @Test
    void fluidTransfersRespectCapacityIdentityAndComponents() {
        var tank = new TestTank(1_000);
        var tagged = new FluidStack(Fluids.WATER, 800);
        tagged.set(DataComponents.CUSTOM_NAME, Component.literal("contract"));
        assertEquals(800, tank.fill(tagged, FluidTanks.Action.EXECUTE));
        assertEquals(0, tank.fill(new FluidStack(Fluids.WATER, 100), FluidTanks.Action.EXECUTE), "Different components never merge");
        assertEquals(200, tank.fill(tagged, FluidTanks.Action.EXECUTE));
        assertTrue(tank.drain(new FluidStack(Fluids.LAVA, 100), FluidTanks.Action.EXECUTE).isEmpty());
        assertTrue(tank.drain(new FluidStack(Fluids.WATER, 100), FluidTanks.Action.EXECUTE).isEmpty());
        var drained = tank.drain(tagged.copyWithAmount(5_000), FluidTanks.Action.EXECUTE);
        assertEquals(1_000, drained.getAmount());
        assertTrue(FluidStack.isSameFluidSameComponents(tagged, drained));
        assertTrue(tank.drain(1, FluidTanks.Action.EXECUTE).isEmpty());
    }

    @Test
    void aHeldContainerIsIsolatedFromTheStackInTheHand() {
        var held = new ItemStack(Items.WATER_BUCKET);
        var container = HeldFluidContainer.of(held).orElseThrow();
        assertEquals(1_000, container.tanks().drain(1_000, FluidTanks.Action.SIMULATE).getAmount());
        assertTrue(container.container().is(Items.WATER_BUCKET), "Simulating must not empty the bucket");
        assertEquals(1_000, container.tanks().drain(1_000, FluidTanks.Action.EXECUTE).getAmount());
        assertTrue(container.container().is(Items.BUCKET));
        assertTrue(held.is(Items.WATER_BUCKET), "Only the caller replaces the original stack");
        assertTrue(HeldFluidContainer.of(new ItemStack(Items.STONE)).isEmpty());
        assertTrue(HeldFluidContainer.of(ItemStack.EMPTY).isEmpty());
    }

    @Test
    void oneUnitOfAStackOfContainersIsFilled() {
        var held = new ItemStack(Items.BUCKET, 16);
        var container = HeldFluidContainer.of(held).orElseThrow();
        assertEquals(1_000, container.tanks().fill(new FluidStack(Fluids.LAVA, 1_000), FluidTanks.Action.EXECUTE));
        assertTrue(container.container().is(Items.LAVA_BUCKET));
        assertEquals(1, container.container().getCount());
        assertEquals(16, held.getCount());
    }
}
