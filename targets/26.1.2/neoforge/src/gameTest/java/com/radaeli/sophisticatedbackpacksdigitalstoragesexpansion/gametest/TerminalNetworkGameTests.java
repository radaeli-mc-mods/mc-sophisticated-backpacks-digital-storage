package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.gametest;

import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageEndpoint;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageTarget;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.terminal.TerminalAction;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteTerminalSettings.InventoryShift;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.TerminalAccess;

/**
 * The Remote Terminal against native blocks of every installed backend: its own listing view, extraction, insertion
 * and Shift + click routing, with no substituted storage. Backends absent from the profile pass immediately.
 */
public final class TerminalNetworkGameTests {
    private TerminalNetworkGameTests() {
    }

    public static void ae2(GameTestHelper helper) {
        run(helper, "ae2");
    }

    public static void refinedstorage(GameTestHelper helper) {
        run(helper, "refinedstorage");
    }

    public static void toms(GameTestHelper helper) {
        run(helper, "toms_storage");
    }

    public static void scc(GameTestHelper helper) {
        run(helper, "scc");
    }

    public static void integrated(GameTestHelper helper) {
        run(helper, "integrateddynamics");
    }

    static void run(GameTestHelper helper, String backend) {
        ServerPlayer player = TerminalHarness.player(helper, new Vec3(2.5, 1.5, 3.5));
        RealNetworks network = RealNetworks.create(helper, backend, false);
        StorageEndpoint endpoint = network.binding();
        ItemStack stone = new ItemStack(Items.COBBLESTONE);
        ItemStack named = new ItemStack(Items.DIAMOND);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Terminal diamond"));
        ItemStack dirt = new ItemStack(Items.DIRT);
        TerminalHarness[] terminal = new TerminalHarness[1];
        // Backends may accept items only some ticks after their blocks are ready, so seeding retries the remainder.
        // The tab is opened first: Tom's finds insertion slots only after its stock has been read once.
        ItemStack[] pending = {stone.copyWithCount(64), stone.copyWithCount(36), named.copyWithCount(3)};

        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(network.ready(player), "Network not ready: " + backend))
                .thenIdle(20)
                // A failed assertion does not stop the sequence, so the terminal exists before anything can fail.
                .thenExecute(() -> {
                    terminal[0] = TerminalHarness.create(helper, player, endpoint, TerminalAccess.NATIVE);
                    terminal[0].open();
                })
                .thenWaitUntil(() -> {
                    poll(network, terminal[0]);
                    StorageTarget target = network.target(player);
                    for (int i = 0; i < pending.length; i++) {
                        if (!pending[i].isEmpty()) pending[i] = target.insert(pending[i], player);
                    }
                    helper.assertTrue(pending[0].isEmpty() && pending[1].isEmpty() && pending[2].isEmpty(),
                            "Seeding failed for " + backend + ": " + pending[0] + " / " + pending[1] + " / " + pending[2]);
                })
                .thenWaitUntil(() -> {
                    poll(network, terminal[0]);
                    helper.assertTrue(terminal[0].listed(stone) == 100 && terminal[0].listed(named) == 3,
                            backend + " listing: " + terminal[0].client.entries().stream()
                                    .map(entry -> entry.stack() + " " + entry.stack().getComponentsPatch() + " x" + entry.amount())
                                    .toList());
                })
                // One terminal action per game tick: every click waits for the next one.
                .thenIdle(1)
                .thenExecute(() -> {
                    terminal[0].click(terminal[0].serial(stone), TerminalAction.TAKE_STACK);
                    helper.assertTrue(terminal[0].cursor().getCount() == 64, backend + " extraction to the cursor");
                })
                .thenWaitUntil(() -> {
                    poll(network, terminal[0]);
                    helper.assertTrue(terminal[0].listed(stone) == 36, backend + " refresh after extraction: " + terminal[0].listed(stone));
                })
                .thenIdle(1)
                .thenExecute(() -> {
                    terminal[0].click(0, TerminalAction.INSERT_CURSOR);
                    helper.assertTrue(terminal[0].cursor().isEmpty(), backend + " insertion from the cursor");
                })
                .thenWaitUntil(() -> {
                    poll(network, terminal[0]);
                    helper.assertTrue(terminal[0].listed(stone) == 100, backend + " refresh after insertion: " + terminal[0].listed(stone));
                })
                .thenIdle(1)
                .thenExecute(() -> {
                    terminal[0].click(terminal[0].serial(named), TerminalAction.SHIFT_TAKE);
                    helper.assertTrue(terminal[0].inventoryCount(named) == 3, backend + " Shift + click extraction keeps components");
                    terminal[0].settings(terminal[0].settings().withInventoryShift(InventoryShift.NETWORK));
                    terminal[0].inventorySlot(0, dirt.copyWithCount(10));
                    terminal[0].shiftInventorySlot(0);
                    helper.assertTrue(terminal[0].player.getInventory().getItem(9).isEmpty(), backend + " Shift + click into the network");
                })
                .thenWaitUntil(() -> {
                    poll(network, terminal[0]);
                    helper.assertTrue(terminal[0].listed(dirt) == 10 && terminal[0].listed(named) == 0,
                            backend + " refresh after routing: " + terminal[0].listed(dirt) + " / " + terminal[0].listed(named));
                })
                .thenExecute(() -> {
                    terminal[0].discard();
                    helper.succeed();
                });
    }

    private static void poll(RealNetworks network, TerminalHarness terminal) {
        network.power();
        terminal.tick();
    }
}
