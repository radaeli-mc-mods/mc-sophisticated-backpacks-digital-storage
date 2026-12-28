package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.testsupport.TestTank;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GuardedFluidHandlerTest extends MinecraftStorageTest {
    @Test
    void cachedCapabilityIsBlockedDuringTransferAndResumesAfterwards() {
        UUID id = UUID.randomUUID();
        TestTank internal = new TestTank(2_000);
        internal.fill(new FluidStack(Fluids.WATER, 1_000), FluidTanks.Action.EXECUTE);
        FluidTanks cached = new GuardedFluidHandler(internal, () -> id);
        assertEquals(1_000, cached.getFluidInTank(0).getAmount());
        try (var outer = FluidTransferGuard.blockExternalAccess(id)) {
            try (var nested = FluidTransferGuard.blockExternalAccess(id)) {
                assertEquals(0, cached.getTanks());
                assertEquals(0, cached.getTankCapacity(0));
                assertTrue(cached.getFluidInTank(0).isEmpty());
                for (var action : FluidTanks.Action.values()) {
                    assertEquals(0, cached.fill(new FluidStack(Fluids.WATER, 1_000), action));
                    assertTrue(cached.drain(1_000, action).isEmpty());
                    assertTrue(cached.drain(new FluidStack(Fluids.WATER, 1_000), action).isEmpty());
                }
                // Pump retains authorized internal access to its tank.
                assertEquals(500, internal.drain(500, FluidTanks.Action.EXECUTE).getAmount());
            }
            assertTrue(cached.drain(500, FluidTanks.Action.EXECUTE).isEmpty());
        }
        assertEquals(500, cached.drain(500, FluidTanks.Action.EXECUTE).getAmount());
    }

    @Test
    void cachedViewTracksTheCurrentBackpackContentsAndScopeReleasesOnException() {
        AtomicReference<UUID> id = new AtomicReference<>(UUID.randomUUID());
        TestTank tank = new TestTank(1_000);
        FluidTanks cached = new GuardedFluidHandler(tank, id::get);
        UUID old = id.get();
        assertThrows(IllegalStateException.class, () -> {
            try (var ignored = FluidTransferGuard.blockExternalAccess(old)) {
                assertEquals(0, cached.getTanks());
                id.set(UUID.randomUUID());
                assertEquals(1, cached.getTanks());
                throw new IllegalStateException("Interrupted operation");
            }
        });
        assertFalse(FluidTransferGuard.isBlocked(old));
    }
}
