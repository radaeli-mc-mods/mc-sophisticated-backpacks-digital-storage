package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.client;

import java.util.List;
import java.util.Optional;
import java.util.function.DoubleConsumer;
import java.util.function.Supplier;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.p3pp3rf1y.sophisticatedcore.client.gui.StorageScreenBase;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.Button;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.ButtonDefinition;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.ButtonDefinitions;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.ToggleButton;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.ToggleButton.StateData;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.WidgetBase;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.Dimension;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.GuiHelper;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.Position;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.TranslationHelper;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.UV;
import net.p3pp3rf1y.sophisticatedcore.upgrades.xppump.AutomationDirection;
import net.p3pp3rf1y.sophisticatedcore.upgrades.xppump.XpPumpUpgradeTab;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteXpPumpUpgradeContainer;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.SourcePriority;

/** XP Pump controls mirroring SophisticatedCore's XpPumpUpgradeTab with remote priority and link status (26.1.2). */
public final class RemoteXpPumpUpgradeTab extends LinkedStorageUpgradeTab<RemoteXpPumpUpgradeContainer> {
    private static final ButtonDefinition.Toggle<AutomationDirection> DIRECTION = ButtonDefinitions.createToggleButtonDefinition(
            java.util.Map.of(
                    AutomationDirection.INPUT, state(144, 0, "xp_pump_input"),
                    AutomationDirection.OUTPUT, state(128, 16, "xp_pump_output"),
                    AutomationDirection.KEEP, state(96, 96, "xp_pump_keep"),
                    AutomationDirection.OFF, state(240, 0, "xp_pump_off")));

    private static final ButtonDefinition.Toggle<Boolean> MEND_ITEMS = ButtonDefinitions.createToggleButtonDefinition(
            ButtonDefinitions.getBooleanStateData(
                    state(144, 32, "mend_items"),
                    state(160, 32, "do_not_mend_items")));

    private final Button takeButton;
    private final Button storeButton;

    public RemoteXpPumpUpgradeTab(RemoteXpPumpUpgradeContainer container, Position position,
            StorageScreenBase<?> screen) {
        super(container, position, screen,
                Component.translatable("upgrade.sophisticated_backpacks_digital_storages_expansion.remote_xp_pump_upgrade"),
                Component.translatable("upgrade.sophisticated_backpacks_digital_storages_expansion.remote_xp_pump_upgrade.tooltip"));

        int row = 24;
        addHideableChild(new ToggleButton<>(new Position(x + 3, y + row), DIRECTION,
                button -> container.setDirection(container.getDirection().next()), container::getDirection));
        addHideableChild(new LevelSelector(new Position(x + 21, y + row),
                () -> String.valueOf(container.getLevel()),
                delta -> container.setLevel(container.getLevel() + (delta > 0 ? 1 : -1))));
        row += 20;

        if (container.isMendingConfigEnabled()) {
            addHideableChild(new ToggleButton<>(new Position(x + 3, y + row), MEND_ITEMS,
                    button -> container.setMendItems(!container.shouldMendItems()), container::shouldMendItems));
            row += 20;
        }

        addHideableChild(new Button(new Position(x + 3, y + row), XpPumpUpgradeTab.TAKE_ALL,
                button -> container.takeAllExperience()));
        takeButton = new Button(new Position(x + 21, y + row), XpPumpUpgradeTab.TAKE,
                button -> container.takeLevels()) {
            @Override
            public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
                container.setLevelsToTake(container.getLevelsToTake() + (scrollY > 0 ? 1 : -1));
                setTakeTooltip();
                return true;
            }
        };
        setTakeTooltip();
        addHideableChild(takeButton);

        storeButton = new Button(new Position(x + 39, y + row), XpPumpUpgradeTab.STORE,
                button -> container.storeLevels()) {
            @Override
            public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
                container.setLevelsToStore(container.getLevelsToStore() + (scrollY > 0 ? 1 : -1));
                setStoreTooltip();
                return true;
            }
        };
        setStoreTooltip();
        addHideableChild(storeButton);

        addHideableChild(new Button(new Position(x + 57, y + row), XpPumpUpgradeTab.STORE_ALL,
                button -> container.storeAllExperience()));

        int priorityY = y + row + 21;
        var priorityControl = addHideableChild(SourcePriorityControl.create(new Position(x + 5, priorityY),
                () -> container.getSourcePriority() == SourcePriority.NETWORK_FIRST, container::toggleSourcePriority));
        int connectionY = priorityControl.getY() + priorityControl.getHeight() + 8;
        addConnectionStatus(5, connectionY - y);
        addHideableChild(new XpPumpStatusLabel(new Position(x + 5, connectionY + 14), container));
    }

    private void setStoreTooltip() {
        storeButton.setTooltip(List.of(
                Component.translatable(TranslationHelper.INSTANCE.translUpgradeButton("store_levels"),
                        Component.literal(String.valueOf(getContainer().getLevelsToStore())).withStyle(ChatFormatting.RED)),
                Component.translatable(TranslationHelper.INSTANCE.translUpgradeButton("store_levels.controls"))
                        .withStyle(ChatFormatting.ITALIC, ChatFormatting.DARK_GRAY)));
    }

    private void setTakeTooltip() {
        takeButton.setTooltip(List.of(
                Component.translatable(TranslationHelper.INSTANCE.translUpgradeButton("take_levels"),
                        Component.literal(String.valueOf(getContainer().getLevelsToTake())).withStyle(ChatFormatting.GREEN)),
                Component.translatable(TranslationHelper.INSTANCE.translUpgradeButton("take_levels.controls"))
                        .withStyle(ChatFormatting.ITALIC, ChatFormatting.DARK_GRAY)));
    }

    private static StateData state(int u, int v, String buttonKey) {
        return GuiHelper.getButtonStateData(new UV(u, v),
                TranslationHelper.INSTANCE.translUpgradeButton(buttonKey),
                Dimension.SQUARE_16, new Position(1, 1));
    }

    @Override
    protected void moveSlotsToTab() {
    }

    private static final class LevelSelector extends WidgetBase {
        private static final List<Component> TOOLTIP = List.of(
                Component.translatable(TranslationHelper.INSTANCE.translUpgradeControl("xp_level_select.tooltip")),
                Component.translatable(TranslationHelper.INSTANCE.translUpgradeControl("xp_level_select.tooltip.controls"))
                        .withStyle(ChatFormatting.ITALIC, ChatFormatting.DARK_GRAY));
        private final Supplier<String> getText;
        private final DoubleConsumer onScroll;

        private LevelSelector(Position position, Supplier<String> getText, DoubleConsumer onScroll) {
            super(position, new Dimension(54, 18));
            this.getText = getText;
            this.onScroll = onScroll;
        }

        @Override
        protected void extractBg(GuiGraphicsExtractor graphics, Minecraft minecraft, int mouseX, int mouseY) {
            GuiHelper.renderControlBackground(graphics, x, y, 54, 18);
        }

        @Override
        protected void extractWidget(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            Component text = Component.translatable(
                    TranslationHelper.INSTANCE.translUpgradeControl("xp_level_select"),
                    Component.literal(getText.get()).withStyle(ChatFormatting.WHITE))
                    .withStyle(ChatFormatting.GRAY);
            int textX = (getWidth() - minecraft.font.width(text)) / 2;
            int textY = (int) Math.ceil((getHeight() - 9) / 2.0D);
            graphics.text(minecraft.font, text, x + textX, y + textY, DyeColor.BLACK.getTextColor(), false);
        }

        @Override
        public void extractTooltip(Screen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
            super.extractTooltip(screen, graphics, mouseX, mouseY);
            if (isMouseOver(mouseX, mouseY)) {
                graphics.setTooltipForNextFrame(screen.getFont(), TOOLTIP, Optional.empty(), mouseX, mouseY);
            }
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
            onScroll.accept(scrollY);
            return true;
        }

        @Override
        public void updateNarration(NarrationElementOutput narrationElementOutput) {
        }
    }

    private static final class XpPumpStatusLabel extends WidgetBase {
        private final RemoteXpPumpUpgradeContainer container;

        private XpPumpStatusLabel(Position position, RemoteXpPumpUpgradeContainer container) {
            super(position, new Dimension(94, 10));
            this.container = container;
        }

        @Override
        protected void extractBg(GuiGraphicsExtractor graphics, Minecraft minecraft, int mouseX, int mouseY) {
        }

        @Override
        protected void extractWidget(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            Component status = container.getXpPumpStatus();
            if (!status.getString().isEmpty()) {
                graphics.text(minecraft.font, status, x, y, 0xFFFFFFFF, false);
            }
        }
    }
}
