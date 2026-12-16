package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionDiagnosticsPayload;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionDiagnosticsService;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;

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

    public SophisticatedBackpacksDigitalStoragesExpansion(IEventBus modEventBus, ModContainer modContainer) {
        modEventBus.addListener(com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.CraftingCatalogPayload::register);
        modContainer.registerConfig(ModConfig.Type.CLIENT, CraftingClientConfig.SPEC);
        modContainer.registerConfig(ModConfig.Type.SERVER, com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.config.RemoteBatteryConfig.SPEC);
        ModItems.ITEMS.register(modEventBus);
        ModCreativeTabs.TABS.register(modEventBus);
        ModRecipes.SERIALIZERS.register(modEventBus);
        RemoteDepositUpgradeRegistration.registerContainer();
        RemoteRestockUpgradeRegistration.registerContainer();
        RemoteUpgradeRegistrations.registerContainers();
        NeoForge.EVENT_BUS.addListener(EndpointLinkHandler::onRightClickBlock);
        // P06 exceptions: the Remote Terminal listing and the connection diagnostics are the S2C payloads of this target.
        modEventBus.addListener(com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteTerminalSyncPayload::register);
        NeoForge.EVENT_BUS.addListener(com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteTerminalUpgradeContainer::onPlayerTick);
        modEventBus.addListener(ConnectionDiagnosticsPayload::register);
        NeoForge.EVENT_BUS.addListener(ConnectionDiagnosticsService::onPlayerTick);
    }
}
