package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.p3pp3rf1y.sophisticatedcore.init.ModFluids;
import net.p3pp3rf1y.sophisticatedcore.upgrades.cooking.CookingLogic;
import net.p3pp3rf1y.sophisticatedcore.util.RecipeHelper;
import net.p3pp3rf1y.sophisticatedcore.util.XpHelper;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.cooking.RemoteCookingPlanner;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.ItemDelivery;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.ItemDeliveryJournal;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.ItemInsertion;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.LocalItemAccess;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.SourceLocation;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageAdapterRegistry;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageOperation;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageTarget;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageTransferGuard;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StoredItemAmount;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.transfer.CheckpointedDelivery;

/**
 * Remote half of Remote Auto-Smelting: drains finished products and empty fuel containers, and
 * refills the fuel slot. Without a player, link or access it does nothing and Sophisticated's
 * native tick keeps working against the backpack.
 */
final class RemoteAutoSmeltingService {
    private static final int RETRY_TICKS = 60;
    private static final int NO_FUEL_RETRY_TICKS = 100;
    private static final int INPUT_SCAN_TICKS = 10;

    private RemoteAutoSmeltingService() {
    }

    static final class Cooldowns {
        private long output;
        private long container;
        private long fuel;
        private long inputScan;
        private long custody;
    }

    /** The authenticated player and the linked network, resolved anew with the rights each step needs. */
    record Remote(ServerPlayer player, Function<StorageOperation, Optional<StorageTarget>> network) {
        Optional<StorageTarget> connect(StorageOperation operation) {
            return network.apply(operation);
        }
    }

    static void tick(RemoteAutoSmeltingUpgradeWrapper wrapper, Entity entity, Level level, BlockPos pos) {
        ServerPlayer player = RemoteMagnetService.interactingPlayer(entity, level, pos);
        Remote remote = null;
        if (player != null && wrapper.getEndpoint().isPresent()) {
            SourceLocation location = entity == null
                    ? new SourceLocation(level.dimension(), Vec3.atCenterOf(pos))
                    : SourceLocation.carriedBy(player);
            remote = new Remote(player, operation -> StorageAdapterRegistry
                    .connect(player, wrapper.getEndpoint(), location, operation).target());
        }
        run(wrapper, level, remote);
    }

    static void run(RemoteAutoSmeltingUpgradeWrapper wrapper, Level level, Remote remote) {
        ItemDeliveryJournal journal = wrapper.deliveryJournal(level.registryAccess());
        if (journal.hasPending()) {
            // Known remainders settle before any new transfer; uncertain ones stay quarantined.
            if (!journal.uncertain()) recover(wrapper, level.getGameTime(), remote, journal);
            return;
        }
        if (remote == null) {
            return;
        }
        drainOutput(wrapper, level.getGameTime(), level.registryAccess(), remote);
        if (!journal.hasPending()) returnFuelContainer(wrapper, level.getGameTime(), level.registryAccess(), remote);
        if (!journal.hasPending()) refillFuel(wrapper, level, remote);
    }

    private static int networkRoom(RemoteAutoSmeltingUpgradeWrapper wrapper, Remote remote, StorageTarget target,
            ItemStack stack) {
        try (StorageTransferGuard ignored = StorageTransferGuard.blockExternalInsertion(wrapper.getStorageWrapper())) {
            return ItemInsertion.acceptedCount(stack, target.simulateInsert(stack.copy(), remote.player()));
        }
    }

    private static int backpackRoom(RemoteAutoSmeltingUpgradeWrapper wrapper, ItemStack stack) {
        return stack.getCount() - backpack(wrapper).insertItem(stack.copy(), true).getCount();
    }

    private static LocalItemAccess backpack(RemoteAutoSmeltingUpgradeWrapper wrapper) {
        return LocalItemAccess.of(wrapper.getStorageWrapper().getInventoryForUpgradeProcessing());
    }

    private static LocalItemAccess cookingSlots(CookingLogic<?> logic) {
        return LocalItemAccess.of(logic.getCookingInventory());
    }

    private static CheckpointedDelivery.Step<ItemStack> networkStep(RemoteAutoSmeltingUpgradeWrapper wrapper,
            Remote remote, StorageTarget target) {
        return ItemDelivery.step("smelting.network", stack -> {
            try (StorageTransferGuard ignored = StorageTransferGuard.blockExternalInsertion(wrapper.getStorageWrapper())) {
                return target.insert(stack, remote.player());
            }
        });
    }

    private static CheckpointedDelivery.Step<ItemStack> backpackStep(RemoteAutoSmeltingUpgradeWrapper wrapper) {
        return ItemDelivery.step("smelting.backpack", stack -> backpack(wrapper).insertItem(stack, false));
    }

    private static CheckpointedDelivery.Step<ItemStack> playerStep(ServerPlayer player) {
        return ItemDelivery.step("smelting.player", stack -> {
            player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
            return ItemStack.EMPTY;
        });
    }

    private static boolean settle(ItemStack taken, List<CheckpointedDelivery.Step<ItemStack>> steps,
            ItemDeliveryJournal journal) {
        var result = ItemDelivery.deliver(taken, steps, journal);
        if (!result.uncertain() && result.remainder().isEmpty()) {
            journal.clear();
            return true;
        }
        return false;
    }

    static void drainOutput(RemoteAutoSmeltingUpgradeWrapper wrapper, long time, HolderLookup.Provider registries,
            Remote remote) {
        CookingLogic<?> logic = wrapper.getCookingLogic();
        ItemStack output = logic.getCookOutput().copy();
        if (output.isEmpty() || time < wrapper.cooldowns.output) {
            return;
        }
        boolean networkFirst = wrapper.getSourcePriority() == SourcePriority.NETWORK_FIRST;
        if (!networkFirst && backpackRoom(wrapper, output) >= output.getCount()) {
            return; // The native push handles a backpack that takes everything.
        }
        Optional<StorageTarget> target = remote.connect(StorageOperation.INSERT);
        if (target.isEmpty() || networkRoom(wrapper, remote, target.get(), output) <= 0) {
            wrapper.cooldowns.output = time + RETRY_TICKS;
            return;
        }
        ItemStack taken = cookingSlots(logic).extractItem(CookingLogic.COOK_OUTPUT_SLOT, output.getCount(), false);
        if (taken.isEmpty()) {
            return;
        }
        var steps = new ArrayList<CheckpointedDelivery.Step<ItemStack>>();
        steps.add(networkFirst ? networkStep(wrapper, remote, target.get()) : backpackStep(wrapper));
        steps.add(networkFirst ? backpackStep(wrapper) : networkStep(wrapper, remote, target.get()));
        steps.add(ItemDelivery.step("smelting.output_slot",
                stack -> cookingSlots(logic).insertItem(CookingLogic.COOK_OUTPUT_SLOT, stack, false)));
        settle(taken, steps, wrapper.deliveryJournal(registries));
        int left = logic.getCookOutput().getCount();
        if (left < taken.getCount()) {
            pushExperienceToTanks(wrapper);
        }
        if (left > 0) {
            wrapper.cooldowns.output = time + RETRY_TICKS;
        }
    }

    /** Mirrors the native auto-cooking behaviour that accompanies every automatic output push. */
    private static void pushExperienceToTanks(RemoteAutoSmeltingUpgradeWrapper wrapper) {
        wrapper.getStorageWrapper().getFluidHandler().ifPresent(handler -> {
            CookingLogic<?> logic = wrapper.getCookingLogic();
            float experience = logic.getStoredExperience();
            FluidResource fluid = FluidResource.of(ModFluids.XP_STILL.get());
            for (int tank = 0; tank < handler.size() && experience > 0; tank++) {
                try (Transaction transaction = Transaction.openRoot()) {
                    int inserted = handler.insert(fluid, XpHelper.experienceToLiquid(experience), transaction);
                    if (inserted > 0) {
                        transaction.commit();
                        float stored = XpHelper.liquidToExperience(inserted);
                        logic.drainStoredExperience(stored);
                        experience -= stored;
                    }
                }
            }
        });
    }

    /** Empty containers left in the fuel slot go to the network, then the backpack, otherwise stay. */
    static void returnFuelContainer(RemoteAutoSmeltingUpgradeWrapper wrapper, long time, HolderLookup.Provider registries,
            Remote remote) {
        CookingLogic<?> logic = wrapper.getCookingLogic();
        ItemStack fuel = logic.getFuel().copy();
        if (fuel.isEmpty() || RemoteAutoSmeltingUpgradeWrapper.isFuel(fuel) || time < wrapper.cooldowns.container) {
            return;
        }
        Optional<StorageTarget> target = remote.connect(StorageOperation.INSERT);
        if (target.isEmpty()
                || networkRoom(wrapper, remote, target.get(), fuel) <= 0 && backpackRoom(wrapper, fuel) <= 0) {
            wrapper.cooldowns.container = time + RETRY_TICKS;
            return;
        }
        ItemStack taken = cookingSlots(logic).extractItem(CookingLogic.FUEL_SLOT, fuel.getCount(), false);
        if (taken.isEmpty()) {
            return;
        }
        settle(taken, List.of(networkStep(wrapper, remote, target.get()), backpackStep(wrapper),
                ItemDelivery.step("smelting.fuel_slot", stack -> {
                    if (!logic.getFuel().isEmpty()) return stack;
                    // Empty containers are not valid fuel; restore them as native burning leaves them.
                    logic.getCookingInventory().setStackInSlotWithoutValidation(CookingLogic.FUEL_SLOT, stack.copy());
                    return ItemStack.EMPTY;
                })), wrapper.deliveryJournal(registries));
        if (!logic.getFuel().isEmpty()) {
            wrapper.cooldowns.container = time + RETRY_TICKS;
        }
    }

    private static void refillFuel(RemoteAutoSmeltingUpgradeWrapper wrapper, Level level, Remote remote) {
        long time = level.getGameTime();
        if (!wrapper.getCookingLogic().getFuel().isEmpty() || time < wrapper.cooldowns.fuel) {
            return;
        }
        boolean networkFirst = wrapper.getSourcePriority() == SourcePriority.NETWORK_FIRST;
        if (!hasSmeltableWork(wrapper, level, networkFirst)) {
            return;
        }
        boolean localFuel = !networkFirst && backpackContains(wrapper, wrapper::isApprovedFuel);
        if (!RemoteCookingPlanner.shouldPullRemoteFuel(true, true, networkFirst, localFuel)) {
            return;
        }
        Optional<StorageTarget> target = remote.connect(StorageOperation.EXTRACT);
        if (target.isEmpty() || !pullFuel(wrapper, level, remote, target.get())) {
            wrapper.cooldowns.fuel = time + NO_FUEL_RETRY_TICKS;
        }
    }

    /**
     * Fuel is only wanted for a product that can actually be made. Network priority also looks at the
     * backpack input the native tick is about to move, so local fuel does not win the first refill.
     */
    private static boolean hasSmeltableWork(RemoteAutoSmeltingUpgradeWrapper wrapper, Level level, boolean networkFirst) {
        CookingLogic<?> logic = wrapper.getCookingLogic();
        ItemStack input = logic.getCookInput();
        if (!input.isEmpty()) {
            return outputFits(logic, input);
        }
        long time = level.getGameTime();
        if (!networkFirst || time < wrapper.cooldowns.inputScan) {
            return false;
        }
        boolean found = backpackContains(wrapper,
                stack -> wrapper.isSmeltableInput(stack) && outputFits(logic, stack));
        if (!found) wrapper.cooldowns.inputScan = time + INPUT_SCAN_TICKS;
        return found;
    }

    private static boolean outputFits(CookingLogic<?> logic, ItemStack input) {
        return RecipeHelper.getCookingRecipe(input, RecipeType.SMELTING).map(recipe -> {
            ItemStack result = recipe.value().assemble(new SingleRecipeInput(input));
            ItemStack output = logic.getCookOutput();
            return output.isEmpty() || ItemStack.isSameItemSameComponents(output, result)
                    && output.getCount() + result.getCount() <= output.getMaxStackSize();
        }).orElse(false);
    }

    private static boolean backpackContains(RemoteAutoSmeltingUpgradeWrapper wrapper, Predicate<ItemStack> matches) {
        LocalItemAccess inventory = backpack(wrapper);
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (!stack.isEmpty() && matches.test(stack)) return true;
        }
        return false;
    }

    private static boolean hasFuelFilter(RemoteAutoSmeltingUpgradeWrapper wrapper) {
        var filters = wrapper.getFuelFilterLogic().getFilterHandler();
        for (int slot = 0; slot < filters.size(); slot++) {
            if (!filters.getStackInSlot(slot).isEmpty()) return true;
        }
        return false;
    }

    private static boolean pullFuel(RemoteAutoSmeltingUpgradeWrapper wrapper, Level level, Remote remote,
            StorageTarget target) {
        Predicate<ItemStack> eligible = wrapper::isApprovedFuel;
        if (!hasFuelFilter(wrapper)) {
            // Unfiltered pulls never burn tools or anything carrying its own data from the network.
            eligible = eligible.and(stack -> !stack.isDamageableItem() && stack.getComponentsPatch().isEmpty());
        }
        try (StorageTransferGuard ignored = StorageTransferGuard.blockExternalExtraction(wrapper.getStorageWrapper())) {
            // Directed queries keep the common case from enumerating the whole network.
            for (Item preferred : List.of(Items.COAL, Items.CHARCOAL)) {
                if (extractFuel(wrapper, level, remote, target, query(target, remote, eligible, Optional.of(preferred)))) {
                    return true;
                }
            }
            return extractFuel(wrapper, level, remote, target, query(target, remote, eligible, Optional.empty()));
        }
    }

    private static List<StoredItemAmount> query(StorageTarget target, Remote remote, Predicate<ItemStack> eligible,
            Optional<Item> item) {
        List<StoredItemAmount> found = new ArrayList<>(
                target.queryItems(remote.player(), eligible, item, Integer.MAX_VALUE));
        found.sort(Comparator.<StoredItemAmount, RemoteCookingPlanner.FuelPreference>comparing(
                        amount -> preference(amount.exemplar()))
                .thenComparing(amount -> BuiltInRegistries.ITEM.getKey(amount.exemplar().getItem()).toString()));
        return found;
    }

    static RemoteCookingPlanner.FuelPreference preference(ItemStack stack) {
        return RemoteCookingPlanner.preference(stack.is(Items.COAL), stack.is(Items.CHARCOAL), stack.is(ItemTags.COALS),
                BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath());
    }

    private static boolean extractFuel(RemoteAutoSmeltingUpgradeWrapper wrapper, Level level, Remote remote,
            StorageTarget target, List<StoredItemAmount> candidates) {
        CookingLogic<?> logic = wrapper.getCookingLogic();
        for (StoredItemAmount candidate : candidates) {
            ItemStack identity = candidate.exemplar();
            int request = RemoteCookingPlanner.fuelRequest(wrapper.getFuelBatch(), identity.getMaxStackSize(),
                    candidate.amount());
            if (request <= 0) continue;
            int available = Math.min(request, target.simulateExtract(identity, request, remote.player()));
            if (available <= 0) continue;
            ItemStack extracted = target.extract(identity, available, remote.player());
            if (extracted.isEmpty()) continue;
            boolean expected = ItemStack.isSameItemSameComponents(identity, extracted);
            var steps = new ArrayList<CheckpointedDelivery.Step<ItemStack>>();
            if (expected) {
                steps.add(ItemDelivery.step("smelting.fuel_slot",
                        stack -> cookingSlots(logic).insertItem(CookingLogic.FUEL_SLOT, stack, false)));
            }
            remote.connect(StorageOperation.INSERT)
                    .ifPresent(insertion -> steps.add(networkStep(wrapper, remote, insertion)));
            steps.add(backpackStep(wrapper));
            steps.add(playerStep(remote.player()));
            settle(extracted, steps, wrapper.deliveryJournal(level.registryAccess()));
            return expected;
        }
        return false;
    }

    private static void recover(RemoteAutoSmeltingUpgradeWrapper wrapper, long time, Remote remote,
            ItemDeliveryJournal journal) {
        if (time < wrapper.cooldowns.custody) {
            return;
        }
        var steps = new ArrayList<CheckpointedDelivery.Step<ItemStack>>();
        if (remote != null) {
            remote.connect(StorageOperation.INSERT)
                    .ifPresent(target -> steps.add(networkStep(wrapper, remote, target)));
        }
        steps.add(backpackStep(wrapper));
        if (remote != null) steps.add(playerStep(remote.player()));
        if (!settle(journal.pending(), steps, journal)) {
            wrapper.cooldowns.custody = time + RETRY_TICKS;
        }
    }
}
