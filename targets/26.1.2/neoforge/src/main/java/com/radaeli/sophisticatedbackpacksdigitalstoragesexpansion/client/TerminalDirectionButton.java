package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.client;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.ButtonBase;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.Dimension;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.GuiHelper;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.Position;

/** Small 12 px Sophisticated button showing the sort direction as a pixel arrow. */
final class TerminalDirectionButton extends ButtonBase {
    private static final int ARROW = 0xFF404040;
    private final BooleanSupplier descending;

    TerminalDirectionButton(Position position, IntConsumer onClick, BooleanSupplier descending) {
        super(position, Dimension.SQUARE_12, onClick);
        this.descending = descending;
    }

    @Override
    protected void extractBg(GuiGraphicsExtractor graphics, Minecraft minecraft, int mouseX, int mouseY) {
        GuiHelper.blit(graphics, x, y, isMouseOver(mouseX, mouseY)
                ? GuiHelper.SMALL_BUTTON_HOVERED_BACKGROUND : GuiHelper.SMALL_BUTTON_BACKGROUND);
    }

    @Override
    protected void extractWidget(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {
        // A 7 x 4 triangle plus a 3 px stem, centered in the 12 px face.
        boolean down = descending.getAsBoolean();
        int left = x + 3;
        for (int row = 0; row < 4; row++) {
            int inset = down ? row : 3 - row;
            int top = y + (down ? 6 : 2) + row;
            graphics.fill(left + inset, top, left + 7 - inset, top + 1, ARROW);
        }
        int stemTop = down ? y + 3 : y + 6;
        graphics.fill(x + 5, stemTop, x + 7, stemTop + 3, ARROW);
    }

    @Override
    public void extractTooltip(Screen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (visible && isMouseOver(mouseX, mouseY)) {
            graphics.setComponentTooltipForNextFrame(font, List.of(Component.translatable(RemoteTerminalUpgradeTab.TEXT
                    + (descending.getAsBoolean() ? "descending" : "ascending"))), mouseX, mouseY);
        }
    }

    @Override
    public void updateNarration(NarrationElementOutput output) {
    }
}
