package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;

/** Client-only delivery of a terminal page to the open menu; referenced from the network handler through DistExecutor. */
final class RemoteTerminalClientHandler {
    private RemoteTerminalClientHandler() {
    }

    static void handle(RemoteTerminalSyncPayload payload) {
        Player player = Minecraft.getInstance().player;
        if (player != null && player.containerMenu instanceof StorageContainerMenuBase<?> menu
                && menu.containerId == payload.menu()
                && menu.getUpgradeContainers().get(payload.container()) instanceof RemoteTerminalUpgradeContainer container) {
            container.receiveSync(payload);
        }
    }
}
