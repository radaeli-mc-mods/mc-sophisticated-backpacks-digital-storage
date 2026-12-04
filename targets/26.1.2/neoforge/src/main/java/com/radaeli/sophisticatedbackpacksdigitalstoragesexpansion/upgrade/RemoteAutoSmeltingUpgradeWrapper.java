package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade;

import java.util.Optional;
import java.util.function.Consumer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.RecipePropertySet;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.Level;
import net.p3pp3rf1y.sophisticatedcore.api.IIOFilterUpgrade;
import net.p3pp3rf1y.sophisticatedcore.api.IStorageWrapper;
import net.p3pp3rf1y.sophisticatedcore.upgrades.FilterLogic;
import net.p3pp3rf1y.sophisticatedcore.upgrades.cooking.AutoCookingUpgradeWrapper;
import net.p3pp3rf1y.sophisticatedcore.util.RecipeHelper;
import net.p3pp3rf1y.sophisticatedcore.util.WorldHelper;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.cooking.RemoteCookingPlanner;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.EndpointBinding;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.ItemDeliveryJournal;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageEndpoint;

/** Native auto-smelting with the linked network added around Sophisticated's own cooking tick. */
public final class RemoteAutoSmeltingUpgradeWrapper extends AutoCookingUpgradeWrapper<RemoteAutoSmeltingUpgradeWrapper,
        RemoteAutoSmeltingUpgradeItem, SmeltingRecipe> implements IIOFilterUpgrade, LinkedUpgradeInventory {
    private static final String FUEL_BATCH = "fuel_batch";
    private final FilterLogic externalInputFilter;
    private final FilterLogic externalOutputFilter;
    /** Transient retry times; a reload simply tries again. */
    final RemoteAutoSmeltingService.Cooldowns cooldowns = new RemoteAutoSmeltingService.Cooldowns();

    public RemoteAutoSmeltingUpgradeWrapper(IStorageWrapper storageWrapper, ItemStack upgrade,
            Consumer<ItemStack> saveHandler) {
        super(storageWrapper, upgrade, saveHandler, RecipeType.SMELTING, RecipePropertySet.FURNACE_INPUT, 1.0F);
        externalInputFilter = new TransferInputFilter(storageWrapper, upgrade, saveHandler);
        externalOutputFilter = new TransferOutputFilter(storageWrapper, upgrade, saveHandler);
    }

    @Override
    public IStorageWrapper getStorageWrapper() {
        return storageWrapper;
    }

    @Override
    public Optional<StorageEndpoint> getEndpoint() {
        return EndpointBinding.read(upgrade);
    }

    public void setEndpoint(StorageEndpoint endpoint) {
        EndpointBinding.write(upgrade, endpoint);
        save();
    }

    @Override
    public Optional<FilterLogic> getInputFilter() {
        return Optional.of(externalInputFilter);
    }

    @Override
    public Optional<FilterLogic> getOutputFilter() {
        return Optional.of(externalOutputFilter);
    }

    public SourcePriority getSourcePriority() {
        return PriorityLinkedStorageUpgradeWrapper.readSourcePriority(upgrade);
    }

    public void setSourcePriority(SourcePriority priority) {
        PriorityLinkedStorageUpgradeWrapper.writeSourcePriority(upgrade, priority);
        save();
    }

    public int getFuelBatch() {
        CustomData data = upgrade.get(DataComponents.CUSTOM_DATA);
        return RemoteCookingPlanner.sanitizeBatch(data == null ? 0 : data.copyTag().getIntOr(FUEL_BATCH, 0));
    }

    public void setFuelBatch(int batch) {
        CustomData.update(DataComponents.CUSTOM_DATA, upgrade,
                tag -> tag.putInt(FUEL_BATCH, RemoteCookingPlanner.sanitizeBatch(batch)));
        save();
    }

    public ItemDeliveryJournal deliveryJournal(HolderLookup.Provider registries) {
        return new ItemDeliveryJournal(upgrade, registries, this::save);
    }

    public boolean hasPendingDelivery() {
        return ItemDeliveryJournal.hasPending(upgrade);
    }

    boolean isSmeltableInput(ItemStack stack) {
        return !stack.isEmpty() && RecipeHelper.getCookingRecipe(stack, RecipeType.SMELTING).isPresent()
                && getInputFilterLogic().matchesFilter(stack);
    }

    boolean isApprovedFuel(ItemStack stack) {
        return isFuel(stack) && getFuelFilterLogic().matchesFilter(stack);
    }

    static boolean isFuel(ItemStack stack) {
        return !stack.isEmpty() && stack.getBurnTime(RecipeType.SMELTING, WorldHelper.getFuelValues()) > 0;
    }

    @Override
    public void tick(Entity entity, Level level, BlockPos pos) {
        if (!level.isClientSide()) {
            RemoteAutoSmeltingService.tick(this, entity, level, pos);
        }
        // Input pull, cooking, progress, rendering and every local fallback remain native.
        super.tick(entity, level, pos);
    }
}
