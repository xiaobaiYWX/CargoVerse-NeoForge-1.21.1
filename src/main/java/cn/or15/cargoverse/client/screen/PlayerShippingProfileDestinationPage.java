package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.trademap.TradeMapClient;
import cn.or15.cargoverse.player.PlayerShippingProfileViewData;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/** Current destination printed below the folded map on the right page. */
final class PlayerShippingProfileDestinationPage {
    private static final int INK = 0xFF70451F;
    private static final String LANG = "screen.cargoverse.player_shipping_profile.destination.";

    private PlayerShippingProfileDestinationPage() {
    }

    static void render(PlayerShippingProfileContent.PageCanvas canvas,
                       PlayerShippingProfileViewData profile) {
        centered(canvas, Component.translatable(LANG + "title"), 65, 122, 48, 0.75F);
        var destination = TradeMapClient.navigationDestination();
        if (destination == null) {
            centered(canvas, Component.translatable(LANG + "none"), 65, 165, 114, 0.6F);
            return;
        }
        TradeMapClient.renderNavigationDestinationIcon(canvas.graphics(), destination,
            canvas.screenX(10), canvas.screenY(143), 38);
        canvas.drawScaledWrapped(destination.name(), 57, 140, 72, 16, 0.8F, INK);
        int coordinatesY = 140 + textHeight(canvas, destination.name(), 72, 16, 0.8F) + 4;
        canvas.drawScaled(Component.translatable(LANG + "coordinates"), 57, coordinatesY, 0.55F, INK);
        var position = destination.position();
        Component coordinates = Component.literal(String.format(Locale.ROOT,
            "x%d y%d z%d", position.getX(), position.getY(), position.getZ()));
        int coordinatesValueY = coordinatesY + 7;
        canvas.drawScaledWrapped(coordinates, 57, coordinatesValueY, 72, 10, 0.5F, INK);
        int distanceY = coordinatesValueY + textHeight(canvas, coordinates, 72, 10, 0.5F) + 3;
        canvas.drawScaled(Component.translatable(LANG + "distance"), 57, distanceY, 0.55F, INK);
        Component distance = Component.literal(String.format(Locale.ROOT, "%,d m",
            Math.round(TradeMapClient.navigationDistance(destination))));
        canvas.drawScaled(distance, 57, distanceY + 7,
            Math.min(0.75F, 72 / (float) Math.max(1, canvas.font().width(distance))), INK);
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
