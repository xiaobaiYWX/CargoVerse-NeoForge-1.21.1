package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.CargoGoodIcon;
import cn.or15.cargoverse.client.CargoGoodNames;
import cn.or15.cargoverse.client.trademap.TradeMapClient;
import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.player.PlayerShippingProfileViewData;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** The three route cards printed on the map chapter's left page. */
final class PlayerShippingProfileRoutesPage {
    private static final int INK = 0xFF70451F;
    private static final String LANG = "screen.cargoverse.player_shipping_profile.routes.";
    private static final int ROW_STEP = 66;
    private static final int SHOW_BUTTON_X = 114;
    private static final int SHOW_BUTTON_Y = 15;
    private static final int SHOW_BUTTON_WIDTH = 12;
    private static final int SHOW_BUTTON_HEIGHT = 10;
    private static final int DESTINATION_X = 59;
    private static final int DESTINATION_WIDTH = SHOW_BUTTON_X - DESTINATION_X - 3;
    private static final ResourceLocation SHOW_ON_MAP = ResourceLocation.fromNamespaceAndPath(
        CargoVerseMod.MOD_ID, "textures/gui/player_shipping_profile/buttons/show_on_map.png");

    private PlayerShippingProfileRoutesPage() {
    }

    static void render(PlayerShippingProfileContent.PageCanvas canvas,
                       PlayerShippingProfileViewData profile) {
        var routes = TradeMapClient.potentialRoutes(profile.cargoUnits());
        for (int index = 0; index < Math.min(3, routes.size()); index++) {
            int y = index * ROW_STEP;
            centered(canvas, Component.translatable(LANG + "title"),
                65, y + (index == 0 ? 5 : 7), 48, 0.8F);
            var route = routes.get(index);
            drawShowButton(canvas, y, canvas.isMouseOver(SHOW_BUTTON_X,
                y + SHOW_BUTTON_Y, SHOW_BUTTON_WIDTH, SHOW_BUTTON_HEIGHT), route.demandKnown());
            CargoGoodIcon.render(canvas.graphics(), route.cargoGood(),
                canvas.screenX(13), canvas.screenY(y + 17), 28);
            centered(canvas, CargoGoodNames.name(route.cargoGood()),
                28, y + 47, 45, 0.55F);
            centered(canvas, Component.translatable(LANG + "quantity", route.units()),
                28, y + 56, 44, 0.6F);
            if (!route.demandKnown()) {
                centered(canvas, Component.translatable(LANG + "unknown_demand"),
                    93, y + 33, 67, 0.75F);
                continue;
            }
            destinationLabel(canvas, route.destination(), y + 18);
            label(canvas, Component.translatable(LANG + "distance",
                Math.round(route.distance())), 59, y + 27, 67, 0.6F);
            cargoSection(canvas, route.sales(), y + 35);
        }
    }

    /** Draw only while the map is folded, so covered buttons cannot leak tooltips. */
    static void renderTooltip(GuiGraphics graphics, Font font, int bookLeft, int bookTop,
                               int mouseX, int mouseY, PlayerShippingProfileViewData profile) {
        var routes = TradeMapClient.potentialRoutes(profile.cargoUnits());
        int index = showOnMapIndexAt(mouseX, mouseY, bookLeft, bookTop, routes.size());
        if (index < 0) return;
        graphics.renderTooltip(font, Component.translatable(LANG
            + (routes.get(index).demandKnown() ? "show_on_map" : "no_destination")), mouseX, mouseY);
    }

    static int showOnMapIndexAt(double mouseX, double mouseY,
                                int bookLeft, int bookTop, int routeCount) {
        int x = PlayerShippingProfileLayout.LEFT_PAGE.screenX(bookLeft, SHOW_BUTTON_X);
        if (mouseX < x || mouseX >= x + SHOW_BUTTON_WIDTH) return -1;
        for (int index = 0; index < Math.min(3, routeCount); index++) {
            int y = PlayerShippingProfileLayout.LEFT_PAGE.screenY(bookTop,
                SHOW_BUTTON_Y + index * ROW_STEP);
            if (mouseY >= y && mouseY < y + SHOW_BUTTON_HEIGHT) return index;
        }
        return -1;
    }

    private static void drawShowButton(PlayerShippingProfileContent.PageCanvas canvas,
                                       int y, boolean hovered, boolean enabled) {
        var graphics = canvas.graphics();
        graphics.flush();
        float brightness = enabled && hovered ? 1.25F : 1.0F;
        RenderSystem.setShaderColor(brightness, brightness, brightness, enabled ? 1.0F : 0.35F);
        try {
            graphics.blit(SHOW_ON_MAP, canvas.screenX(SHOW_BUTTON_X),
                canvas.screenY(y + SHOW_BUTTON_Y), SHOW_BUTTON_WIDTH, SHOW_BUTTON_HEIGHT,
                0.0F, 0.0F, 14, 12, 14, 12);
            graphics.flush();
        } finally {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    private static void cargoSection(PlayerShippingProfileContent.PageCanvas canvas,
                                     List<String> goods, int y) {
        label(canvas, Component.translatable(LANG + "sales"), 59, y, 65, 0.6F);
        // Seven icons per row, two rows. Reserve the final cell for overflow.
        int shown = Math.min(goods.size(), goods.size() > 14 ? 13 : 14);
        CargoGoodIcon.renderGrid(canvas.graphics(), goods.subList(0, shown),
            canvas.screenX(59), canvas.screenY(y + 7), 65, 8, 1, 1);
        if (goods.size() > shown) {
            label(canvas, Component.literal("+" + (goods.size() - shown)),
                113, y + 18, 14, 0.45F);
        }
    }

    private static void label(PlayerShippingProfileContent.PageCanvas canvas,
                               Component text, int x, int y, int width, float scale) {
        // Keep long names legible by clipping rather than shrinking without limit.
        String value = canvas.font().plainSubstrByWidth(text.getString(),
            (int) (width / scale));
        canvas.drawScaled(Component.literal(value), x, y, scale, INK);
    }

    private static void destinationLabel(PlayerShippingProfileContent.PageCanvas canvas,
                                          Component name, int y) {
        float scale = 0.6F;
        int sourceWidth = (int) Math.floor(DESTINATION_WIDTH / scale);
        String value = name.getString();
        if (canvas.font().width(value) > sourceWidth) {
            String suffix = "...";
            value = canvas.font().plainSubstrByWidth(value,
                Math.max(0, sourceWidth - canvas.font().width(suffix))) + suffix;
        }
        canvas.drawScaled(Component.literal(value), DESTINATION_X, y, scale, INK);
    }

    private static void centered(PlayerShippingProfileContent.PageCanvas canvas,
                                  Component text, int centerX, int y,
                                  int width, float scale) {
        canvas.drawScaledCenteredAt(text, centerX, y,
            Math.min(scale, width / (float) Math.max(1, canvas.font().width(text))), INK);
    }
}
