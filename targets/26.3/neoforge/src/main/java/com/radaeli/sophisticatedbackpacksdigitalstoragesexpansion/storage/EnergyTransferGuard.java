package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Scoped guard for external energy access to the backpack taking part in a Remote Battery operation (P10).
 * While open, the backpack's exposed energy capability reports nothing, so a network extraction cannot
 * pull the backpack's own battery back in as if it were network energy.
 */
public final class EnergyTransferGuard implements AutoCloseable {
    private static final ThreadLocal<Map<UUID, Integer>> BLOCKED_CONTENTS = new ThreadLocal<>();

    private final UUID contentsId;
    private boolean closed;

    private EnergyTransferGuard(UUID contentsId) {
        this.contentsId = contentsId;
        if (BLOCKED_CONTENTS.get() == null) {
            BLOCKED_CONTENTS.set(new HashMap<>());
        }
        BLOCKED_CONTENTS.get().merge(contentsId, 1, Integer::sum);
    }

    public static EnergyTransferGuard blockExternalAccess(UUID contentsId) {
        if (contentsId == null) {
            throw new IllegalArgumentException("An energy transfer guard requires a backpack contents UUID");
        }
        return new EnergyTransferGuard(contentsId);
    }

    public static boolean isBlocked(UUID contentsId) {
        Map<UUID, Integer> blocked = BLOCKED_CONTENTS.get();
        return contentsId != null && blocked != null && blocked.containsKey(contentsId);
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        Map<UUID, Integer> blocked = BLOCKED_CONTENTS.get();
        Integer count = blocked.get(contentsId);
        if (count == null || count <= 1) {
            blocked.remove(contentsId);
        } else {
            blocked.put(contentsId, count - 1);
        }
        if (blocked.isEmpty()) {
            BLOCKED_CONTENTS.remove();
        }
    }
}
