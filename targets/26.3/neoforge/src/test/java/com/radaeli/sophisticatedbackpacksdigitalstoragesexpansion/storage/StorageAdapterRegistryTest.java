package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import java.util.Set;

import net.neoforged.fml.ModList;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StorageAdapterRegistryTest extends MinecraftStorageTest {
    @Test
    void onlyTheRequestedOptionalAdaptersAreLoaded() {
        assertTrue(ModList.get().isLoaded("sophisticatedcore"));
        assertTrue(ModList.get().isLoaded("sophisticatedbackpacks"));
        Set<String> expected = switch (System.getProperty("digitalstorage.backendProfile", "none")) {
            case "none", "dynamics" -> Set.of(); case "integrated", "terminals", "full" -> Set.of("integrateddynamics"); case "ae2" -> Set.of("ae2");
            case "toms" -> Set.of("toms_storage");
            case "all" -> Set.of("ae2", "toms_storage", "integrateddynamics");
            default -> throw new IllegalArgumentException("Unknown backend profile");
        };
        for (String backend : Set.of("ae2", "toms_storage", "integrateddynamics")) {
            assertEquals(expected.contains(backend) || (backend.equals("integrateddynamics") && System.getProperty("digitalstorage.backendProfile").equals("dynamics")), ModList.get().isLoaded(backend), backend);
        }
        assertEquals(expected.contains("ae2"), ModList.get().isLoaded("guideme"), "GuideME must follow the AE2 profile");
        assertEquals(expected, StorageAdapterRegistry.installedBackendIds());
        assertThrows(UnsupportedOperationException.class, () -> StorageAdapterRegistry.installedBackendIds().add("ae2"));
    }

    @Test
    void backendsWithoutA263ReleaseStayUnregisteredButTheirLinksStayReadable() {
        for (String absent : Set.of("refinedstorage", "scc")) {
            assertFalse(StorageAdapterRegistry.installedBackendIds().contains(absent), absent);
            var endpoint = new StorageEndpoint(absent, net.minecraft.world.level.Level.OVERWORLD, new net.minecraft.core.BlockPos(1, 64, 2));
            var upgrade = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.PAPER);
            EndpointBinding.write(upgrade, endpoint);
            assertEquals(java.util.Optional.of(endpoint),
                    EndpointBinding.read(upgrade.copy()), absent);
        }
    }

    @Test
    void connectionResultsCannotClaimConnectivityWithoutATarget() {
        assertThrows(IllegalArgumentException.class,
                () -> StorageConnection.unavailable(StorageConnection.Status.CONNECTED));
        StorageConnection missing = StorageConnection.unavailable(StorageConnection.Status.BACKEND_MISSING);
        assertTrue(missing.target().isEmpty());
        assertEquals(StorageConnection.Status.BACKEND_MISSING, missing.status());
    }
}
