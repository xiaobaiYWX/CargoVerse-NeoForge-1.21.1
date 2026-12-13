package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.client.gui.GuiButtonFeedback;
import cn.or15.cargoverse.client.gui.GuiTextLayout;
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

import static cn.or15.cargoverse.client.gui.GuiTextLayout.Alignment.*;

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
    private static final int ICON_STEP = ICON_SIZE + ICON_GAP;
    private static final int CONTENT_WIDTH = WIDTH - PADDING * 2;
    private static final int ICON_COLUMNS = (CONTENT_WIDTH + ICON_GAP) / ICON_STEP;
    private static final int ICON_TOP_OFFSET = 10;
    private static final int CARGO_START_Y = PADDING + DETAIL_HEADER_HEIGHT;
    private static final int BUTTON_SIZE = 20;
    private static final int BUTTON_Y = -BUTTON_SIZE - 2;
    private static final ResourceLocation BUTTON =
        ResourceLocation.withDefaultNamespace("widget/button");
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
        return CARGO_START_Y + cargoSectionHeight(marker.consumedCargoGoods())
            + cargoSectionHeight(marker.outputCargoGoods()) + PADDING;
    }

    private static void renderLocation(GuiGraphics graphics, Font font,
                       TradeMapSelectableMarker marker, int left, int top) {
        drawBackground(graphics, left, top, height(marker));
        renderTitle(graphics, font, marker.mapName(), left, top);
        var position = marker.position();
        drawFittedText(graphics, font, Component.translatable(
            "screen.cargoverse.trade_map.info.coordinates",
            position.getX(), position.getY(), position.getZ()),
            left + PADDING, top + PADDING + 22, 14, 1.0F);
    }

    static void render(GuiGraphics graphics, Font font,
                       TradeMapSelectableMarker marker, int left, int top) {
        switch (marker) {
            case TradeMapTradePointMarker point -> render(graphics, font, point, left, top);
            case TradeMapStructureMarker structure -> renderLocation(graphics, font, structure, left, top);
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
        int y = top + CARGO_START_Y;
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
            graphics.blitSprite(BUTTON,
                action.x, BUTTON_Y, BUTTON_SIZE, BUTTON_SIZE);
        }
        graphics.blit(COMPASS_ICON, Action.NAVIGATION.x + 2, BUTTON_Y + 2,
            0.0F, 0.0F, 16, 16, 16, 16);
        graphics.blitSprite(CENTER_ICON, Action.CENTER.x + 2, BUTTON_Y + 2, 16, 16);
        GuiTextLayout.drawFitted(graphics, font, Component.literal("×"), Action.CLOSE.x, BUTTON_Y,
            BUTTON_SIZE, BUTTON_SIZE, 1.0F, 1.0F, CENTER, 0xFFFFFFFF);
        if (hovered != null) {
            GuiButtonFeedback.draw(graphics, hovered.x, BUTTON_Y, BUTTON_SIZE, BUTTON_SIZE, true);
            Component tooltip = Component.translatable(hovered.tooltipKey);
            var text = GuiTextLayout.fit(font.getSplitter(), font.lineHeight, tooltip, WIDTH - 8, 24, 1.0F, 0.8F);
            int textWidth = text.width(font.getSplitter());
            int textHeight = text.height(font.lineHeight);
            int x = Math.max(2, Math.min(hovered.x, WIDTH - textWidth - 2));
            int y = BUTTON_Y - textHeight - 5;
            graphics.fill(x - 2, y - 2, x + textWidth + 2,
                y + textHeight + 2, 0xEE1B1611);
            text.draw(graphics, font, x, y, textWidth, textHeight, TOP_LEFT, 0xFFFFFFFF);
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
        if (cargoGoods.isEmpty()) {
            drawText(graphics, font, label.copy().append(" ")
                .append(Component.translatable("screen.cargoverse.trade_map.info.none")), x, y);
            return y + LINE_STEP;
        }
        drawText(graphics, font, label, x, y);

        ItemCargoIcon.renderGrid(graphics, cargoGoods, x, y + ICON_TOP_OFFSET,
            CONTENT_WIDTH, ICON_SIZE, ICON_GAP, ICON_GAP);
        return y + cargoSectionHeight(cargoGoods);
    }

    static String hoveredCargo(TradeMapTradePointMarker marker, double x, double y) {
        var consumed = marker.consumedCargoGoods();
        int outputY = CARGO_START_Y + cargoSectionHeight(consumed);
        return y < outputY ? cargoAt(consumed, x, y, CARGO_START_Y)
            : cargoAt(marker.outputCargoGoods(), x, y, outputY);
    }

    private static String cargoAt(List<String> goods, double x, double y, int sectionY) {
        double gridX = x - PADDING;
        double gridY = y - sectionY - ICON_TOP_OFFSET;
        if (gridX < 0 || gridX >= CONTENT_WIDTH || gridY < 0
            || gridX % ICON_STEP >= ICON_SIZE || gridY % ICON_STEP >= ICON_SIZE) return null;
        int column = (int) (gridX / ICON_STEP);
        if (column >= ICON_COLUMNS) return null;
        int index = (int) (gridY / ICON_STEP) * ICON_COLUMNS + column;
        return index < goods.size() ? goods.get(index) : null;
    }

    private static int cargoSectionHeight(List<String> cargoGoods) {
        if (cargoGoods.isEmpty()) return LINE_STEP;
        int rows = (cargoGoods.size() + ICON_COLUMNS - 1) / ICON_COLUMNS;
        return ICON_TOP_OFFSET + rows * ICON_STEP + 2;
    }

    private static void drawText(GuiGraphics graphics, Font font,
                                 Component text, int x, int y) {
        drawFittedText(graphics, font, text, x, y, 10, 1.0F);
    }

    private static void renderTitle(GuiGraphics graphics, Font font,
                                    Component name, int left, int top) {
        drawFittedText(graphics, font, name, left + PADDING, top + PADDING, 21, 1.35F);
    }

    private static void drawFittedText(GuiGraphics graphics, Font font,
                                      Component text, int x, int y, int height, float maximumScale) {
        GuiTextLayout.drawFitted(graphics, font, text, x, y, WIDTH - PADDING * 2,
            height, maximumScale, 0.7F, CENTER_LEFT, INK);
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
