package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.terminal;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Server-side state of one open terminal session, in the style of AE2's incremental update helper and Tom's
 * terminal sync manager: each identity gets a stable serial for the session, and only new, changed or removed
 * identities are sent after the first full list. The client refers to entries by serial; the server resolves the
 * serial back to the exact identity, so a stale client index can never select another item.
 *
 * <p>Keys must implement value equality. The tracker is transient: it lives in the open container and is dropped
 * when the session ends (P11).
 */
public final class TerminalSyncTracker<K> {
    private final Map<K, Tracked<K>> byKey = new HashMap<>();
    private final Map<Long, Tracked<K>> bySerial = new HashMap<>();
    private long nextSerial = 1;
    private long generation;
    private boolean fullPending = true;

    /** Forces the next delta to be a complete list, e.g. when the client (re)opens the tab. */
    public void reset() {
        byKey.clear();
        bySerial.clear();
        fullPending = true;
    }

    public boolean isEmpty() {
        return byKey.isEmpty();
    }

    public int size() {
        return byKey.size();
    }

    public Optional<K> keyFor(long serial) {
        Tracked<K> tracked = bySerial.get(serial);
        return tracked == null ? Optional.empty() : Optional.of(tracked.key);
    }

    public long amountOf(long serial) {
        Tracked<K> tracked = bySerial.get(serial);
        return tracked == null ? 0 : tracked.amount;
    }

    /**
     * Compares a fresh snapshot with the previous one. Duplicate keys in the snapshot are summed. Entries with a zero
     * amount are treated as absent.
     */
    public Delta<K> update(Iterable<Stock<K>> snapshot) {
        long current = ++generation;
        boolean full = fullPending;
        fullPending = false;
        Map<K, Long> merged = new HashMap<>();
        for (Stock<K> stock : snapshot) {
            if (stock.amount() > 0) merged.merge(stock.key(), stock.amount(), TerminalSyncTracker::saturatedAdd);
        }
        List<Upsert<K>> upserts = new ArrayList<>();
        for (Map.Entry<K, Long> entry : merged.entrySet()) {
            Tracked<K> tracked = byKey.get(entry.getKey());
            if (tracked == null) {
                tracked = new Tracked<>(entry.getKey(), nextSerial++);
                tracked.amount = entry.getValue();
                byKey.put(tracked.key, tracked);
                bySerial.put(tracked.serial, tracked);
                upserts.add(new Upsert<>(tracked.serial, tracked.key, tracked.amount, true));
            } else if (tracked.amount != entry.getValue() || full) {
                tracked.amount = entry.getValue();
                upserts.add(new Upsert<>(tracked.serial, tracked.key, tracked.amount, full));
            }
            tracked.generation = current;
        }
        List<Long> removed = new ArrayList<>();
        Iterator<Tracked<K>> iterator = byKey.values().iterator();
        while (iterator.hasNext()) {
            Tracked<K> tracked = iterator.next();
            if (tracked.generation != current) {
                iterator.remove();
                bySerial.remove(tracked.serial);
                removed.add(tracked.serial);
            }
        }
        return new Delta<>(full, List.copyOf(upserts), full ? List.of() : List.copyOf(removed));
    }

    private static long saturatedAdd(long a, long b) {
        long sum = a + b;
        return ((a ^ sum) & (b ^ sum)) < 0 ? Long.MAX_VALUE : sum;
    }

    private static final class Tracked<K> {
        private final K key;
        private final long serial;
        private long amount;
        private long generation;

        private Tracked(K key, long serial) {
            this.key = key;
            this.serial = serial;
        }
    }

    public record Stock<K>(K key, long amount) {
    }

    /** {@code isNew} tells the sender the client has never seen this serial and needs the full identity. */
    public record Upsert<K>(long serial, K key, long amount, boolean isNew) {
    }

    public record Delta<K>(boolean full, List<Upsert<K>> upserts, List<Long> removed) {
        public boolean isEmpty() {
            return !full && upserts.isEmpty() && removed.isEmpty();
        }
    }
}
