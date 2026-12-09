package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.terminal;

/**
 * Pure geometry of the expanded Remote Terminal panel. The panel is attached to the right edge of the storage GUI and
 * top-aligned with it; when the screen lacks room on the right, the storage GUI is shifted left only as much as
 * needed, never over its own left-side decorations. The GUI height bounds the grid; the panel itself only grows to
 * the rows the network listing needs ({@link Layout#withEntries}). Coordinates in {@link Layout} are relative to the
 * panel origin unless stated otherwise.
 *
 * <pre>
 *  header   tab icon + title (drawn by Sophisticated)
 *  search   [ full-width search box                                         ]
 *  toolbar  [sort][dir]                                   shift glyph [net][bp][inv]
 *  grid     slots ........................................................ scrollbar
 *  footer   link status dot + network name .......................... type count
 * </pre>
 */
public final class TerminalLayout {
    public static final int SLOT = 18;
    /** Horizontal inner padding, same as vanilla container borders. */
    public static final int PAD = 7;
    public static final int SCROLLBAR_WIDTH = 14;
    public static final int SCROLLBAR_GAP = 4;
    public static final int MIN_COLUMNS = 5;
    public static final int MAX_COLUMNS = 9;
    /** Rows always shown, even for an empty network or a status message. */
    public static final int MIN_ROWS = 3;
    /** Sophisticated draws the tab icon at y+4 and the title at y+8; controls start below that header. */
    public static final int SEARCH_Y = 22;
    /** Link status dot drawn at the start of the footer, before the network name. */
    public static final int STATUS_DOT = 5;
    public static final int STATUS_DOT_GAP = 3;
    public static final int CONTROL_HEIGHT = 12;
    public static final int ROW_GAP = 3;
    public static final int TOOLBAR_Y = SEARCH_Y + CONTROL_HEIGHT + ROW_GAP;
    public static final int BUTTON_SIZE = 12;
    public static final int BUTTON_GAP = 2;
    /** Sort and direction, left-aligned on the toolbar. */
    public static final int VIEW_BUTTONS = 2;
    /** Shift + click routing for the network, the backpack and the player inventory, right-aligned. */
    public static final int SHIFT_BUTTONS = 3;
    /** Width of the Shift glyph that labels the routing group, plus its gap to the first button. */
    public static final int SHIFT_GLYPH = 7;
    public static final int SHIFT_GLYPH_GAP = 3;
    public static final int GRID_Y = TOOLBAR_Y + CONTROL_HEIGHT + 4;
    public static final int FOOTER_HEIGHT = 8;
    public static final int FOOTER_GAP = 3;
    /** Matches the right/bottom border Sophisticated adds around an open tab's content. */
    public static final int BORDER = 6;
    public static final int SCREEN_MARGIN = 4;

    private TerminalLayout() {
    }

    public static int panelWidth(int columns) {
        return PAD + columns * SLOT + SCROLLBAR_GAP + SCROLLBAR_WIDTH + PAD;
    }

    /** Panel height that holds {@code rows} grid rows plus the footer and Sophisticated's bottom border. */
    public static int panelHeight(int rows) {
        return GRID_Y + rows * SLOT + FOOTER_GAP + FOOTER_HEIGHT + 1 + BORDER;
    }

    /**
     * @param screenWidth   scaled screen width
     * @param baseLeftPos   the storage GUI's centered (unshifted) left position
     * @param imageWidth    the storage GUI width
     * @param imageHeight   the storage GUI height; the panel never grows past it
     * @param leftReserved  width of decorations drawn left of the GUI (upgrade column, switches)
     */
    public static Layout compute(int screenWidth, int baseLeftPos, int imageWidth, int imageHeight, int leftReserved) {
        int rightRoom = screenWidth - SCREEN_MARGIN - (baseLeftPos + imageWidth);
        int maxShift = Math.max(0, baseLeftPos - leftReserved - SCREEN_MARGIN);
        int columns = MIN_COLUMNS;
        for (int candidate = MAX_COLUMNS; candidate >= MIN_COLUMNS; candidate--) {
            if (panelWidth(candidate) <= rightRoom + maxShift) {
                columns = candidate;
                break;
            }
        }
        int width = panelWidth(columns);
        int shift = Math.max(0, Math.min(width - rightRoom, maxShift));
        int maxRows = Math.max(MIN_ROWS, (imageHeight - panelHeight(0)) / SLOT);
        return new Layout(shift, columns, maxRows, maxRows, width);
    }

    /**
     * @param rows    grid rows currently shown, between {@link #MIN_ROWS} (or {@code maxRows} if smaller) and
     *                {@code maxRows}
     * @param maxRows rows that fit in the storage GUI height
     */
    public record Layout(int shift, int columns, int rows, int maxRows, int panelWidth) {
        /** Same panel sized for a listing of {@code entries} types: no taller than needed, never taller than the GUI. */
        public Layout withEntries(int entries) {
            return withRows(rowsFor(entries, columns, maxRows));
        }

        public Layout withRows(int value) {
            int clamped = Math.max(Math.min(MIN_ROWS, maxRows), Math.min(value, maxRows));
            return clamped == rows ? this : new Layout(shift, columns, clamped, maxRows, panelWidth);
        }

        public int panelHeight() {
            return TerminalLayout.panelHeight(rows);
        }

        public int maxPanelHeight() {
            return TerminalLayout.panelHeight(maxRows);
        }

        public int gridX() {
            return PAD;
        }

        public int gridY() {
            return GRID_Y;
        }

        public int gridWidth() {
            return columns * SLOT;
        }

        public int gridHeight() {
            return rows * SLOT;
        }

        public int visibleSlots() {
            return columns * rows;
        }

        public int scrollbarX() {
            return PAD + gridWidth() + SCROLLBAR_GAP;
        }

        /** Right edge of the content area (search box, toolbar, footer text). */
        public int contentRight() {
            return panelWidth - PAD;
        }

        public int searchX() {
            return PAD;
        }

        public int searchY() {
            return SEARCH_Y;
        }

        public int searchWidth() {
            return contentRight() - PAD;
        }

        public int toolbarY() {
            return TOOLBAR_Y;
        }

        public int viewButtonX(int index) {
            return PAD + index * (BUTTON_SIZE + BUTTON_GAP);
        }

        public int shiftButtonX(int index) {
            int groupWidth = SHIFT_BUTTONS * BUTTON_SIZE + (SHIFT_BUTTONS - 1) * BUTTON_GAP;
            return contentRight() - groupWidth + index * (BUTTON_SIZE + BUTTON_GAP);
        }

        public int shiftGlyphX() {
            return shiftButtonX(0) - SHIFT_GLYPH_GAP - SHIFT_GLYPH;
        }

        public int footerY() {
            return gridY() + gridHeight() + FOOTER_GAP;
        }
    }

    /** Grid rows a listing of {@code entries} types needs, bounded by the minimum and by the GUI height. */
    public static int rowsFor(int entries, int columns, int maxRows) {
        int needed = (Math.max(0, entries) + columns - 1) / columns;
        return Math.max(Math.min(MIN_ROWS, maxRows), Math.min(needed, maxRows));
    }

    /** Scrolling by whole rows over a filtered list. */
    public static int maxScrollRow(int entries, int columns, int rows) {
        int totalRows = (entries + columns - 1) / columns;
        return Math.max(0, totalRows - rows);
    }

    public static int clampScrollRow(int row, int entries, int columns, int rows) {
        return Math.max(0, Math.min(row, maxScrollRow(entries, columns, rows)));
    }

    /** Height of the draggable thumb, proportional to the visible fraction but never smaller than 15 px. */
    public static int thumbHeight(int trackHeight, int entries, int columns, int rows) {
        int totalRows = Math.max(1, (entries + columns - 1) / columns);
        if (totalRows <= rows) return trackHeight;
        return Math.max(15, Math.min(trackHeight, trackHeight * rows / totalRows));
    }

    public static int thumbOffset(int trackHeight, int thumbHeight, int scrollRow, int maxScrollRow) {
        if (maxScrollRow <= 0) return 0;
        return (int) Math.round((trackHeight - thumbHeight) * (double) scrollRow / maxScrollRow);
    }

    /** Converts a pointer position inside the track (thumb centered on the pointer) to a row. */
    public static int scrollRowAt(int pointerInTrack, int trackHeight, int thumbHeight, int maxScrollRow) {
        int travel = trackHeight - thumbHeight;
        if (travel <= 0 || maxScrollRow <= 0) return 0;
        double ratio = (pointerInTrack - thumbHeight / 2.0) / travel;
        return (int) Math.round(Math.max(0, Math.min(1, ratio)) * maxScrollRow);
    }
}
