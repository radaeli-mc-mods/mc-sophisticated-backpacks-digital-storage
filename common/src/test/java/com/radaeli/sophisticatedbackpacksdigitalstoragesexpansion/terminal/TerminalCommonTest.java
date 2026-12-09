package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.terminal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.terminal.TerminalSyncTracker.Stock;

class TerminalCommonTest {
    @Test
    void compactAmountsFitTheSlotAndRoundDown() {
        assertEquals("0", CompactAmount.format(0));
        assertEquals("999", CompactAmount.format(999));
        assertEquals("1k", CompactAmount.format(1_000));
        assertEquals("1.2k", CompactAmount.format(1_299));
        assertEquals("45k", CompactAmount.format(45_999));
        assertEquals("999k", CompactAmount.format(999_999));
        assertEquals("1M", CompactAmount.format(1_000_000));
        assertEquals("1.4M", CompactAmount.format(1_480_000));
        assertEquals("2G", CompactAmount.format(2_000_000_000L));
        assertTrue(CompactAmount.format(Long.MAX_VALUE).length() <= 4);
        for (long value = 1; value > 0 && value < Long.MAX_VALUE / 7; value *= 7) {
            assertTrue(CompactAmount.format(value).length() <= 4, () -> "too long for slot");
        }
        assertEquals("1,234,567", CompactAmount.exact(1_234_567));
        assertEquals("999", CompactAmount.exact(999));
    }

    @Test
    void queryMatchesNamesModsAndTagsTogether() {
        Entry iron = new Entry(1, 10, "iron ingot", "minecraft", "minecraft", List.of("c:ingots/iron", "c:ingots"));
        Entry gear = new Entry(2, 3, "iron gear", "thermal", "thermal series", List.of("c:gears/iron"));
        assertTrue(TerminalQuery.parse("").matches(iron));
        assertTrue(TerminalQuery.parse("IRON").matches(gear));
        assertTrue(TerminalQuery.parse("@thermal iron").matches(gear));
        assertFalse(TerminalQuery.parse("@thermal").matches(iron));
        assertTrue(TerminalQuery.parse("@series").matches(gear));
        assertTrue(TerminalQuery.parse("#ingots").matches(iron));
        assertFalse(TerminalQuery.parse("#ingots").matches(gear));
        assertTrue(TerminalQuery.parse("#ingots").usesTags());
        assertFalse(TerminalQuery.parse("iron @minecraft").usesTags());
        assertTrue(TerminalQuery.parse("@ #").isEmpty());
    }

    @Test
    void plannerOrdersDeterministicallyAndHidesEmptyEntries() {
        List<Entry> entries = List.of(
                new Entry(3, 5, "b", "z", "z", List.of()),
                new Entry(1, 5, "a", "y", "y", List.of()),
                new Entry(2, 50, "c", "x", "x", List.of()),
                new Entry(4, 0, "d", "x", "x", List.of()));
        assertEquals(List.of(2L, 1L, 3L), serials(TerminalViewPlanner.plan(entries, TerminalQuery.ALL,
                TerminalViewPlanner.Sort.AMOUNT, true)));
        assertEquals(List.of(1L, 3L, 2L), serials(TerminalViewPlanner.plan(entries, TerminalQuery.ALL,
                TerminalViewPlanner.Sort.AMOUNT, false)));
        assertEquals(List.of(1L, 3L, 2L), serials(TerminalViewPlanner.plan(entries, TerminalQuery.ALL,
                TerminalViewPlanner.Sort.NAME, false)));
        assertEquals(List.of(2L, 1L, 3L), serials(TerminalViewPlanner.plan(entries, TerminalQuery.ALL,
                TerminalViewPlanner.Sort.MOD, false)));
        assertEquals(TerminalViewPlanner.Sort.NAME, TerminalViewPlanner.Sort.AMOUNT.next());
        assertEquals(TerminalViewPlanner.Sort.AMOUNT, TerminalViewPlanner.Sort.MOD.next());
    }

    @Test
    void trackerSendsFullListThenOnlyChangesWithStableSerials() {
        TerminalSyncTracker<String> tracker = new TerminalSyncTracker<>();
        var first = tracker.update(List.of(new Stock<>("iron", 10), new Stock<>("gold", 2), new Stock<>("iron", 5)));
        assertTrue(first.full());
        assertEquals(2, first.upserts().size());
        long iron = first.upserts().stream().filter(u -> u.key().equals("iron")).findFirst().orElseThrow().serial();
        assertEquals(15, tracker.amountOf(iron));

        assertTrue(tracker.update(List.of(new Stock<>("iron", 15), new Stock<>("gold", 2))).isEmpty());

        var changed = tracker.update(List.of(new Stock<>("iron", 14), new Stock<>("dirt", 64)));
        assertFalse(changed.full());
        assertEquals(1, changed.removed().size());
        assertEquals(2, changed.upserts().size());
        assertTrue(changed.upserts().stream().anyMatch(u -> u.serial() == iron && !u.isNew() && u.amount() == 14));
        assertTrue(changed.upserts().stream().anyMatch(u -> u.key().equals("dirt") && u.isNew()));
        assertEquals("iron", tracker.keyFor(iron).orElseThrow());
        assertTrue(tracker.keyFor(changed.removed().get(0)).isEmpty());

        tracker.reset();
        var resent = tracker.update(List.of(new Stock<>("iron", 14)));
        assertTrue(resent.full());
        assertTrue(resent.removed().isEmpty());
        assertTrue(tracker.keyFor(iron).isEmpty(), "a reset session must not resolve stale serials");
    }

    @Test
    void trackerSaturatesHugeDuplicateAmounts() {
        TerminalSyncTracker<String> tracker = new TerminalSyncTracker<>();
        var delta = tracker.update(List.of(new Stock<>("x", Long.MAX_VALUE), new Stock<>("x", 5)));
        assertEquals(Long.MAX_VALUE, delta.upserts().get(0).amount());
    }

    @Test
    void layoutKeepsNineColumnsWithoutShiftOnWideScreens() {
        // 1080p at GUI scale 3: 640 x 360; a 176 px backpack centered at 232.
        var layout = TerminalLayout.compute(640, 232, 176, 168, 29);
        assertEquals(9, layout.columns());
        assertEquals(0, layout.shift());
        assertEquals(194, layout.panelWidth());
        assertEquals(5, layout.maxRows());
        assertEquals(5, layout.rows());
        assertTrue(layout.maxPanelHeight() <= 168);
        assertTrue(layout.maxPanelHeight() + TerminalLayout.SLOT > 168, "the grid uses every row that fits");
        assertGridFits(layout);
    }

    @Test
    void layoutShiftsTheBackpackOnlyAsMuchAsNeeded() {
        // 1080p at GUI scale 4: 480 x 270.
        var layout = TerminalLayout.compute(480, 152, 176, 222, 29);
        assertEquals(9, layout.columns());
        int rightRoom = 480 - TerminalLayout.SCREEN_MARGIN - (152 + 176);
        assertEquals(layout.panelWidth() - rightRoom, layout.shift());
        assertTrue(152 - layout.shift() >= 29 + TerminalLayout.SCREEN_MARGIN);
        assertGridFits(layout);
    }

    @Test
    void layoutDropsColumnsWhenShiftingIsNotEnough() {
        var layout = TerminalLayout.compute(400, 112, 176, 168, 29);
        assertTrue(layout.columns() < 9 && layout.columns() >= TerminalLayout.MIN_COLUMNS);
        assertEquals(8, layout.columns());
        assertEquals(layout.panelWidth() - (400 - TerminalLayout.SCREEN_MARGIN - (112 + 176)), layout.shift());
        assertTrue(layout.shift() <= 112 - 29 - TerminalLayout.SCREEN_MARGIN);
        assertTrue(112 - layout.shift() + 176 + layout.panelWidth() <= 400 - TerminalLayout.SCREEN_MARGIN);
    }

    @Test
    void panelGrowsWithTheBackpack() {
        int previousRows = 0;
        for (int storageRows = 3; storageRows <= 12; storageRows++) {
            var layout = TerminalLayout.compute(1000, 400, 176, 114 + storageRows * 18, 29);
            assertTrue(layout.maxRows() > previousRows);
            assertEquals(storageRows + 2, layout.maxRows(), "each storage row adds one terminal row");
            previousRows = layout.maxRows();
            assertGridFits(layout);
        }
    }

    @Test
    void panelOnlyTakesTheRowsTheListingNeeds() {
        var layout = TerminalLayout.compute(1000, 400, 176, 114 + 6 * 18, 29);
        assertEquals(8, layout.maxRows());
        assertEquals(TerminalLayout.MIN_ROWS, layout.withEntries(0).rows());
        assertEquals(TerminalLayout.MIN_ROWS, layout.withEntries(9).rows());
        assertEquals(4, layout.withEntries(28).rows());
        assertEquals(4, layout.withEntries(36).rows());
        assertEquals(8, layout.withEntries(10_000).rows());
        assertTrue(layout.withEntries(28).panelHeight() < layout.maxPanelHeight());
        assertEquals(layout.maxPanelHeight(), layout.withEntries(10_000).panelHeight());
        assertSame(layout.withEntries(10_000), layout.withEntries(10_000).withEntries(500));
        assertGridFits(layout.withEntries(28));
        // A GUI too short for the minimum keeps every row it can hold.
        var tiny = TerminalLayout.compute(1000, 400, 176, 100, 29);
        assertEquals(TerminalLayout.MIN_ROWS, tiny.withEntries(0).rows());
    }

    @Test
    void scrollGeometryClampsAndRoundTrips() {
        assertEquals(0, TerminalLayout.maxScrollRow(54, 9, 6));
        assertEquals(1, TerminalLayout.maxScrollRow(55, 9, 6));
        assertEquals(0, TerminalLayout.clampScrollRow(-3, 100, 9, 6));
        assertEquals(6, TerminalLayout.clampScrollRow(99, 100, 9, 6));
        int track = 108;
        int thumb = TerminalLayout.thumbHeight(track, 1000, 9, 6);
        assertTrue(thumb >= 15 && thumb < track);
        int max = TerminalLayout.maxScrollRow(1000, 9, 6);
        assertEquals(0, TerminalLayout.thumbOffset(track, thumb, 0, max));
        assertEquals(track - thumb, TerminalLayout.thumbOffset(track, thumb, max, max));
        assertEquals(max, TerminalLayout.scrollRowAt(track, track, thumb, max));
        assertEquals(0, TerminalLayout.scrollRowAt(0, track, thumb, max));
        assertEquals(track, TerminalLayout.thumbHeight(track, 10, 9, 6));
    }

    @Test
    void actionsPlanCursorRequestsWithinTheStack() {
        assertEquals(TerminalAction.TAKE_STACK, TerminalAction.fromClick(0, false, true));
        assertEquals(TerminalAction.TAKE_HALF, TerminalAction.fromClick(1, false, true));
        assertEquals(TerminalAction.SHIFT_TAKE, TerminalAction.fromClick(0, true, true));
        assertEquals(TerminalAction.INSERT_CURSOR, TerminalAction.fromClick(0, true, false));
        assertEquals(TerminalAction.INSERT_ONE, TerminalAction.fromClick(1, false, false));
        assertEquals(64, TerminalAction.TAKE_STACK.cursorRequest(64, 0, 1_000));
        assertEquals(14, TerminalAction.TAKE_STACK.cursorRequest(64, 50, 1_000));
        assertEquals(32, TerminalAction.TAKE_HALF.cursorRequest(64, 0, 1_000));
        assertEquals(3, TerminalAction.TAKE_HALF.cursorRequest(64, 0, 5));
        assertEquals(1, TerminalAction.TAKE_HALF.cursorRequest(16, 0, 1));
        assertEquals(0, TerminalAction.TAKE_STACK.cursorRequest(1, 1, 10));
        assertEquals(null, TerminalAction.byOrdinal(99));
    }

    private static void assertGridFits(TerminalLayout.Layout layout) {
        assertTrue(layout.gridY() + layout.gridHeight() + TerminalLayout.FOOTER_GAP <= layout.footerY());
        assertTrue(layout.footerY() + TerminalLayout.FOOTER_HEIGHT <= layout.panelHeight() - TerminalLayout.BORDER);
        assertTrue(layout.scrollbarX() + TerminalLayout.SCROLLBAR_WIDTH + TerminalLayout.PAD == layout.panelWidth());
        assertTrue(layout.searchWidth() >= 90);
        assertEquals(layout.contentRight(),
                layout.shiftButtonX(TerminalLayout.SHIFT_BUTTONS - 1) + TerminalLayout.BUTTON_SIZE);
        int viewRight = layout.viewButtonX(TerminalLayout.VIEW_BUTTONS - 1) + TerminalLayout.BUTTON_SIZE;
        assertTrue(viewRight + 4 <= layout.shiftGlyphX(), "view and Shift groups never touch");
        assertTrue(TerminalLayout.TOOLBAR_Y + TerminalLayout.CONTROL_HEIGHT < layout.gridY());
    }

    private static List<Long> serials(List<Entry> entries) {
        List<Long> result = new ArrayList<>();
        entries.forEach(entry -> result.add(entry.serial()));
        return result;
    }

    private record Entry(long serial, long amount, String name, String modId, String modName, List<String> tags)
            implements TerminalViewPlanner.Entry {
    }
}
