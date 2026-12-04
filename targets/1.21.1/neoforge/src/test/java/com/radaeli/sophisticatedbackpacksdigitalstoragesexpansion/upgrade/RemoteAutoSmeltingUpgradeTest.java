package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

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
import net.neoforged.fml.config.ConfigTracker;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.p3pp3rf1y.sophisticatedbackpacks.Config;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.IBackpackWrapper;
import net.p3pp3rf1y.sophisticatedcore.init.ModCoreDataComponents;
import net.p3pp3rf1y.sophisticatedcore.upgrades.cooking.AutoCookingUpgradeWrapper;
import net.p3pp3rf1y.sophisticatedcore.upgrades.cooking.CookingLogic;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.ModItems;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.SophisticatedBackpacksDigitalStoragesExpansion;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.EndpointBinding;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.SourceLocation;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageEndpoint;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageTarget;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageTransferGuard;

import static org.junit.jupiter.api.Assertions.*;

class RemoteAutoSmeltingUpgradeTest {
    private static final RegistryAccess REGISTRIES;
    private static boolean loadedTestConfig;

    static {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        REGISTRIES = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    }

    @BeforeAll
    static void loadConfig() {
        if (!Config.SERVER_SPEC.isLoaded()) {
            ConfigTracker.INSTANCE.loadDefaultServerConfigs();
            loadedTestConfig = true;
        }
    }

    @AfterAll
    static void unloadTestConfig() {
        if (loadedTestConfig) {
            ConfigTracker.INSTANCE.unloadConfigs(ModConfig.Type.SERVER);
        }
    }

    private static IBackpackWrapper backpack() {
        ItemStack backpack = new ItemStack(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.NETHERITE_BACKPACK.get());
        backpack.set(ModCoreDataComponents.STORAGE_UUID, UUID.randomUUID());
        var wrapper = BackpackWrapper.fromStack(backpack);
        wrapper.setSlotNumbers(27, 4);
        return wrapper;
    }

    private static RemoteAutoSmeltingUpgradeWrapper upgrade(IBackpackWrapper storage) {
        return new RemoteAutoSmeltingUpgradeWrapper(storage,
                new ItemStack(ModItems.REMOTE_AUTO_SMELTING_UPGRADE.get()), ignored -> {});
    }

    private static void setOutput(RemoteAutoSmeltingUpgradeWrapper wrapper, ItemStack stack) {
        wrapper.getCookingLogic().getCookingInventory().setStackInSlot(CookingLogic.COOK_OUTPUT_SLOT, stack);
    }

    private static int count(IBackpackWrapper storage, net.minecraft.world.item.Item item) {
        var inventory = storage.getInventoryForUpgradeProcessing();
        int total = 0;
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            if (inventory.getStackInSlot(slot).is(item)) total += inventory.getStackInSlot(slot).getCount();
        }
        return total;
    }

    private static RemoteAutoSmeltingService.Remote remote(FakeNetwork network) {
        return new RemoteAutoSmeltingService.Remote(null, operation -> Optional.of(network));
    }

    @Test
    void packagedRecipeKeepsNativeSlotsAndSettings() throws Exception {
        String path = "/data/" + SophisticatedBackpacksDigitalStoragesExpansion.MOD_ID + "/recipe/remote_auto_smelting_upgrade.json";
        CraftingRecipe recipe;
        try (var input = getClass().getResourceAsStream(path);
                var reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
            recipe = (CraftingRecipe) Recipe.CODEC
                    .parse(RegistryOps.create(JsonOps.INSTANCE, REGISTRIES), JsonParser.parseReader(reader)).getOrThrow();
        }
        ItemStack original = new ItemStack(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.AUTO_SMELTING_UPGRADE.get());
        original.set(DataComponents.CUSTOM_NAME, Component.literal("Field furnace"));
        var nativeWrapper = new AutoCookingUpgradeWrapper.AutoSmeltingUpgradeWrapper(backpack(), original, ignored -> {});
        nativeWrapper.getCookingLogic().getCookingInventory()
                .setStackInSlot(CookingLogic.COOK_OUTPUT_SLOT, new ItemStack(Items.IRON_INGOT, 5));
        nativeWrapper.getFuelFilterLogic().getFilterHandler().setStackInSlot(0, new ItemStack(Items.COAL));

        CraftingInput input = CraftingInput.of(3, 3, List.of(
                new ItemStack(Items.ENDER_PEARL), new ItemStack(Items.DIAMOND), new ItemStack(Items.ENDER_PEARL),
                new ItemStack(Items.DIAMOND), original, new ItemStack(Items.DIAMOND),
                new ItemStack(Items.REDSTONE), ItemStack.EMPTY, new ItemStack(Items.REDSTONE)));
        assertTrue(recipe.matches(input, null));
        ItemStack result = recipe.assemble(input, REGISTRIES);
        assertTrue(result.is(ModItems.REMOTE_AUTO_SMELTING_UPGRADE.get()));
        assertEquals(original.getHoverName(), result.getHoverName());

        var converted = new RemoteAutoSmeltingUpgradeWrapper(backpack(), result, ignored -> {});
        assertEquals(5, converted.getCookingLogic().getCookOutput().getCount());
        assertTrue(converted.getFuelFilterLogic().getFilterHandler().getStackInSlot(0).is(Items.COAL));
        assertEquals(SourcePriority.NETWORK_FIRST, converted.getSourcePriority());
        assertEquals(8, converted.getFuelBatch());
    }

    @Test
    void conflictsInBothDirectionsWithNativeSmeltingUpgrades() {
        for (var nativeItem : List.of(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.SMELTING_UPGRADE.get(),
                net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.AUTO_SMELTING_UPGRADE.get())) {
            var storage = backpack();
            storage.getUpgradeHandler().setStackInSlot(0, new ItemStack(nativeItem));
            assertFalse(storage.getUpgradeHandler().isItemValid(1,
                    new ItemStack(ModItems.REMOTE_AUTO_SMELTING_UPGRADE.get())));

            var reverse = backpack();
            reverse.getUpgradeHandler().setStackInSlot(0, new ItemStack(ModItems.REMOTE_AUTO_SMELTING_UPGRADE.get()));
            assertFalse(reverse.getUpgradeHandler().isItemValid(1, new ItemStack(nativeItem)));
        }
    }

    @Test
    void settingsSurviveCopies() {
        var storage = backpack();
        var wrapper = upgrade(storage);
        wrapper.setFuelBatch(32);
        wrapper.setSourcePriority(SourcePriority.BACKPACK_FIRST);
        wrapper.setEndpoint(new StorageEndpoint("ae2", Level.OVERWORLD, BlockPos.ZERO));

        var copy = new RemoteAutoSmeltingUpgradeWrapper(storage, wrapper.getUpgradeStack().copy(), ignored -> {});
        assertEquals(32, copy.getFuelBatch());
        assertEquals(SourcePriority.BACKPACK_FIRST, copy.getSourcePriority());
        assertTrue(copy.getEndpoint().isPresent());
        assertTrue(EndpointBinding.hasBinding(copy.getUpgradeStack()));
    }

    @Test
    void outputGoesToNetworkFirstAndOnlyTheRealRemainderToTheBackpack() {
        var storage = backpack();
        var wrapper = upgrade(storage);
        var network = new FakeNetwork(storage, 3);
        setOutput(wrapper, new ItemStack(Items.IRON_INGOT, 10));

        RemoteAutoSmeltingService.drainOutput(wrapper, 100, REGISTRIES, remote(network));

        assertEquals(3, network.stored(Items.IRON_INGOT));
        assertEquals(7, count(storage, Items.IRON_INGOT));
        assertTrue(wrapper.getCookingLogic().getCookOutput().isEmpty());
        assertFalse(wrapper.hasPendingDelivery());
        assertTrue(network.insertionWasGuarded);
    }

    @Test
    void fullNetworkLeavesTheOutputForTheNativeBackpackPush() {
        var storage = backpack();
        var wrapper = upgrade(storage);
        var network = new FakeNetwork(storage, 0);
        setOutput(wrapper, new ItemStack(Items.IRON_INGOT, 4));

        RemoteAutoSmeltingService.drainOutput(wrapper, 100, REGISTRIES, remote(network));

        assertEquals(4, wrapper.getCookingLogic().getCookOutput().getCount());
        assertEquals(0, count(storage, Items.IRON_INGOT));
        assertFalse(wrapper.hasPendingDelivery());
    }

    @Test
    void backpackPriorityDoesNotTouchTheNetworkWhileTheBackpackTakesEverything() {
        var storage = backpack();
        var wrapper = upgrade(storage);
        wrapper.setSourcePriority(SourcePriority.BACKPACK_FIRST);
        var network = new FakeNetwork(storage, 64);
        setOutput(wrapper, new ItemStack(Items.IRON_INGOT, 4));

        RemoteAutoSmeltingService.drainOutput(wrapper, 100, REGISTRIES, remote(network));

        assertEquals(0, network.stored(Items.IRON_INGOT));
        assertEquals(4, wrapper.getCookingLogic().getCookOutput().getCount());
    }

    @Test
    void emptyBucketReturnsToTheNetworkAndStaysWhenNothingAcceptsIt() {
        var storage = backpack();
        var wrapper = upgrade(storage);
        var inventory = wrapper.getCookingLogic().getCookingInventory();
        inventory.setStackInSlotWithoutValidation(CookingLogic.FUEL_SLOT, new ItemStack(Items.BUCKET));
        var network = new FakeNetwork(storage, 64);

        RemoteAutoSmeltingService.returnFuelContainer(wrapper, 100, REGISTRIES, remote(network));

        assertEquals(1, network.stored(Items.BUCKET));
        assertTrue(wrapper.getCookingLogic().getFuel().isEmpty());

        var internal = storage.getInventoryForUpgradeProcessing();
        for (int slot = 0; slot < internal.getSlots(); slot++) {
            internal.insertItem(slot, new ItemStack(Items.STICK, 64), false);
        }
        inventory.setStackInSlotWithoutValidation(CookingLogic.FUEL_SLOT, new ItemStack(Items.BUCKET));
        RemoteAutoSmeltingService.returnFuelContainer(wrapper, 500, REGISTRIES, remote(new FakeNetwork(storage, 0)));

        assertTrue(wrapper.getCookingLogic().getFuel().is(Items.BUCKET));
        assertFalse(wrapper.hasPendingDelivery());
    }

    @Test
    void uncertainDeliveryIsQuarantinedAndBlocksRelinking() {
        var storage = backpack();
        var wrapper = upgrade(storage);
        var network = new FakeNetwork(storage, 64);
        network.fail = true;
        setOutput(wrapper, new ItemStack(Items.IRON_INGOT, 4));

        RemoteAutoSmeltingService.drainOutput(wrapper, 100, REGISTRIES, remote(network));

        assertTrue(wrapper.getCookingLogic().getCookOutput().isEmpty());
        assertEquals(0, count(storage, Items.IRON_INGOT));
        var journal = wrapper.deliveryJournal(REGISTRIES);
        assertTrue(journal.uncertain());
        assertEquals(4, journal.pending().getCount());
        assertFalse(((RemoteAutoSmeltingUpgradeItem) wrapper.getUpgradeStack().getItem())
                .canChangeBinding(wrapper.getUpgradeStack()));
    }

    private static final class FakeNetwork implements StorageTarget {
        private final IBackpackWrapper source;
        private final int capacity;
        private final List<ItemStack> contents = new ArrayList<>();
        private boolean fail;
        private boolean insertionWasGuarded;

        private FakeNetwork(IBackpackWrapper source, int capacity) {
            this.source = source;
            this.capacity = capacity;
        }

        private int stored(net.minecraft.world.item.Item item) {
            return contents.stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
        }

        @Override public StorageEndpoint endpoint() { return new StorageEndpoint("ae2", Level.OVERWORLD, BlockPos.ZERO); }
        @Override public boolean isReachable(ServerPlayer player, SourceLocation location) { return true; }
        @Override public IItemHandler getAvailableItems(ServerPlayer player) { return new ItemStackHandler(0); }
        @Override public int simulateInsert(ItemStack stack, ServerPlayer player) {
            return Math.min(stack.getCount(), Math.max(0, capacity - contents.stream().mapToInt(ItemStack::getCount).sum()));
        }
        @Override public ItemStack insert(ItemStack stack, ServerPlayer player) {
            insertionWasGuarded = StorageTransferGuard.isExternalInsertionBlocked(source);
            if (fail) throw new IllegalStateException("injected failure");
            int accepted = simulateInsert(stack, player);
            if (accepted > 0) contents.add(stack.copyWithCount(accepted));
            return stack.copyWithCount(stack.getCount() - accepted);
        }
    }
}
