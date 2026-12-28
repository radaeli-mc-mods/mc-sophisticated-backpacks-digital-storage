package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.client;

import java.util.List;
import java.util.Optional;
import java.util.function.IntSupplier;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems;
import net.p3pp3rf1y.sophisticatedcore.client.gui.StorageScreenBase;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.WidgetBase;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.Dimension;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.GuiHelper;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.Position;
import net.p3pp3rf1y.sophisticatedcore.upgrades.cooking.AutoCookingUpgradeContainer;
import net.p3pp3rf1y.sophisticatedcore.upgrades.cooking.AutoCookingUpgradeTab;

import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteAutoSmeltingUpgradeContainer;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.RemoteAutoSmeltingUpgradeWrapper;
import com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.upgrade.SourcePriority;

/** Native auto-smelting tab with priority, fuel quantity and link status below it. */
public final class RemoteAutoSmeltingUpgradeTab
        extends AutoCookingUpgradeTab<SmeltingRecipe, RemoteAutoSmeltingUpgradeWrapper> {
    public RemoteAutoSmeltingUpgradeTab(
            AutoCookingUpgradeContainer<SmeltingRecipe, RemoteAutoSmeltingUpgradeWrapper> container,
            Position position, StorageScreenBase<?> screen) {
        super(container, position, screen, "remote_auto_smelting", "remote_auto_smelting",
                ModItems.AUTO_SMELTING_UPGRADE.get().getAutoCookingUpgradeConfig().inputFilterSlotsInRow.get(),
                ModItems.AUTO_SMELTING_UPGRADE.get().getAutoCookingUpgradeConfig().fuelFilterSlotsInRow.get());
        RemoteAutoSmeltingUpgradeContainer remote = (RemoteAutoSmeltingUpgradeContainer) container;
        int top = openTabDimension.height() + 1;
        var priority = addHideableChild(SourcePriorityControl.create(new Position(x + 5, y + top),
                () -> remote.getSourcePriority() == SourcePriority.NETWORK_FIRST, remote::toggleSourcePriority));
        addHideableChild(new FuelBatchButton(new Position(x + 25, y + top), remote::getFuelBatch,
                remote::cycleFuelBatch));
        int connection = top + priority.getHeight() + 4;
        addHideableChild(LinkedStorageUpgradeTab.connectionLabel(new Position(x + 5, y + connection), remote::getEndpoint));
        addHideableChild(new PendingLabel(new Position(x + 5, y + connection + 12), remote));
    }

    private static final class FuelBatchButton extends WidgetBase {
        private static final int WIDTH = 66;
        private final IntSupplier batch;
        private final Runnable cycle;

        private FuelBatchButton(Position position, IntSupplier batch, Runnable cycle) {
            super(position, new Dimension(WIDTH, 18));
            this.batch = batch;
            this.cycle = cycle;
        }

        @Override
        protected void extractBg(GuiGraphicsExtractor graphics, Minecraft minecraft, int mouseX, int mouseY) {
            GuiHelper.renderControlBackground(graphics, x, y, WIDTH, 18);
        }

        @Override
        protected void extractWidget(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            Component text = Component.translatable(
                    "gui.sophisticated_backpacks_digital_storages_expansion.fuel_batch", batch.getAsInt());
            graphics.centeredText(minecraft.font, text, x + WIDTH / 2, y + 5,
                    isMouseOver(mouseX, mouseY) ? 0xFFFFFFA0 : 0xFFFFFFFF);
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            if (!MouseButtons.isPrimary(event.button()) || !isMouseOver(event.x(), event.y())) {
                return false;
            }
            cycle.run();
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            return true;
        }

        @Override
        public void extractTooltip(Screen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
            super.extractTooltip(screen, graphics, mouseX, mouseY);
            if (isMouseOver(mouseX, mouseY)) {
                graphics.setTooltipForNextFrame(screen.getFont(), List.of(
                        Component.translatable("gui.sophisticated_backpacks_digital_storages_expansion.fuel_batch.tooltip"),
                        Component.translatable("gui.sophisticated_backpacks_digital_storages_expansion.fuel_batch.unfiltered")
                                .withStyle(ChatFormatting.DARK_GRAY)), Optional.empty(), mouseX, mouseY);
            }
        }

        @Override
        public void updateNarration(NarrationElementOutput narrationElementOutput) {
        }
    }

    private static final class PendingLabel extends WidgetBase {
        private final RemoteAutoSmeltingUpgradeContainer container;

        private PendingLabel(Position position, RemoteAutoSmeltingUpgradeContainer container) {
            super(position, new Dimension(86, 10));
            this.container = container;
        }

        @Override
        protected void extractBg(GuiGraphicsExtractor graphics, Minecraft minecraft, int mouseX, int mouseY) {
        }

        @Override
        protected void extractWidget(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            if (container.hasPendingDelivery()) {
                graphics.text(minecraft.font, Component.translatable(
                        "gui.sophisticated_backpacks_digital_storages_expansion.delivery_pending"), x, y, 0xFFFFFFFF, false);
            }
        }

        @Override
        public void updateNarration(NarrationElementOutput narrationElementOutput) {
        }
    }
}
