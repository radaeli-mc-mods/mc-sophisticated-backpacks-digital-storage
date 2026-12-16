package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;
import net.p3pp3rf1y.sophisticatedcore.common.gui.UpgradeContainerBase;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.EnergyStorageAdapterRegistry;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.EnergyStorageConnection;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.FluidStorageAccess;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.FluidStorageAdapterRegistry;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.FluidStorageConnection;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.SourceLocation;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageAdapterRegistry;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageEndpoint;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageOperation;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.ManuallyLinkedUpgrade;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.UpgradeOperationContext;

/** Server side of the tab diagnostics: only the open tab is checked, without listing or keeping any target (P11). */
public final class ConnectionDiagnosticsService {
    private ConnectionDiagnosticsService() {
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            tick(player, payload -> PacketDistributor.sendToPlayer(player, payload));
        }
    }

    /** Returns whether the open tab was checked on this tick. */
    public static boolean tick(ServerPlayer player, Consumer<ConnectionDiagnosticsPayload> sender) {
        if (!(player.containerMenu instanceof StorageContainerMenuBase<?> menu)) return false;
        UpgradeContainerBase<?, ?> open = menu.getOpenContainer().orElse(null);
        if (!(open instanceof ConnectionDiagnosticsSource source)) return false;
        UpgradeOperationContext context = UpgradeOperationContext.fromCurrentMenu(player, open).orElse(null);
        if (context == null) return false;
        ConnectionDiagnosticsState state = source.diagnosticsState();
        StorageEndpoint endpoint = source.getEndpoint().orElse(null);
        if (endpoint == null) {
            state.reset();
            return false;
        }
        if (!state.due(player.serverLevel().getGameTime())) return false;
        ConnectionHealthResolver.Result result = evaluate(player, context.source(), source, endpoint);
        if (state.changed(result)) {
            sender.accept(new ConnectionDiagnosticsPayload(menu.containerId, open.getUpgradeContainerId(),
                    result.state().id(), result.flags()));
        }
        return true;
    }

    private static ConnectionHealthResolver.Result evaluate(ServerPlayer player, SourceLocation origin,
            ConnectionDiagnosticsSource source, StorageEndpoint endpoint) {
        List<ConnectionHealthResolver.OperationCheck> checks = new ArrayList<>();
        for (ConnectionDiagnosticsSource.RequiredCheck required : source.requiredChecks()) {
            checks.add(new ConnectionHealthResolver.OperationCheck(required.op(),
                    check(player, origin, endpoint, required)));
        }
        var stack = source.upgradeStack();
        boolean pending = stack.getItem() instanceof ManuallyLinkedUpgrade upgrade && !upgrade.canChangeBinding(stack);
        return ConnectionHealthResolver.resolve(checks, pending).withDisabled(!source.isUpgradeEnabled());
    }

    private static ConnectionHealthState check(ServerPlayer player, SourceLocation origin, StorageEndpoint endpoint,
            ConnectionDiagnosticsSource.RequiredCheck required) {
        boolean insert = required.op() == ConnectionHealthResolver.Op.INSERT;
        StorageOperation operation = insert ? StorageOperation.INSERT : StorageOperation.EXTRACT;
        return switch (required.resource()) {
            case ITEMS -> {
                var diagnosis = StorageAdapterRegistry.diagnose(player, endpoint, origin, operation);
                yield ConnectionDiagnosticsMapping.item(diagnosis.status(), diagnosis.reach());
            }
            case FLUIDS -> {
                var status = FluidStorageAdapterRegistry.connect(player, endpoint, origin,
                        insert ? FluidStorageAccess.INSERT : FluidStorageAccess.EXTRACT).status();
                ReachFailure itemReach = status == FluidStorageConnection.Status.UNAVAILABLE
                        ? StorageAdapterRegistry.diagnose(player, endpoint, origin, operation).reach() : ReachFailure.NONE;
                yield ConnectionDiagnosticsMapping.fluid(status, itemReach);
            }
            case ENERGY -> {
                var status = EnergyStorageAdapterRegistry.connect(player, endpoint, origin).status();
                ReachFailure itemReach = status == EnergyStorageConnection.Status.UNAVAILABLE
                        ? StorageAdapterRegistry.diagnose(player, endpoint, origin, operation).reach() : ReachFailure.NONE;
                yield ConnectionDiagnosticsMapping.energy(status, itemReach);
            }
        };
    }
}
