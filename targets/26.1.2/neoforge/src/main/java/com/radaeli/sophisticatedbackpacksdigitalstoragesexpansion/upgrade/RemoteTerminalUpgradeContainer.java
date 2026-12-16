package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionDiagnosticsSource.RequiredCheck;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

import com.mojang.logging.LogUtils;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.p3pp3rf1y.sophisticatedcore.api.IStorageWrapper;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;
import net.p3pp3rf1y.sophisticatedcore.common.gui.UpgradeContainerType;
import org.slf4j.Logger;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageConnection;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageOperation;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageTarget;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageTransferGuard;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.TerminalKey;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.terminal.TerminalAction;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.terminal.TerminalSyncTracker;

/**
 * Remote Terminal session over the native container channel (P04/P06). The client opens a session when the tab
 * opens; while the tab stays open and valid the server refreshes the listing every {@link #REFRESH_TICKS} ticks and
 * sends only changes. Nothing is read from the network while the tab is closed, and the session state is dropped
 * with it (P11).
 */
public final class RemoteTerminalUpgradeContainer extends LinkedStorageUpgradeContainer<RemoteTerminalUpgradeWrapper,
        RemoteTerminalUpgradeContainer> {
    public static final UpgradeContainerType<RemoteTerminalUpgradeWrapper, RemoteTerminalUpgradeContainer> TYPE =
            new UpgradeContainerType<>(RemoteTerminalUpgradeContainer::new);
    static final int REFRESH_TICKS = 10;
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final AtomicLong CLIENT_SESSIONS = new AtomicLong();
    private static final String SESSION = "remoteTerminal";
    private static final String SETTINGS = "remoteTerminalSettings";
    private static final String OPEN = "open";
    private static final String CLOSE = "close";
    private static final String CLICK = "click";

    // Server session state; transient and owned by this container instance.
    private final TerminalSyncTracker<TerminalKey> tracker = new TerminalSyncTracker<>();
    private long serverSession;
    private int refreshIn;
    private int sentStatus = -1;
    private int sentFlags = -1;
    private long lastClickTick = Long.MIN_VALUE;
    private boolean listingFailed;
    // Insert connection reused by Shift + click moves within one game tick (P11).
    private long shiftTick = Long.MIN_VALUE;
    private Optional<StorageTarget> shiftTarget = Optional.empty();
    private TerminalAccess access = TerminalAccess.NATIVE;
    private Consumer<RemoteTerminalSyncPayload> sender = this::sendToPlayer;

    // Client session state.
    private final RemoteTerminalRepository repository = new RemoteTerminalRepository();
    private long clientSession;
    private int clientStatus = StorageConnection.Status.UNAVAILABLE.ordinal();
    private int clientFlags;
    private boolean synced;

    public RemoteTerminalUpgradeContainer(Player player, int id, RemoteTerminalUpgradeWrapper wrapper,
            UpgradeContainerType<RemoteTerminalUpgradeWrapper, RemoteTerminalUpgradeContainer> type) {
        super(player, id, wrapper, type);
    }

    /**
     * The terminal always starts closed when the storage is opened, even if it was the last open tab, so the storage
     * GUI opens centered. Rebuilding containers inside an already open menu (upgrade changes) keeps the tab state.
     */
    @Override
    public void onInit() {
        IStorageWrapper storage = upgradeWrapper.getStorageWrapper();
        boolean sameMenu = player.containerMenu instanceof StorageContainerMenuBase<?> menu && menu.getStorageWrapper() == storage;
        if (!sameMenu && storage.getOpenTabId().filter(id -> id == getUpgradeContainerId()).isPresent()) {
            storage.removeOpenTabId();
        }
    }

    /** Test seam: replaces how the session reaches storage and where its listing pages go. */
    public void useTestAccess(TerminalAccess access, Consumer<RemoteTerminalSyncPayload> sender) {
        this.access = access;
        this.sender = sender;
    }

    // ----- C2S messages of the native container channel, also built by tests -----

    public static CompoundTag openMessage(long token) {
        CompoundTag data = sessionMessage(OPEN);
        data.putLong("token", token);
        return data;
    }

    public static CompoundTag closeMessage() {
        return sessionMessage(CLOSE);
    }

    public static CompoundTag clickMessage(long serial, TerminalAction action) {
        CompoundTag data = sessionMessage(CLICK);
        data.putLong("serial", serial);
        data.putInt("action", action.ordinal());
        return data;
    }

    public static CompoundTag settingsMessage(RemoteTerminalSettings settings) {
        CompoundTag data = new CompoundTag();
        data.put(SETTINGS, settings.toTag());
        return data;
    }

    private static CompoundTag sessionMessage(String type) {
        CompoundTag data = new CompoundTag();
        data.putString(SESSION, type);
        return data;
    }

    @Override
    protected void handleSettingsPacket(CompoundTag data) {
        if (com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.NbtChecks.has(data, SETTINGS, Tag.TAG_COMPOUND)) {
            upgradeWrapper.setSettings(RemoteTerminalSettings.fromTag(data.getCompoundOrEmpty(SETTINGS)));
        }
    }

    @Override
    protected void handleAction(String action, UpgradeOperationContext context) {
    }

    @Override
    protected boolean handleSessionPacket(CompoundTag data, UpgradeOperationContext context) {
        if (!com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.NbtChecks.has(data, SESSION, Tag.TAG_STRING)) return false;
        switch (data.getStringOr(SESSION, "")) {
            case OPEN -> {
                serverSession = data.getLongOr("token", 0L);
                tracker.reset();
                sentStatus = -1;
                sentFlags = -1;
                listingFailed = false;
                refresh(context);
                refreshIn = REFRESH_TICKS;
            }
            case CLOSE -> endServerSession();
            case CLICK -> click(data, context);
            default -> {
            }
        }
        return true;
    }

    private void click(CompoundTag data, UpgradeOperationContext context) {
        if (serverSession == 0) return;
        TerminalAction action = TerminalAction.byOrdinal(data.getIntOr("action", -1));
        if (action == null) return;
        if (!upgradeWrapper.isEnabled()) {
            context.player().sendSystemMessage(net.minecraft.network.chat.Component.translatable(
                    "message.sophisticated_backpacks_digital_storages_expansion.disabled"), true);
            return;
        }
        long tick = context.player().level().getGameTime();
        if (lastClickTick == tick) return;
        lastClickTick = tick;
        long serial = data.getLongOr("serial", 0L);
        // The serial resolves to this session's exact identity; unknown or stale serials do nothing.
        Optional<TerminalKey> key = tracker.keyFor(serial);
        if (action.extracts() && key.isEmpty()) return;
        RemoteTerminalService.click(access, context, upgradeWrapper, action, key, tracker.amountOf(serial));
        // Native caches (AE2's cached inventory, Tom's terminal cache) settle at the end of the tick.
        refreshIn = 1;
    }

    /**
     * Drives open sessions; without one this costs a pass over the menu's few upgrade containers and no network access.
     * The container is visited even when its tab is no longer open, because the client's close message arrives after
     * Sophisticated has already switched tabs and is then rejected: the tick is what ends such a session.
     */
    public static void onPlayerTick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer
                && serverPlayer.containerMenu instanceof StorageContainerMenuBase<?> menu) {
            for (var upgrade : menu.getUpgradeContainers().values()) {
                if (upgrade instanceof RemoteTerminalUpgradeContainer terminal) terminal.serverTick(serverPlayer);
            }
        }
    }

    /** Called from the server player tick; ends the session as soon as this container stops being the open tab. */
    public void serverTick(ServerPlayer serverPlayer) {
        if (serverSession == 0) return;
        Optional<UpgradeOperationContext> context = UpgradeOperationContext.fromCurrentMenu(serverPlayer, this);
        if (context.isEmpty()) {
            endServerSession();
            return;
        }
        if (--refreshIn > 0) return;
        refreshIn = REFRESH_TICKS;
        refresh(context.get());
    }

    /**
     * Shift + click interception (P08/P10/P11), called from the quick-move mixin for a backpack storage slot
     * ({@code fromBackpack}) or a player inventory slot. Returns -1 when the native routing must run; otherwise the
     * quantity moved into the network (0 cancels the move). On the client it never predicts: it only cancels.
     */
    public int interceptShiftMove(ItemStack stack, boolean fromBackpack) {
        if (stack.isEmpty() || !upgradeWrapper.isEnabled()) return -1;
        RemoteTerminalSettings settings = upgradeWrapper.getSettings();
        if (fromBackpack ? settings.backpackShift() != RemoteTerminalSettings.BackpackShift.NETWORK
                : settings.inventoryShift() != RemoteTerminalSettings.InventoryShift.NETWORK) {
            return -1;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return clientSession != 0 && isSynced() && canInsert() && !isDisabled() ? 0 : -1;
        }
        if (serverSession == 0) return -1;
        long tick = serverPlayer.level().getGameTime();
        if (tick != shiftTick) {
            shiftTick = tick;
            shiftTarget = Optional.empty();
            Optional<UpgradeOperationContext> context = UpgradeOperationContext.fromCurrentMenu(serverPlayer, this);
            if (context.isPresent()) {
                shiftTarget = access.connect(serverPlayer, getEndpoint(), context.get().source(),
                        StorageOperation.INSERT).target();
            }
        }
        if (shiftTarget.isEmpty()) return -1;
        int accepted;
        try (StorageTransferGuard ignored = StorageTransferGuard.blockExternalInsertion(upgradeWrapper.getStorageWrapper())) {
            ItemStack offer = stack.copy();
            ItemStack remainder = shiftTarget.get().insert(offer, serverPlayer);
            accepted = Math.max(0, offer.getCount() - (remainder.isEmpty() ? 0 : remainder.getCount()));
        }
        if (accepted == 0) {
            serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.translatable(
                    "message.sophisticated_backpacks_digital_storages_expansion.terminal.network_full"), true);
            return 0;
        }
        stack.shrink(accepted);
        refreshIn = 1;
        return accepted;
    }

    private void endServerSession() {
        serverSession = 0;
        shiftTarget = Optional.empty();
        shiftTick = Long.MIN_VALUE;
        tracker.reset();
    }

    private void refresh(UpgradeOperationContext context) {
        ServerPlayer serverPlayer = context.player();
        int flags = 0;
        int status;
        List<TerminalSyncTracker.Stock<TerminalKey>> stocks = List.of();
        if (!upgradeWrapper.isEnabled()) {
            flags |= RemoteTerminalSyncPayload.FLAG_DISABLED;
            status = StorageConnection.Status.UNAVAILABLE.ordinal();
        } else {
            StorageConnection extract = access.connect(serverPlayer, getEndpoint(), context.source(),
                    StorageOperation.EXTRACT);
            StorageConnection insert = access.connect(serverPlayer, getEndpoint(), context.source(),
                    StorageOperation.INSERT);
            if (extract.target().isPresent()) flags |= RemoteTerminalSyncPayload.FLAG_EXTRACT;
            if (insert.target().isPresent()) flags |= RemoteTerminalSyncPayload.FLAG_INSERT;
            status = flags != 0 ? StorageConnection.Status.CONNECTED.ordinal() : extract.status().ordinal();
            // Without extraction rights the grid stays empty: deposit-only access does not reveal contents.
            if (extract.target().isPresent()) {
                try {
                    stocks = extract.target().get().terminalStocks(serverPlayer);
                    listingFailed = false;
                } catch (RuntimeException exception) {
                    if (!listingFailed) LOGGER.warn("Remote Terminal could not list {}", getEndpoint().orElse(null), exception);
                    listingFailed = true;
                    status = StorageConnection.Status.UNAVAILABLE.ordinal();
                }
            }
        }
        TerminalSyncTracker.Delta<TerminalKey> delta = tracker.update(stocks);
        if (delta.isEmpty() && status == sentStatus && flags == sentFlags) return;
        sentStatus = status;
        sentFlags = flags;
        send(serverPlayer, delta, status, flags);
    }

    private void send(ServerPlayer serverPlayer, TerminalSyncTracker.Delta<TerminalKey> delta, int status, int flags) {
        int menuId = serverPlayer.containerMenu.containerId;
        List<RemoteTerminalSyncPayload.Entry> page = new ArrayList<>();
        boolean first = true;
        int removedOffset = 0;
        List<Long> removed = delta.removed();
        var upserts = delta.upserts();
        int index = 0;
        do {
            page.clear();
            int bytes = 0;
            while (index < upserts.size() && page.size() < RemoteTerminalSyncPayload.MAX_ENTRIES) {
                var upsert = upserts.get(index);
                var entry = new RemoteTerminalSyncPayload.Entry(upsert.serial(), upsert.amount(),
                        upsert.isNew() ? upsert.key().exemplar() : ItemStack.EMPTY);
                int size = RemoteTerminalSyncPayload.encodedSize(serverPlayer.registryAccess(), entry);
                if (size > RemoteTerminalSyncPayload.MAX_ENTRY_BYTES) {
                    // A stack this large cannot travel in one packet; the grid simply does not show it.
                    index++;
                    continue;
                }
                if (!page.isEmpty() && bytes + size > RemoteTerminalSyncPayload.MAX_PAGE_BYTES) break;
                page.add(entry);
                bytes += size;
                index++;
            }
            int removedCount = Math.min(RemoteTerminalSyncPayload.MAX_REMOVED, removed.size() - removedOffset);
            long[] removedPage = new long[removedCount];
            for (int i = 0; i < removedCount; i++) removedPage[i] = removed.get(removedOffset + i);
            removedOffset += removedCount;
            sender.accept(new RemoteTerminalSyncPayload(menuId, getUpgradeContainerId(), serverSession,
                    first && delta.full(), status, flags, List.copyOf(page), removedPage));
            first = false;
        } while (index < upserts.size() || removedOffset < removed.size());
    }

    private void sendToPlayer(RemoteTerminalSyncPayload payload) {
        PacketDistributor.sendToPlayer((ServerPlayer) player, payload);
    }

    // ----- client side -----

    public void openSession() {
        clientSession = CLIENT_SESSIONS.incrementAndGet();
        repository.clear();
        synced = false;
        long token = clientSession;
        sendDataToServer(() -> openMessage(token));
    }

    public void closeSession() {
        if (clientSession == 0) return;
        clientSession = 0;
        repository.clear();
        synced = false;
        sendDataToServer(RemoteTerminalUpgradeContainer::closeMessage);
    }

    public void click(long serial, TerminalAction action) {
        if (clientSession == 0) return;
        sendDataToServer(() -> clickMessage(serial, action));
    }

    void receiveSync(RemoteTerminalSyncPayload payload) {
        // Pages of an earlier session (tab closed and reopened) are ignored.
        if (clientSession == 0 || payload.session() != clientSession) return;
        repository.apply(payload);
        clientStatus = payload.status();
        clientFlags = payload.flags();
        synced = true;
    }

    public boolean hasClientSession() {
        return clientSession != 0;
    }

    public RemoteTerminalRepository getRepository() {
        return repository;
    }

    public boolean isSynced() {
        return synced;
    }

    public StorageConnection.Status getStatus() {
        StorageConnection.Status[] values = StorageConnection.Status.values();
        return clientStatus >= 0 && clientStatus < values.length ? values[clientStatus] : StorageConnection.Status.UNAVAILABLE;
    }

    public boolean canExtract() {
        return (clientFlags & RemoteTerminalSyncPayload.FLAG_EXTRACT) != 0;
    }

    public boolean canInsert() {
        return (clientFlags & RemoteTerminalSyncPayload.FLAG_INSERT) != 0;
    }

    public boolean isDisabled() {
        return (clientFlags & RemoteTerminalSyncPayload.FLAG_DISABLED) != 0;
    }

    public RemoteTerminalSettings getSettings() {
        return upgradeWrapper.getSettings();
    }

    public void setSettings(RemoteTerminalSettings settings) {
        // Follow native controls: update the client wrapper before sending the selected value.
        upgradeWrapper.setSettings(settings);
        sendDataToServer(() -> settingsMessage(settings));
    }

    @Override
    public List<RequiredCheck> requiredChecks() {
        return List.of(RequiredCheck.TAKE_ITEMS, RequiredCheck.STORE_ITEMS);
    }
}
