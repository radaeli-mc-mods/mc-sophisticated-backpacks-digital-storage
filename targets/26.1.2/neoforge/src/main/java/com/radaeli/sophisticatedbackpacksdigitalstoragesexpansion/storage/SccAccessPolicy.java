package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ReachFailure;
import java.util.Optional;
import de.scc.calculator.api.SccNetwork;
import de.scc.calculator.network.NetworkAntennaBlockEntity;
import de.scc.calculator.network.NetworkView;
import de.scc.calculator.network.SccSecurity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** SCC 1.6.5 access policy. Never uses WirelessAccess.antenna, which can load chunks. */
final class SccAccessPolicy {
    private SccAccessPolicy() {}


    static Optional<NetworkView> resolve(ServerPlayer player, StorageEndpoint endpoint,
            SourceLocation source, SccSecurity.Right right) {
        return Optional.ofNullable(check(player, endpoint, source, right).view());
    }

    /** {@code view} is present exactly when {@code failure} is {@link ReachFailure#NONE}. */
    record Access(ReachFailure failure, NetworkView view) {
        private static Access refused(ReachFailure failure) {
            return new Access(failure, null);
        }
    }

    static Access check(ServerPlayer player, StorageEndpoint endpoint, SourceLocation source, SccSecurity.Right right) {
        if (source == null || player == null || !player.isAlive() || player.isSpectator()
                || player instanceof net.neoforged.neoforge.common.util.FakePlayer) return Access.refused(ReachFailure.UNKNOWN);
        var level = player.level().getServer().getLevel(endpoint.dimension());
        if (level == null || !level.isLoaded(endpoint.pos())) return Access.refused(ReachFailure.UNKNOWN);
        if (!level.mayInteract(player, endpoint.pos())) return Access.refused(ReachFailure.ACCESS_DENIED);
        if (!(level.getBlockEntity(endpoint.pos()) instanceof NetworkAntennaBlockEntity antenna)
                || antenna.isRemoved()) return Access.refused(ReachFailure.UNKNOWN);
        boolean sameDimension = source.dimension().equals(endpoint.dimension());
        if (!SccCoverage.inRange(antenna.dimensional(), sameDimension, antenna.infinite(),
                source.position().distanceToSqr(Vec3.atCenterOf(endpoint.pos())), antenna.range())) {
            return Access.refused(!antenna.dimensional() && !sameDimension
                    ? ReachFailure.WRONG_DIMENSION : ReachFailure.OUT_OF_RANGE);
        }
        NetworkView view = SccNetwork.at(level, endpoint.pos());
        if (!view.online() || !SccNetwork.connected(view)) return Access.refused(ReachFailure.NETWORK_OFFLINE);
        boolean allowed = right == null
                ? SccSecurity.may(player, view, SccSecurity.Right.PUT) || SccSecurity.may(player, view, SccSecurity.Right.TAKE)
                : SccSecurity.may(player, view, right);
        return allowed ? new Access(ReachFailure.NONE, view) : Access.refused(ReachFailure.ACCESS_DENIED);
    }
}
