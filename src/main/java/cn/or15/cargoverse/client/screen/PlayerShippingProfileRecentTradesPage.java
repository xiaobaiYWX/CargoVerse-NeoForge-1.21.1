package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.player.PlayerShippingProfileViewData;
import cn.or15.cargoverse.player.RecentNaturalTrade;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** Recent natural trade points on the map chapter's left page. */
final class PlayerShippingProfileRecentTradesPage {
    private static final int INK = 0xFF70451F;
    private static final String LANG = "screen.cargoverse.player_shipping_profile.recent_trades.";
    private static final int ROW_STEP = 66;
    private static final int SHOW_BUTTON_X = 114;
    private static final int SHOW_BUTTON_Y = 15;
    private static final int SHOW_BUTTON_WIDTH = 12;
    private static final int SHOW_BUTTON_HEIGHT = 10;
    private static final ResourceLocation SHOW_ON_MAP = ResourceLocation.fromNamespaceAndPath(
        CargoVerseMod.MOD_ID, "textures/gui/player_shipping_profile/buttons/show_on_map.png");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy/MM/dd")
        .withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss")
        .withZone(ZoneId.systemDefault());

    private PlayerShippingProfileRecentTradesPage() {
    }

    static void render(PlayerShippingProfileContent.PageCanvas canvas,
                       PlayerShippingProfileViewData profile) {
        var trades = profile.careerStatistics().recentNaturalTrades();
        canvas.drawScaledCenteredAt(Component.translatable(LANG + "title"), 65, 5, 0.7F, INK);
        if (trades.isEmpty()) {
            canvas.drawScaledCenteredAt(Component.translatable(LANG + "empty"), 65, 32, 0.75F, INK);
            return;
        }
        for (int index = 0; index < trades.size(); index++) {
            var trade = trades.get(index);
            int y = index * ROW_STEP;
            Instant completed = Instant.ofEpochMilli(trade.completedAtEpochMillis());
            canvas.drawScaledCenteredAt(Component.literal(DATE.format(completed)), 27, y + 28, 0.7F, INK);
            canvas.drawScaledCenteredAt(Component.literal(TIME.format(completed)), 27, y + 40, 0.7F, INK);
            drawStationName(canvas, trade.stationName(), y + 29);
            var pos = trade.position();
            canvas.drawScaled(Component.literal(pos.getX() + ", " + pos.getY() + ", " + pos.getZ()),
                59, y + 44, 0.55F, INK);
            drawShowButton(canvas, y, isCurrentDimension(trade));
        }
    }

    static boolean isCurrentDimension(RecentNaturalTrade trade) {
        var level = Minecraft.getInstance().level;
        return level != null && level.dimension().location().equals(trade.dimension());
    }

    static void renderTooltip(GuiGraphics graphics, Font font, int bookLeft, int bookTop,
                              int mouseX, int mouseY, PlayerShippingProfileViewData profile) {
        var trades = profile.careerStatistics().recentNaturalTrades();
        int index = showOnMapIndexAt(mouseX, mouseY, bookLeft, bookTop, trades.size());
        if (index < 0) return;
        var trade = trades.get(index);
        Component text = isCurrentDimension(trade) ? Component.translatable(LANG + "show_on_map")
            : Component.translatable(LANG + "different_dimension", trade.dimension().toString());
        graphics.renderTooltip(font, text, mouseX, mouseY);
    }

    static int showOnMapIndexAt(double mouseX, double mouseY,
                                int bookLeft, int bookTop, int tradeCount) {
        int x = PlayerShippingProfileLayout.LEFT_PAGE.screenX(bookLeft, SHOW_BUTTON_X);
        if (mouseX < x || mouseX >= x + SHOW_BUTTON_WIDTH) return -1;
        for (int index = 0; index < Math.min(RecentNaturalTrade.MAX_STATIONS, tradeCount); index++) {
            int y = PlayerShippingProfileLayout.LEFT_PAGE.screenY(bookTop,
                SHOW_BUTTON_Y + index * ROW_STEP);
            if (mouseY >= y && mouseY < y + SHOW_BUTTON_HEIGHT) return index;
        }
        return -1;
    }

    private static void drawShowButton(PlayerShippingProfileContent.PageCanvas canvas,
                                       int y, boolean enabled) {
        var graphics = canvas.graphics();
        graphics.flush();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, enabled ? 1.0F : 0.35F);
        try {
            graphics.blit(SHOW_ON_MAP, canvas.screenX(SHOW_BUTTON_X),
                canvas.screenY(y + SHOW_BUTTON_Y), SHOW_BUTTON_WIDTH, SHOW_BUTTON_HEIGHT,
                0.0F, 0.0F, 14, 12, 14, 12);
            graphics.flush();
        } finally {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
        if (enabled) canvas.buttonFeedback(SHOW_BUTTON_X, y + SHOW_BUTTON_Y, SHOW_BUTTON_WIDTH, SHOW_BUTTON_HEIGHT);
    }

    private static void drawStationName(PlayerShippingProfileContent.PageCanvas canvas,
                                        String name, int y) {
        float scale = 0.73F;
        int width = (int) (66 / scale);
        String suffix = "...";
        String visible = canvas.font().width(name) <= width ? name
            : canvas.font().plainSubstrByWidth(name, width - canvas.font().width(suffix)) + suffix;
        canvas.drawScaled(Component.literal(visible), 59, y, scale, INK);
    }
}
