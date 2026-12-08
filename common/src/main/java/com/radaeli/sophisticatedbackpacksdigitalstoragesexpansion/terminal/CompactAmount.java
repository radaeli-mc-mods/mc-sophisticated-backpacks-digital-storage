package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.terminal;

/**
 * Formats network quantities for a 16 px slot: at most four characters, always rounded down so the grid never
 * promises more than the network holds. Exact values belong in the tooltip.
 */
public final class CompactAmount {
    private static final char[] UNITS = {'k', 'M', 'G', 'T', 'P', 'E'};

    private CompactAmount() {
    }

    public static String format(long amount) {
        if (amount < 0) throw new IllegalArgumentException("amount must be non-negative");
        if (amount < 1_000) return Long.toString(amount);
        long base = 1_000;
        int unit = 0;
        // Advance while the scaled value would need four integer digits ("1000k" -> "1M").
        while (unit < UNITS.length - 1 && amount / base >= 1_000) {
            base *= 1_000;
            unit++;
        }
        long whole = amount / base;
        if (whole >= 10) return whole + String.valueOf(UNITS[unit]);
        long tenth = (amount % base) / (base / 10);
        return tenth == 0 ? whole + String.valueOf(UNITS[unit]) : whole + "." + tenth + UNITS[unit];
    }

    /** Groups thousands for tooltips without depending on the JVM locale. */
    public static String exact(long amount) {
        if (amount < 0) throw new IllegalArgumentException("amount must be non-negative");
        String digits = Long.toString(amount);
        StringBuilder grouped = new StringBuilder(digits.length() + digits.length() / 3);
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0 && (digits.length() - i) % 3 == 0) grouped.append(',');
            grouped.append(digits.charAt(i));
        }
        return grouped.toString();
    }
}
