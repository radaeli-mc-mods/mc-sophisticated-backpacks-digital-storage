package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.p3pp3rf1y.sophisticatedcore.api.IStorageWrapper;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.SourceLocation;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageConnection;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageEndpoint;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageOperation;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageTarget;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageTransferGuard;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StoredItemAmount;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.TerminalAccess;

/** In-memory linked storage with switchable permissions, capacity and faults, for deterministic terminal cases. */
final class MemoryNetwork implements StorageTarget, TerminalAccess {
    private final List<Stock> stocks = new ArrayList<>();
    boolean online = true;
    boolean allowInsert = true;
    boolean allowExtract = true;
    long capacity = Long.MAX_VALUE;
    /** When set, the next extraction hands out this stack instead of the requested one. */
    ItemStack foreignExtraction = ItemStack.EMPTY;
    IStorageWrapper guarded;
    int connections;
    int unguardedTransfers;

    private static final class Stock {
        private final ItemStack exemplar;
        private long amount;

        private Stock(ItemStack exemplar, long amount) {
            this.exemplar = exemplar;
            this.amount = amount;
        }
    }

    void set(ItemStack like, long amount) {
        stocks.removeIf(stock -> ItemStack.isSameItemSameComponents(stock.exemplar, like));
        if (amount > 0) stocks.add(new Stock(like.copyWithCount(1), amount));
    }

    long amount(ItemStack like) {
        return stocks.stream().filter(stock -> ItemStack.isSameItemSameComponents(stock.exemplar, like))
                .mapToLong(stock -> stock.amount).sum();
    }

    private long total() {
        return stocks.stream().mapToLong(stock -> stock.amount).sum();
    }

    @Override
    public StorageConnection connect(ServerPlayer player, Optional<StorageEndpoint> endpoint, SourceLocation source,
            StorageOperation operation) {
        connections++;
        if (endpoint.isEmpty()) return StorageConnection.unavailable(StorageConnection.Status.NOT_LINKED);
        boolean allowed = operation == StorageOperation.INSERT ? allowInsert : allowExtract;
        return online && allowed ? StorageConnection.connected(this)
                : StorageConnection.unavailable(StorageConnection.Status.UNAVAILABLE);
    }

    @Override
    public StorageEndpoint endpoint() {
        return new StorageEndpoint("memory", net.minecraft.world.level.Level.OVERWORLD, net.minecraft.core.BlockPos.ZERO);
    }

    @Override
    public boolean isReachable(ServerPlayer player, SourceLocation source) {
        return online;
    }

    @Override
    public IItemHandler getAvailableItems(ServerPlayer player) {
        ItemStackHandler handler = new ItemStackHandler(stocks.size());
        for (int i = 0; i < stocks.size(); i++) handler.setStackInSlot(i, stocks.get(i).exemplar.copy());
        return handler;
    }

    @Override
    public List<StoredItemAmount> getAvailableItemAmounts(ServerPlayer player) {
        return stocks.stream().map(stock -> new StoredItemAmount(stock.exemplar.copy(), stock.amount)).toList();
    }

    @Override
    public int simulateInsert(ItemStack stack, ServerPlayer player) {
        return (int) Math.min(stack.getCount(), Math.max(0, capacity - total()));
    }

    @Override
    public ItemStack insert(ItemStack stack, ServerPlayer player) {
        if (guarded != null && !StorageTransferGuard.isExternalInsertionBlocked(guarded)) unguardedTransfers++;
        int accepted = simulateInsert(stack, player);
        if (accepted > 0) set(stack, amount(stack) + accepted);
        return accepted == stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - accepted);
    }

    @Override
    public ItemStack extract(ItemStack stack, int amount, ServerPlayer player) {
        if (guarded != null && !StorageTransferGuard.isExternalExtractionBlocked(guarded)) unguardedTransfers++;
        if (!foreignExtraction.isEmpty()) {
            ItemStack foreign = foreignExtraction;
            foreignExtraction = ItemStack.EMPTY;
            return foreign;
        }
        int taken = (int) Math.min(amount, amount(stack));
        if (taken <= 0) return ItemStack.EMPTY;
        set(stack, amount(stack) - taken);
        return stack.copyWithCount(taken);
    }
}
