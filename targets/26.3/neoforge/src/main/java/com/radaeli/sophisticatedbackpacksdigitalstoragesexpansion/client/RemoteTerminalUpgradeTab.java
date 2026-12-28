package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;
import net.p3pp3rf1y.sophisticatedcore.client.gui.StorageScreenBase;
import net.p3pp3rf1y.sophisticatedcore.client.gui.Tab;
import net.p3pp3rf1y.sophisticatedcore.client.gui.UpgradeSettingsTabControl;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.ItemButton;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.Label;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.WidgetBase;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.Position;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.terminal.TerminalLayout;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteTerminalUpgradeContainer;

/**
 * Remote Terminal tab. Closed it is a normal Sophisticated tab button; open it becomes a panel attached to the storage
 * GUI's right edge (top aligned with the GUI, not with the tab button), covering the tabs behind it. The panel is as
 * tall as the network listing needs, never taller than the GUI, and resizes the tab when that changes. When the
 * screen lacks room the storage GUI is shifted left through {@link RemoteTerminalScreenShift}.
 */
public final class RemoteTerminalUpgradeTab extends LinkedStorageUpgradeTab<RemoteTerminalUpgradeContainer> {
    static final String TEXT = "gui.sophisticated_backpacks_digital_storages_expansion.terminal.";
    /** Upgrade slot column and storage switches drawn left of the storage GUI. */
    private static final int LEFT_RESERVED = 29;

    /**
     * Sophisticated draws tabs wider than 128 px with a tiled sprite that has a 3 px left border; narrower tabs have
     * none. The icon and title are laid out for the narrow sprite, so they are nudged right while the tab is wide.
     */
    private static final int WIDE_BORDER = 3;

    private final int closedY;
    private boolean headerNudged;
    private final TerminalLayout.Layout layout;
    private final RemoteTerminalPanel panel;

    public RemoteTerminalUpgradeTab(RemoteTerminalUpgradeContainer container, Position position, StorageScreenBase<?> screen) {
        super(container, position, screen,
                Component.translatable("upgrade.sophisticated_backpacks_digital_storages_expansion.remote_terminal_upgrade"),
                Component.translatable("upgrade.sophisticated_backpacks_digital_storages_expansion.remote_terminal_upgrade.tooltip"));
        closedY = y;
        layout = TerminalLayout.compute(screen.width, RemoteTerminalScreenShift.baseLeftPos(screen), screen.getImageWidth(),
                screen.getImageHeight(), LEFT_RESERVED);
        panel = addHideableChild(new RemoteTerminalPanel(new Position(x, y), layout, container, screen, this::onPanelResized));
    }

    /**
     * Sophisticated sizes the open tab from every child, including the title label, whose width is itself derived from
     * the tab width. With the header nudged right that feedback adds the nudge on every refresh, so the tab would keep
     * growing. The refresh therefore runs with the header at its native position.
     */
    @Override
    protected void refreshOpenTabDimension() {
        boolean nudged = headerNudged;
        if (nudged) nudgeHeader(false);
        super.refreshOpenTabDimension();
        if (nudged) nudgeHeader(true);
    }

    private void onPanelResized() {
        if (isOpen) refreshOpenTabDimension();
    }

    @Override
    protected void moveSlotsToTab() {
    }

    @Override
    protected void onTabOpen() {
        super.onTabOpen();
        // The expanded panel spans the GUI height, so it starts at the GUI top instead of at this tab's button.
        setPosition(new Position(x, screen.getGuiTop()));
        nudgeHeader(true);
        RemoteTerminalScreenShift.request(screen, layout.shift());
        if (!getContainer().hasClientSession()) getContainer().openSession();
    }

    @Override
    protected void onTabClose() {
        // SettingsTabBase.close() runs this twice; every step below is idempotent.
        if (y != closedY) setPosition(new Position(x, closedY));
        panel.onClosed();
        nudgeHeader(false);
        super.onTabClose();
        setSiblingsVisible(true);
        getContainer().closeSession();
        RemoteTerminalScreenShift.request(screen, 0);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {
        // Covered tabs are already not drawn by Sophisticated, but they still sit earlier in the click order. The check
        // runs every frame because the panel height follows the listing, uncovering or covering tabs below it.
        if (isOpen) setSiblingsVisible(false);
        super.extractRenderState(graphics, mouseX, mouseY, partialTicks);
    }

    private void nudgeHeader(boolean wide) {
        if (headerNudged == wide) return;
        headerNudged = wide;
        int dx = wide ? WIDE_BORDER : -WIDE_BORDER;
        for (GuiEventListener child : children()) {
            if (child instanceof ItemButton || child instanceof Label) {
                WidgetBase widget = (WidgetBase) child;
                widget.setPosition(new Position(widget.getX() + dx, widget.getY()));
            }
        }
    }

    private void setSiblingsVisible(boolean visible) {
        UpgradeSettingsTabControl control = screen.getUpgradeSettingsControl();
        if (control == null) return;
        int bottom = getBottomY();
        for (GuiEventListener child : control.children()) {
            if (child instanceof Tab tab && tab != this) {
                tab.setVisible(visible || tab.getTopY() >= bottom);
            }
        }
    }
}
