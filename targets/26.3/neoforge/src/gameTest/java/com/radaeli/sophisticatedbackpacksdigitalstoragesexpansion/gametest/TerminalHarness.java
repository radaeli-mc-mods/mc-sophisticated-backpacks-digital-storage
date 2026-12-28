package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContext;
import net.p3pp3rf1y.sophisticatedcore.api.IStorageWrapper;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.ModItems;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageEndpoint;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.terminal.TerminalAction;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteTerminalRepository;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteTerminalSettings;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteTerminalSyncPayload;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteTerminalUpgradeContainer;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteTerminalUpgradeWrapper;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.TerminalAccess;

/**
 * A real server player holding a real backpack with the Remote Terminal installed and its menu open, driven through
 * the same container messages and slot clicks the client sends.
 */
final class TerminalHarness {
    /** Menu slot index of the hotbar slot that holds the opened backpack. */
    private static final int BACKPACK_HOTBAR_SLOT = 0;

    final GameTestHelper helper;
    final ServerPlayer player;
    final BackpackContainer menu;
    final IStorageWrapper storage;
    final RemoteTerminalUpgradeContainer container;
    final RemoteTerminalUpgradeWrapper wrapper;
    final List<RemoteTerminalSyncPayload> pages = new ArrayList<>();
    /** What the client would show after applying every page received so far. */
    final RemoteTerminalRepository client = new RemoteTerminalRepository();

    private TerminalHarness(GameTestHelper helper, ServerPlayer player, StorageEndpoint endpoint) {
        this.helper = helper;
        this.player = player;
        ItemStack bag = new ItemStack(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.NETHERITE_BACKPACK.get());
        player.getInventory().setItem(BACKPACK_HOTBAR_SLOT, bag);
        var wrapperOfBag = BackpackWrapper.fromStack(bag);
        wrapperOfBag.onInit(helper.getLevel());
        wrapperOfBag.getUpgradeHandler().set(0, ItemResource.of(ModItems.REMOTE_TERMINAL_UPGRADE.get()), 1);
        menu = new BackpackContainer(1, player, new BackpackContext.Item("main", BACKPACK_HOTBAR_SLOT));
        player.containerMenu = menu;
        storage = menu.getStorageWrapper();
        container = (RemoteTerminalUpgradeContainer) menu.getUpgradeContainers().get(0);
        wrapper = (RemoteTerminalUpgradeWrapper) storage.getUpgradeHandler().getSlotWrappers().get(0);
        wrapper.setEndpoint(endpoint);
        openTab();
    }

    static ServerPlayer player(GameTestHelper helper, Vec3 relative) {
        var level = helper.getLevel();
        var profile = new GameProfile(UUID.randomUUID(), "terminal-test");
        var cookie = CommonListenerCookie.createInitial(profile, false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation()) {};
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(relative));
        return player;
    }

    /** Terminal linked to an endpoint, reaching it through {@code access} and recording every listing page. */
    static TerminalHarness create(GameTestHelper helper, ServerPlayer player, StorageEndpoint endpoint, TerminalAccess access) {
        TerminalHarness harness = new TerminalHarness(helper, player, endpoint);
        harness.container.useTestAccess(access, page -> {
            harness.pages.add(page);
            harness.client.apply(page);
        });
        return harness;
    }

    static TerminalHarness memory(GameTestHelper helper, MemoryNetwork network) {
        TerminalHarness harness = create(helper, player(helper, new Vec3(1.5, 2, 1.5)),
                new StorageEndpoint("memory", helper.getLevel().dimension(), BlockPos.ZERO), network);
        network.guarded = harness.storage;
        return harness;
    }

    void openTab() {
        storage.setOpenTabId(0);
    }

    void closeTab() {
        storage.removeOpenTabId();
    }

    void send(CompoundTag message) {
        container.handlePacket(message);
    }

    void open() {
        send(RemoteTerminalUpgradeContainer.openMessage(7));
    }

    void settings(RemoteTerminalSettings settings) {
        send(RemoteTerminalUpgradeContainer.settingsMessage(settings));
    }

    RemoteTerminalSettings settings() {
        return wrapper.getSettings();
    }

    void click(long serial, TerminalAction action) {
        send(RemoteTerminalUpgradeContainer.clickMessage(serial, action));
    }

    /** Fires the real server player tick the terminal listens to. */
    void tick() {
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
    }

    void tick(int times) {
        for (int i = 0; i < times; i++) tick();
    }

    long serial(ItemStack stack) {
        return client.entries().stream().filter(entry -> ItemStack.isSameItemSameComponents(entry.stack(), stack))
                .mapToLong(RemoteTerminalRepository.Entry::serial).findFirst()
                .orElseThrow(() -> new IllegalStateException("Not listed: " + stack));
    }

    long listed(ItemStack stack) {
        return client.entries().stream().filter(entry -> ItemStack.isSameItemSameComponents(entry.stack(), stack))
                .mapToLong(RemoteTerminalRepository.Entry::amount).sum();
    }

    ItemStack cursor() {
        return menu.getCarried();
    }

    void cursor(ItemStack stack) {
        menu.setCarried(stack);
    }

    int inventoryCount(ItemStack like) {
        int count = 0;
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
            if (ItemStack.isSameItemSameComponents(stack, like)) count += stack.getCount();
        }
        return count;
    }

    int backpackCount(ItemStack like) {
        var inventory = storage.getInventoryHandler();
        int count = 0;
        for (int slot = 0; slot < inventory.size(); slot++) {
            ItemStack stack = backpackSlot(slot);
            if (ItemStack.isSameItemSameComponents(stack, like)) count += stack.getCount();
        }
        return count;
    }

    ItemStack backpackSlot(int slot) {
        var inventory = storage.getInventoryHandler();
        return inventory.getResource(slot).toStack(inventory.getAmountAsInt(slot));
    }

    void backpackSlot(int slot, ItemStack stack) {
        storage.getInventoryHandler().set(slot, ItemResource.of(stack), stack.getCount());
    }

    /** Shift + click on a backpack storage slot, through the native menu click. */
    void shiftBackpackSlot(int slot) {
        menu.clicked(slot, 0, ContainerInput.QUICK_MOVE, player);
    }

    /** Shift + click on a main inventory slot (0 is the first slot above the hotbar). */
    void shiftInventorySlot(int slot) {
        menu.clicked(menu.getNumberOfStorageInventorySlots() + slot, 0, ContainerInput.QUICK_MOVE, player);
    }

    /** Main inventory slot index matching {@link #shiftInventorySlot(int)}. */
    void inventorySlot(int slot, ItemStack stack) {
        player.getInventory().setItem(9 + slot, stack);
    }

    void discard() {
        player.containerMenu = player.inventoryMenu;
        helper.getLevel().getServer().getPlayerList().remove(player);
    }
}
