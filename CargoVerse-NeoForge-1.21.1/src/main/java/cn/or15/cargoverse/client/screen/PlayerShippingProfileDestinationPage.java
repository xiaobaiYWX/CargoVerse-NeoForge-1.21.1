package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.trademap.TradeMapClient;
import cn.or15.cargoverse.client.gui.GuiAtlasRegion;
import cn.or15.cargoverse.client.handbook.HandbookArtwork;
import cn.or15.cargoverse.player.PlayerShippingProfileViewData;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.Font;
import cn.or15.cargoverse.client.gui.GuiButtonFeedback;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/** Current destination printed below the folded map on the right page. */
final class PlayerShippingProfileDestinationPage {
    private static final int INK = 0xFF70451F;
    private static final String LANG = "screen.cargoverse.player_shipping_profile.destination.";
    private static final int BUTTON_Y = 184;
    private static final int BUTTON_SIZE = 14;
    private static final int CLEAR_X = 97, CLEAR_WIDTH = 11, CLEAR_HEIGHT = 13;
    private static final int SHOW_X = 114, SHOW_WIDTH = 14, SHOW_HEIGHT = 12;
    private static final int DETAILS_X = 57;
    private static final int DETAILS_WIDTH = 72;

    enum Action { NONE, CLEAR, SHOW_ON_MAP }

    private PlayerShippingProfileDestinationPage() {
    }

    static void render(PlayerShippingProfileContent.PageCanvas canvas,
                       PlayerShippingProfileViewData profile) {
        canvas.drawFittedAtCenter(Component.translatable(LANG + "title"),
            65, 124, 42, 12, 0.75F, 0.5F, INK);
        var destination = TradeMapClient.navigationDestination();
        drawButton(canvas, HandbookArtwork.DELETE, CLEAR_X, CLEAR_WIDTH, CLEAR_HEIGHT, destination != null);
        drawButton(canvas, HandbookArtwork.SHOW_ON_MAP, SHOW_X, SHOW_WIDTH, SHOW_HEIGHT, destination != null);
        if (destination == null) {
            canvas.drawFitted(Component.translatable(LANG + "none"),
                DETAILS_X, 149, DETAILS_WIDTH, 16, 0.6F, 0.45F, INK);
            return;
        }
        TradeMapClient.renderNavigationDestinationIcon(canvas.graphics(), destination,
            canvas.screenX(10), canvas.screenY(143), 38);
        canvas.drawFitted(destination.name(), DETAILS_X, 139, DETAILS_WIDTH, 14, 0.8F, 0.48F, INK);
        canvas.drawFitted(Component.translatable(LANG + "coordinates"), DETAILS_X, 154,
            DETAILS_WIDTH, 7, 0.55F, 0.42F, INK);
        var position = destination.position();
        Component coordinates = Component.literal(String.format(Locale.ROOT,
            "x%d y%d z%d", position.getX(), position.getY(), position.getZ()));
        canvas.drawFitted(coordinates, DETAILS_X, 161, DETAILS_WIDTH, 8, 0.5F, 0.42F, INK);
        canvas.drawFitted(Component.translatable(LANG + "distance"), DETAILS_X, 170,
            DETAILS_WIDTH, 7, 0.55F, 0.42F, INK);
        Component distance = Component.literal(TradeMapClient.navigationDistanceText(destination));
        canvas.drawFitted(distance, DETAILS_X, 177, DETAILS_WIDTH, 8, 0.75F, 0.42F, INK);
    }

    static Action actionAt(double mouseX, double mouseY, int bookLeft, int bookTop) {
        var page = PlayerShippingProfileLayout.RIGHT_PAGE;
        double x = mouseX - page.screenX(bookLeft, 0);
        double y = mouseY - page.screenY(bookTop, 0);
        if (GuiButtonFeedback.contains(CLEAR_X, buttonTop(CLEAR_HEIGHT), CLEAR_WIDTH, CLEAR_HEIGHT, x, y)) return Action.CLEAR;
        if (GuiButtonFeedback.contains(SHOW_X, buttonTop(SHOW_HEIGHT), SHOW_WIDTH, SHOW_HEIGHT, x, y)) return Action.SHOW_ON_MAP;
        return Action.NONE;
    }

    /** Called only on the folded, stationary chapter so overlays cannot leak tooltips. */
    static void renderTooltip(GuiGraphics graphics, Font font, int bookLeft, int bookTop,
                               int mouseX, int mouseY) {
        Action action = actionAt(mouseX, mouseY, bookLeft, bookTop);
        if (action == Action.NONE) return;
        String key = TradeMapClient.navigationDestination() == null ? "none"
            : action == Action.CLEAR ? "clear" : "show_on_map";
        graphics.renderTooltip(font, Component.translatable(LANG + key), mouseX, mouseY);
    }

    private static int buttonTop(int height) { return BUTTON_Y + BUTTON_SIZE - height; }

    private static void drawButton(PlayerShippingProfileContent.PageCanvas canvas,
                                     GuiAtlasRegion icon, int x,
                                     int width, int height, boolean enabled) {
        var graphics = canvas.graphics();
        graphics.flush();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, enabled ? 1.0F : 0.35F);
        try {
            icon.draw(graphics, HandbookArtwork.ATLAS, canvas.screenX(x), canvas.screenY(buttonTop(height)), width, height);
            graphics.flush();
        } finally {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
        if (enabled) canvas.buttonFeedback(x, buttonTop(height), width, height);
    }
}
