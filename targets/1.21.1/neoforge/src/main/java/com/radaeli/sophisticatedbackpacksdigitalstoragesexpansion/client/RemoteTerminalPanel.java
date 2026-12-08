package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.client;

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
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.terminal.CompactAmount;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.terminal.TerminalAction;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.terminal.TerminalLayout;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.terminal.TerminalQuery;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.terminal.TerminalViewPlanner;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteTerminalRepository;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteTerminalSettings;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteTerminalUpgradeContainer;

/**
 * Content of the expanded Remote Terminal tab: search and view controls, the item grid with its scrollbar, and a
 * footer with the link and the number of listed types. All geometry comes from {@link TerminalLayout}; the widget
 * itself covers the panel minus Sophisticated's right/bottom tab border.
 */
final class RemoteTerminalPanel extends CompositeWidgetBase<WidgetBase> {
    private static final String TEXT = RemoteTerminalUpgradeTab.TEXT;
    private static final ResourceLocation SCROLLER = ResourceLocation.withDefaultNamespace("container/creative_inventory/scroller");
    private static final ResourceLocation SCROLLER_DISABLED =
            ResourceLocation.withDefaultNamespace("container/creative_inventory/scroller_disabled");
    private static final int THUMB_HEIGHT = 15;
    private static final int LABEL = 0x404040;
    private static final int MUTED = 0x707070;

    private static final ButtonDefinition.Toggle<TerminalViewPlanner.Sort> SORT = ButtonDefinitions.createSmallToggleButtonDefinition(Map.of(
            TerminalViewPlanner.Sort.AMOUNT, GuiHelper.getButtonStateData(new UV(36, 144), TEXT + "sort.amount", Dimension.SQUARE_12),
            TerminalViewPlanner.Sort.NAME, GuiHelper.getButtonStateData(new UV(24, 144), TEXT + "sort.name", Dimension.SQUARE_12),
            TerminalViewPlanner.Sort.MOD, GuiHelper.getButtonStateData(new UV(0, 156), TEXT + "sort.mod", Dimension.SQUARE_12)));
    private static final ButtonDefinition.Toggle<RemoteTerminalSettings.Destination> DESTINATION =
            ButtonDefinitions.createSmallToggleButtonDefinition(Map.of(
                    RemoteTerminalSettings.Destination.PLAYER,
                    GuiHelper.getButtonStateData(new UV(12, 156), TEXT + "destination.player", Dimension.SQUARE_12),
                    RemoteTerminalSettings.Destination.BACKPACK,
                    GuiHelper.getButtonStateData(new UV(0, 144), TEXT + "destination.backpack", Dimension.SQUARE_12)));

    private final StorageScreenBase<?> screen;
    private final RemoteTerminalUpgradeContainer container;
    private final TerminalLayout.Layout layout;
    private final TextBox search;
    private final WidgetBase connection;
    private TerminalQuery query = TerminalQuery.ALL;
    private List<RemoteTerminalRepository.Entry> view = List.of();
    private int viewRevision = -1;
    private RemoteTerminalSettings viewSettings;
    private boolean viewDirty = true;
    private int scrollRow;
    private boolean draggingThumb;

    RemoteTerminalPanel(Position position, TerminalLayout.Layout layout, RemoteTerminalUpgradeContainer container,
            StorageScreenBase<?> screen) {
        super(position, new Dimension(layout.panelWidth() - TerminalLayout.BORDER, layout.panelHeight() - TerminalLayout.BORDER));
        this.screen = screen;
        this.container = container;
        this.layout = layout;
        search = new TextBox(new Position(x + layout.searchX(), y + layout.controlsY()),
                new Dimension(layout.searchWidth(), TerminalLayout.CONTROL_HEIGHT));
        search.setBordered(true);
        search.setMaxLength(64);
        search.setResponder(value -> {
            query = TerminalQuery.parse(value);
            scrollRow = 0;
            viewDirty = true;
        });
        addChild(search);
        addChild(new ToggleButton<>(new Position(x + layout.buttonX(0), y + layout.controlsY()), SORT,
                button -> cycleSort(button == 1), () -> container.getSettings().sort()));
        addChild(new TerminalDirectionButton(new Position(x + layout.buttonX(1), y + layout.controlsY()),
                button -> container.setSettings(container.getSettings().withDescending(!container.getSettings().descending())),
                () -> container.getSettings().descending()));
        addChild(new ToggleButton<>(new Position(x + layout.buttonX(2), y + layout.controlsY()), DESTINATION,
                button -> container.setSettings(container.getSettings().withDestination(container.getSettings().destination().next())),
                () -> container.getSettings().destination()));
        connection = LinkedStorageUpgradeTab.connectionLabel(new Position(x + TerminalLayout.PAD, y + layout.footerY()),
                container::getEndpoint);
        addChild(connection);
    }

    private void cycleSort(boolean backwards) {
        TerminalViewPlanner.Sort current = container.getSettings().sort();
        TerminalViewPlanner.Sort next = backwards ? current.next().next() : current.next();
        container.setSettings(container.getSettings().withSort(next));
    }

    // ----- view -----

    private void refreshView() {
        RemoteTerminalRepository repository = container.getRepository();
        RemoteTerminalSettings settings = container.getSettings();
        if (!viewDirty && viewRevision == repository.revision() && settings.equals(viewSettings)) return;
        view = repository.view(query, settings.sort(), settings.descending());
        viewRevision = repository.revision();
        viewSettings = settings;
        viewDirty = false;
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

    private int maxScrollRow() {
        return TerminalLayout.maxScrollRow(view.size(), layout.columns(), layout.rows());
    }

    // ----- rendering -----

    @Override
    protected void renderBg(GuiGraphics graphics, Minecraft minecraft, int mouseX, int mouseY) {
        GuiHelper.renderSlotsBackground(graphics, gridLeft(), gridTop(), layout.columns(), layout.rows());
        int left = trackLeft();
        int top = gridTop();
        int right = left + TerminalLayout.SCROLLBAR_WIDTH;
        int bottom = top + layout.gridHeight();
        // Inset track drawn like a vanilla slot: dark top-left edge, light bottom-right edge.
        graphics.fill(left, top, right, bottom, 0xFF8B8B8B);
        graphics.fill(left, top, right - 1, top + 1, 0xFF373737);
        graphics.fill(left, top, left + 1, bottom - 1, 0xFF373737);
        graphics.fill(left + 1, bottom - 1, right, bottom, 0xFFFFFFFF);
        graphics.fill(right - 1, top + 1, right, bottom, 0xFFFFFFFF);
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        refreshView();
        if (draggingThumb && !minecraft.mouseHandler.isLeftPressed()) draggingThumb = false;
        super.renderWidget(graphics, mouseX, mouseY, partialTicks);
        renderScrollbar(graphics);
        Component message = gridMessage();
        if (message != null) {
            renderGridMessage(graphics, message);
        } else {
            renderItems(graphics, mouseX, mouseY);
        }
        renderFooterCount(graphics);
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
        if (!container.canExtract() && !container.canInsert()) {
            StorageConnection.Status status = container.getStatus();
            return Component.translatable(status == StorageConnection.Status.UNAVAILABLE || status == StorageConnection.Status.CONNECTED
                    ? TEXT + "offline" : status.messageKey());
        }
        if (!container.canExtract()) return Component.translatable(TEXT + "deposit_only");
        if (view.isEmpty()) return Component.translatable(TEXT + (query.isEmpty() ? "empty" : "no_results"));
        return null;
    }

    private void renderGridMessage(GuiGraphics graphics, Component message) {
        int width = layout.gridWidth() - 12;
        List<FormattedCharSequence> lines = font.split(message, width);
        int lineHeight = font.lineHeight + 1;
        int top = gridTop() + (layout.gridHeight() - lines.size() * lineHeight) / 2;
        // A soft veil keeps the text readable over the slot texture without hiding the grid's shape.
        graphics.fill(gridLeft() + 1, gridTop() + 1, gridLeft() + layout.gridWidth() - 1, gridTop() + layout.gridHeight() - 1, 0x66C6C6C6);
        for (FormattedCharSequence line : lines) {
            graphics.drawString(font, line, gridLeft() + (layout.gridWidth() - font.width(line)) / 2, top, LABEL, false);
            top += lineHeight;
        }
    }

    private void renderFooterCount(GuiGraphics graphics) {
        if (!container.isSynced() || !container.canExtract()) return;
        String count = CompactAmount.exact(view.size());
        Component text = query.isEmpty() ? Component.translatable(TEXT + "types", count)
                : Component.translatable(TEXT + "matches", count, CompactAmount.exact(container.getRepository().size()));
        int right = x + layout.panelWidth() - TerminalLayout.PAD;
        graphics.drawString(font, text, right - font.width(text), y + layout.footerY(), MUTED, false);
    }

    @Override
    public void renderTooltip(Screen screen, GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderTooltip(screen, graphics, mouseX, mouseY);
        if (!visible || !isMouseOver(mouseX, mouseY) || gridMessage() != null) return;
        int index = slotAt(mouseX, mouseY);
        if (index < 0 || index >= view.size() || !this.screen.getMenu().getCarried().isEmpty()) return;
        RemoteTerminalRepository.Entry entry = view.get(index);
        ItemStack stack = entry.stack();
        List<Component> lines = new ArrayList<>(Screen.getTooltipFromItem(minecraft, stack));
        lines.add(Component.translatable(TEXT + "stored", CompactAmount.exact(entry.amount())).withStyle(ChatFormatting.GRAY));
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

    private void focusSearch(boolean focused) {
        search.setFocused(focused);
        if (focused) {
            screen.setFocused(search);
        } else if (screen.getFocused() == search) {
            screen.setFocused(null);
        }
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

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!search.isFocused()) return false;
        if (keyCode == 256) {
            // Escape leaves the search first; a second Escape closes the screen natively.
            focusSearch(false);
            return true;
        }
        return search.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char character, int modifiers) {
        return search.isFocused() && search.charTyped(character, modifiers);
    }

    void onClosed() {
        focusSearch(false);
        draggingThumb = false;
    }

    @Override
    public void updateNarration(NarrationElementOutput output) {
    }
}
