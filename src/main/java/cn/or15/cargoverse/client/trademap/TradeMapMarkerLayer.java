package cn.or15.cargoverse.client.trademap;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

import java.util.List;

import static cn.or15.cargoverse.client.trademap.TradeMapMarkerAssets.*;

/** Coordinates visible marker icons, coverage ranges and hover panels. */
final class TradeMapMarkerLayer {
    private static final double ARTWORK_SCALE = 0.5D;
    private final TradeMapInfoHoverState infoHover = new TradeMapInfoHoverState();
    private final TradeMapInfoSelectionState infoSelection =
        new TradeMapInfoSelectionState();

    TradeMapMarkerLayer() {
    }

    void render(GuiGraphics graphics, Font font,
                       TradeMapViewport viewport,
                       TradeMapVisibleMarkers visibleMarkers,
                       double sourceBlockX, double sourceBlockZ,
                       int mouseX, int mouseY) {
        TradeMapMarkerRangeRenderer.render(graphics, viewport,
            visibleMarkers.structures(), visibleMarkers.tradePoints());
        renderStructureMarkers(graphics, font, viewport,
            visibleMarkers.structures());
        renderTradePointMarkers(graphics, font, viewport,
            visibleMarkers.tradePoints());
        renderNavigationMarkers(graphics, font, viewport,
            visibleMarkers.navigation());
        TradeMapMarkerIconRenderer.drawSource(graphics, viewport,
            sourceBlockX, sourceBlockZ);
        renderHoveredMarkerInfo(graphics, font, viewport, mouseX, mouseY,
            visibleMarkers);
    }

    boolean mouseClicked(TradeMapViewport viewport,
                         TradeMapVisibleMarkers visibleMarkers,
                         double mouseX, double mouseY, int button) {
        if (button != 0 || !viewport.contains(mouseX, mouseY)) return false;
        List<TradeMapTradePointMarker> tradePoints = visibleMarkers.tradePoints();
        for (int index = tradePoints.size() - 1; index >= 0; index--) {
            TradeMapTradePointMarker marker = tradePoints.get(index);
            if (!markerIconContains(viewport, marker.position().getX(),
                marker.position().getZ(), TRADE_POINT_START_WIDTH,
                TRADE_POINT_START_HEIGHT, TRADE_POINT_ANCHOR_X,
                TRADE_POINT_ANCHOR_Y, mouseX, mouseY)) continue;
            this.infoSelection.toggle(marker);
            this.infoHover.clear();
            return true;
        }
        this.infoSelection.clear();
        this.infoHover.clear();
        return false;
    }

    static double markerScreenScale(double mapScale) {
        return TradeMapMarkerIconRenderer.screenScale(mapScale);
    }

    static double markerInfoPanelScale(double mapScale) {
        return 0.5D * markerScreenScale(mapScale);
    }

    private static void renderStructureMarkers(
        GuiGraphics graphics, Font font, TradeMapViewport viewport,
        List<TradeMapStructureMarker> markers
    ) {
        for (TradeMapStructureMarker marker : markers) {
            int x = viewport.worldToScreenX(marker.position().getX());
            int y = viewport.worldToScreenZ(marker.position().getZ());
            if (!viewport.contains(x, y)) continue;
            TradeMapMarkerIconRenderer.drawStructure(graphics, font, marker,
                x, y, viewport.scale());
        }
    }

    private static void renderTradePointMarkers(
        GuiGraphics graphics, Font font, TradeMapViewport viewport,
        List<TradeMapTradePointMarker> markers
    ) {
        for (TradeMapTradePointMarker marker : markers) {
            int x = viewport.worldToScreenX(marker.position().getX());
            int y = viewport.worldToScreenZ(marker.position().getZ());
            if (!viewport.contains(x, y)) continue;
            TradeMapMarkerIconRenderer.drawTradePoint(graphics, font, marker,
                x, y, viewport.scale());
        }
    }

    private static void renderNavigationMarkers(
        GuiGraphics graphics, Font font, TradeMapViewport viewport,
        List<TradeMapNavigationMarker> markers
    ) {
        for (TradeMapNavigationMarker marker : markers) {
            int x = viewport.worldToScreenX(marker.position().getX());
            int y = viewport.worldToScreenZ(marker.position().getZ());
            if (!viewport.contains(x, y)) continue;
            TradeMapMarkerIconRenderer.drawNavigation(graphics, font, marker,
                x, y, viewport.scale());
        }
    }

    private void renderHoveredMarkerInfo(
        GuiGraphics graphics, Font font, TradeMapViewport viewport,
        int mouseX, int mouseY, TradeMapVisibleMarkers visibleMarkers
    ) {
        var tradePoints = visibleMarkers.tradePoints();
        TradeMapTradePointMarker selected = this.infoSelection.selected(tradePoints);
        if (selected != null) {
            int markerX = viewport.worldToScreenX(selected.position().getX());
            int markerY = viewport.worldToScreenZ(selected.position().getZ());
            double panelScale = markerInfoPanelScale(viewport.scale());
            int[] position = infoPanelPosition(viewport, markerX, markerY,
                TradeMapMarkerInfoPanel.height(selected), panelScale);
            renderTradePointInfoAt(graphics, font, viewport, selected,
                position[0], position[1]);
            return;
        }
        if (!viewport.contains(mouseX, mouseY)) {
            infoHover.clear();
            return;
        }
        var retained = infoHover.retain(viewport, tradePoints, mouseX, mouseY);
        if (retained != null) {
            renderTradePointInfoAt(graphics, font, viewport, retained, infoHover.left(), infoHover.top());
            return;
        }
        for (int index = tradePoints.size() - 1; index >= 0; index--) {
            TradeMapTradePointMarker marker = tradePoints.get(index);
            if (!markerIconContains(viewport, marker.position().getX(),
                marker.position().getZ(), TRADE_POINT_START_WIDTH,
                TRADE_POINT_START_HEIGHT, TRADE_POINT_ANCHOR_X,
                TRADE_POINT_ANCHOR_Y, mouseX, mouseY)) continue;
            renderInfoBesideMouse(graphics, font, viewport, marker,
                mouseX, mouseY);
            return;
        }

        var structures = visibleMarkers.structures();
        for (int index = structures.size() - 1; index >= 0; index--) {
            TradeMapStructureMarker marker = structures.get(index);
            if (!markerIconContains(viewport, marker.position().getX(),
                marker.position().getZ(), STRUCTURE_START_WIDTH,
                STRUCTURE_START_HEIGHT, STRUCTURE_ANCHOR_X,
                STRUCTURE_ANCHOR_Y, mouseX, mouseY)) continue;
            renderInfoBesideMouse(graphics, font, viewport, marker,
                mouseX, mouseY);
            return;
        }
    }

    private static void renderInfoBesideMouse(
        GuiGraphics graphics, Font font, TradeMapViewport viewport,
        TradeMapStructureMarker marker, int mouseX, int mouseY
    ) {
        double panelScale = markerInfoPanelScale(viewport.scale());
        int[] position = infoPanelPosition(viewport, mouseX, mouseY,
            TradeMapMarkerInfoPanel.height(marker), panelScale);
        graphics.pose().pushPose();
        graphics.pose().translate(position[0], position[1], 200.0F);
        graphics.pose().scale((float) panelScale, (float) panelScale, 1.0F);
        TradeMapMarkerInfoPanel.render(graphics, font, marker, 0, 0);
        graphics.pose().popPose();
    }

    private void renderInfoBesideMouse(
        GuiGraphics graphics, Font font, TradeMapViewport viewport,
        TradeMapTradePointMarker marker, int mouseX, int mouseY
    ) {
        double panelScale = markerInfoPanelScale(viewport.scale());
        int[] position = infoPanelPosition(viewport, mouseX, mouseY,
            TradeMapMarkerInfoPanel.height(marker), panelScale);
        infoHover.open(marker, viewport, position[0], position[1],
            (int) Math.ceil(TradeMapMarkerInfoPanel.WIDTH * panelScale),
            (int) Math.ceil(TradeMapMarkerInfoPanel.height(marker) * panelScale), mouseX, mouseY);
        renderTradePointInfoAt(graphics, font, viewport, marker, position[0], position[1]);
    }

    private static void renderTradePointInfoAt(GuiGraphics graphics, Font font, TradeMapViewport viewport,
                                              TradeMapTradePointMarker marker, int left, int top) {
        double panelScale = markerInfoPanelScale(viewport.scale());
        graphics.pose().pushPose();
        graphics.pose().translate(left, top, 200.0F);
        graphics.pose().scale((float) panelScale, (float) panelScale, 1.0F);
        TradeMapMarkerInfoPanel.render(graphics, font, marker, 0, 0);
        graphics.pose().popPose();
    }

    private static int[] infoPanelPosition(TradeMapViewport viewport,
                                           int mouseX, int mouseY,
                                           int sourceHeight,
                                           double panelScale) {
        int panelWidth = (int) Math.ceil(
            TradeMapMarkerInfoPanel.WIDTH * panelScale);
        int panelHeight = (int) Math.ceil(sourceHeight * panelScale);
        int requestedX = mouseX + 8;
        int requestedY = mouseY + 8;
        if (requestedX + panelWidth > viewport.right()) {
            requestedX = mouseX - panelWidth - 8;
        }
        if (requestedY + panelHeight > viewport.bottom()) {
            requestedY = mouseY - panelHeight - 8;
        }
        return new int[] {
            Mth.clamp(requestedX, viewport.left(),
                Math.max(viewport.left(), viewport.right() - panelWidth)),
            Mth.clamp(requestedY, viewport.top(),
                Math.max(viewport.top(), viewport.bottom() - panelHeight))
        };
    }

    private static boolean markerIconContains(
        TradeMapViewport viewport, double worldX, double worldZ,
        int sourceWidth, int sourceHeight, int sourceAnchorX,
        int sourceAnchorY, double mouseX, double mouseY
    ) {
        int x = viewport.worldToScreenX(worldX);
        int y = viewport.worldToScreenZ(worldZ);
        double screenScale = ARTWORK_SCALE
            * markerScreenScale(viewport.scale());
        double left = x - sourceAnchorX * screenScale;
        double top = y - sourceAnchorY * screenScale;
        return mouseX >= left && mouseX < left + sourceWidth * screenScale
            && mouseY >= top && mouseY < top + sourceHeight * screenScale;
    }
}
