package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.trademap.marker.TradeMapMarkerIconSets;
import cn.or15.cargoverse.client.gui.ProsperityArtwork;
import com.mojang.math.Axis;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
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
        IconArtwork icon;
        if (destination.structureIconSet() != null) {
            var structureIcon = TradeMapMarkerIconSets.get(destination.structureIconSet());
            icon = new IconArtwork(structureIcon.texture(), structureIcon.width(), structureIcon.height());
        } else {
            icon = prosperity(destination.prosperityLevel());
        }
        double factor = size / (double) Math.max(icon.width(), icon.height());
        int width = Math.max(1, (int) Math.round(icon.width() * factor));
        int height = Math.max(1, (int) Math.round(icon.height() * factor));
        graphics.blit(icon.texture(), x + (size - width) / 2, y + (size - height) / 2,
            width, height, icon.u(), icon.v(), icon.width(), icon.height(),
            icon.textureWidth(), icon.textureHeight());
    }

    static double screenScale(double mapScale) {
        if (mapScale >= FIXED_SCALE_THRESHOLD) return 1.0D;
        return Mth.clamp(mapScale / FIXED_SCALE_THRESHOLD, 0.0D, 1.0D);
    }

    static void drawSource(GuiGraphics graphics, TradeMapViewport viewport,
                           double sourceBlockX, double sourceBlockZ, float headingDegrees) {
        int x = viewport.worldToScreenX(sourceBlockX);
        int y = viewport.worldToScreenZ(sourceBlockZ);
        TradeMapMarkerIconSets.IconSet icon = TradeMapMarkerIconSets.get(
            TradeMapMarkerIconSets.PLAYER);
        int[] size = fittedSize(icon, Math.max(1, (int) Math.round(
            22.0D * screenScale(viewport.scale()))));
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 100.0F);
        graphics.pose().mulPose(Axis.ZP.rotationDegrees(headingDegrees));
        graphics.pose().translate(-size[0] / 2.0D, -size[1] / 2.0D, 0);
        graphics.blit(icon.texture(), 0, 0,
            size[0], size[1], 0.0F, 0.0F, icon.width(), icon.height(),
            icon.width(), icon.height());
        graphics.pose().popPose();
    }

    static void drawNavigation(GuiGraphics graphics, Font font,
                               TradeMapNavigationMarker marker,
                               int anchorX, int anchorY, double mapScale, boolean destination) {
        Component name = marker.mapName();
        int textWidth = font.width(name);
        TradeMapMarkerAssets.NavigationLabelLayout layout =
            navigationLabelLayout(textWidth);
        float markerScale = (float) (ARTWORK_SCALE * screenScale(mapScale));
        int startX = -NAVIGATION_ANCHOR_X;
        int startY = -NAVIGATION_ANCHOR_Y;
        int leftExtensionX = startX - layout.leftExtensionWidth();
        int leftEndX = leftExtensionX - NAVIGATION_END_WIDTH;
        int rightExtensionX = startX + NAVIGATION_START_WIDTH;
        int rightEndX = rightExtensionX + layout.rightExtensionWidth();

        graphics.pose().pushPose();
        graphics.pose().translate(anchorX, anchorY, 92.0F);
        graphics.pose().scale(markerScale, markerScale, 1.0F);
        graphics.blit(NAVIGATION_END, leftEndX, startY,
            NAVIGATION_END_WIDTH, NAVIGATION_BAR_HEIGHT, 0.0F, 0.0F,
            NAVIGATION_END_WIDTH, NAVIGATION_BAR_HEIGHT,
            NAVIGATION_END_WIDTH, NAVIGATION_BAR_HEIGHT);
        graphics.blit(NAVIGATION_EXTENSION, leftExtensionX, startY,
            layout.leftExtensionWidth(), NAVIGATION_BAR_HEIGHT,
            0.0F, 0.0F, NAVIGATION_EXTENSION_SOURCE_WIDTH,
            NAVIGATION_BAR_HEIGHT, NAVIGATION_EXTENSION_SOURCE_WIDTH,
            NAVIGATION_BAR_HEIGHT);
        graphics.blit(NAVIGATION_START, startX, startY,
            NAVIGATION_START_WIDTH, NAVIGATION_START_HEIGHT,
            0.0F, 0.0F, NAVIGATION_START_WIDTH, NAVIGATION_START_HEIGHT,
            NAVIGATION_START_WIDTH, NAVIGATION_START_HEIGHT);
        graphics.blit(NAVIGATION_EXTENSION, rightExtensionX, startY,
            layout.rightExtensionWidth(), NAVIGATION_BAR_HEIGHT,
            0.0F, 0.0F, NAVIGATION_EXTENSION_SOURCE_WIDTH,
            NAVIGATION_BAR_HEIGHT, NAVIGATION_EXTENSION_SOURCE_WIDTH,
            NAVIGATION_BAR_HEIGHT);
        graphics.blit(NAVIGATION_END_RIGHT, rightEndX, startY,
            NAVIGATION_END_WIDTH, NAVIGATION_BAR_HEIGHT,
            0.0F, 0.0F, NAVIGATION_END_WIDTH, NAVIGATION_BAR_HEIGHT,
            NAVIGATION_END_WIDTH, NAVIGATION_BAR_HEIGHT);
        int textX = leftExtensionX + (layout.contentWidth() - textWidth) / 2;
        int textY = startY + (NAVIGATION_BAR_HEIGHT - font.lineHeight) / 2;
        graphics.drawString(font, name, textX, textY, INK, false);
        if (destination) drawDestinationBadge(graphics, leftEndX, startY + NAVIGATION_BAR_HEIGHT / 2);
        graphics.pose().popPose();
    }

    static void drawTradePoint(GuiGraphics graphics, Font font,
                               TradeMapTradePointMarker marker,
                               int anchorX, int anchorY, double mapScale, boolean destination) {
        Component name = marker.mapName();
        int textWidth = font.width(name);
        int labelWidth = textWidth + TRADE_POINT_TEXT_PADDING * 2;
        IconArtwork markerIcon = marker.playerTradePoint()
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
        graphics.blit(TRADE_POINT_START, startX, startY,
            TRADE_POINT_START_WIDTH, TRADE_POINT_START_HEIGHT,
            0.0F, 0.0F, TRADE_POINT_START_WIDTH, TRADE_POINT_START_HEIGHT,
            TRADE_POINT_START_WIDTH, TRADE_POINT_START_HEIGHT);
        int labelX = startX + TRADE_POINT_JOIN_X;
        int joinY = startY + TRADE_POINT_JOIN_Y;
        graphics.blit(TRADE_POINT_EXTENSION, labelX, joinY,
            labelWidth, TRADE_POINT_EXTENSION_HEIGHT,
            0.0F, 0.0F, TRADE_POINT_EXTENSION_WIDTH,
            TRADE_POINT_EXTENSION_HEIGHT, TRADE_POINT_EXTENSION_WIDTH,
            TRADE_POINT_EXTENSION_HEIGHT);
        graphics.blit(TRADE_POINT_END, labelX + labelWidth, joinY,
            TRADE_POINT_END_WIDTH, TRADE_POINT_END_HEIGHT,
            0.0F, 0.0F, TRADE_POINT_END_WIDTH, TRADE_POINT_END_HEIGHT,
            TRADE_POINT_END_WIDTH, TRADE_POINT_END_HEIGHT);
        int iconX = startX + TRADE_POINT_ICON_CENTER_X - iconWidth / 2;
        int iconY = startY + TRADE_POINT_ICON_CENTER_Y - iconHeight / 2;
        if (marker.playerTradePoint()) {
            PlayerFaceRenderer.draw(graphics,
                TradeMapPlayerSkinResolver.resolve(marker.ownerId()),
                iconX, iconY, iconWidth);
        } else {
            graphics.blit(markerIcon.texture(), iconX, iconY,
                iconWidth, iconHeight, markerIcon.u(), markerIcon.v(), sourceWidth,
                sourceHeight, markerIcon.textureWidth(), markerIcon.textureHeight());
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
        TradeMapMarkerIconSets.IconSet icon = TradeMapMarkerIconSets.get(
            marker.iconSet());
        float markerScale = (float) (ARTWORK_SCALE * screenScale(mapScale));

        graphics.pose().pushPose();
        graphics.pose().translate(anchorX, anchorY, 90.0F);
        graphics.pose().scale(markerScale, markerScale, 1.0F);
        int startX = -STRUCTURE_ANCHOR_X;
        int startY = -STRUCTURE_ANCHOR_Y;
        graphics.blit(STRUCTURE_START, startX, startY,
            STRUCTURE_START_WIDTH, STRUCTURE_START_HEIGHT, 0.0F, 0.0F,
            STRUCTURE_START_WIDTH, STRUCTURE_START_HEIGHT,
            STRUCTURE_START_WIDTH, STRUCTURE_START_HEIGHT);
        int barX = startX + STRUCTURE_BAR_X;
        int barY = startY + STRUCTURE_BAR_Y;
        graphics.blit(STRUCTURE_EXTENSION, barX, barY,
            extensionWidth, STRUCTURE_BAR_HEIGHT, 0.0F, 0.0F,
            STRUCTURE_EXTENSION_WIDTH, STRUCTURE_BAR_HEIGHT,
            STRUCTURE_EXTENSION_WIDTH, STRUCTURE_BAR_HEIGHT);
        graphics.blit(STRUCTURE_END, barX + extensionWidth, barY,
            STRUCTURE_END_WIDTH, STRUCTURE_BAR_HEIGHT, 0.0F, 0.0F,
            STRUCTURE_END_WIDTH, STRUCTURE_BAR_HEIGHT,
            STRUCTURE_END_WIDTH, STRUCTURE_BAR_HEIGHT);
        int iconX = startX + STRUCTURE_ICON_CENTER_X - icon.width() / 2;
        int iconY = startY + STRUCTURE_ICON_CENTER_Y - icon.height() / 2;
        graphics.blit(icon.texture(), iconX, iconY, icon.width(), icon.height(),
            0.0F, 0.0F, icon.width(), icon.height(), icon.width(), icon.height());
        int textY = barY + (STRUCTURE_BAR_HEIGHT - font.lineHeight) / 2;
        int textX = barX + (extensionWidth - textWidth) / 2;
        graphics.drawString(font, name, textX, textY, INK, false);
        if (destination) drawDestinationBadge(graphics, startX, startY + STRUCTURE_ICON_CENTER_Y);
        graphics.pose().popPose();
    }

    private static int[] fittedSize(TradeMapMarkerIconSets.IconSet icon,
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
        graphics.blit(DESTINATION_BADGE, layout.left(), layout.top(),
            DESTINATION_BADGE_SIZE, DESTINATION_BADGE_SIZE, 0, 0,
            DESTINATION_BADGE_SIZE, DESTINATION_BADGE_SIZE, DESTINATION_BADGE_SIZE, DESTINATION_BADGE_SIZE);
    }

    private static IconArtwork prosperity(int level) {
        var region = ProsperityArtwork.level(level);
        return new IconArtwork(ProsperityArtwork.ATLAS, region.u(), region.v(), region.width(), region.height(),
            ProsperityArtwork.ATLAS_SIZE, ProsperityArtwork.ATLAS_SIZE);
    }

    private record IconArtwork(ResourceLocation texture, int u, int v, int width,
                               int height, int textureWidth, int textureHeight) {
        private IconArtwork(ResourceLocation texture, int width, int height) {
            this(texture, 0, 0, width, height, width, height);
        }
    }
}
