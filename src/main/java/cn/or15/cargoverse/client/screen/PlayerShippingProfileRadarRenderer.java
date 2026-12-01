package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.player.PlayerShippingProfileRadarData;
import cn.or15.cargoverse.player.PlayerShippingProfileViewData;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Draws the shipping-style radar chart in the player profile. */
final class PlayerShippingProfileRadarRenderer {
    private static final int CENTER_X = 65;
    private static final int CENTER_Y = 164;
    private static final int RADIUS = 34;
    private static final int AXIS_COLOR = 0x485C462A;
    private static final int VALUE_LINE_COLOR = 0xD670451F;
    private static final int VALUE_POINT_COLOR = 0xFFD0AE7E;
    private static final int LABEL_COLOR = 0xFF70451F;
    private static final float LABEL_SCALE = 0.45F;
    private static final int LABEL_WIDTH = 38;
    private static final String LABEL_KEY =
        "screen.cargoverse.player_shipping_profile.overview.radar.";
    private static final Label[] LABELS = {
        new Label("load_scale", 65, 123),
        new Label("cargo_value", 108, 150),
        new Label("richness", 104, 196),
        new Label("coverage", 25, 196),
        new Label("reliability", 20, 150)
    };

    private PlayerShippingProfileRadarRenderer() {
    }

    static void render(PlayerShippingProfileContent.PageCanvas canvas,
                       PlayerShippingProfileViewData profile) {
        if (!profile.registered()) {
            return;
        }
        GuiGraphics graphics = canvas.graphics();
        for (int axis = 0; axis < 5; axis++) {
            Point edge = point(canvas, axis, RADIUS);
            line(graphics, canvas.screenX(CENTER_X),
                canvas.screenY(CENTER_Y), edge.x(), edge.y(), AXIS_COLOR);
        }
        if (profile.radarData().available()) {
            drawValues(canvas, profile.radarData());
        }
        drawLabels(canvas);
    }

    private static void drawLabels(
        PlayerShippingProfileContent.PageCanvas canvas) {
        for (Label label : LABELS) {
            canvas.drawFittedAtCenter(Component.translatable(LABEL_KEY + label.key()),
                label.centerX(), label.centerY(), LABEL_WIDTH, 7,
                LABEL_SCALE, 0.4F, LABEL_COLOR);
        }
    }

    private static void drawValues(
        PlayerShippingProfileContent.PageCanvas canvas,
        PlayerShippingProfileRadarData data) {
        GuiGraphics graphics = canvas.graphics();
        Point previous = valuePoint(canvas, 4, data);
        for (int axis = 0; axis < 5; axis++) {
            Point current = valuePoint(canvas, axis, data);
            line(graphics, previous.x(), previous.y(), current.x(),
                current.y(), VALUE_LINE_COLOR);
            graphics.fill(current.x() - 1, current.y() - 1,
                current.x() + 2, current.y() + 2, VALUE_POINT_COLOR);
            previous = current;
        }
    }

    private static Point valuePoint(
        PlayerShippingProfileContent.PageCanvas canvas, int axis,
        PlayerShippingProfileRadarData data) {
        return point(canvas, axis,
            (int) Math.round(RADIUS * data.value(axis)));
    }

    private static Point point(PlayerShippingProfileContent.PageCanvas canvas,
                               int axis, int radius) {
        double angle = Math.toRadians(-90.0D + axis * 72.0D);
        return new Point(
            canvas.screenX(CENTER_X
                + (int) Math.round(Math.cos(angle) * radius)),
            canvas.screenY(CENTER_Y
                + (int) Math.round(Math.sin(angle) * radius)));
    }

    private static void line(GuiGraphics graphics, int x0, int y0,
                             int x1, int y1, int color) {
        int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        if (steps == 0) {
            graphics.fill(x0, y0, x0 + 1, y0 + 1, color);
            return;
        }
        for (int step = 0; step <= steps; step++) {
            int x = x0 + (x1 - x0) * step / steps;
            int y = y0 + (y1 - y0) * step / steps;
            graphics.fill(x, y, x + 1, y + 1, color);
        }
    }

    private record Point(int x, int y) {
    }

    private record Label(String key, int centerX, int centerY) {
    }
}
