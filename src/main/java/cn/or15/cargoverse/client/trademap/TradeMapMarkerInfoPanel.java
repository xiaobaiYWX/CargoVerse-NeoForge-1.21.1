package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.client.screen.TradePointCargoIconRenderer;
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
    private static final DateTimeFormatter DATE = DateTimeFormatter
        .ofPattern("yyyy/MM/dd").withZone(ZoneId.systemDefault());

    private TradeMapMarkerInfoPanel() {
    }

    static int height(TradeMapStructureMarker marker) {
        return PADDING * 2 + LINE_STEP * 3;
    }

    static int height(TradeMapTradePointMarker marker) {
        int contentWidth = WIDTH - PADDING * 2;
        int y = PADDING + LINE_STEP * 3;
        y += cargoSectionHeight(marker.consumedCargoTypes(), contentWidth);
        y += cargoSectionHeight(marker.outputCargoTypes(), contentWidth);
        return y + PADDING;
    }

    static void render(GuiGraphics graphics, Font font,
                       TradeMapStructureMarker marker, int left, int top) {
        int height = height(marker);
        drawBackground(graphics, left, top, height);
        renderDiscoveryRows(graphics, font, marker.discovery(), marker.lastVisitedAt(),
            marker.structureId(), left, top);
    }

    static void render(GuiGraphics graphics, Font font,
                       TradeMapTradePointMarker marker, int left, int top) {
        int height = height(marker);
        drawBackground(graphics, left, top, height);
        int y = renderDiscoveryRows(graphics, font, marker.discovery(), marker.lastVisitedAt(),
            marker.structureId(), left, top);
        y = renderCargoSection(graphics, font,
            Component.translatable("screen.cargoverse.trade_map.info.consumed_cargo"),
            marker.consumedCargoTypes(), marker.catalogKnown(), left, y);
        renderCargoSection(graphics, font,
            Component.translatable("screen.cargoverse.trade_map.info.output_cargo"),
            marker.outputCargoTypes(), marker.catalogKnown(), left, y);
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
                                          Component label, List<String> cargoTypes,
                                          boolean catalogKnown, int left, int y) {
        int x = left + PADDING;
        drawText(graphics, font, label, x, y);
        if (!catalogKnown) {
            graphics.drawString(font,
                Component.translatable("screen.cargoverse.trade_map.info.unrecorded"),
                x + font.width(label) + 4, y, INK, false);
            return y + LINE_STEP;
        }
        if (cargoTypes.isEmpty()) {
            graphics.drawString(font,
                Component.translatable("screen.cargoverse.trade_map.info.none"),
                x + font.width(label) + 4, y, INK, false);
            return y + LINE_STEP;
        }

        int contentWidth = WIDTH - PADDING * 2;
        int perRow = Math.max(1, (contentWidth + ICON_GAP)
            / (ICON_SIZE + ICON_GAP));
        int iconY = y + 10;
        for (int index = 0; index < cargoTypes.size(); index++) {
            int column = index % perRow;
            int row = index / perRow;
            TradePointCargoIconRenderer.render(graphics, cargoTypes.get(index),
                x + column * (ICON_SIZE + ICON_GAP),
                iconY + row * (ICON_SIZE + ICON_GAP), ICON_SIZE);
        }
        int rows = (cargoTypes.size() + perRow - 1) / perRow;
        return iconY + rows * (ICON_SIZE + ICON_GAP) + 2;
    }

    private static int cargoSectionHeight(List<String> cargoTypes,
                                          int contentWidth) {
        if (cargoTypes.isEmpty()) return LINE_STEP;
        int perRow = Math.max(1, (contentWidth + ICON_GAP)
            / (ICON_SIZE + ICON_GAP));
        int rows = (cargoTypes.size() + perRow - 1) / perRow;
        return 10 + rows * (ICON_SIZE + ICON_GAP) + 2;
    }

    private static void drawText(GuiGraphics graphics, Font font,
                                 Component text, int x, int y) {
        String clipped = font.plainSubstrByWidth(text.getString(),
            WIDTH - PADDING * 2);
        graphics.drawString(font, clipped, x, y, INK, false);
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
