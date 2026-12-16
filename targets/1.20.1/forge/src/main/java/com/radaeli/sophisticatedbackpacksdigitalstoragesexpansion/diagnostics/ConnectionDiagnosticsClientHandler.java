package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;

/** Client-only delivery of a state to the open menu; referenced from the network handler through DistExecutor. */
final class ConnectionDiagnosticsClientHandler {
    private ConnectionDiagnosticsClientHandler() {
    }

    /** Ignored unless it addresses the menu the player still has open. */
    static void handle(ConnectionDiagnosticsPayload payload) {
        Player player = Minecraft.getInstance().player;
        if (player != null && player.containerMenu instanceof StorageContainerMenuBase<?> menu
                && menu.containerId == payload.menu()
                && menu.getUpgradeContainers().get(payload.container()) instanceof ConnectionDiagnosticsSource source) {
            source.receiveDiagnostics(ConnectionHealthState.fromId(payload.state()), payload.flags());
        }
    }
}
