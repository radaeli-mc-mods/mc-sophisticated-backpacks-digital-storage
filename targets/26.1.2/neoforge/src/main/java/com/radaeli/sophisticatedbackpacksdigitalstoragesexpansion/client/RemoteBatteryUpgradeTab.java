package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.p3pp3rf1y.sophisticatedcore.client.gui.StorageScreenBase;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.ButtonDefinition;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.ButtonDefinitions;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.ToggleButton;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.ToggleButton.StateData;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.WidgetBase;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.Dimension;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.GuiHelper;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.Position;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.UV;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteBatteryUpgradeContainer;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteBatteryUpgradeWrapper.Target;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.SourcePriority;

/**
 * Remote Battery tab (BATTERY.md D6), laid out like the XP Pump tab: one row of native 16×16 toggles, the shared
 * priority control, the link status and a status line bounded to the link label's width.
 */
public final class RemoteBatteryUpgradeTab extends LinkedStorageUpgradeTab<RemoteBatteryUpgradeContainer> {
    private static final String BUTTONS = "gui.sophisticated_backpacks_digital_storages_expansion.remote_battery.";
    private static final ButtonDefinition.Toggle<Boolean> EQUIPMENT = toggle(32, 64, 48, 64, "equipment");
    private static final ButtonDefinition.Toggle<Boolean> INVENTORY = toggle(16, 80, 0, 80, "inventory");
    private static final ButtonDefinition.Toggle<Boolean> BACKPACK = toggle(176, 32, 192, 32, "backpack");
    private static final int STATUS_WIDTH = 86;

    public RemoteBatteryUpgradeTab(RemoteBatteryUpgradeContainer container, Position position,
            StorageScreenBase<?> screen) {
        super(container, position, screen,
                Component.translatable("upgrade.sophisticated_backpacks_digital_storages_expansion.remote_battery_upgrade"),
                Component.translatable("upgrade.sophisticated_backpacks_digital_storages_expansion.remote_battery_upgrade.tooltip"));

        int row = 24;
        addToggle(3, row, EQUIPMENT, Target.EQUIPMENT);
        addToggle(21, row, INVENTORY, Target.INVENTORY);
        addToggle(39, row, BACKPACK, Target.BACKPACK);

        int priorityY = y + row + 21;
        var priorityControl = addHideableChild(SourcePriorityControl.create(new Position(x + 5, priorityY),
                () -> container.getSourcePriority() == SourcePriority.NETWORK_FIRST, container::toggleSourcePriority));
        int connectionY = priorityControl.getY() + priorityControl.getHeight() + 8;
        addConnectionStatus(5, connectionY - y);
        addHideableChild(new StatusLabel(new Position(x + 5, connectionY + 14), container));
    }

    private void addToggle(int offsetX, int offsetY, ButtonDefinition.Toggle<Boolean> definition, Target target) {
        RemoteBatteryUpgradeContainer container = getContainer();
        addHideableChild(new ToggleButton<>(new Position(x + offsetX, y + offsetY), definition,
                button -> container.toggleCharge(target), () -> container.shouldCharge(target)));
    }

    private static ButtonDefinition.Toggle<Boolean> toggle(int onU, int onV, int offU, int offV, String key) {
        return ButtonDefinitions.createToggleButtonDefinition(ButtonDefinitions.getBooleanStateData(
                state(onU, onV, BUTTONS + "charge_" + key),
                state(offU, offV, BUTTONS + "do_not_charge_" + key)));
    }

    private static StateData state(int u, int v, String tooltipKey) {
        return GuiHelper.getButtonStateData(new UV(u, v), Dimension.SQUARE_16, new Position(1, 1),
                Component.translatable(tooltipKey));
    }

    @Override
    protected void moveSlotsToTab() {
        // No slots: dedicated input/output slots remain the native Battery Upgrade's (D6).
    }

    /** Status bounded to the link label's width; the full text shows on hover when it had to be shortened. */
    private static final class StatusLabel extends WidgetBase {
        private final RemoteBatteryUpgradeContainer container;

        private StatusLabel(Position position, RemoteBatteryUpgradeContainer container) {
            super(position, new Dimension(STATUS_WIDTH, 10));
            this.container = container;
        }

        @Override
        protected void extractBg(GuiGraphicsExtractor graphics, Minecraft minecraft, int mouseX, int mouseY) {
        }

        @Override
        protected void extractWidget(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            Component status = container.getBatteryStatus();
            if (!status.getString().isEmpty()) {
                graphics.text(minecraft.font, fitted(status), x, y, 0xFFFFFFFF, false);
            }
        }

        private FormattedCharSequence fitted(Component status) {
            var font = minecraft.font;
            if (font.width(status) <= STATUS_WIDTH) {
                return status.getVisualOrderText();
            }
            FormattedText ellipsis = Component.literal("…");
            FormattedText head = font.substrByWidth(status, STATUS_WIDTH - font.width(ellipsis));
            return net.minecraft.locale.Language.getInstance().getVisualOrder(FormattedText.composite(head, ellipsis));
        }

        @Override
        public void extractTooltip(Screen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
            super.extractTooltip(screen, graphics, mouseX, mouseY);
            Component status = container.getBatteryStatus();
            if (isMouseOver(mouseX, mouseY) && minecraft.font.width(status) > STATUS_WIDTH) {
                graphics.setTooltipForNextFrame(minecraft.font, minecraft.font.split(status, 200), mouseX, mouseY);
            }
        }

        @Override
        public void updateNarration(NarrationElementOutput narrationElementOutput) {
        }
    }
}
