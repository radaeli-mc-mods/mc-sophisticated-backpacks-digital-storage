package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics;

import java.util.List;

/** Folds the operations one upgrade needs into the single state its tab shows. */
public final class ConnectionHealthResolver {
    public static final int FLAG_PENDING = 1;
    public static final int FLAG_DISABLED = 2;
    public static final int FLAG_INSERT_OK = 4;
    public static final int FLAG_EXTRACT_OK = 8;

    public enum Op { INSERT, EXTRACT, ACCESS }

    public record OperationCheck(Op op, ConnectionHealthState failureOrConnected) {
    }

    public record Result(ConnectionHealthState state, int flags) {
        /** A disabled upgrade is still diagnosed; only the flag changes. */
        public Result withDisabled(boolean disabled) {
            return disabled ? new Result(state, flags | FLAG_DISABLED) : this;
        }
    }

    private ConnectionHealthResolver() {
    }

    /**
     * @param checks required operations in the order that decides the reason when all of them fail; empty without a link
     * @param pending whether the upgrade holds a reservation or delivery that blocks changing its link
     */
    public static Result resolve(List<OperationCheck> checks, boolean pending) {
        int flags = pending ? FLAG_PENDING : 0;
        if (checks.isEmpty()) return new Result(ConnectionHealthState.UNLINKED, flags);
        ConnectionHealthState failure = null;
        int succeeded = 0;
        for (OperationCheck check : checks) {
            if (check.failureOrConnected() == ConnectionHealthState.CONNECTED) {
                succeeded++;
                if (check.op() == Op.INSERT) flags |= FLAG_INSERT_OK;
                if (check.op() == Op.EXTRACT) flags |= FLAG_EXTRACT_OK;
            } else if (failure == null) {
                failure = check.failureOrConnected();
            }
        }
        if (failure == null) {
            return new Result(pending ? ConnectionHealthState.QUARANTINED : ConnectionHealthState.CONNECTED, flags);
        }
        return new Result(succeeded == 0 ? failure : ConnectionHealthState.PARTIAL, flags);
    }
}
