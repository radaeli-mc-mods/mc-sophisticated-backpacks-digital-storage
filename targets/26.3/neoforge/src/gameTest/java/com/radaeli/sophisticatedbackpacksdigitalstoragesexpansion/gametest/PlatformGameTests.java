package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.gametest;

import java.util.List;
import java.util.Map;

import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper;
import net.p3pp3rf1y.sophisticatedcore.upgrades.ITickableUpgrade;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.ModItems;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.SophisticatedBackpacksDigitalStoragesExpansion;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.*;

/** What holds in every profile of this target, including the backends that have no 26.3 release. */
final class PlatformGameTests {
    private static final List<String> UNRELEASED = List.of("refinedstorage", "scc");

    private PlatformGameTests() {
    }

    /** An item linked to a missing backend keeps the link, says why, and neither moves nor loses anything (P02). */
    static void absentBackends(GameTestHelper helper) {
        ServerPlayer player = TerminalHarness.player(helper, new Vec3(2.5, 1.5, 3.5));
        var source = SourceLocation.carriedBy(player);
        for (String backend : UNRELEASED) {
            var endpoint = new StorageEndpoint(backend, helper.getLevel().dimension(), helper.absolutePos(new net.minecraft.core.BlockPos(2, 1, 2)));
            for (var operation : StorageOperation.values()) helper.assertTrue(StorageAdapterRegistry.connect(player, endpoint, source, operation).status()
                    == StorageConnection.Status.BACKEND_MISSING, backend + " items did not report a missing backend");
            for (var access : FluidStorageAccess.values()) helper.assertTrue(FluidStorageAdapterRegistry.connect(player, endpoint, source, access).status()
                    == FluidStorageConnection.Status.BACKEND_MISSING, backend + " fluids did not report a missing backend");
            helper.assertTrue(EnergyStorageAdapterRegistry.connect(player, endpoint, source).status()
                    == EnergyStorageConnection.Status.BACKEND_MISSING, backend + " energy did not report a missing backend");
            for (var holder : ModItems.ITEMS.getEntries()) {
                var bag = new ItemStack(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.NETHERITE_BACKPACK.get());
                player.getInventory().setItem(0, bag);
                var storage = BackpackWrapper.fromStack(bag);
                storage.onInit(player.level());
                var upgrade = new ItemStack(holder.get());
                EndpointBinding.write(upgrade, endpoint);
                storage.getUpgradeHandler().set(0, ItemResource.of(upgrade), 1);
                var local = LocalItemAccess.of(storage.getInventoryForUpgradeProcessing());
                local.insertItem(new ItemStack(Items.STONE, 7), false);
                var wrapper = storage.getUpgradeHandler().getSlotWrappers().get(0);
                if (wrapper instanceof ITickableUpgrade tickable) tickable.tick(player, player.level(), player.blockPosition());
                helper.assertTrue(EndpointBinding.read(wrapper.getUpgradeStack()).filter(endpoint::equals).isPresent(),
                        holder.getId() + " lost its link to " + backend);
                helper.assertTrue(local.getStackInSlot(0).is(Items.STONE) && local.getStackInSlot(0).getCount() == 7,
                        holder.getId() + " moved items without a backend");
            }
        }
        helper.succeed();
    }

    /** Every upgrade is craftable; a backpack variant only exists for a loaded mod. */
    static void variantRecipes(GameTestHelper helper) {
        var recipes = helper.getLevel().getServer().getRecipeManager();
        java.util.function.Predicate<String> present = path -> recipes.byKey(ResourceKey.create(Registries.RECIPE,
                Identifier.fromNamespaceAndPath(SophisticatedBackpacksDigitalStoragesExpansion.MOD_ID, path))).isPresent();
        for (var holder : ModItems.ITEMS.getEntries()) helper.assertTrue(present.test(holder.getId().getPath()), "Missing recipe: " + holder.getId());
        helper.assertTrue(present.test("unlink_upgrade"), "Missing unlink recipe");
        Map.of("ae2", "ae2", "toms", "toms_storage", "id", "integrateddynamics", "rs", "refinedstorage", "scc", "scc").forEach((variant, mod) ->
                helper.assertTrue(present.test("backpack_variant_" + variant) == ModList.get().isLoaded(mod), "Unexpected variant recipe state: " + variant));
        helper.succeed();
    }
}
