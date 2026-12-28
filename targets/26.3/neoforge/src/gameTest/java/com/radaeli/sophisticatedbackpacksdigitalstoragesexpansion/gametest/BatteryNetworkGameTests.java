package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.gametest;

import java.util.function.LongSupplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.ModItems;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.config.RemoteBatteryConfig;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.EnergyStorageAdapterRegistry;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.EnergyStorageConnection;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.EnergyStorageTarget;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.SourceLocation;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageEndpoint;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteBatteryUpgradeWrapper;

/** The installed Remote Battery charging a real item from native blocks (BATTERY.md §5). */
final class BatteryNetworkGameTests {
    private static final int CHARGED_SLOT = 1;

    private BatteryNetworkGameTests() {
    }

    /** A finite AE2 cell pays for every FE delivered and is never drawn below the configured reserve (D3/D5). */
    static void ae2NetworkEnergy(GameTestHelper helper) {
        ServerPlayer player = TerminalHarness.player(helper, new Vec3(2.5, 1.5, 3.5));
        RealNetworks network = RealNetworks.create(helper, "ae2");
        var point = (appeng.blockentity.networking.WirelessAccessPointBlockEntity) helper.getLevel().getBlockEntity(network.endpoint());
        BlockPos cellPos = network.endpoint().relative(point.getGridConnectableSides(point.getOrientation()).iterator().next());
        helper.getLevel().setBlockAndUpdate(cellPos, BuiltInRegistries.BLOCK.getValue(Identifier.parse("ae2:dense_energy_cell")).defaultBlockState());
        var cell = (appeng.blockentity.networking.EnergyCellBlockEntity) helper.getLevel().getBlockEntity(cellPos);
        double floor = cell.getAEMaxPower() * RemoteBatteryConfig.networkReserveRatio();
        // Half of the reserve: enough to keep the network running, nothing to spare.
        cell.injectAEPower(floor / 2, appeng.api.config.Actionable.MODULATE);
        RemoteBatteryUpgradeWrapper battery = install(player, network.binding(), "ae2:portable_item_cell_1k");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(network.ready(player), "Network not ready: " + network.diagnostic(player)))
                .thenExecute(() -> {
                    EnergyStorageTarget target = connect(player, network.binding());
                    helper.assertTrue(target.capacity(player) > 0 && target.stored(player) > 0, "Grid power not visible");
                    helper.assertTrue(target.extractStored(1_000L, true, player) == 0L, "AE2 alone has no stored FE pool on 26.3");
                    double before = cell.getAECurrentPower();
                    helper.assertTrue(target.extract(1_000L, true, player) == 1_000L && cell.getAECurrentPower() == before,
                            "Simulated extraction moved grid power");
                })
                .thenExecuteFor(30, () -> {
                    battery.tick(player, player.level(), player.blockPosition());
                    helper.assertTrue(charge(player) == 0L, "The reserve floor was ignored");
                })
                .thenExecute(() -> cell.injectAEPower(floor * 3, appeng.api.config.Actionable.MODULATE))
                .thenWaitUntil(() -> chargeAndMeasure(helper, player, battery, () -> Math.round(cell.getAECurrentPower() * 2)))
                .thenExecute(() -> helper.assertTrue(cell.getAECurrentPower() >= floor, "Charging went below the reserve"))
                .thenSucceed();
    }

    /** The batteries of an Integrated Dynamics network are stored energy: they pay for the charge with no floor (D4/D8). */
    static void integratedStoredEnergy(GameTestHelper helper) {
        BlockPos omni = IntegratedAccessGameTests.network(helper, 1);
        helper.getLevel().setBlockAndUpdate(omni.below(), Blocks.STONE.defaultBlockState());
        BlockPos batteryPos = omni.east().below();
        helper.getLevel().setBlockAndUpdate(batteryPos, ((net.minecraft.world.level.block.Block)
                org.cyclops.integrateddynamics.RegistryEntries.BLOCK_ENERGY_BATTERY.get()).defaultBlockState());
        var stored = (org.cyclops.integrateddynamics.blockentity.BlockEntityEnergyBattery) helper.getLevel().getBlockEntity(batteryPos);
        stored.setEnergyStored(100_000);
        ServerPlayer player = IntegratedAccessGameTests.player(helper);
        player.setShiftKeyDown(false);
        var endpoint = new StorageEndpoint("integrateddynamics", helper.getLevel().dimension(), omni);
        IntegratedAccessGameTests.whenReady(helper, omni, player, () -> {
            RemoteBatteryUpgradeWrapper battery = install(player, endpoint, "integrateddynamics:energy_battery");
            helper.succeedWhen(() -> chargeAndMeasure(helper, player, battery, stored::getEnergyStored));
        });
    }

    /** Tom's has no energy API: the link is kept, the reason is explicit and nothing is charged. */
    static void tomsHasNoEnergy(GameTestHelper helper) {
        ServerPlayer player = TerminalHarness.player(helper, new Vec3(2.5, 1.5, 3.5));
        RealNetworks network = RealNetworks.create(helper, "toms_storage");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(network.ready(player), "Network not ready: " + network.diagnostic(player)))
                .thenExecute(() -> {
                    var connection = EnergyStorageAdapterRegistry.connect(player, network.binding(), SourceLocation.carriedBy(player));
                    helper.assertTrue(connection.status() == EnergyStorageConnection.Status.UNSUPPORTED_ENERGY && connection.target().isEmpty(),
                            "Tom's did not report its explicit energy incompatibility: " + connection.status());
                    RemoteBatteryUpgradeWrapper battery = install(player, network.binding(), "minecraft:stone");
                    battery.tick(player, player.level(), player.blockPosition());
                    helper.assertTrue(battery.getEndpoint().orElseThrow().equals(network.binding()), "The incompatible link was dropped");
                })
                .thenSucceed();
    }

    /** One tick at a time, so that idle network drain never hides energy created or lost by the upgrade. */
    private static void chargeAndMeasure(GameTestHelper helper, ServerPlayer player, RemoteBatteryUpgradeWrapper battery, LongSupplier networkFe) {
        long networkBefore = networkFe.getAsLong();
        long itemBefore = charge(player);
        battery.tick(player, player.level(), player.blockPosition());
        long delivered = charge(player) - itemBefore;
        long paid = networkBefore - networkFe.getAsLong();
        helper.assertTrue(delivered > 0L, "The item was not charged");
        // One AE is two FE and a delivery may be rounded to a whole AE.
        if (Math.abs(paid - delivered) > 2L) throw helper.assertionException("Energy not conserved: network paid " + paid + " FE, item got " + delivered);
    }

    private static EnergyStorageTarget connect(ServerPlayer player, StorageEndpoint endpoint) {
        var connection = EnergyStorageAdapterRegistry.connect(player, endpoint, SourceLocation.carriedBy(player));
        return connection.target().orElseThrow(() -> new IllegalStateException("Energy endpoint not connected: " + connection.status()));
    }

    private static RemoteBatteryUpgradeWrapper install(ServerPlayer player, StorageEndpoint endpoint, String heldItem) {
        var bag = new ItemStack(net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.NETHERITE_BACKPACK.get());
        player.getInventory().setItem(0, bag);
        var key = Identifier.parse(heldItem);
        if (!BuiltInRegistries.ITEM.containsKey(key)) throw new IllegalStateException("Missing fixture item " + heldItem);
        player.getInventory().setItem(CHARGED_SLOT, new ItemStack(BuiltInRegistries.ITEM.getValue(key)));
        player.getInventory().setSelectedSlot(CHARGED_SLOT);
        var storage = BackpackWrapper.fromStack(bag);
        storage.onInit(player.level());
        storage.getUpgradeHandler().set(0, ItemResource.of(ModItems.REMOTE_BATTERY_UPGRADE.get()), 1);
        var wrapper = (RemoteBatteryUpgradeWrapper) storage.getUpgradeHandler().getSlotWrappers().get(0);
        wrapper.setEndpoint(endpoint);
        return wrapper;
    }

    private static long charge(ServerPlayer player) {
        var energy = ItemAccess.forPlayerSlot(player, CHARGED_SLOT).getCapability(Capabilities.Energy.ITEM);
        if (energy == null) throw new IllegalStateException("The fixture item does not hold energy");
        return energy.getAmountAsLong();
    }
}
