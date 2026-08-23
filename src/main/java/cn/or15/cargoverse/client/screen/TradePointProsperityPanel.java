package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.network.dto.TradePointSnapshot;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

final class TradePointProsperityPanel {
    private static final int ICON_SIZE = 42;
    private static final int[] SOURCE_W = {17, 26, 37, 35, 35, 64};
    private static final int[] SOURCE_H = {21, 33, 30, 30, 43, 44};

    void renderBackground(GuiGraphics graphics, int left, int top) {
        UiSkin.drawCargoVersePanel(graphics, left + TradePointScreenLayout.TOP_X,
            top + TradePointScreenLayout.TOP_Y, TradePointScreenLayout.TOP_W, TradePointScreenLayout.TOP_H);
    }

    void render(GuiGraphics graphics, Font font, TradePointSnapshot snapshot) {
        int level = Math.max(0, Math.min(5, snapshot.prosperityLevel()));
        for (int index = 0; index <= 5; index++) {
            int x = TradePointScreenLayout.TOP_X + 34 + index * 92;
            int y = TradePointScreenLayout.TOP_Y + 10;
            renderIcon(graphics, index, x, y, index <= level);
            Component name = Component.translatable("screen.cargoverse.trade_point.prosperity.level." + index);
            centered(graphics, font, trim(font, name, 82), x + ICON_SIZE / 2, y + 48,
                index <= level ? 0xFFEBD8B5 : 0xFF5D5147);
        }
        int barX = TradePointScreenLayout.TOP_X + 112;
        int barY = TradePointScreenLayout.TOP_Y + 78;
        int barW = 380;
        double required = snapshot.nextProsperityExperience();
        double progress = required <= 0.0D || required == Integer.MAX_VALUE ? 1.0D
            : Math.max(0.0D, Math.min(1.0D, snapshot.prosperityExperience() / required));
        graphics.drawString(font, Component.translatable(
            "screen.cargoverse.trade_point.prosperity.level_label", level),
            TradePointScreenLayout.TOP_X + 18, barY + 2, 0xFFE6D65A, false);
        graphics.fill(barX, barY, barX + barW, barY + 12, 0xFF9FB7D9);
        graphics.fill(barX, barY, barX + (int) Math.round(barW * progress), barY + 12, 0xFF4E91F2);
        graphics.drawString(font, xpText(snapshot), barX + barW + 8, barY + 2, 0xFFEFEFEF, false);
    }

    private static void renderIcon(GuiGraphics graphics, int level, int x, int y, boolean active) {
        ResourceLocation texture = ResourceLocation.fromNamespaceAndPath(
            "cargoverse", "textures/gui/prosperity/level_" + level + ".png");
        if (!active) {
            RenderSystem.enableBlend();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 0.22F);
        }
        double factor = Math.min(1.0D, ICON_SIZE
            / (double) Math.max(SOURCE_W[level], SOURCE_H[level]));
        int width = Math.max(1, (int) Math.round(SOURCE_W[level] * factor));
        int height = Math.max(1, (int) Math.round(SOURCE_H[level] * factor));
        int drawX = x + (ICON_SIZE - width) / 2;
        int drawY = y + (ICON_SIZE - height) / 2;
        graphics.blit(texture, drawX, drawY, width, height, 0.0F, 0.0F,
            SOURCE_W[level], SOURCE_H[level], SOURCE_W[level], SOURCE_H[level]);
        if (!active) RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private static Component xpText(TradePointSnapshot snapshot) {
        if (snapshot.nextProsperityExperience() == Integer.MAX_VALUE)
            return Component.translatable("screen.cargoverse.trade_point.prosperity.max");
        return Component.literal((int) Math.floor(snapshot.prosperityExperience()) + "/"
            + snapshot.nextProsperityExperience() + " XP");
    }

    private static Component trim(Font font, Component text, int width) {
        return Component.literal(font.plainSubstrByWidth(text.getString(), width));
    }

    private static void centered(GuiGraphics graphics, Font font, Component text, int x, int y, int color) {
        graphics.drawString(font, text, x - font.width(text) / 2, y, color, false);
    }
}
