package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.terminal;

/**
 * Pure geometry of the expanded Remote Terminal panel. The panel is attached to the right edge of the storage GUI,
 * spans its full height and grows with it; when the screen lacks room on the right, the storage GUI is shifted left
 * only as much as needed, never over its own left-side decorations. Coordinates in {@link Layout} are relative to
 * the panel origin unless stated otherwise.
 */
public final class TerminalLayout {
    public static final int SLOT = 18;
    /** Horizontal inner padding, same as vanilla container borders. */
    public static final int PAD = 7;
    public static final int SCROLLBAR_WIDTH = 14;
    public static final int SCROLLBAR_GAP = 4;
    public static final int MIN_COLUMNS = 5;
    public static final int MAX_COLUMNS = 9;
    public static final int MIN_ROWS = 2;
    /** Sophisticated draws the tab icon at y+4 and the title at y+8; controls start below that header. */
    public static final int CONTROLS_Y = 22;
    public static final int CONTROL_HEIGHT = 12;
    public static final int BUTTON_SIZE = 12;
    public static final int BUTTON_GAP = 2;
    public static final int BUTTONS = 3;
    public static final int GRID_Y = CONTROLS_Y + CONTROL_HEIGHT + 4;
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

    /**
     * @param screenWidth   scaled screen width
     * @param baseLeftPos   the storage GUI's centered (unshifted) left position
     * @param imageWidth    the storage GUI width
     * @param imageHeight   the storage GUI height; the panel uses the same height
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

        int footerY = imageHeight - BORDER - FOOTER_HEIGHT - 1;
        int rows = Math.max(MIN_ROWS, (footerY - FOOTER_GAP - GRID_Y) / SLOT);
        int gridWidth = columns * SLOT;
        int scrollbarX = PAD + gridWidth + SCROLLBAR_GAP;
        int buttonsWidth = BUTTONS * BUTTON_SIZE + (BUTTONS - 1) * BUTTON_GAP;
        int buttonsX = width - PAD - buttonsWidth;
        int searchWidth = buttonsX - BUTTON_GAP - 1 - PAD;
        return new Layout(shift, columns, rows, width, imageHeight, PAD, GRID_Y, scrollbarX, PAD, CONTROLS_Y,
                searchWidth, buttonsX, Math.max(footerY, GRID_Y + rows * SLOT + FOOTER_GAP));
    }

    public record Layout(int shift, int columns, int rows, int panelWidth, int panelHeight, int gridX, int gridY,
            int scrollbarX, int searchX, int controlsY, int searchWidth, int buttonsX, int footerY) {
        public int gridWidth() {
            return columns * SLOT;
        }

        public int gridHeight() {
            return rows * SLOT;
        }

        public int visibleSlots() {
            return columns * rows;
        }

        public int buttonX(int index) {
            return buttonsX + index * (BUTTON_SIZE + BUTTON_GAP);
        }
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
