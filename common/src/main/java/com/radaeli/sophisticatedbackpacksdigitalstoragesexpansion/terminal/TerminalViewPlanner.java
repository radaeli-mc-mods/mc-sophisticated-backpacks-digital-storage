package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.terminal;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/**
 * Filters and orders the client repository of a terminal session. The order is total and deterministic, so the
 * grid does not reshuffle entries with equal keys between refreshes.
 */
public final class TerminalViewPlanner {
    private TerminalViewPlanner() {
    }

    public static <E extends Entry> List<E> plan(Collection<E> entries, TerminalQuery query, Sort sort, boolean descending) {
        List<E> visible = new ArrayList<>(query.isEmpty() ? entries.size() : Math.min(entries.size(), 256));
        for (E entry : entries) {
            if (entry.amount() > 0 && (query.isEmpty() || query.matches(entry))) visible.add(entry);
        }
        visible.sort(comparator(sort, descending));
        return visible;
    }

    static Comparator<Entry> comparator(Sort sort, boolean descending) {
        Comparator<Entry> primary = switch (sort) {
            case AMOUNT -> Comparator.comparingLong(Entry::amount);
            case NAME -> Comparator.comparing(Entry::name);
            case MOD -> Comparator.comparing(Entry::modId);
        };
        if (descending) primary = primary.reversed();
        // Ties are always resolved ascending by name, then by the session serial.
        return primary.thenComparing(Entry::name).thenComparingLong(Entry::serial);
    }

    public enum Sort {
        AMOUNT, NAME, MOD;

        public Sort next() {
            return values()[(ordinal() + 1) % values().length];
        }

        /** Larger quantities first is what players expect; names and mods read A–Z. */
        public boolean defaultDescending() {
            return this == AMOUNT;
        }
    }

    public interface Entry extends TerminalQuery.Facts {
        long serial();

        long amount();
    }
}
