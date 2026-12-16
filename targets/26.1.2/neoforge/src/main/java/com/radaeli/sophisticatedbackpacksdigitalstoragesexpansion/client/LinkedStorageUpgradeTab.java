package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.client;

import java.util.Optional;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.p3pp3rf1y.sophisticatedcore.client.gui.StorageScreenBase;
import net.p3pp3rf1y.sophisticatedcore.client.gui.UpgradeSettingsTab;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.Label;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.WidgetBase;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.Dimension;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.Position;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.config.DiagnosticsClientConfig;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionBadgeLayout;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionDiagnosticsSource;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.diagnostics.ConnectionStatusPalette;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageText;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.storage.StorageEndpoint;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.LinkedStorageUpgradeContainer;

/** Shared connection controls; each upgrade chooses its own filter and action layout. */
public abstract class LinkedStorageUpgradeTab<C extends LinkedStorageUpgradeContainer<?, ?>> extends UpgradeSettingsTab<C> {
    protected LinkedStorageUpgradeTab(C container, Position position, StorageScreenBase<?> screen,
            Component title, Component tooltip) {
        super(container, position, screen, title, tooltip);
    }

    protected final void addConnectionStatus(int offsetX, int offsetY) {
        addHideableChild(connectionLabel(new Position(x + offsetX, y + offsetY), getContainer()));
    }

    static WidgetBase connectionLabel(Position position, ConnectionDiagnosticsSource source) {
        return new ConnectionLabel(position, source);
    }

    private static final class ConnectionLabel extends WidgetBase {
        private final ConnectionDiagnosticsSource source;
        private Label label;
        private Component previous;
        private int previousTextX;

        private ConnectionLabel(Position position, ConnectionDiagnosticsSource source) {
            super(position, new Dimension(ConnectionBadgeLayout.WIDTH, ConnectionBadgeLayout.HEIGHT));
            this.source = source;
        }

        @Override
        protected void extractBg(GuiGraphicsExtractor graphics, Minecraft minecraft, int mouseX, int mouseY) {
        }

        @Override
        protected void extractWidget(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            Optional<StorageEndpoint> endpoint = source.getEndpoint();
            Component current = endpoint.map(StorageText::summary).orElseGet(
                    () -> Component.translatable("gui.sophisticated_backpacks_digital_storages_expansion.not_linked"));
            boolean badge = DiagnosticsClientConfig.showTabStatusBadge();
            int textX = ConnectionBadgeLayout.textX(badge);
            if (!current.equals(previous) || textX != previousTextX) {
                // Replace the native label to avoid MutableComponent's cached visual-order text.
                int width = ConnectionBadgeLayout.textWidth(badge);
                label = new Label(new Position(x + textX, y), current, () -> width);
                previous = current;
                previousTextX = textX;
            }
            label.setPosition(new Position(x + textX, y));
            label.extractRenderState(graphics, mouseX, mouseY, partialTick);
            if (badge) {
                StatusDot.draw(graphics, x + ConnectionBadgeLayout.DOT_X, y + ConnectionBadgeLayout.DOT_Y,
                        ConnectionStatusPalette.color(source.clientDiagnostics().severity(endpoint.isPresent())));
            }
        }

        @Override
        public void extractTooltip(Screen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
            if (isMouseOver(mouseX, mouseY)) {
                graphics.setComponentTooltipForNextFrame(Minecraft.getInstance().font,
                        ConnectionDiagnosticsText.tooltip(source.getEndpoint(), source.clientDiagnostics()), mouseX, mouseY);
            }
        }
    }
}
