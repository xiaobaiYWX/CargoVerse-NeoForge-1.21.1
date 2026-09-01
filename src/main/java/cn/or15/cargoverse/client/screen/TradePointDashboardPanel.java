package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.ClientTerminalClock;
import cn.or15.cargoverse.client.gui.SegmentedTextureProgressBar;
import cn.or15.cargoverse.client.gui.CargoUiPalette;
import cn.or15.cargoverse.client.gui.TradePointDisplayValues;
import cn.or15.cargoverse.network.dto.TradePointSnapshot;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

import static cn.or15.cargoverse.client.screen.TradePointScreenLayout.*;

/** Trade-day countdown and economy metrics; intentionally has no inventory rendering. */
final class TradePointDashboardPanel {
    private static final int TEXT = CargoUiPalette.DEFAULT_TEXT;
    private static final ResourceLocation CLOCK = element("clock");
    private static final ResourceLocation ACTIVITY = element("activity");
    private static final ResourceLocation TRADE_VALUE = element("trade_value");
    private static final SegmentedTextureProgressBar ACTIVITY_BAR = new SegmentedTextureProgressBar(20, 6, 11, 1);

    void renderBackground(GuiGraphics graphics, int left, int top) {
        UiSkin.drawCargoVersePanel(graphics, left + COUNTDOWN_X, top + COUNTDOWN_Y, COUNTDOWN_W, COUNTDOWN_H);
        UiSkin.drawCargoVersePanel(graphics, left + ACTIVITY_X, top + ACTIVITY_Y, ACTIVITY_W, ACTIVITY_H);
        UiSkin.drawCargoVersePanel(graphics, left + TRADE_VALUE_X, top + TRADE_VALUE_Y, TRADE_VALUE_W, TRADE_VALUE_H);
    }

    void render(GuiGraphics graphics, Font font, TradePointSnapshot snapshot, long remainingTicks,
                int mouseX, int mouseY) {
        renderCountdown(graphics, font, remainingTicks, mouseX, mouseY);
        renderActivity(graphics, font, snapshot.activity(), mouseX, mouseY);
        renderTradeValue(graphics, font, snapshot.currentDayTradeValue(), mouseX, mouseY);
    }

    private static void renderCountdown(GuiGraphics graphics, Font font, long remainingTicks, int mouseX, int mouseY) {
        header(graphics, font, CLOCK, 134, 151, "countdown", COUNTDOWN_X, COUNTDOWN_Y, COUNTDOWN_W);
        int boxX = COUNTDOWN_X + 20, boxY = COUNTDOWN_Y + 37, boxW = COUNTDOWN_W - 40;
        graphics.fill(boxX, boxY, boxX + boxW, boxY + 57, 0xFF261809);
        metric(graphics, font, ClientTerminalClock.formatTicks(remainingTicks), boxX, boxY + 17,
            boxW, 3.0F, mouseX, mouseY);
        centered(graphics, font, label("remaining"), COUNTDOWN_X + COUNTDOWN_W / 2, COUNTDOWN_Y + 99);
    }

    private static void renderActivity(GuiGraphics graphics, Font font, double activity, int mouseX, int mouseY) {
        header(graphics, font, ACTIVITY, 154, 94, "activity", ACTIVITY_X, ACTIVITY_Y, ACTIVITY_W);
        metric(graphics, font, TradePointDisplayValues.activityPercent(activity),
            ACTIVITY_X + 10, ACTIVITY_Y + 30, 48, 2.0F, mouseX, mouseY);
        ACTIVITY_BAR.renderProgress(graphics, ACTIVITY_X + 70, ACTIVITY_Y + 33,
            TradePointDisplayValues.activity(activity));
    }

    private static void renderTradeValue(GuiGraphics graphics, Font font, double value, int mouseX, int mouseY) {
        header(graphics, font, TRADE_VALUE, 139, 133, "trade_value", TRADE_VALUE_X, TRADE_VALUE_Y, TRADE_VALUE_W);
        metric(graphics, font, TradePointDisplayValues.tradeValue(value), TRADE_VALUE_X + 12,
            TRADE_VALUE_Y + 29, TRADE_VALUE_W - 24, 2.0F, mouseX, mouseY);
        centered(graphics, font, label("effective_trade_value"),
            TRADE_VALUE_X + TRADE_VALUE_W / 2, TRADE_VALUE_Y + 48);
    }

    private static void header(GuiGraphics graphics, Font font, ResourceLocation icon, int sourceW, int sourceH,
                               String key, int x, int y, int width) {
        float factor = 18.0F / Math.max(sourceW, sourceH);
        int drawW = Math.round(sourceW * factor), drawH = Math.round(sourceH * factor);
        graphics.blit(icon, x + 10 + (18 - drawW) / 2, y + 10 + (18 - drawH) / 2,
            drawW, drawH, 0.0F, 0.0F, sourceW, sourceH, sourceW, sourceH);
        var lines = font.split(label(key).withStyle(ChatFormatting.BOLD), width - 44);
        for (int index = 0; index < Math.min(2, lines.size()); index++) {
            graphics.drawString(font, lines.get(index), x + 34, y + 14 + index * font.lineHeight, TEXT, false);
        }
    }

    /** Fixed typography, not screen-size-dependent scaling; long values keep their full hover text. */
    private static void metric(GuiGraphics graphics, Font font, String text, int x, int y, int width,
                               float scale, int mouseX, int mouseY) {
        int available = (int) (width / scale);
        boolean truncated = font.width(text) > available;
        String visible = truncated ? font.plainSubstrByWidth(text, Math.max(0, available - font.width("…"))) + "…" : text;
        graphics.pose().pushPose();
        graphics.pose().translate(x + (width - font.width(visible) * scale) / 2.0F, y, 0);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.drawString(font, visible, 0, 0, TEXT, false);
        graphics.pose().popPose();
        if (truncated && mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + font.lineHeight * scale) {
            var screen = Minecraft.getInstance().screen;
            if (screen != null) screen.setTooltipForNextRenderPass(Component.literal(text));
        }
    }

    private static MutableComponent label(String key) {
        return Component.translatable("screen.cargoverse.trade_point.dashboard." + key);
    }

    private static void centered(GuiGraphics graphics, Font font, Component text, int centerX, int y) {
        graphics.drawString(font, text, centerX - font.width(text) / 2, y, TEXT, false);
    }

    private static ResourceLocation element(String name) {
        return ResourceLocation.fromNamespaceAndPath("cargoverse", "textures/gui/elements/" + name + ".png");
    }
}
