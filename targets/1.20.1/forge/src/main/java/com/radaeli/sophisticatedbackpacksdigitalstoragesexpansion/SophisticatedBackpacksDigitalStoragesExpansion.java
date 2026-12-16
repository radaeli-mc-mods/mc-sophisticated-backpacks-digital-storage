package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionDiagnosticsPayload;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionDiagnosticsService;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.config.CraftingClientConfig;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.EndpointLinkHandler;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.recipe.ModRecipes;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.registry.ModCreativeTabs;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteDepositUpgradeRegistration;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteRestockUpgradeRegistration;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteUpgradeRegistrations;

/** NeoForge entry point for Sophisticated Backpacks digital storage integrations. */
@Mod(SophisticatedBackpacksDigitalStoragesExpansion.MOD_ID)
public final class SophisticatedBackpacksDigitalStoragesExpansion {
    public static final String MOD_ID = "sophisticated_backpacks_digital_storages_expansion";

    public SophisticatedBackpacksDigitalStoragesExpansion() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, CraftingClientConfig.SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.config.RemoteBatteryConfig.SPEC);
        var modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModItems.ITEMS.register(modEventBus);
        ModCreativeTabs.TABS.register(modEventBus);
        ModRecipes.SERIALIZERS.register(modEventBus);
        RemoteDepositUpgradeRegistration.registerContainer();
        RemoteRestockUpgradeRegistration.registerContainer();
        RemoteUpgradeRegistrations.registerContainers();
        MinecraftForge.EVENT_BUS.addListener(EndpointLinkHandler::onRightClickBlock);
        // P06 exception: the Remote Terminal listing and the connection diagnostics are the S2C messages of this target.
        com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteTerminalSyncPayload.register();
        MinecraftForge.EVENT_BUS.addListener(com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteTerminalUpgradeContainer::onPlayerTick);
        ConnectionDiagnosticsPayload.register();
        MinecraftForge.EVENT_BUS.addListener(ConnectionDiagnosticsService::onPlayerTick);
    }
}
