package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.trademap.TradeMapClient;
import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.player.PlayerShippingProfileViewData;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.Font;
import cn.or15.cargoverse.client.gui.GuiButtonFeedback;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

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
    private static final ResourceLocation CLEAR_ICON = ResourceLocation.fromNamespaceAndPath(
        CargoVerseMod.MOD_ID, "textures/gui/player_shipping_profile/delete_button.png");
    private static final ResourceLocation SHOW_ICON = ResourceLocation.fromNamespaceAndPath(
        CargoVerseMod.MOD_ID, "textures/gui/player_shipping_profile/buttons/show_on_map.png");

    enum Action { NONE, CLEAR, SHOW_ON_MAP }

    private PlayerShippingProfileDestinationPage() {
    }

    static void render(PlayerShippingProfileContent.PageCanvas canvas,
                       PlayerShippingProfileViewData profile) {
        centered(canvas, Component.translatable(LANG + "title"), 65, 122, 48, 0.75F);
        var destination = TradeMapClient.navigationDestination();
        drawButton(canvas, CLEAR_ICON, CLEAR_X, 21, 25, CLEAR_WIDTH, CLEAR_HEIGHT, destination != null);
        drawButton(canvas, SHOW_ICON, SHOW_X, 14, 12, SHOW_WIDTH, SHOW_HEIGHT, destination != null);
        if (destination == null) {
            centered(canvas, Component.translatable(LANG + "none"), 65, 165, 114, 0.6F);
            return;
        }
        TradeMapClient.renderNavigationDestinationIcon(canvas.graphics(), destination,
            canvas.screenX(10), canvas.screenY(143), 38);
        canvas.drawScaledWrapped(destination.name(), DETAILS_X, 140, DETAILS_WIDTH, 16, 0.8F, INK);
        int coordinatesY = 140 + textHeight(canvas, destination.name(), DETAILS_WIDTH, 16, 0.8F) + 4;
        canvas.drawScaled(Component.translatable(LANG + "coordinates"), DETAILS_X, coordinatesY, 0.55F, INK);
        var position = destination.position();
        Component coordinates = Component.literal(String.format(Locale.ROOT,
            "x%d y%d z%d", position.getX(), position.getY(), position.getZ()));
        int coordinatesValueY = coordinatesY + 7;
        canvas.drawScaledWrapped(coordinates, DETAILS_X, coordinatesValueY, DETAILS_WIDTH, 10, 0.5F, INK);
        int distanceY = coordinatesValueY + textHeight(canvas, coordinates, DETAILS_WIDTH, 10, 0.5F) + 3;
        canvas.drawScaled(Component.translatable(LANG + "distance"), DETAILS_X, distanceY, 0.55F, INK);
        Component distance = Component.literal(String.format(Locale.ROOT, "%,d m",
            Math.round(TradeMapClient.navigationDistance(destination))));
        // Long names/coordinates can push this row into the footer: reserve the action buttons.
        int distanceWidth = distanceY + 14 > BUTTON_Y ? CLEAR_X - DETAILS_X - 4 : DETAILS_WIDTH;
        canvas.drawScaled(distance, DETAILS_X, distanceY + 7,
            Math.min(0.75F, distanceWidth
                / (float) Math.max(1, canvas.font().width(distance))), INK);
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
                                     ResourceLocation icon, int x, int sourceWidth, int sourceHeight,
                                     int width, int height, boolean enabled) {
        var graphics = canvas.graphics();
        graphics.flush();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, enabled ? 1.0F : 0.35F);
        try {
            graphics.blit(icon, canvas.screenX(x),
                canvas.screenY(buttonTop(height)), width, height,
                0.0F, 0.0F, sourceWidth, sourceHeight, sourceWidth, sourceHeight);
            graphics.flush();
        } finally {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
        if (enabled) canvas.buttonFeedback(x, buttonTop(height), width, height);
    }

    private static int textHeight(PlayerShippingProfileContent.PageCanvas canvas,
                                   Component text, int width, int height, float scale) {
        int sourceWidth = Math.max(1, (int) Math.floor(width / scale));
        float lineStep = (canvas.font().lineHeight + 1) * scale;
        int maximumLines = Math.max(1, (int) Math.floor(height / lineStep));
        int lines = Math.min(canvas.font().split(text, sourceWidth).size(), maximumLines);
        return (int) Math.ceil(lines * lineStep);
    }

    private static void centered(PlayerShippingProfileContent.PageCanvas canvas,
                                  Component text, int centerX, int y,
                                  int width, float scale) {
        canvas.drawScaledCenteredAt(text, centerX, y,
            Math.min(scale, width / (float) Math.max(1, canvas.font().width(text))), INK);
    }
}
