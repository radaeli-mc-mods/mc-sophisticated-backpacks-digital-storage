package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.gametest;

import java.util.UUID;

import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent;
import com.refinedmods.refinedstorage.common.controller.ControllerBlockEntity;
import com.ultramega.refinedtypes.type.energy.EnergyResource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.EnergyStorageAdapterRegistry;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.EnergyStorageConnection;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.SourceLocation;

/** Remote Battery against energy kept in a network's storage, on native blocks (BATTERY.md §3). */
final class BatteryNetworkGameTests {
    private static final long STORED = 50_000L;

    private BatteryNetworkGameTests() {
    }

    /** A Refined Types energy storage block is the stored pool: it is drawn and refilled, the controller is not used. */
    static void refinedTypesStoredEnergy(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        RealNetworks network = RealNetworks.create(helper, "refinedstorage", false);
        BlockPos energyBlock = network.endpoint().north();
        var key = Identifier.parse("refinedtypes:64k_energy_storage_block");
        helper.assertTrue(BuiltInRegistries.BLOCK.containsKey(key), "Refined Types is not loaded");
        helper.getLevel().setBlockAndUpdate(energyBlock, BuiltInRegistries.BLOCK.getValue(key).defaultBlockState());
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(network.ready(player) && storage(helper, network).insert(
                        EnergyResource.ENERGY_RESOURCE, 1L, Action.SIMULATE, () -> "test") == 1L,
                        "Network not ready: " + network.diagnostic(player)))
                .thenExecute(() -> {
                    StorageNetworkComponent storage = storage(helper, network);
                    helper.assertTrue(storage.insert(EnergyResource.ENERGY_RESOURCE, STORED, Action.EXECUTE,
                            () -> "test") == STORED, "Energy storage block refused the fixture energy");
                    var connection = EnergyStorageAdapterRegistry.connect(player, network.binding(),
                            SourceLocation.carriedBy(player));
                    helper.assertTrue(connection.status() == EnergyStorageConnection.Status.CONNECTED,
                            "Energy endpoint not connected: " + connection.status());
                    var target = connection.target().orElseThrow();
                    helper.assertTrue(target.extractStored(1_000L, true, player) == 1_000L, "Stored energy not visible");
                    helper.assertTrue(storage.get(EnergyResource.ENERGY_RESOURCE) == STORED, "Simulation moved energy");
                    helper.assertTrue(target.extractStored(1_000L, false, player) == 1_000L, "Stored energy not drawn");
                    helper.assertTrue(storage.get(EnergyResource.ENERGY_RESOURCE) == STORED - 1_000L,
                            "The energy storage block did not lose the drawn energy");
                    helper.assertTrue(target.insertStored(400L, false, player) == 400L, "Surplus did not return");
                    helper.assertTrue(storage.get(EnergyResource.ENERGY_RESOURCE) == STORED - 600L,
                            "The returned surplus is not in the energy storage block");
                    helper.succeed();
                });
    }

    private static StorageNetworkComponent storage(GameTestHelper helper, RealNetworks network) {
        var controller = (ControllerBlockEntity) helper.getLevel().getBlockEntity(network.endpoint());
        var rsNetwork = controller.getNetworkForItem();
        if (rsNetwork == null) {
            throw new IllegalStateException("Refined Storage network not formed");
        }
        return rsNetwork.getComponent(StorageNetworkComponent.class);
    }

    private static ServerPlayer player(GameTestHelper helper) {
        var level = helper.getLevel();
        var profile = new com.mojang.authlib.GameProfile(UUID.randomUUID(), "battery-test");
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation()) {};
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 1.5, 3.5)));
        return player;
    }
}
