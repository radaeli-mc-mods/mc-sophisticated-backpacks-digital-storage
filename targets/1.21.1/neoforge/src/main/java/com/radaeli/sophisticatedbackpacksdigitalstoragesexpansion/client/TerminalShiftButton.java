package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.client;

import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.ButtonBase;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.Dimension;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.GuiHelper;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.Position;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.TextureBlitData;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.UV;

/**
 * Small 12 px Sophisticated button that shows where Shift + click on one source (the network grid, the backpack or the
 * player inventory) sends the stack. The face shows the destination: Sophisticated's own player and backpack icons,
 * or the linked upgrade itself, scaled down, for the network, so no new texture is needed (P07).
 */
final class TerminalShiftButton extends ButtonBase {
    enum Target {
        PLAYER, BACKPACK, NETWORK;

        Component label() {
            return Component.translatable(RemoteTerminalUpgradeTab.TEXT + "place." + name().toLowerCase(java.util.Locale.ROOT));
        }
    }

    private static final TextureBlitData PLAYER_ICON =
            new TextureBlitData(GuiHelper.ICONS, Dimension.SQUARE_256, new UV(12, 156), Dimension.SQUARE_12);
    private static final TextureBlitData BACKPACK_ICON =
            new TextureBlitData(GuiHelper.ICONS, Dimension.SQUARE_256, new UV(0, 144), Dimension.SQUARE_12);

    private final String sourceKey;
    private final Supplier<Target> target;
    private final Supplier<ItemStack> networkIcon;

    TerminalShiftButton(Position position, String sourceKey, Supplier<Target> target, Supplier<ItemStack> networkIcon,
            IntConsumer onClick) {
        super(position, Dimension.SQUARE_12, onClick);
        this.sourceKey = sourceKey;
        this.target = target;
        this.networkIcon = networkIcon;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, Minecraft minecraft, int mouseX, int mouseY) {
        GuiHelper.blit(graphics, x, y, isMouseOver(mouseX, mouseY)
                ? GuiHelper.SMALL_BUTTON_HOVERED_BACKGROUND : GuiHelper.SMALL_BUTTON_BACKGROUND);
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        switch (target.get()) {
            case PLAYER -> GuiHelper.blit(graphics, x, y, PLAYER_ICON);
            case BACKPACK -> GuiHelper.blit(graphics, x, y, BACKPACK_ICON);
            case NETWORK -> {
                // A 16 px item drawn at 10 px, centered in the 12 px face.
                PoseStack pose = graphics.pose();
                pose.pushPose();
                pose.translate(x + 1, y + 1, 0);
                pose.scale(0.625F, 0.625F, 1);
                graphics.renderFakeItem(networkIcon.get(), 0, 0);
                pose.popPose();
            }
        }
    }

    @Override
    public void renderTooltip(Screen screen, GuiGraphics graphics, int mouseX, int mouseY) {
        if (!visible || !isMouseOver(mouseX, mouseY)) return;
        graphics.renderComponentTooltip(font, List.of(
                Component.translatable(RemoteTerminalUpgradeTab.TEXT + "shift." + sourceKey),
                Component.literal("→ ").append(target.get().label()).withStyle(ChatFormatting.YELLOW),
                Component.translatable(RemoteTerminalUpgradeTab.TEXT + "shift.toggle").withStyle(ChatFormatting.DARK_GRAY)),
                mouseX, mouseY);
    }

    @Override
    public void updateNarration(NarrationElementOutput output) {
    }
}
