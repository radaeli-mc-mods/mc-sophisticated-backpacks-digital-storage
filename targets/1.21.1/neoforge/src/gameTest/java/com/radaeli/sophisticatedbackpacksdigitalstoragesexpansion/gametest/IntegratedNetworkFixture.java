package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import org.cyclops.integrateddynamics.RegistryEntries;
import org.cyclops.integrateddynamics.core.helper.PartHelpers;
import org.cyclops.integrateddynamics.part.PartTypeConnectorOmniDirectional;

/** Native Omni, creative battery and a Tunnels item interface over a vanilla chest. */
final class IntegratedNetworkFixture {
    static void create(GameTestHelper helper, BlockPos origin) {
        var level = helper.getLevel();
        for (var pos : java.util.List.of(origin, origin.east(), origin.east(2))) {
            level.setBlockAndUpdate(pos, RegistryEntries.BLOCK_CABLE.get().defaultBlockState());
        }
        level.setBlockAndUpdate(origin.below(), ((net.minecraft.world.level.block.Block)
                RegistryEntries.BLOCK_ENERGY_BATTERY_CREATIVE.get()).defaultBlockState());
        ((org.cyclops.integrateddynamics.blockentity.BlockEntityEnergyBattery) level.getBlockEntity(origin.below())).setEnergyStored(1_000_000);
        var omni = new PartTypeConnectorOmniDirectional.State();
        omni.generateId();
        omni.setGroupId(PartTypeConnectorOmniDirectional.generateGroupId());
        helper.assertTrue(PartHelpers.addPart(level, origin, Direction.UP,
                org.cyclops.integrateddynamics.core.part.PartTypes.CONNECTOR_OMNI, omni), "Omni placement failed");
        level.setBlockAndUpdate(origin.east().below(), net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
        var item = org.cyclops.integratedtunnels.part.PartTypes.INTERFACE_ITEM.defaultBlockState();
        item.generateId();
        helper.assertTrue(PartHelpers.addPart(level, origin.east(), Direction.DOWN,
                org.cyclops.integratedtunnels.part.PartTypes.INTERFACE_ITEM, item), "Item interface placement failed");
    }
}
