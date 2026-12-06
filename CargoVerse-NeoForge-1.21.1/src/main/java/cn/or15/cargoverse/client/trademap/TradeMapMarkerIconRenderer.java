package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.client.gui.GuiAtlasRegion;
import cn.or15.cargoverse.client.gui.ProsperityArtwork;
import com.mojang.math.Axis;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import static cn.or15.cargoverse.client.trademap.TradeMapMarkerAssets.*;

/** Renders the artwork for each map marker type. */
final class TradeMapMarkerIconRenderer {
    private static final int INK = 0xFF4B3425;
    private static final int PLAYER_FACE_SIZE = 30;
    private static final double FIXED_SCALE_THRESHOLD = 0.4D;
    private static final double ARTWORK_SCALE = 0.5D;

    private TradeMapMarkerIconRenderer() {
    }

    static void drawDestinationIcon(GuiGraphics graphics,
                                    TradeMapNavigationDestination destination,
                                    int x, int y, int size) {
        if (destination.playerTradePoint()) {
            PlayerFaceRenderer.draw(graphics,
                TradeMapPlayerSkinResolver.resolve(destination.ownerId()), x, y, size);
            return;
        }
        var structure = destination.markerIcon();
        var icon = structure != null ? structure.region() : prosperity(destination.prosperityLevel());
        var atlas = structure != null ? MARKER_ATLAS : ProsperityArtwork.ATLAS;
        double factor = size / (double) Math.max(icon.width(), icon.height());
        int width = Math.max(1, (int) Math.round(icon.width() * factor));
        int height = Math.max(1, (int) Math.round(icon.height() * factor));
        icon.draw(graphics, atlas, x + (size - width) / 2, y + (size - height) / 2, width, height);
    }

    static double screenScale(double mapScale) {
        if (mapScale >= FIXED_SCALE_THRESHOLD) return 1.0D;
        return Mth.clamp(mapScale / FIXED_SCALE_THRESHOLD, 0.0D, 1.0D);
    }

    static void drawSource(GuiGraphics graphics, TradeMapViewport viewport,
                           double sourceBlockX, double sourceBlockZ, float headingDegrees) {
        int x = viewport.worldToScreenX(sourceBlockX);
        int y = viewport.worldToScreenZ(sourceBlockZ);
        TradeMapMarkerIcon icon = TradeMapMarkerIcon.PLAYER;
        int[] size = fittedSize(icon, Math.max(1, (int) Math.round(
            22.0D * screenScale(viewport.scale()))));
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 100.0F);
        graphics.pose().mulPose(Axis.ZP.rotationDegrees(headingDegrees));
        graphics.pose().translate(-size[0] / 2.0D, -size[1] / 2.0D, 0);
        icon.region().draw(graphics, MARKER_ATLAS, 0, 0, size[0], size[1]);
        graphics.pose().popPose();
    }

    static void drawTradePoint(GuiGraphics graphics, Font font,
                               TradeMapTradePointMarker marker,
                               int anchorX, int anchorY, double mapScale, boolean destination) {
        Component name = marker.mapName();
        int textWidth = font.width(name);
        int labelWidth = textWidth + TRADE_POINT_TEXT_PADDING * 2;
        GuiAtlasRegion markerIcon = marker.playerTradePoint()
            ? null : prosperity(marker.prosperityLevel());
        int sourceWidth = markerIcon == null
            ? PLAYER_FACE_SIZE : markerIcon.width();
        int sourceHeight = markerIcon == null
            ? PLAYER_FACE_SIZE : markerIcon.height();
        double iconFactor = Math.min(1.0D,
            40.0D / Math.max(sourceWidth, sourceHeight));
        int iconWidth = Math.max(1, (int) Math.round(sourceWidth * iconFactor));
        int iconHeight = Math.max(1,
            (int) Math.round(sourceHeight * iconFactor));
        float markerScale = (float) (ARTWORK_SCALE * screenScale(mapScale));

        graphics.pose().pushPose();
        graphics.pose().translate(anchorX, anchorY, 91.0F);
        graphics.pose().scale(markerScale, markerScale, 1.0F);
        int startX = -TRADE_POINT_ANCHOR_X;
        int startY = -TRADE_POINT_ANCHOR_Y;
        TRADE_POINT_START.draw(graphics, MARKER_ATLAS, startX, startY);
        int labelX = startX + TRADE_POINT_JOIN_X;
        int joinY = startY + TRADE_POINT_JOIN_Y;
        TRADE_POINT_EXTENSION.draw(graphics, MARKER_ATLAS, labelX, joinY, labelWidth, TRADE_POINT_EXTENSION_HEIGHT);
        TRADE_POINT_END.draw(graphics, MARKER_ATLAS, labelX + labelWidth, joinY);
        int iconX = startX + TRADE_POINT_ICON_CENTER_X - iconWidth / 2;
        int iconY = startY + TRADE_POINT_ICON_CENTER_Y - iconHeight / 2;
        if (marker.playerTradePoint()) {
            PlayerFaceRenderer.draw(graphics,
                TradeMapPlayerSkinResolver.resolve(marker.ownerId()),
                iconX, iconY, iconWidth);
        } else {
            markerIcon.draw(graphics, ProsperityArtwork.ATLAS, iconX, iconY, iconWidth, iconHeight);
        }
        int textX = labelX + (labelWidth - textWidth) / 2;
        int textY = joinY + (TRADE_POINT_EXTENSION_HEIGHT - font.lineHeight) / 2;
        graphics.drawString(font, name, textX, textY, INK, false);
        if (destination) drawDestinationBadge(graphics, startX, startY + TRADE_POINT_ICON_CENTER_Y);
        graphics.pose().popPose();
    }

    static void drawStructure(GuiGraphics graphics, Font font,
                              TradeMapStructureMarker marker,
                              int anchorX, int anchorY, double mapScale, boolean destination) {
        Component name = marker.mapName();
        int textWidth = font.width(name);
        int extensionWidth = textWidth + STRUCTURE_TEXT_PADDING * 2;
        TradeMapMarkerIcon icon = marker.icon();
        float markerScale = (float) (ARTWORK_SCALE * screenScale(mapScale));

        graphics.pose().pushPose();
        graphics.pose().translate(anchorX, anchorY, 90.0F);
        graphics.pose().scale(markerScale, markerScale, 1.0F);
        int startX = -STRUCTURE_ANCHOR_X;
        int startY = -STRUCTURE_ANCHOR_Y;
        STRUCTURE_START.draw(graphics, MARKER_ATLAS, startX, startY);
        int barX = startX + STRUCTURE_BAR_X;
        int barY = startY + STRUCTURE_BAR_Y;
        STRUCTURE_EXTENSION.draw(graphics, MARKER_ATLAS, barX, barY, extensionWidth, STRUCTURE_BAR_HEIGHT);
        STRUCTURE_END.draw(graphics, MARKER_ATLAS, barX + extensionWidth, barY);
        int iconX = startX + STRUCTURE_ICON_CENTER_X - icon.width() / 2;
        int iconY = startY + STRUCTURE_ICON_CENTER_Y - icon.height() / 2;
        icon.region().draw(graphics, MARKER_ATLAS, iconX, iconY);
        int textY = barY + (STRUCTURE_BAR_HEIGHT - font.lineHeight) / 2;
        int textX = barX + (extensionWidth - textWidth) / 2;
        graphics.drawString(font, name, textX, textY, INK, false);
        if (destination) drawDestinationBadge(graphics, startX, startY + STRUCTURE_ICON_CENTER_Y);
        graphics.pose().popPose();
    }

    private static int[] fittedSize(TradeMapMarkerIcon icon,
                                    int maximumSize) {
        double factor = Math.min(1.0D, maximumSize
            / (double) Math.max(icon.width(), icon.height()));
        return new int[] {
            Math.max(1, (int) Math.round(icon.width() * factor)),
            Math.max(1, (int) Math.round(icon.height() * factor))
        };
    }

    private static void drawDestinationBadge(GuiGraphics graphics, int markerLeft, int iconCenterY) {
        var layout = navigationBadgeLayout(markerLeft, iconCenterY);
        DESTINATION_BADGE.draw(graphics, MARKER_ATLAS, layout.left(), layout.top());
    }

    private static GuiAtlasRegion prosperity(int level) {
        var region = ProsperityArtwork.level(level);
        return new GuiAtlasRegion(region.u(), region.v(), region.width(), region.height());
    }
}
