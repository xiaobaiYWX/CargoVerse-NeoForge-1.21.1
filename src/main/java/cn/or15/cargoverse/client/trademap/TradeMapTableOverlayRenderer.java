package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.trademap.marker.TradeMapMarkerIconSets;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import static cn.or15.cargoverse.client.trademap.TradeMapMarkerAssets.*;

/** Dynamic structure, trade-point and chart-origin layers for an in-world table. */
final class TradeMapTableOverlayRenderer {
    private static final double STRUCTURE_MARKER_SIZE = 0.32D;
    private static final double LOCATION_MARKER_SIZE = 0.36D;
    private static final int PLAYER_FACE_SIZE = 30;
    private static final double TRADE_MARKER_PIXEL_SIZE = 1.0D / 128.0D;
    /** Lets a label whose anchor is just outside the chart remain partly visible. */
    private static final double LABEL_EDGE_MARGIN = 0.20D;

    private final Font font;

    TradeMapTableOverlayRenderer(Font font) {
        this.font = font;
    }

    void render(PoseStack poseStack, MultiBufferSource buffers,
                TradeMapTableSurface surface, TradeMapClientController controller,
                int light, int overlay, double mapMinX, double mapMinZ,
                double worldSpan, Vec3 worldCenter) {
        double queryMargin = worldSpan * LABEL_EDGE_MARGIN;
        TradeMapVisibleMarkers visible = controller.markersInside(
            mapMinX - queryMargin, mapMinZ - queryMargin,
            mapMinX + worldSpan + queryMargin,
            mapMinZ + worldSpan + queryMargin);
        drawStructureMarkers(poseStack, buffers, surface, visible,
            light, overlay, mapMinX, mapMinZ, worldSpan);
        drawTradePointMarkers(poseStack, buffers, surface, visible,
            light, overlay, mapMinX, mapMinZ, worldSpan);
        drawNavigationMarkers(poseStack, buffers, surface, visible,
            light, overlay, mapMinX, mapMinZ, worldSpan);
        TradeMapMarkerIconSets.IconSet locationIcon = TradeMapMarkerIconSets.get(
            TradeMapMarkerIconSets.PLAYER);
        drawIcon(poseStack, buffers, surface, light, overlay,
            locationIcon.texture(), locationIcon.width(), locationIcon.height(),
            normalized(worldCenter.x, mapMinX, worldSpan),
            normalized(worldCenter.z, mapMinZ, worldSpan),
            LOCATION_MARKER_SIZE, TradeMapTableSurface.LAYER_OFFSET * 5.0D);
    }

    private static void drawStructureMarkers(PoseStack poseStack,
                                             MultiBufferSource buffers,
                                             TradeMapTableSurface surface,
                                             TradeMapVisibleMarkers visible,
                                             int light, int overlay,
                                             double mapMinX, double mapMinZ,
                                             double worldSpan) {
        for (TradeMapStructureMarker marker : visible.structures()) {
            double edgeMargin = STRUCTURE_MARKER_SIZE * 0.5D
                / surface.drawableSize();
            if (!insideMapBounds(marker.position().getX(), marker.position().getZ(),
                mapMinX, mapMinZ, worldSpan, edgeMargin)) continue;
            TradeMapMarkerIconSets.IconSet icon = TradeMapMarkerIconSets.get(
                marker.iconSet());
            drawIcon(poseStack, buffers, surface, light, overlay, icon.texture(),
                icon.width(), icon.height(),
                normalized(marker.position().getX(), mapMinX, worldSpan),
                normalized(marker.position().getZ(), mapMinZ, worldSpan),
                STRUCTURE_MARKER_SIZE, TradeMapTableSurface.LAYER_OFFSET);
        }
    }

    private void drawTradePointMarkers(PoseStack poseStack,
                                       MultiBufferSource buffers,
                                       TradeMapTableSurface surface,
                                       TradeMapVisibleMarkers visible,
                                       int light, int overlay,
                                       double mapMinX, double mapMinZ,
                                       double worldSpan) {
        for (TradeMapTradePointMarker marker : visible.tradePoints()) {
            if (!insideMapBounds(marker.position().getX(), marker.position().getZ(),
                mapMinX, mapMinZ, worldSpan, LABEL_EDGE_MARGIN)) continue;
            drawTradePointMarker(poseStack, buffers, surface, light, overlay,
                marker, normalized(marker.position().getX(), mapMinX, worldSpan),
                normalized(marker.position().getZ(), mapMinZ, worldSpan));
        }
    }

    private void drawTradePointMarker(PoseStack poseStack,
                                      MultiBufferSource buffers,
                                      TradeMapTableSurface surface,
                                      int light, int overlay,
                                      TradeMapTradePointMarker marker,
                                      double markerX, double markerY) {
        Component name = marker.mapName();
        int textWidth = this.font.width(name);
        int labelWidth = textWidth + TRADE_POINT_TEXT_PADDING * 2;
        int startX = -TRADE_POINT_ANCHOR_X;
        int startY = -TRADE_POINT_ANCHOR_Y;
        int labelX = startX + TRADE_POINT_START_WIDTH;
        int labelY = startY + TRADE_POINT_JOIN_Y;
        double backgroundOffset = TradeMapTableSurface.LAYER_OFFSET * 2.0D;
        drawMarkerPart(poseStack, buffers, surface, light, overlay,
            TRADE_POINT_START, markerX, markerY, startX, startY,
            TRADE_POINT_START_WIDTH, TRADE_POINT_START_HEIGHT,
            backgroundOffset);
        drawMarkerPart(poseStack, buffers, surface, light, overlay,
            TRADE_POINT_EXTENSION, markerX, markerY, labelX, labelY,
            labelWidth, TRADE_POINT_EXTENSION_HEIGHT, backgroundOffset);
        drawMarkerPart(poseStack, buffers, surface, light, overlay,
            TRADE_POINT_END, markerX, markerY, labelX + labelWidth, labelY,
            TRADE_POINT_END_WIDTH, TRADE_POINT_END_HEIGHT, backgroundOffset);

        ProsperityIcon icon = marker.playerTradePoint()
            ? null : prosperity(marker.prosperityLevel());
        double iconFactor = icon == null ? 1.0D : Math.min(1.0D, 40.0D
            / Math.max(icon.width(), icon.height()));
        int iconWidth = icon == null ? PLAYER_FACE_SIZE
            : Math.max(1, (int) Math.round(icon.width() * iconFactor));
        int iconHeight = icon == null ? PLAYER_FACE_SIZE
            : Math.max(1, (int) Math.round(icon.height() * iconFactor));
        int iconX = startX + TRADE_POINT_ICON_CENTER_X - iconWidth / 2;
        int iconY = startY + TRADE_POINT_ICON_CENTER_Y - iconHeight / 2;
        if (marker.playerTradePoint()) {
            PlayerSkin skin = TradeMapPlayerSkinResolver.resolve(
                marker.ownerId());
            drawPlayerFace(poseStack, buffers, surface, light, overlay,
                skin.texture(), markerX, markerY, iconX, iconY,
                iconWidth, iconHeight);
        } else {
            drawMarkerPart(poseStack, buffers, surface, light, overlay,
                icon.texture(), markerX, markerY, iconX, iconY,
                iconWidth, iconHeight,
                TradeMapTableSurface.LAYER_OFFSET * 3.0D);
        }

        int textX = labelX + (labelWidth - textWidth) / 2;
        int textY = labelY
            + (TRADE_POINT_EXTENSION_HEIGHT - this.font.lineHeight) / 2;
        drawMarkerText(poseStack, buffers, surface, name, light,
            markerX, markerY, textX, textY, textWidth);
    }

    private void drawNavigationMarkers(PoseStack poseStack,
                                       MultiBufferSource buffers,
                                       TradeMapTableSurface surface,
                                       TradeMapVisibleMarkers visible,
                                       int light, int overlay,
                                       double mapMinX, double mapMinZ,
                                       double worldSpan) {
        for (TradeMapNavigationMarker marker : visible.navigation()) {
            if (!insideMapBounds(marker.position().getX(), marker.position().getZ(),
                mapMinX, mapMinZ, worldSpan, LABEL_EDGE_MARGIN)) continue;
            drawNavigationMarker(poseStack, buffers, surface, light, overlay,
                marker, normalized(marker.position().getX(), mapMinX, worldSpan),
                normalized(marker.position().getZ(), mapMinZ, worldSpan));
        }
    }

    private void drawNavigationMarker(PoseStack poseStack,
                                      MultiBufferSource buffers,
                                      TradeMapTableSurface surface,
                                      int light, int overlay,
                                      TradeMapNavigationMarker marker,
                                      double markerX, double markerY) {
        Component name = marker.mapName();
        int textWidth = this.font.width(name);
        TradeMapMarkerAssets.NavigationLabelLayout layout =
            navigationLabelLayout(textWidth);
        int startX = -NAVIGATION_ANCHOR_X;
        int startY = -NAVIGATION_ANCHOR_Y;
        int leftExtensionX = startX - layout.leftExtensionWidth();
        int leftEndX = leftExtensionX - NAVIGATION_END_WIDTH;
        int rightExtensionX = startX + NAVIGATION_START_WIDTH;
        int rightEndX = rightExtensionX + layout.rightExtensionWidth();
        double backgroundOffset = TradeMapTableSurface.LAYER_OFFSET * 2.0D;
        drawMarkerPart(poseStack, buffers, surface, light, overlay,
            NAVIGATION_END, markerX, markerY, leftEndX, startY,
            NAVIGATION_END_WIDTH, NAVIGATION_BAR_HEIGHT, backgroundOffset);
        drawMarkerPart(poseStack, buffers, surface, light, overlay,
            NAVIGATION_EXTENSION, markerX, markerY, leftExtensionX, startY,
            layout.leftExtensionWidth(), NAVIGATION_BAR_HEIGHT,
            backgroundOffset);
        drawMarkerPart(poseStack, buffers, surface, light, overlay,
            NAVIGATION_START, markerX, markerY, startX, startY,
            NAVIGATION_START_WIDTH, NAVIGATION_START_HEIGHT,
            backgroundOffset);
        drawMarkerPart(poseStack, buffers, surface, light, overlay,
            NAVIGATION_EXTENSION, markerX, markerY, rightExtensionX,
            startY, layout.rightExtensionWidth(), NAVIGATION_BAR_HEIGHT,
            backgroundOffset);
        drawMarkerPart(poseStack, buffers, surface, light, overlay,
            NAVIGATION_END_RIGHT, markerX, markerY, rightEndX, startY,
            NAVIGATION_END_WIDTH, NAVIGATION_BAR_HEIGHT, backgroundOffset);
        int textX = leftExtensionX
            + (layout.contentWidth() - textWidth) / 2;
        int textY = startY
            + (NAVIGATION_BAR_HEIGHT - this.font.lineHeight) / 2;
        drawMarkerText(poseStack, buffers, surface, name, light,
            markerX, markerY, textX, textY, textWidth);
    }

    private static void drawMarkerPart(PoseStack poseStack,
                                       MultiBufferSource buffers,
                                       TradeMapTableSurface surface,
                                       int light, int overlay,
                                       ResourceLocation texture,
                                       double markerX, double markerY,
                                       int pixelX, int pixelY,
                                       int pixelWidth, int pixelHeight,
                                       double outward) {
        double x0 = markerX
            + pixelX * TRADE_MARKER_PIXEL_SIZE / surface.drawableSize();
        double y0 = markerY
            + pixelY * TRADE_MARKER_PIXEL_SIZE / surface.drawableSize();
        double x1 = x0
            + pixelWidth * TRADE_MARKER_PIXEL_SIZE / surface.drawableSize();
        double y1 = y0
            + pixelHeight * TRADE_MARKER_PIXEL_SIZE / surface.drawableSize();
        drawTextureRect(poseStack, buffers, surface, light, overlay, texture,
            x0, y0, x1, y1, outward);
    }

    private static void drawPlayerFace(PoseStack poseStack,
                                       MultiBufferSource buffers,
                                       TradeMapTableSurface surface,
                                       int light, int overlay,
                                       ResourceLocation texture,
                                       double markerX, double markerY,
                                       int pixelX, int pixelY,
                                       int pixelWidth, int pixelHeight) {
        double x0 = markerX
            + pixelX * TRADE_MARKER_PIXEL_SIZE / surface.drawableSize();
        double y0 = markerY
            + pixelY * TRADE_MARKER_PIXEL_SIZE / surface.drawableSize();
        double x1 = x0
            + pixelWidth * TRADE_MARKER_PIXEL_SIZE / surface.drawableSize();
        double y1 = y0
            + pixelHeight * TRADE_MARKER_PIXEL_SIZE / surface.drawableSize();
        double baseOffset = TradeMapTableSurface.LAYER_OFFSET * 3.0D;
        drawTextureRegion(poseStack, buffers, surface, light, overlay,
            texture, x0, y0, x1, y1, baseOffset,
            8.0F / 64.0F, 8.0F / 64.0F,
            16.0F / 64.0F, 16.0F / 64.0F);
        drawTextureRegion(poseStack, buffers, surface, light, overlay,
            texture, x0, y0, x1, y1,
            baseOffset + TradeMapTableSurface.LAYER_OFFSET * 0.1D,
            40.0F / 64.0F, 8.0F / 64.0F,
            48.0F / 64.0F, 16.0F / 64.0F);
    }

    private void drawMarkerText(PoseStack poseStack, MultiBufferSource buffers,
                                TradeMapTableSurface surface, Component text,
                                int light, double markerX, double markerY,
                                int pixelX, int pixelY, int textWidth) {
        double x = markerX
            + pixelX * TRADE_MARKER_PIXEL_SIZE / surface.drawableSize();
        double y = markerY
            + pixelY * TRADE_MARKER_PIXEL_SIZE / surface.drawableSize();
        double right = x
            + textWidth * TRADE_MARKER_PIXEL_SIZE / surface.drawableSize();
        double bottom = y
            + this.font.lineHeight * TRADE_MARKER_PIXEL_SIZE / surface.drawableSize();
        if (x < 0.0D || y < 0.0D || right > 1.0D || bottom > 1.0D) return;
        Vec3 origin = surface.point(x, y,
            TradeMapTableSurface.LAYER_OFFSET * 4.0D);
        poseStack.pushPose();
        poseStack.translate(origin.x, origin.y, origin.z);
        poseStack.mulPose(surface.textBasis());
        poseStack.scale((float) TRADE_MARKER_PIXEL_SIZE,
            (float) TRADE_MARKER_PIXEL_SIZE,
            (float) TRADE_MARKER_PIXEL_SIZE);
        this.font.drawInBatch(text, 0.0F, 0.0F, MARKER_INK, false,
            poseStack.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET,
            0, light);
        poseStack.popPose();
    }

    private static void drawIcon(PoseStack poseStack, MultiBufferSource buffers,
                                 TradeMapTableSurface surface,
                                 int light, int overlay,
                                 ResourceLocation texture, int sourceWidth,
                                 int sourceHeight, double markerX, double markerY,
                                 double maximumSize, double outward) {
        if (sourceWidth <= 0 || sourceHeight <= 0) return;
        double width = maximumSize;
        double height = maximumSize;
        if (sourceWidth >= sourceHeight) {
            height *= sourceHeight / (double) sourceWidth;
        } else {
            width *= sourceWidth / (double) sourceHeight;
        }
        double halfWidth = width * 0.5D / surface.drawableSize();
        double halfHeight = height * 0.5D / surface.drawableSize();
        drawTextureRect(poseStack, buffers, surface, light, overlay, texture,
            markerX - halfWidth, markerY - halfHeight,
            markerX + halfWidth, markerY + halfHeight, outward);
    }

    /** UV-clips overlays to the drawable chart instead of the surrounding frame. */
    private static void drawTextureRect(PoseStack poseStack,
                                        MultiBufferSource buffers,
                                        TradeMapTableSurface surface,
                                        int light, int overlay,
                                        ResourceLocation texture,
                                        double rawX0, double rawY0,
                                        double rawX1, double rawY1,
                                        double outward) {
        drawTextureRegion(poseStack, buffers, surface, light, overlay,
            texture, rawX0, rawY0, rawX1, rawY1, outward,
            0.0F, 0.0F, 1.0F, 1.0F);
    }

    private static void drawTextureRegion(PoseStack poseStack,
                                          MultiBufferSource buffers,
                                          TradeMapTableSurface surface,
                                          int light, int overlay,
                                          ResourceLocation texture,
                                          double rawX0, double rawY0,
                                          double rawX1, double rawY1,
                                          double outward,
                                          float rawU0, float rawV0,
                                          float rawU1, float rawV1) {
        double x0 = Math.max(0.0D, rawX0);
        double y0 = Math.max(0.0D, rawY0);
        double x1 = Math.min(1.0D, rawX1);
        double y1 = Math.min(1.0D, rawY1);
        if (x1 <= x0 || y1 <= y0) return;
        float u0 = Mth.lerp((float) normalized(x0, rawX0,
            rawX1 - rawX0), rawU0, rawU1);
        float v0 = Mth.lerp((float) normalized(y0, rawY0,
            rawY1 - rawY0), rawV0, rawV1);
        float u1 = Mth.lerp((float) normalized(x1, rawX0,
            rawX1 - rawX0), rawU0, rawU1);
        float v1 = Mth.lerp((float) normalized(y1, rawY0,
            rawY1 - rawY0), rawV0, rawV1);
        VertexConsumer consumer = buffers.getBuffer(
            RenderType.entityCutoutNoCull(texture));
        surface.drawQuad(poseStack, consumer, light, overlay,
            x0, y0, x1, y1, outward, u0, v0, u1, v1);
    }

    private static double normalized(double value, double origin, double length) {
        return (value - origin) / length;
    }

    static boolean insideMapBounds(double worldX, double worldZ,
                                   double mapMinX, double mapMinZ,
                                   double worldSpan, double normalizedMargin) {
        if (worldSpan <= 0.0D) return false;
        double margin = worldSpan * Math.max(0.0D, normalizedMargin);
        return worldX >= mapMinX - margin
            && worldX <= mapMinX + worldSpan + margin
            && worldZ >= mapMinZ - margin
            && worldZ <= mapMinZ + worldSpan + margin;
    }
}
