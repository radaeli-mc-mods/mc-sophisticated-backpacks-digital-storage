package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.SourceLocation;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageAdapterRegistry;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageEndpoint;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageOperation;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageTarget;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.terminal.TerminalAction;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteTerminalSettings.InventoryShift;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.TerminalAccess;

/**
 * The Remote Terminal against native blocks of every installed backend: its own listing view, extraction, insertion
 * and Shift + click routing, with no substituted storage. Backends absent from the profile pass immediately.
 */
@PrefixGameTestTemplate(false)
public final class TerminalNetworkGameTests {
    private TerminalNetworkGameTests() {
    }

    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests", timeoutTicks = 600)
    public static void terminalNativeAe2(GameTestHelper helper) {
        run(helper, "ae2");
    }

    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests", timeoutTicks = 600)
    public static void terminalNativeRefinedStorage(GameTestHelper helper) {
        run(helper, "refinedstorage");
    }

    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests", timeoutTicks = 600)
    public static void terminalNativeToms(GameTestHelper helper) {
        run(helper, "toms_storage");
    }

    @GameTest(template = "empty", templateNamespace = "digitalstorage_tests", timeoutTicks = 600)
    public static void terminalNativeIntegrated(GameTestHelper helper) {
        run(helper, "integrateddynamics");
    }

    private static void run(GameTestHelper helper, String backend) {
        if (!StorageAdapterRegistry.installedBackendIds().contains(backend)) {
            helper.succeed();
            return;
        }
        ServerPlayer player = TerminalHarness.player(helper, new Vec3(2.5, 1.5, 3.5));
        BlockPos origin = helper.absolutePos(new BlockPos(2, 1, 2));
        build(helper, backend, origin);
        StorageEndpoint endpoint = new StorageEndpoint(backend, helper.getLevel().dimension(), origin);
        ItemStack stone = new ItemStack(Items.COBBLESTONE);
        ItemStack named = new ItemStack(Items.DIAMOND);
        named.setHoverName(Component.literal("Terminal diamond"));
        ItemStack dirt = new ItemStack(Items.DIRT);
        TerminalHarness[] terminal = new TerminalHarness[1];
        // Backends may accept items only some ticks after their blocks are ready, so seeding retries the remainder.
        // The tab is opened first: Tom's finds insertion slots only after its stock has been read once.
        ItemStack[] pending = {stone.copyWithCount(64), stone.copyWithCount(36), named.copyWithCount(3)};

        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(ready(helper, backend, player, endpoint), "Network not ready: " + backend))
                .thenIdle(20)
                // A failed assertion does not stop the sequence, so the terminal exists before anything can fail.
                .thenExecute(() -> {
                    terminal[0] = TerminalHarness.create(helper, player, endpoint, TerminalAccess.NATIVE);
                    terminal[0].open();
                })
                .thenWaitUntil(() -> {
                    poll(helper, backend, terminal[0]);
                    StorageTarget target = target(helper, backend, player, endpoint);
                    for (int i = 0; i < pending.length; i++) {
                        if (!pending[i].isEmpty()) pending[i] = target.insert(pending[i], player);
                    }
                    helper.assertTrue(pending[0].isEmpty() && pending[1].isEmpty() && pending[2].isEmpty(),
                            "Seeding failed for " + backend + ": " + pending[0] + " / " + pending[1] + " / " + pending[2]);
                })
                .thenWaitUntil(() -> {
                    poll(helper, backend, terminal[0]);
                    helper.assertTrue(terminal[0].listed(stone) == 100 && terminal[0].listed(named) == 3,
                            backend + " listing: " + terminal[0].client.entries().stream()
                                    .map(entry -> entry.stack() + " " + entry.stack().getTag() + " x" + entry.amount())
                                    .toList());
                })
                // One terminal action per game tick: every click waits for the next one.
                .thenIdle(1)
                .thenExecute(() -> {
                    terminal[0].click(terminal[0].serial(stone), TerminalAction.TAKE_STACK);
                    helper.assertTrue(terminal[0].cursor().getCount() == 64, backend + " extraction to the cursor");
                })
                .thenWaitUntil(() -> {
                    poll(helper, backend, terminal[0]);
                    helper.assertTrue(terminal[0].listed(stone) == 36, backend + " refresh after extraction: " + terminal[0].listed(stone));
                })
                .thenIdle(1)
                .thenExecute(() -> {
                    terminal[0].click(0, TerminalAction.INSERT_CURSOR);
                    helper.assertTrue(terminal[0].cursor().isEmpty(), backend + " insertion from the cursor");
                })
                .thenWaitUntil(() -> {
                    poll(helper, backend, terminal[0]);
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
                    poll(helper, backend, terminal[0]);
                    helper.assertTrue(terminal[0].listed(dirt) == 10 && terminal[0].listed(named) == 0,
                            backend + " refresh after routing: " + terminal[0].listed(dirt) + " / " + terminal[0].listed(named));
                })
                .thenExecute(() -> {
                    terminal[0].discard();
                    helper.succeed();
                });
    }

    private static void poll(GameTestHelper helper, String backend, TerminalHarness terminal) {
        power(helper, backend, terminal.wrapper.getEndpoint().orElseThrow().pos());
        terminal.tick();
    }

    private static boolean ready(GameTestHelper helper, String backend, ServerPlayer player, StorageEndpoint endpoint) {
        power(helper, backend, endpoint.pos());
        var source = SourceLocation.carriedBy(player);
        return StorageAdapterRegistry.connect(player, endpoint, source, StorageOperation.EXTRACT).target().isPresent()
                && StorageAdapterRegistry.connect(player, endpoint, source, StorageOperation.INSERT).target()
                        .filter(target -> target.simulateInsert(new ItemStack(Items.STONE), player) == 1).isPresent();
    }

    private static StorageTarget target(GameTestHelper helper, String backend, ServerPlayer player, StorageEndpoint endpoint) {
        power(helper, backend, endpoint.pos());
        return StorageAdapterRegistry.connect(player, endpoint, SourceLocation.carriedBy(player), StorageOperation.INSERT)
                .target().orElseThrow(() -> new IllegalStateException("Network unavailable: " + backend));
    }

    private static void power(GameTestHelper helper, String backend, BlockPos endpoint) {
    }

    private static void build(GameTestHelper helper, String backend, BlockPos origin) {
        switch (backend) {
            case "ae2" -> {
                place(helper, origin, "ae2:wireless_access_point");
                var point = (appeng.blockentity.networking.WirelessAccessPointBlockEntity) helper.getLevel().getBlockEntity(origin);
                var back = point.getGridConnectableSides(point.getOrientation()).iterator().next();
                place(helper, origin.relative(back), "ae2:creative_energy_cell");
                // The drive cannot connect through its front face.
                BlockPos drivePos = origin.relative(back).east();
                place(helper, drivePos, "ae2:drive");
                var drive = (appeng.blockentity.storage.DriveBlockEntity) helper.getLevel().getBlockEntity(drivePos);
                drive.getInternalInventory().setItemDirect(0, new ItemStack(BuiltInRegistries.ITEM.get(
                        new ResourceLocation("ae2:item_storage_cell_1k"))));
            }
            case "refinedstorage" -> {
                place(helper, origin, "refinedstorage:creative_controller");
                place(helper, origin.west(), "refinedstorage:disk_drive");
                // A transmitter conducts only through its own facing: it must face the controller.
                var transmitter = (com.refinedmods.refinedstorage.block.WirelessTransmitterBlock) BuiltInRegistries.BLOCK
                        .get(new ResourceLocation("refinedstorage:wireless_transmitter"));
                helper.getLevel().setBlockAndUpdate(origin.east(), transmitter.defaultBlockState()
                        .setValue(transmitter.getDirection().getProperty(), net.minecraft.core.Direction.WEST));
                var level = helper.getLevel();
                var manager = com.refinedmods.refinedstorage.apiimpl.API.instance().getStorageDiskManager(level);
                java.util.UUID id = java.util.UUID.randomUUID();
                manager.set(id, com.refinedmods.refinedstorage.apiimpl.API.instance().createDefaultItemDisk(level, 1000, null));
                manager.markForSaving();
                ItemStack disk = new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation("refinedstorage:1k_storage_disk")));
                ((com.refinedmods.refinedstorage.item.StorageDiskItem) disk.getItem()).setId(disk, id);
                var driveEntity = (com.refinedmods.refinedstorage.blockentity.DiskDriveBlockEntity) level.getBlockEntity(origin.west());
                driveEntity.getNode().getDisks().insertItem(0, disk, false);
            }
            case "toms_storage" -> {
                place(helper, origin.north(), "toms_storage:ts.inventory_connector");
                place(helper, origin.north(2), "minecraft:chest");
                place(helper, origin, "toms_storage:ts.storage_terminal");
            }
            case "integrateddynamics" -> IntegratedNetworkFixture.create(helper, origin);
            default -> throw new IllegalArgumentException(backend);
        }
    }

    private static void place(GameTestHelper helper, BlockPos pos, String id) {
        var key = new ResourceLocation(id);
        if (!BuiltInRegistries.BLOCK.containsKey(key)) throw new IllegalStateException("Missing fixture block " + id);
        helper.getLevel().setBlockAndUpdate(pos, BuiltInRegistries.BLOCK.get(key).defaultBlockState());
    }
}
