package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.gametest;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.*;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.*;

/** Native blocks, native topology and native storage; no substituted StorageTarget. */
record RealNetworks(ServerLevel level, String backend, BlockPos endpoint) {
    static RealNetworks create(GameTestHelper helper, String backend) {
        return createAt(helper.getLevel(), backend, helper.absolutePos(new BlockPos(2, 1, 2)));
    }
    static RealNetworks createAt(ServerLevel level, String backend, BlockPos origin) {
        var network = new RealNetworks(level, backend, origin);
        switch (backend) {
            case "ae2" -> {
                network.place(origin, "ae2:wireless_access_point");
                var point = (appeng.blockentity.networking.WirelessAccessPointBlockEntity) level.getBlockEntity(origin);
                var back = point.getGridConnectableSides(point.getOrientation()).iterator().next();
                network.place(origin.relative(back), "ae2:creative_energy_cell");
                // The drive cannot connect through its front face.
                BlockPos drivePos = origin.relative(back).east();
                network.place(drivePos, "ae2:drive");
                var drive = (appeng.blockentity.storage.DriveBlockEntity) level.getBlockEntity(drivePos);
                drive.getInternalInventory().setItemDirect(0, item("ae2:item_storage_cell_1k"));
                drive.getInternalInventory().setItemDirect(1, item("ae2:fluid_storage_cell_1k"));
            }
            case "toms_storage" -> {
                network.place(origin.north(), "toms_storage:inventory_connector");
                network.place(origin.north(2), "minecraft:chest");
                network.place(origin, "toms_storage:storage_terminal");
            }
            case "integrateddynamics" -> IntegratedNetworkFixture.create(level, origin);
            default -> throw new IllegalArgumentException(backend);
        }
        return network;
    }

    private void place(BlockPos pos, String id) {
        var key = Identifier.parse(id);
        if (!BuiltInRegistries.BLOCK.containsKey(key)) throw new IllegalStateException("Missing fixture block " + id);
        level.setBlockAndUpdate(pos, BuiltInRegistries.BLOCK.getValue(key).defaultBlockState());
    }
    private static ItemStack item(String id) {
        var key = Identifier.parse(id);
        if (!BuiltInRegistries.ITEM.containsKey(key)) throw new IllegalStateException("Missing fixture item " + id);
        return new ItemStack(BuiltInRegistries.ITEM.getValue(key));
    }
    void disconnectPower() {
        switch (backend) {
            case "ae2" -> {
                var point = (appeng.blockentity.networking.WirelessAccessPointBlockEntity) level.getBlockEntity(endpoint);
                var back = point.getGridConnectableSides(point.getOrientation()).iterator().next();
                level.removeBlock(endpoint.relative(back), false);
            }
            case "integrateddynamics" -> level.removeBlock(endpoint.below(), false);
            default -> throw new IllegalStateException("This backend does not use network power");
        }
    }
    StorageEndpoint binding() { return new StorageEndpoint(backend, level.dimension(), endpoint); }
    StorageTarget target(ServerPlayer player) {
        return StorageAdapterRegistry.connect(player, binding(), SourceLocation.carriedBy(player),
                StorageOperation.INSERT).target().orElseThrow(() -> new IllegalStateException("Network unavailable: " + backend));
    }
    String diagnostic(ServerPlayer player) {
        var connection = StorageAdapterRegistry.connect(player, binding(), SourceLocation.carriedBy(player), StorageOperation.INSERT);
        if (backend.equals("integrateddynamics")) return IntegratedNetworkFixture.diagnostic(level, endpoint, connection.status().toString());
        if (backend.equals("toms_storage")) return connection.status() + "; connector=" + ((com.tom.storagemod.block.entity.InventoryConnectorBlockEntity) level.getBlockEntity(endpoint.north())).getUsage() + "; nodes=" + com.tom.storagemod.inventory.InventoryCableNetwork.getNetwork(level).getNetworkNodes(endpoint);
        return connection.status().toString();
    }
    boolean ready(ServerPlayer player) {
        if (backend.equals("toms_storage") && ((com.tom.storagemod.block.entity.InventoryConnectorBlockEntity) level.getBlockEntity(endpoint.north())).getUsage().all() == 0) return false;
        return StorageAdapterRegistry.connect(player, binding(), SourceLocation.carriedBy(player),
                StorageOperation.INSERT).target().filter(target -> target.simulateInsert(new ItemStack(net.minecraft.world.item.Items.STONE), player) == 1).isPresent();
    }
}



