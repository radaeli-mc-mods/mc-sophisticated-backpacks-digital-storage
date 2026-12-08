package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.terminal;

/**
 * Grid interactions of the Remote Terminal. The client only names the action and the entry serial; quantities are
 * planned again on the server from the real cursor and the network's last known amount, and the actual transfer uses
 * the amount the adapter really returns (P08).
 */
public enum TerminalAction {
    /** Left click with an empty or matching cursor: up to one stack into the cursor. */
    TAKE_STACK,
    /** Right click with an empty or matching cursor: half of what one stack would take. */
    TAKE_HALF,
    /** Shift + left click: up to one stack straight to the configured destination. */
    SHIFT_TAKE,
    /** Left click with a cursor stack: deposit the whole cursor. */
    INSERT_CURSOR,
    /** Right click with a cursor stack: deposit one item. */
    INSERT_ONE;

    public boolean extracts() {
        return this == TAKE_STACK || this == TAKE_HALF || this == SHIFT_TAKE;
    }

    public static TerminalAction fromClick(int button, boolean shift, boolean cursorEmpty) {
        if (!cursorEmpty) return button == 1 ? INSERT_ONE : INSERT_CURSOR;
        if (shift) return SHIFT_TAKE;
        return button == 1 ? TAKE_HALF : TAKE_STACK;
    }

    /**
     * Items to request from the network for an extraction into the cursor.
     *
     * @param maxStackSize  the identity's max stack size
     * @param cursorCount   items of the same identity already in the cursor (0 when empty)
     * @param knownAmount   the server-side last known network amount, used only to size half-stacks
     */
    public int cursorRequest(int maxStackSize, int cursorCount, long knownAmount) {
        int room = Math.max(0, maxStackSize - cursorCount);
        int stack = (int) Math.min(maxStackSize, Math.max(0, knownAmount));
        int wanted = switch (this) {
            case TAKE_STACK, SHIFT_TAKE -> maxStackSize;
            case TAKE_HALF -> Math.max(1, (stack + 1) / 2);
            default -> 0;
        };
        return Math.min(room, wanted);
    }

    public static TerminalAction byOrdinal(int ordinal) {
        TerminalAction[] values = values();
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : null;
    }
}
