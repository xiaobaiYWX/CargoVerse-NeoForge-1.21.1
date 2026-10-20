package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.client.gui.ItemCargoIcon;
import cn.or15.cargoverse.client.screen.UiSkin;
import cn.or15.cargoverse.trademap.TradeMapDiscoveryInfo;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Fixed-size transient details panel anchored to one map marker. */
final class TradeMapMarkerInfoPanel {
    static final int WIDTH = 210;
    private static final int PAPER = 0xFFE4D19B;
    private static final int INK = 0xFF4B3425;
    private static final int PADDING = 7;
    private static final int LINE_STEP = 12;
    private static final int ICON_SIZE = 16;
    private static final int ICON_GAP = 2;
    private static final int DETAIL_HEADER_HEIGHT = 38;
    private static final int BUTTON_SIZE = 20;
    private static final int BUTTON_Y = -BUTTON_SIZE - 2;
    private static final ResourceLocation BUTTON =
        ResourceLocation.withDefaultNamespace("widget/button");
    private static final ResourceLocation BUTTON_HOVER =
        ResourceLocation.withDefaultNamespace("widget/button_highlighted");
    private static final ResourceLocation CENTER_ICON =
        ResourceLocation.withDefaultNamespace("hud/crosshair");
    private static final ResourceLocation COMPASS_ICON =
        ResourceLocation.withDefaultNamespace("textures/item/compass_00.png");
    private static final DateTimeFormatter DATE = DateTimeFormatter
        .ofPattern("yyyy/MM/dd").withZone(ZoneId.systemDefault());

    private TradeMapMarkerInfoPanel() {
    }

    static int height(TradeMapSelectableMarker marker) {
        return switch (marker) {
            case TradeMapTradePointMarker point -> height(point);
            case TradeMapStructureMarker ignored -> PADDING * 2 + DETAIL_HEADER_HEIGHT;
            case TradeMapNavigationMarker ignored -> PADDING * 2 + DETAIL_HEADER_HEIGHT;
        };
    }

    static int basicHeight() {
        return PADDING * 2 + LINE_STEP * 3;
    }

    static void renderBasic(GuiGraphics graphics, Font font,
                            TradeMapSelectableMarker marker, int left, int top) {
        drawBackground(graphics, left, top, basicHeight());
        renderDiscoveryRows(graphics, font, marker.discovery(), marker.lastVisitedAt(),
            marker.structureId(), left, top);
    }

    static int height(TradeMapTradePointMarker marker) {
        int contentWidth = WIDTH - PADDING * 2;
        int y = PADDING + DETAIL_HEADER_HEIGHT;
        y += cargoSectionHeight(marker.consumedCargoGoods(), contentWidth);
        y += cargoSectionHeight(marker.outputCargoGoods(), contentWidth);
        return y + PADDING;
    }

    private static void renderLocation(GuiGraphics graphics, Font font,
                       TradeMapSelectableMarker marker, int left, int top) {
        drawBackground(graphics, left, top, height(marker));
        renderTitle(graphics, font, marker.mapName(), left, top);
        var position = marker.position();
        drawFittedText(graphics, font, Component.translatable(
            "screen.cargoverse.trade_map.info.coordinates",
            position.getX(), position.getY(), position.getZ()),
            left + PADDING, top + PADDING + 22, 1.0F);
    }

    static void render(GuiGraphics graphics, Font font,
                       TradeMapSelectableMarker marker, int left, int top) {
        switch (marker) {
            case TradeMapTradePointMarker point -> render(graphics, font, point, left, top);
            case TradeMapStructureMarker structure -> renderLocation(graphics, font, structure, left, top);
            case TradeMapNavigationMarker beacon -> renderLocation(graphics, font, beacon, left, top);
        }
    }

    static void render(GuiGraphics graphics, Font font,
                       TradeMapTradePointMarker marker, int left, int top) {
        int height = height(marker);
        drawBackground(graphics, left, top, height);
        renderTitle(graphics, font, marker.mapName(), left, top);
        Component manufacturer = marker.manufacturerName().isBlank()
                ? Component.translatable("screen.cargoverse.trade_map.info.manufacturer_unknown")
                : marker.manufacturerName().equals("-")
                    ? Component.translatable("screen.cargoverse.trade_map.info.no_manufacturer")
                    : Component.literal(marker.manufacturerName());
        Component ownership = marker.playerTradePoint()
            ? Component.translatable("screen.cargoverse.trade_map.info.player_business")
            : Component.translatable("screen.cargoverse.trade_map.info.manufacturer", manufacturer);
        drawText(graphics, font, ownership,
            left + PADDING, top + PADDING + 22);
        int y = top + PADDING + DETAIL_HEADER_HEIGHT;
        y = renderCargoSection(graphics, font,
            Component.translatable("screen.cargoverse.trade_map.info.consumed_cargo"),
            marker.consumedCargoGoods(), left, y);
        renderCargoSection(graphics, font,
            Component.translatable("screen.cargoverse.trade_map.info.output_cargo"),
            marker.outputCargoGoods(), left, y);
    }

    enum Action {
        NAVIGATION(0, "navigation"),
        CENTER(WIDTH - BUTTON_SIZE * 2 - 2, "center"),
        CLOSE(WIDTH - BUTTON_SIZE, "close");

        final int x;
        final String tooltipKey;

        Action(int x, String tooltip) {
            this.x = x;
            this.tooltipKey = "screen.cargoverse.trade_map.info." + tooltip;
        }
    }

    static Action actionAt(double mouseX, double mouseY) {
        if (mouseY < BUTTON_Y || mouseY >= BUTTON_Y + BUTTON_SIZE) return null;
        for (Action action : Action.values()) {
            if (mouseX >= action.x && mouseX < action.x + BUTTON_SIZE) return action;
        }
        return null;
    }

    static void renderActions(GuiGraphics graphics, Font font,
                              double mouseX, double mouseY) {
        Action hovered = actionAt(mouseX, mouseY);
        for (Action action : Action.values()) {
            graphics.blitSprite(hovered == action ? BUTTON_HOVER : BUTTON,
                action.x, BUTTON_Y, BUTTON_SIZE, BUTTON_SIZE);
        }
        graphics.blit(COMPASS_ICON, Action.NAVIGATION.x + 2, BUTTON_Y + 2,
            0.0F, 0.0F, 16, 16, 16, 16);
        graphics.blitSprite(CENTER_ICON, Action.CENTER.x + 2, BUTTON_Y + 2, 16, 16);
        graphics.drawCenteredString(font, "×", Action.CLOSE.x + BUTTON_SIZE / 2,
            BUTTON_Y + (BUTTON_SIZE - font.lineHeight) / 2, 0xFFFFFFFF);
        if (hovered != null) {
            Component tooltip = Component.translatable(hovered.tooltipKey);
            int textWidth = font.width(tooltip);
            int x = Math.max(2, Math.min(hovered.x, WIDTH - textWidth - 2));
            int y = BUTTON_Y - font.lineHeight - 5;
            graphics.fill(x - 2, y - 2, x + textWidth + 2,
                y + font.lineHeight + 2, 0xEE1B1611);
            graphics.drawString(font, tooltip, x, y, 0xFFFFFFFF, false);
        }
    }

    private static void drawBackground(GuiGraphics graphics, int left, int top,
                                       int height) {
        UiSkin.drawCargoVersePanel(graphics, left, top, WIDTH, height);
        int border = UiSkin.CAROVERSE_PANEL_BORDER;
        graphics.fill(left + border, top + border, left + WIDTH - border,
            top + height - border, PAPER);
    }

    private static int renderDiscoveryRows(GuiGraphics graphics, Font font,
                                           TradeMapDiscoveryInfo discovery,
                                           long lastVisitedAt,
                                           ResourceLocation structureId,
                                           int left, int top) {
        int x = left + PADDING;
        int y = top + PADDING;
        drawText(graphics, font, Component.translatable(
            "screen.cargoverse.trade_map.info.first_discovered",
            discovery.playerName().isBlank() ? "-" : discovery.playerName(),
            formatDate(discovery.discoveredAt())), x, y);
        y += LINE_STEP;
        drawText(graphics, font, Component.translatable(
            "screen.cargoverse.trade_map.info.last_visited",
            formatDate(lastVisitedAt)), x, y);
        y += LINE_STEP;
        drawText(graphics, font, Component.translatable(
            "screen.cargoverse.trade_map.info.owner_mod",
            ownerModName(structureId)), x, y);
        return y + LINE_STEP;
    }

    private static int renderCargoSection(GuiGraphics graphics, Font font,
                                          Component label, List<String> cargoGoods,
                                          int left, int y) {
        int x = left + PADDING;
        drawText(graphics, font, label, x, y);
        if (cargoGoods.isEmpty()) {
            graphics.drawString(font,
                Component.translatable("screen.cargoverse.trade_map.info.none"),
                x + font.width(label) + 4, y, INK, false);
            return y + LINE_STEP;
        }

        int contentWidth = WIDTH - PADDING * 2;
        int perRow = Math.max(1, (contentWidth + ICON_GAP)
            / (ICON_SIZE + ICON_GAP));
        int iconY = y + 10;
        ItemCargoIcon.renderGrid(graphics, cargoGoods, x, iconY, contentWidth, ICON_SIZE, ICON_GAP, ICON_GAP);
        int rows = (cargoGoods.size() + perRow - 1) / perRow;
        return iconY + rows * (ICON_SIZE + ICON_GAP) + 2;
    }

    private static int cargoSectionHeight(List<String> cargoGoods,
                                          int contentWidth) {
        if (cargoGoods.isEmpty()) return LINE_STEP;
        int perRow = Math.max(1, (contentWidth + ICON_GAP)
            / (ICON_SIZE + ICON_GAP));
        int rows = (cargoGoods.size() + perRow - 1) / perRow;
        return 10 + rows * (ICON_SIZE + ICON_GAP) + 2;
    }

    private static void drawText(GuiGraphics graphics, Font font,
                                 Component text, int x, int y) {
        String clipped = font.plainSubstrByWidth(text.getString(),
            WIDTH - PADDING * 2);
        graphics.drawString(font, clipped, x, y, INK, false);
    }

    private static void renderTitle(GuiGraphics graphics, Font font,
                                    Component name, int left, int top) {
        drawFittedText(graphics, font, name, left + PADDING, top + PADDING, 1.35F);
    }

    private static void drawFittedText(GuiGraphics graphics, Font font,
                                      Component text, int x, int y, float maximumScale) {
        float scale = Math.min(maximumScale,
            (WIDTH - PADDING * 2) / (float) Math.max(1, font.width(text)));
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.drawString(font, text, 0, 0, INK, false);
        graphics.pose().popPose();
    }

    private static String formatDate(long epochMillis) {
        if (epochMillis <= 0L) return "-";
        return DATE.format(Instant.ofEpochMilli(Math.max(0L, epochMillis)));
    }

    private static String ownerModName(ResourceLocation structureId) {
        if (structureId == null) return "-";
        String namespace = structureId.getNamespace();
        if ("minecraft".equals(namespace)) return "Minecraft";
        return ModList.get().getModContainerById(namespace)
            .map(container -> container.getModInfo().getDisplayName())
            .orElse(namespace);
    }
}
