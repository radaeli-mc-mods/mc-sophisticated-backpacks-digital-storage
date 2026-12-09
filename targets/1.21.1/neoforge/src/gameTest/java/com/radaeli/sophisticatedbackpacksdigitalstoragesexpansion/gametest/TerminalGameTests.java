package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.gametest;

import io.netty.buffer.Unpooled;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageConnection;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.terminal.TerminalAction;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.terminal.TerminalViewPlanner;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteTerminalSettings;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteTerminalSettings.BackpackShift;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteTerminalSettings.Destination;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteTerminalSettings.InventoryShift;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteTerminalSyncPayload;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteTerminalUpgradeContainer;

/** Remote Terminal session, actions and Shift + click routing (TERMINAL plan, P04/P08/P10/P11). */
@GameTestHolder("digitalstorage_tests")
@PrefixGameTestTemplate(false)
public final class TerminalGameTests {
    private TerminalGameTests() {
    }

    private static ItemStack stone() {
        return new ItemStack(Items.COBBLESTONE);
    }

    private static ItemStack named() {
        ItemStack stack = new ItemStack(Items.DIAMOND);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Terminal diamond"));
        return stack;
    }

    private static MemoryNetwork seeded() {
        MemoryNetwork network = new MemoryNetwork();
        network.set(stone(), 100);
        network.set(named(), 3);
        network.set(new ItemStack(Items.DIAMOND_SWORD), 2);
        return network;
    }

    /** One terminal action per game tick, so every step waits for the next tick. */
    private static GameTestSequence next(GameTestSequence sequence, Runnable step) {
        return sequence.thenIdle(1).thenExecute(step);
    }

    private static void finish(GameTestHelper helper, GameTestSequence sequence, TerminalHarness terminal) {
        sequence.thenExecute(() -> {
            terminal.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void terminalSession(GameTestHelper helper) {
        MemoryNetwork network = seeded();
        TerminalHarness terminal = TerminalHarness.memory(helper, network);
        terminal.tick(30);
        helper.assertTrue(network.connections == 0 && terminal.pages.isEmpty(), "A tab without a session must not read the network");

        terminal.open();
        helper.assertTrue(terminal.pages.size() == 1 && terminal.pages.get(0).full(), "Opening sends one full listing");
        RemoteTerminalSyncPayload first = terminal.pages.get(0);
        helper.assertTrue(first.session() == 7 && first.flags() == (RemoteTerminalSyncPayload.FLAG_EXTRACT
                | RemoteTerminalSyncPayload.FLAG_INSERT), "Session token and both permissions must be reported");
        helper.assertTrue(terminal.client.size() == 3 && terminal.listed(stone()) == 100 && terminal.listed(named()) == 3,
                "The client must see the exact identities and amounts");

        terminal.tick(30);
        helper.assertTrue(terminal.pages.size() == 1, "An unchanged network must not be sent again");

        network.set(stone(), 40);
        network.set(named(), 0);
        terminal.tick(10);
        RemoteTerminalSyncPayload diff = terminal.pages.get(terminal.pages.size() - 1);
        helper.assertTrue(terminal.pages.size() == 2 && !diff.full() && diff.entries().size() == 1
                && diff.entries().get(0).stack().isEmpty() && diff.removed().length == 1,
                "A change travels as a diff without repeating known stacks");
        helper.assertTrue(terminal.listed(stone()) == 40 && terminal.client.size() == 2, "The diff must update the client");

        terminal.send(RemoteTerminalUpgradeContainer.closeMessage());
        int connections = network.connections;
        terminal.tick(30);
        helper.assertTrue(network.connections == connections, "A closed session must stop reading the network");

        terminal.open();
        helper.assertTrue(terminal.pages.get(terminal.pages.size() - 1).full(), "Reopening starts from a full listing");
        terminal.closeTab();
        connections = network.connections;
        terminal.tick(30);
        terminal.openTab();
        terminal.tick(30);
        helper.assertTrue(network.connections == connections, "Switching tabs away must end the session");
        terminal.discard();
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void terminalCursorClicks(GameTestHelper helper) {
        MemoryNetwork network = seeded();
        TerminalHarness terminal = TerminalHarness.memory(helper, network);
        terminal.open();
        GameTestSequence sequence = helper.startSequence();
        next(sequence, () -> {
            terminal.click(terminal.serial(stone()), TerminalAction.TAKE_STACK);
            helper.assertTrue(terminal.cursor().getCount() == 64 && network.amount(stone()) == 36, "Left click takes a stack");
        });
        next(sequence, () -> {
            terminal.click(0, TerminalAction.INSERT_CURSOR);
            helper.assertTrue(terminal.cursor().isEmpty() && network.amount(stone()) == 100, "Clicking with a stack deposits it");
        });
        next(sequence, () -> {
            terminal.tick();
            terminal.click(terminal.serial(stone()), TerminalAction.TAKE_HALF);
            helper.assertTrue(terminal.cursor().getCount() == 32 && network.amount(stone()) == 68, "Right click takes half a stack");
        });
        next(sequence, () -> {
            terminal.click(0, TerminalAction.INSERT_ONE);
            helper.assertTrue(terminal.cursor().getCount() == 31 && network.amount(stone()) == 69, "Right click deposits one");
        });
        next(sequence, () -> {
            terminal.tick();
            terminal.click(terminal.serial(named()), TerminalAction.TAKE_STACK);
            helper.assertTrue(terminal.cursor().getCount() == 31 && network.amount(named()) == 3,
                    "A different carried identity must block extraction");
            terminal.cursor(ItemStack.EMPTY);
        });
        next(sequence, () -> {
            terminal.click(terminal.serial(named()), TerminalAction.TAKE_HALF);
            helper.assertTrue(terminal.cursor().getCount() == 2 && network.amount(named()) == 1
                    && ItemStack.isSameItemSameComponents(terminal.cursor(), named()),
                    "Half of a short stock rounds up and keeps components");
            terminal.cursor(ItemStack.EMPTY);
        });
        next(sequence, () -> {
            terminal.click(terminal.serial(new ItemStack(Items.DIAMOND_SWORD)), TerminalAction.TAKE_STACK);
            helper.assertTrue(terminal.cursor().getCount() == 1 && network.amount(new ItemStack(Items.DIAMOND_SWORD)) == 1,
                    "Unstackables are taken one at a time");
        });
        finish(helper, sequence, terminal);
    }

    @GameTest(template = "empty")
    public static void terminalShiftTake(GameTestHelper helper) {
        MemoryNetwork network = seeded();
        network.set(stone(), 300);
        TerminalHarness terminal = TerminalHarness.memory(helper, network);
        terminal.open();
        GameTestSequence sequence = helper.startSequence();
        next(sequence, () -> {
            terminal.click(terminal.serial(stone()), TerminalAction.SHIFT_TAKE);
            helper.assertTrue(terminal.inventoryCount(stone()) == 64 && network.amount(stone()) == 236
                    && terminal.cursor().isEmpty(), "Shift + click delivers a stack to the inventory by default");
            terminal.settings(terminal.settings().withDestination(Destination.BACKPACK));
        });
        next(sequence, () -> {
            terminal.click(terminal.serial(stone()), TerminalAction.SHIFT_TAKE);
            helper.assertTrue(terminal.backpackCount(stone()) == 64 && network.amount(stone()) == 172,
                    "The backpack destination receives the stack");
            terminal.settings(terminal.settings().withDestination(Destination.PLAYER));
            for (int slot = 0; slot < terminal.player.getInventory().items.size(); slot++) {
                if (terminal.player.getInventory().getItem(slot).isEmpty()) {
                    terminal.player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
                }
            }
        });
        next(sequence, () -> {
            long before = network.amount(stone());
            terminal.click(terminal.serial(stone()), TerminalAction.SHIFT_TAKE);
            helper.assertTrue(network.amount(stone()) == before, "A full destination must not extract anything");
        });
        finish(helper, sequence, terminal);
    }

    @GameTest(template = "empty")
    public static void terminalShiftRouting(GameTestHelper helper) {
        MemoryNetwork network = new MemoryNetwork();
        TerminalHarness terminal = TerminalHarness.memory(helper, network);
        var backpack = terminal.storage.getInventoryHandler();

        // Defaults keep the native routing even with an open session.
        terminal.open();
        backpack.setStackInSlot(0, stone().copyWithCount(10));
        terminal.shiftBackpackSlot(0);
        helper.assertTrue(backpack.getStackInSlot(0).isEmpty() && terminal.inventoryCount(stone()) == 10
                && network.amount(stone()) == 0, "Default backpack Shift + click goes to the inventory");

        terminal.settings(terminal.settings().withBackpackShift(BackpackShift.NETWORK)
                .withInventoryShift(InventoryShift.NETWORK));
        backpack.setStackInSlot(0, stone().copyWithCount(10));
        terminal.shiftBackpackSlot(0);
        helper.assertTrue(backpack.getStackInSlot(0).isEmpty() && network.amount(stone()) == 10,
                "Backpack Shift + click can send the stack to the network");

        terminal.inventorySlot(0, named().copyWithCount(5));
        terminal.shiftInventorySlot(0);
        helper.assertTrue(terminal.player.getInventory().getItem(9).isEmpty() && network.amount(named()) == 5
                && terminal.backpackCount(named()) == 0, "Inventory Shift + click can send the stack to the network");

        // A partial network keeps the remainder in the source slot.
        network.capacity = network.amount(stone()) + network.amount(named()) + 4;
        terminal.inventorySlot(0, new ItemStack(Items.DIRT, 20));
        terminal.shiftInventorySlot(0);
        helper.assertTrue(terminal.player.getInventory().getItem(9).getCount() == 16
                && network.amount(new ItemStack(Items.DIRT)) == 4, "Only what the network accepted leaves the slot");
        terminal.shiftInventorySlot(0);
        helper.assertTrue(terminal.player.getInventory().getItem(9).getCount() == 16
                && terminal.backpackCount(new ItemStack(Items.DIRT)) == 0, "A full network leaves the stack untouched");
        network.capacity = Long.MAX_VALUE;

        // Without a session the native routing applies.
        terminal.send(RemoteTerminalUpgradeContainer.closeMessage());
        terminal.shiftInventorySlot(0);
        helper.assertTrue(terminal.backpackCount(new ItemStack(Items.DIRT)) == 16
                && network.amount(new ItemStack(Items.DIRT)) == 4, "A closed terminal keeps the native routing");
        helper.assertTrue(network.unguardedTransfers == 0, "Every network transfer must run under the cycle guard");
        terminal.discard();
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void terminalShiftRoutingFallsBack(GameTestHelper helper) {
        MemoryNetwork network = new MemoryNetwork();
        network.allowInsert = false;
        TerminalHarness terminal = TerminalHarness.memory(helper, network);
        terminal.open();
        terminal.settings(terminal.settings().withInventoryShift(InventoryShift.NETWORK));
        terminal.inventorySlot(0, stone().copyWithCount(12));
        terminal.shiftInventorySlot(0);
        helper.assertTrue(terminal.backpackCount(stone()) == 12 && network.amount(stone()) == 0,
                "Without insert permission the native routing runs");
        terminal.discard();
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void terminalPermissionsAndCapacity(GameTestHelper helper) {
        MemoryNetwork network = seeded();
        network.allowExtract = false;
        TerminalHarness terminal = TerminalHarness.memory(helper, network);
        terminal.open();
        helper.assertTrue(terminal.pages.get(0).flags() == RemoteTerminalSyncPayload.FLAG_INSERT
                && terminal.client.size() == 0, "Deposit-only access must not reveal the contents");
        GameTestSequence sequence = helper.startSequence();
        next(sequence, () -> {
            terminal.click(1, TerminalAction.TAKE_STACK);
            helper.assertTrue(terminal.cursor().isEmpty() && network.amount(stone()) == 100,
                    "A forged serial must not extract on deposit-only access");
        });
        next(sequence, () -> {
            terminal.cursor(stone().copyWithCount(8));
            network.capacity = 100 + 3 + 2 + 5;
            terminal.click(0, TerminalAction.INSERT_CURSOR);
            helper.assertTrue(terminal.cursor().getCount() == 3 && network.amount(stone()) == 105,
                    "Only the accepted amount leaves the cursor");
        });
        next(sequence, () -> {
            terminal.click(0, TerminalAction.INSERT_CURSOR);
            helper.assertTrue(terminal.cursor().getCount() == 3 && network.amount(stone()) == 105,
                    "A full network keeps the cursor");
            network.capacity = Long.MAX_VALUE;
            network.allowExtract = true;
            network.allowInsert = false;
        });
        next(sequence, () -> {
            terminal.click(0, TerminalAction.INSERT_CURSOR);
            helper.assertTrue(terminal.cursor().getCount() == 3 && network.amount(stone()) == 105,
                    "Without insert permission the cursor is kept");
            terminal.tick(10);
            helper.assertTrue(terminal.client.size() == 3, "Regaining extraction shows the listing again");
            network.online = false;
            terminal.tick(10);
            RemoteTerminalSyncPayload last = terminal.pages.get(terminal.pages.size() - 1);
            helper.assertTrue(last.flags() == 0 && terminal.client.size() == 0
                    && last.status() == StorageConnection.Status.UNAVAILABLE.ordinal(),
                    "An offline network clears the listing and reports it");
        });
        finish(helper, sequence, terminal);
    }

    @GameTest(template = "empty")
    public static void terminalRejectsStaleMessages(GameTestHelper helper) {
        MemoryNetwork network = seeded();
        TerminalHarness terminal = TerminalHarness.memory(helper, network);
        terminal.click(1, TerminalAction.TAKE_STACK);
        helper.assertTrue(terminal.cursor().isEmpty() && network.connections == 0, "A click before opening is ignored");
        terminal.open();
        long serial = terminal.serial(stone());
        GameTestSequence sequence = helper.startSequence();
        next(sequence, () -> {
            terminal.click(9999, TerminalAction.TAKE_STACK);
            CompoundTag forged = RemoteTerminalUpgradeContainer.clickMessage(serial, TerminalAction.TAKE_STACK);
            forged.putInt("action", 99);
            terminal.send(forged);
            helper.assertTrue(terminal.cursor().isEmpty() && network.amount(stone()) == 100,
                    "Unknown serials and actions do nothing");
        });
        next(sequence, () -> {
            terminal.click(serial, TerminalAction.TAKE_STACK);
            terminal.cursor(ItemStack.EMPTY);
            terminal.click(serial, TerminalAction.TAKE_STACK);
            helper.assertTrue(terminal.cursor().isEmpty() && network.amount(stone()) == 36,
                    "Only one action runs per game tick");
        });
        next(sequence, () -> {
            terminal.wrapper.setEnabled(false);
            terminal.click(serial, TerminalAction.TAKE_STACK);
            helper.assertTrue(terminal.cursor().isEmpty() && network.amount(stone()) == 36, "A disabled upgrade does nothing");
            terminal.tick(10);
            helper.assertTrue((terminal.pages.get(terminal.pages.size() - 1).flags()
                    & RemoteTerminalSyncPayload.FLAG_DISABLED) != 0, "The client must learn the upgrade is disabled");
            terminal.wrapper.setEnabled(true);
        });
        next(sequence, () -> {
            terminal.closeTab();
            terminal.click(serial, TerminalAction.TAKE_STACK);
            helper.assertTrue(terminal.cursor().isEmpty() && network.amount(stone()) == 36,
                    "Messages for a tab that is not open are ignored");
            terminal.openTab();
            terminal.send(RemoteTerminalUpgradeContainer.closeMessage());
        });
        next(sequence, () -> {
            terminal.click(serial, TerminalAction.TAKE_STACK);
            helper.assertTrue(terminal.cursor().isEmpty() && network.amount(stone()) == 36,
                    "A click after closing the session is ignored");
        });
        finish(helper, sequence, terminal);
    }

    @GameTest(template = "empty")
    public static void terminalRecovery(GameTestHelper helper) {
        MemoryNetwork network = seeded();
        TerminalHarness terminal = TerminalHarness.memory(helper, network);
        terminal.open();
        GameTestSequence sequence = helper.startSequence();
        next(sequence, () -> {
            network.foreignExtraction = new ItemStack(Items.EMERALD, 4);
            terminal.click(terminal.serial(stone()), TerminalAction.TAKE_STACK);
            helper.assertTrue(terminal.cursor().isEmpty() && network.amount(new ItemStack(Items.EMERALD)) == 4,
                    "An unexpected identity goes back to the network");
        });
        next(sequence, () -> {
            network.foreignExtraction = new ItemStack(Items.EMERALD, 2);
            network.capacity = 0;
            terminal.click(terminal.serial(stone()), TerminalAction.TAKE_STACK);
            helper.assertTrue(terminal.inventoryCount(new ItemStack(Items.EMERALD)) == 2,
                    "What the network refuses is recovered into the inventory");
            helper.assertTrue(network.unguardedTransfers == 0, "Every network transfer must run under the cycle guard");
        });
        finish(helper, sequence, terminal);
    }

    @GameTest(template = "empty")
    public static void terminalSettings(GameTestHelper helper) {
        MemoryNetwork network = seeded();
        TerminalHarness terminal = TerminalHarness.memory(helper, network);
        helper.assertTrue(terminal.settings().equals(RemoteTerminalSettings.DEFAULT), "A new terminal uses the defaults");
        RemoteTerminalSettings changed = RemoteTerminalSettings.DEFAULT.withSort(TerminalViewPlanner.Sort.MOD)
                .withDestination(Destination.BACKPACK).withBackpackShift(BackpackShift.NETWORK)
                .withInventoryShift(InventoryShift.NETWORK);
        terminal.settings(changed);
        ItemStack upgrade = terminal.storage.getUpgradeHandler().getStackInSlot(0);
        helper.assertTrue(RemoteTerminalSettings.read(upgrade.copy()).equals(changed), "Settings persist on the item");
        helper.assertTrue(terminal.wrapper.getEndpoint().isPresent(), "Settings must not touch the link");
        CompoundTag malformed = changed.toTag();
        malformed.putString("sort", "nonsense");
        helper.assertTrue(RemoteTerminalSettings.fromTag(malformed).destination() == Destination.BACKPACK,
                "A malformed value falls back on its own");

        // Reopening the storage never restores the terminal as the open tab, even if it was the last one.
        terminal.openTab();
        terminal.player.closeContainer();
        var reopened = new net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer(2, terminal.player,
                new net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContext.Item("main", 0));
        helper.assertTrue(reopened.getStorageWrapper().getOpenTabId().isEmpty(), "The terminal starts closed");
        terminal.discard();
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void terminalPagingAndCodec(GameTestHelper helper) {
        MemoryNetwork network = new MemoryNetwork();
        for (int i = 0; i < 300; i++) {
            ItemStack stack = new ItemStack(Items.PAPER);
            stack.set(DataComponents.CUSTOM_NAME, Component.literal("Paper " + i));
            network.set(stack, i + 1);
        }
        TerminalHarness terminal = TerminalHarness.memory(helper, network);
        terminal.open();
        helper.assertTrue(terminal.pages.size() == 3 && terminal.client.size() == 300, "Large listings are paged completely");
        helper.assertTrue(terminal.pages.get(0).full() && !terminal.pages.get(1).full() && !terminal.pages.get(2).full(),
                "Only the first page replaces the client listing");

        RemoteTerminalSyncPayload sent = terminal.pages.get(0);
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(),
                net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
        RemoteTerminalSyncPayload.CODEC.encode(buffer, sent);
        RemoteTerminalSyncPayload received = RemoteTerminalSyncPayload.CODEC.decode(buffer);
        helper.assertTrue(received.entries().size() == sent.entries().size() && received.session() == sent.session()
                && received.flags() == sent.flags() && ItemStack.isSameItemSameComponents(
                        received.entries().get(0).stack(), sent.entries().get(0).stack()),
                "The listing page must survive the wire format");
        terminal.discard();
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void terminalPagingBySize(GameTestHelper helper) {
        MemoryNetwork network = new MemoryNetwork();
        // Four entries of about 480 KB each: no two of them fit in one 512 KB page.
        for (int i = 0; i < 4; i++) {
            CompoundTag tag = new CompoundTag();
            for (int part = 0; part < 8; part++) tag.putString("p" + part, "x".repeat(60_000) + i);
            ItemStack stack = new ItemStack(Items.PAPER);
            stack.set(DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
            network.set(stack, i + 1);
        }
        TerminalHarness terminal = TerminalHarness.memory(helper, network);
        terminal.open();
        helper.assertTrue(terminal.client.size() == 4, "Every large stack must reach the client, got " + terminal.client.size());
        helper.assertTrue(terminal.pages.size() == 4, "Pages are closed by size, got " + terminal.pages.size());
        for (RemoteTerminalSyncPayload page : terminal.pages) {
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(),
                    net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
            RemoteTerminalSyncPayload.CODEC.encode(buffer, page);
            int size = buffer.writerIndex();
            helper.assertTrue(size < 1024 * 1024, "A page must stay under the 1 MiB payload limit, got " + size);
        }
        terminal.discard();
        helper.succeed();
    }
}
