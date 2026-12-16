package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.client;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionDiagnosticsView;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionHealthState;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionStatusPalette;
import net.minecraft.network.chat.MutableComponent;
import java.util.Optional;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedcore.client.gui.StorageScreenBase;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.ButtonDefinition;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.ButtonDefinitions;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.CompositeWidgetBase;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.TextBox;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.ToggleButton;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.WidgetBase;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.Dimension;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.GuiHelper;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.Position;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.UV;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageConnection;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageText;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.terminal.CompactAmount;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.terminal.TerminalAction;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.terminal.TerminalLayout;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.terminal.TerminalQuery;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.terminal.TerminalViewPlanner;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteTerminalRepository;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteTerminalSettings;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteTerminalSettings.BackpackShift;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteTerminalSettings.Destination;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteTerminalSettings.InventoryShift;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteTerminalUpgradeContainer;

/**
 * Content of the expanded Remote Terminal tab, laid out by {@link TerminalLayout}: a full-width search row, a toolbar
 * with the view controls on the left and the Shift + click routing on the right, the item grid with its scrollbar and
 * a footer with the link status, network name and number of listed types. The panel only grows to the rows the
 * network listing needs (bounded by the storage GUI height); the widget covers the panel minus Sophisticated's
 * right/bottom tab border.
 */
final class RemoteTerminalPanel extends CompositeWidgetBase<WidgetBase> {
    private static final String TEXT = RemoteTerminalUpgradeTab.TEXT;
    private static final ResourceLocation SCROLLER = ResourceLocation.withDefaultNamespace("container/creative_inventory/scroller");
    private static final ResourceLocation SCROLLER_DISABLED =
            ResourceLocation.withDefaultNamespace("container/creative_inventory/scroller_disabled");
    private static final int THUMB_HEIGHT = 15;
    private static final int MUTED = 0x707070;
    private static final int HINT = 0xFF8B8B8B;
    private static final int WARNING = 0xFFC88A1E;
    /** 7 x 7 outline arrow that labels the Shift + click group, drawn row by row ('#' = pixel). */
    private static final String[] SHIFT_GLYPH = {"...#...", "..#.#..", ".#...#.", "###.###", "..#.#..", "..#.#..", "..###.."};

    private static final ButtonDefinition.Toggle<TerminalViewPlanner.Sort> SORT = ButtonDefinitions.createSmallToggleButtonDefinition(Map.of(
            TerminalViewPlanner.Sort.AMOUNT, GuiHelper.getButtonStateData(new UV(36, 144), TEXT + "sort.amount", Dimension.SQUARE_12),
            TerminalViewPlanner.Sort.NAME, GuiHelper.getButtonStateData(new UV(24, 144), TEXT + "sort.name", Dimension.SQUARE_12),
            TerminalViewPlanner.Sort.MOD, GuiHelper.getButtonStateData(new UV(0, 156), TEXT + "sort.mod", Dimension.SQUARE_12)));

    private final StorageScreenBase<?> screen;
    private final RemoteTerminalUpgradeContainer container;
    /** Geometry with every row that fits in the GUI; {@link #layout} is this sized to the current listing. */
    private final TerminalLayout.Layout fullLayout;
    private final Runnable onResize;
    private final TextBox search;
    private TerminalLayout.Layout layout;
    private TerminalQuery query = TerminalQuery.ALL;
    private List<RemoteTerminalRepository.Entry> view = List.of();
    private int viewRevision = -1;
    private RemoteTerminalSettings viewSettings;
    private boolean viewDirty = true;
    private int scrollRow;
    private boolean draggingThumb;

    RemoteTerminalPanel(Position position, TerminalLayout.Layout fullLayout, RemoteTerminalUpgradeContainer container,
            StorageScreenBase<?> screen, Runnable onResize) {
        super(position, new Dimension(fullLayout.panelWidth() - TerminalLayout.BORDER,
                fullLayout.withEntries(0).panelHeight() - TerminalLayout.BORDER));
        this.screen = screen;
        this.container = container;
        this.fullLayout = fullLayout;
        this.onResize = onResize;
        layout = fullLayout.withEntries(0);

        search = new TextBox(new Position(x + layout.searchX(), y + layout.searchY()),
                new Dimension(layout.searchWidth(), TerminalLayout.CONTROL_HEIGHT)) {
            @Override
            protected void onEnterPressed() {
                // Enter confirms the query: the text stays, the keyboard goes back to the backpack.
                focusSearch(false);
            }
        };
        search.setBordered(true);
        search.setMaxLength(64);
        String remembered = TerminalSearchFocus.query(screen);
        if (!remembered.isEmpty()) {
            search.setValueWithoutNotification(remembered);
            query = TerminalQuery.parse(remembered);
        }
        search.setResponder(value -> {
            query = TerminalQuery.parse(value);
            scrollRow = 0;
            viewDirty = true;
            TerminalSearchFocus.rememberQuery(screen, value);
        });
        addChild(search);

        int toolbarY = y + layout.toolbarY();
        addChild(new ToggleButton<>(new Position(x + layout.viewButtonX(0), toolbarY), SORT,
                button -> cycleSort(button == 1), () -> settings().sort()));
        addChild(new TerminalDirectionButton(new Position(x + layout.viewButtonX(1), toolbarY),
                button -> update(settings().withDescending(!settings().descending())), () -> settings().descending()));

        addChild(new TerminalShiftButton(new Position(x + layout.shiftButtonX(0), toolbarY), "network",
                () -> settings().destination() == Destination.PLAYER ? TerminalShiftButton.Target.PLAYER : TerminalShiftButton.Target.BACKPACK,
                container::getUpgradeStack, button -> update(settings().withDestination(settings().destination().next()))));
        addChild(new TerminalShiftButton(new Position(x + layout.shiftButtonX(1), toolbarY), "backpack",
                () -> settings().backpackShift() == BackpackShift.NETWORK ? TerminalShiftButton.Target.NETWORK : TerminalShiftButton.Target.PLAYER,
                container::getUpgradeStack, button -> update(settings().withBackpackShift(settings().backpackShift().next()))));
        addChild(new TerminalShiftButton(new Position(x + layout.shiftButtonX(2), toolbarY), "inventory",
                () -> settings().inventoryShift() == InventoryShift.NETWORK ? TerminalShiftButton.Target.NETWORK : TerminalShiftButton.Target.BACKPACK,
                container::getUpgradeStack, button -> update(settings().withInventoryShift(settings().inventoryShift().next()))));
    }

    private RemoteTerminalSettings settings() {
        return container.getSettings();
    }

    private void update(RemoteTerminalSettings settings) {
        container.setSettings(settings);
    }

    private void cycleSort(boolean backwards) {
        TerminalViewPlanner.Sort current = settings().sort();
        update(settings().withSort(backwards ? current.next().next() : current.next()));
    }

    // ----- view and size -----

    private boolean showsListing() {
        return container.isSynced() && container.canExtract() && !container.isDisabled();
    }

    private void refreshView() {
        RemoteTerminalRepository repository = container.getRepository();
        RemoteTerminalSettings settings = settings();
        if (viewDirty || viewRevision != repository.revision() || !settings.equals(viewSettings)) {
            view = repository.view(query, settings.sort(), settings.descending());
            viewRevision = repository.revision();
            viewSettings = settings;
            viewDirty = false;
        }
        // The height follows the whole listing, not the search result, so the panel does not jump while typing.
        TerminalLayout.Layout sized = fullLayout.withEntries(showsListing() ? repository.size() : 0);
        if (!sized.equals(layout)) {
            layout = sized;
            updateDimensions(layout.panelWidth() - TerminalLayout.BORDER, layout.panelHeight() - TerminalLayout.BORDER);
            onResize.run();
        }
        scrollRow = TerminalLayout.clampScrollRow(scrollRow, view.size(), layout.columns(), layout.rows());
    }

    private int gridLeft() {
        return x + layout.gridX();
    }

    private int gridTop() {
        return y + layout.gridY();
    }

    private int trackLeft() {
        return x + layout.scrollbarX();
    }

    private int footerTop() {
        return y + layout.footerY();
    }

    /** Index into {@link #view} under the pointer, or -1 outside the grid; may be past the end on empty slots. */
    private int slotAt(double mouseX, double mouseY) {
        if (mouseX < gridLeft() || mouseY < gridTop()) return -1;
        int column = (int) ((mouseX - gridLeft()) / TerminalLayout.SLOT);
        int row = (int) ((mouseY - gridTop()) / TerminalLayout.SLOT);
        if (column >= layout.columns() || row >= layout.rows()) return -1;
        return (scrollRow + row) * layout.columns() + column;
    }

    private boolean overTrack(double mouseX, double mouseY) {
        return mouseX >= trackLeft() && mouseX < trackLeft() + TerminalLayout.SCROLLBAR_WIDTH
                && mouseY >= gridTop() && mouseY < gridTop() + layout.gridHeight();
    }

    private boolean overShiftGlyph(double mouseX, double mouseY) {
        int left = x + layout.shiftGlyphX();
        int top = y + layout.toolbarY();
        return mouseX >= left && mouseX < left + TerminalLayout.SHIFT_GLYPH && mouseY >= top && mouseY < top + TerminalLayout.CONTROL_HEIGHT;
    }

    private boolean overFooterLink(double mouseX, double mouseY) {
        return mouseX >= x + TerminalLayout.PAD && mouseX < x + TerminalLayout.PAD + footerLinkWidth()
                && mouseY >= footerTop() - 1 && mouseY < footerTop() + TerminalLayout.FOOTER_HEIGHT + 1;
    }

    private int maxScrollRow() {
        return TerminalLayout.maxScrollRow(view.size(), layout.columns(), layout.rows());
    }

    /** True when Shift + click on the backpack or inventory is set to the network but the network cannot take items. */
    private boolean shiftFallsBack() {
        RemoteTerminalSettings settings = settings();
        boolean wantsNetwork = settings.backpackShift() == BackpackShift.NETWORK || settings.inventoryShift() == InventoryShift.NETWORK;
        return wantsNetwork && container.getEndpoint().isPresent() && container.isSynced()
                && (container.isDisabled() || !container.canInsert());
    }

    // ----- rendering -----

    @Override
    protected void renderBg(GuiGraphics graphics, Minecraft minecraft, int mouseX, int mouseY) {
        refreshView();
        if (gridMessage() != null) {
            renderInset(graphics, gridLeft(), gridTop(), gridLeft() + layout.gridWidth(), gridTop() + layout.gridHeight());
        } else {
            GuiHelper.renderSlotsBackground(graphics, gridLeft(), gridTop(), layout.columns(), layout.rows());
        }
        renderInset(graphics, trackLeft(), gridTop(), trackLeft() + TerminalLayout.SCROLLBAR_WIDTH, gridTop() + layout.gridHeight());
    }

    /** Recessed area drawn like a vanilla slot: dark top-left edge, light bottom-right edge. */
    private static void renderInset(GuiGraphics graphics, int left, int top, int right, int bottom) {
        graphics.fill(left, top, right, bottom, 0xFF8B8B8B);
        graphics.fill(left, top, right - 1, top + 1, 0xFF373737);
        graphics.fill(left, top, left + 1, bottom - 1, 0xFF373737);
        graphics.fill(left + 1, bottom - 1, right, bottom, 0xFFFFFFFF);
        graphics.fill(right - 1, top + 1, right, bottom, 0xFFFFFFFF);
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        if (draggingThumb && !minecraft.mouseHandler.isLeftPressed()) draggingThumb = false;
        super.renderWidget(graphics, mouseX, mouseY, partialTicks);
        renderSearchHint(graphics);
        renderShiftGlyph(graphics);
        renderScrollbar(graphics);
        Component message = gridMessage();
        if (message != null) {
            renderGridMessage(graphics, message);
        } else {
            renderItems(graphics, mouseX, mouseY);
        }
        renderFooter(graphics);
    }

    private void renderSearchHint(GuiGraphics graphics) {
        if (search.isFocused() || !search.getValue().isEmpty()) return;
        Component hint = Component.translatable(TEXT + "search_hint");
        int width = layout.searchWidth() - 8;
        PoseStack pose = graphics.pose();
        pose.pushPose();
        // The text box draws at z 100; the hint goes just above it.
        pose.translate(0, 0, 101);
        graphics.drawString(font, font.plainSubstrByWidth(hint.getString(), width), x + layout.searchX() + 4,
                y + layout.searchY() + 2, HINT, false);
        pose.popPose();
    }

    private void renderShiftGlyph(GuiGraphics graphics) {
        int color = shiftFallsBack() ? WARNING : 0xFF000000 | MUTED;
        int left = x + layout.shiftGlyphX();
        int top = y + layout.toolbarY() + (TerminalLayout.CONTROL_HEIGHT - SHIFT_GLYPH.length) / 2;
        for (int row = 0; row < SHIFT_GLYPH.length; row++) {
            String line = SHIFT_GLYPH[row];
            for (int column = 0; column < line.length(); column++) {
                if (line.charAt(column) == '#') graphics.fill(left + column, top + row, left + column + 1, top + row + 1, color);
            }
        }
    }

    private void renderItems(GuiGraphics graphics, int mouseX, int mouseY) {
        int first = scrollRow * layout.columns();
        int hovered = isMouseOver(mouseX, mouseY) ? slotAt(mouseX, mouseY) : -1;
        for (int slot = 0; slot < layout.visibleSlots(); slot++) {
            int slotX = gridLeft() + (slot % layout.columns()) * TerminalLayout.SLOT + 1;
            int slotY = gridTop() + (slot / layout.columns()) * TerminalLayout.SLOT + 1;
            int index = first + slot;
            if (index < view.size()) {
                RemoteTerminalRepository.Entry entry = view.get(index);
                graphics.renderItem(entry.stack(), slotX, slotY);
                renderAmount(graphics, entry.amount(), slotX, slotY);
            }
            if (index == hovered) AbstractContainerScreen.renderSlotHighlight(graphics, slotX, slotY, 0);
        }
    }

    private void renderAmount(GuiGraphics graphics, long amount, int slotX, int slotY) {
        String text = CompactAmount.format(amount);
        int width = font.width(text);
        float scale = width <= 16 ? 1.0F : width * 0.75F <= 16 ? 0.75F : 0.5F;
        PoseStack pose = graphics.pose();
        pose.pushPose();
        // Same anchor as vanilla stack counts: right edge at x+17, baseline at the slot bottom; drawn above items.
        pose.translate(slotX + 17, slotY + 17, 200);
        pose.scale(scale, scale, 1);
        graphics.drawString(font, text, -width, -8, 0xFFFFFF, true);
        pose.popPose();
    }

    private void renderScrollbar(GuiGraphics graphics) {
        int max = maxScrollRow();
        int travel = layout.gridHeight() - 2;
        int offset = TerminalLayout.thumbOffset(travel, THUMB_HEIGHT, scrollRow, max);
        graphics.blitSprite(max > 0 ? SCROLLER : SCROLLER_DISABLED, trackLeft() + 1, gridTop() + 1 + offset, 12, THUMB_HEIGHT);
    }

    /** A status message replaces the items while the session cannot show a listing. */
    private Component gridMessage() {
        if (container.getEndpoint().isEmpty()) return Component.translatable(StorageConnection.Status.NOT_LINKED.messageKey());
        if (!container.isSynced()) return Component.translatable(TEXT + "connecting");
        if (container.isDisabled()) return Component.translatable("message.sophisticated_backpacks_digital_storages_expansion.disabled");
        if (showsDiagnosedFailure()) return ConnectionDiagnosticsText.title(container.clientDiagnostics());
        if (!container.canExtract() && !container.canInsert()) {
            StorageConnection.Status status = container.getStatus();
            return Component.translatable(status == StorageConnection.Status.UNAVAILABLE || status == StorageConnection.Status.CONNECTED
                    ? TEXT + "offline" : status.messageKey());
        }
        if (!container.canExtract()) return Component.translatable(TEXT + "deposit_only");
        if (view.isEmpty()) return Component.translatable(TEXT + (query.isEmpty() ? "empty" : "no_results"));
        return null;
    }

    /** The hint follows the message only when both fit inside the recess; otherwise it stays in the footer tooltip. */
    private void renderGridMessage(GuiGraphics graphics, Component message) {
        int width = layout.gridWidth() - 12;
        int lineHeight = font.lineHeight + 1;
        List<FormattedCharSequence> lines = new ArrayList<>(font.split(message, width));
        gridHint().ifPresent(hint -> {
            List<FormattedCharSequence> hintLines = font.split(hint, width);
            if (lines.size() + hintLines.size() <= layout.gridHeight() / lineHeight) lines.addAll(hintLines);
        });
        int top = gridTop() + (layout.gridHeight() - lines.size() * lineHeight + 1) / 2;
        for (FormattedCharSequence line : lines) {
            graphics.drawString(font, line, gridLeft() + (layout.gridWidth() - font.width(line)) / 2, top, 0xFFFFFF, true);
            top += lineHeight;
        }
    }

    /** Whether the grid explains a failure with the diagnosed reason instead of the generic session status. */
    private boolean showsDiagnosedFailure() {
        ConnectionDiagnosticsView diagnostics = container.clientDiagnostics();
        return container.getEndpoint().isPresent() && container.isSynced() && !container.isDisabled()
                && !container.canExtract() && !container.canInsert()
                && diagnostics.severity(true) == ConnectionHealthState.Severity.ERROR;
    }

    private Optional<MutableComponent> gridHint() {
        return showsDiagnosedFailure() ? ConnectionDiagnosticsText.hint(container.clientDiagnostics()) : Optional.empty();
    }

    // ----- footer -----

    private int statusColor() {
        return ConnectionStatusPalette.color(container.clientDiagnostics().severity(container.getEndpoint().isPresent()));
    }

    private Component linkName() {
        return container.getEndpoint().map(StorageText::summary)
                .orElseGet(() -> Component.translatable("gui.sophisticated_backpacks_digital_storages_expansion.not_linked"));
    }

    private Component countText() {
        if (!showsListing()) return Component.empty();
        String count = CompactAmount.exact(view.size());
        return query.isEmpty() ? Component.translatable(TEXT + "types", count)
                : Component.translatable(TEXT + "matches", count, CompactAmount.exact(container.getRepository().size()));
    }

    /** Room left of the type count for the status dot and the network name. */
    private int footerLinkWidth() {
        int count = font.width(countText());
        return layout.contentRight() - TerminalLayout.PAD - (count > 0 ? count + 6 : 0);
    }

    private void renderFooter(GuiGraphics graphics) {
        int top = footerTop();
        int dotLeft = x + TerminalLayout.PAD;
        int dotTop = top + 1;
        int size = TerminalLayout.STATUS_DOT;
        StatusDot.draw(graphics, dotLeft, dotTop, statusColor());

        int nameLeft = dotLeft + size + TerminalLayout.STATUS_DOT_GAP;
        int nameWidth = footerLinkWidth() - size - TerminalLayout.STATUS_DOT_GAP;
        String name = linkName().getString();
        if (font.width(name) > nameWidth) name = font.plainSubstrByWidth(name, nameWidth - font.width("…")) + "…";
        graphics.drawString(font, name, nameLeft, top, MUTED, false);

        Component count = countText();
        graphics.drawString(font, count, x + layout.contentRight() - font.width(count), top, MUTED, false);
    }

    // ----- tooltips -----

    @Override
    public void renderTooltip(Screen screen, GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderTooltip(screen, graphics, mouseX, mouseY);
        if (!visible || !isMouseOver(mouseX, mouseY)) return;
        if (overFooterLink(mouseX, mouseY)) {
            renderLinkTooltip(graphics, mouseX, mouseY);
        } else if (overShiftGlyph(mouseX, mouseY)) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable(TEXT + "shift.group"));
            if (shiftFallsBack()) lines.add(Component.translatable(TEXT + "shift.fallback").withStyle(ChatFormatting.GOLD));
            graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
        } else if (gridMessage() == null) {
            renderItemTooltip(graphics, mouseX, mouseY);
        }
    }

    private void renderLinkTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        List<Component> lines = new ArrayList<>();
        lines.add(container.getEndpoint()
                .map(value -> StorageText.endpoint("gui.sophisticated_backpacks_digital_storages_expansion.endpoint", value))
                .orElseGet(() -> Component.translatable("item.sophisticated_backpacks_digital_storages_expansion.linked_upgrade.hint")));
        Component message = container.getEndpoint().isPresent() ? gridMessage() : null;
        if (message != null && showsListing()) message = null;
        if (message != null) {
            boolean diagnosed = showsDiagnosedFailure();
            lines.add(message.copy().withStyle(diagnosed ? ChatFormatting.RED : ChatFormatting.GRAY));
            gridHint().ifPresent(hint -> lines.add(hint.withStyle(ChatFormatting.GRAY)));
        }
        graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
    }

    private void renderItemTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        int index = slotAt(mouseX, mouseY);
        if (index < 0 || index >= view.size() || !this.screen.getMenu().getCarried().isEmpty()) return;
        RemoteTerminalRepository.Entry entry = view.get(index);
        ItemStack stack = entry.stack();
        List<Component> lines = new ArrayList<>(Screen.getTooltipFromItem(minecraft, stack));
        lines.add(Component.translatable(TEXT + "stored", CompactAmount.exact(entry.amount())).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(TEXT + "hint.click").withStyle(ChatFormatting.DARK_GRAY));
        TerminalShiftButton.Target target = settings().destination() == Destination.PLAYER
                ? TerminalShiftButton.Target.PLAYER : TerminalShiftButton.Target.BACKPACK;
        lines.add(Component.translatable(TEXT + "hint.shift", target.label()).withStyle(ChatFormatting.DARK_GRAY));
        graphics.renderTooltip(font, lines, stack.getTooltipImage(), stack, mouseX, mouseY);
    }

    // ----- input -----

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!isMouseOver(mouseX, mouseY)) return false;
        if (search.isMouseOver(mouseX, mouseY)) {
            if (button == 1) search.setValue("");
            focusSearch(true);
            return true;
        }
        focusSearch(false);
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        if (button == 0 && overTrack(mouseX, mouseY)) {
            draggingThumb = maxScrollRow() > 0;
            scrollToPointer(mouseY);
            return true;
        }
        int index = slotAt(mouseX, mouseY);
        if (index >= 0 && (button == 0 || button == 1) && container.isSynced()) {
            ItemStack carried = screen.getMenu().getCarried();
            TerminalAction action = TerminalAction.fromClick(button, Screen.hasShiftDown(), carried.isEmpty());
            if (!action.extracts()) {
                if (container.canInsert()) container.click(0, action);
            } else if (container.canExtract() && index < view.size()) {
                container.click(view.get(index).serial(), action);
            }
        }
        // The whole panel consumes clicks so a carried stack is never dropped by clicking its background.
        return true;
    }

    /**
     * Focus is applied by the screen after the click finishes bubbling (see {@link TerminalSearchFocus}); setting it
     * here directly would be undone by vanilla focusing the tab control during the same click.
     */
    private void focusSearch(boolean focused) {
        search.setFocused(focused);
        if (focused) {
            TerminalSearchFocus.request(screen, search);
            return;
        }
        TerminalSearchFocus.cancel(screen);
        if (screen.getFocused() == search) screen.setFocused(null);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingThumb) {
            scrollToPointer(mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        draggingThumb = false;
        return isMouseOver(mouseX, mouseY);
    }

    private void scrollToPointer(double mouseY) {
        int travel = layout.gridHeight() - 2;
        scrollRow = TerminalLayout.scrollRowAt((int) mouseY - gridTop() - 1, travel, THUMB_HEIGHT, maxScrollRow());
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!isMouseOver(mouseX, mouseY) || scrollY == 0) return false;
        int step = Screen.hasShiftDown() ? layout.rows() : 1;
        scrollRow = TerminalLayout.clampScrollRow(scrollRow + (scrollY > 0 ? -step : step), view.size(),
                layout.columns(), layout.rows());
        return true;
    }

    void onClosed() {
        focusSearch(false);
        draggingThumb = false;
    }

    @Override
    public void updateNarration(NarrationElementOutput output) {
    }
}
