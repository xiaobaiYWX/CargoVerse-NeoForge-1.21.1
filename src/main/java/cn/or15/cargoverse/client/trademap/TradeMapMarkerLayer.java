package cn.or15.cargoverse.client.trademap;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.Util;

import static cn.or15.cargoverse.client.trademap.TradeMapMarkerAssets.*;

/** Coordinates visible marker icons, coverage ranges and hover panels. */
final class TradeMapMarkerLayer {
    private static final double ARTWORK_SCALE = 0.5D;
    private static final double DETAIL_PANEL_SCALE = 0.5D;
    private static final int PANEL_MARGIN = 10;
    private Font markerFont;
    private final TradeMapInfoSelectionState infoSelection =
        new TradeMapInfoSelectionState();
    private final Function<TradeMapSelectableMarker.Reference, TradeMapSelectableMarker> markerLookup;
    private final Consumer<TradeMapSelectableMarker> centerOnMarker;
    private final Consumer<TradeMapSelectableMarker> navigateToMarker;
    private final Supplier<TradeMapSelectableMarker.Reference> navigationSelection;
    private final TradeMapMarkerClickState clicks = new TradeMapMarkerClickState();

    TradeMapMarkerLayer(Function<TradeMapSelectableMarker.Reference, TradeMapSelectableMarker> markerLookup,
                        Consumer<TradeMapSelectableMarker> centerOnMarker,
                        Consumer<TradeMapSelectableMarker> navigateToMarker,
                        Supplier<TradeMapSelectableMarker.Reference> navigationSelection) {
        this.markerLookup = markerLookup;
        this.centerOnMarker = centerOnMarker;
        this.navigateToMarker = navigateToMarker;
        this.navigationSelection = navigationSelection;
    }

    private TradeMapSelectableMarker selectedMarker() {
        var selected = markerLookup.apply(infoSelection.selected());
        if (selected == null) infoSelection.clear();
        return selected;
    }

    void select(TradeMapSelectableMarker marker) {
        clicks.clear();
        this.infoSelection.select(marker);
    }

    void render(GuiGraphics graphics, Font font,
                       TradeMapViewport viewport,
                       TradeMapVisibleMarkers visibleMarkers,
                       double sourceBlockX, double sourceBlockZ,
                       float sourceHeading,
                       int mouseX, int mouseY) {
        this.markerFont = font;
        var destination = navigationSelection.get();
        TradeMapMarkerRangeRenderer.render(graphics, viewport,
            visibleMarkers.structures(), visibleMarkers.tradePoints());
        renderStructureMarkers(graphics, font, viewport,
            visibleMarkers.structures(), destination);
        renderTradePointMarkers(graphics, font, viewport,
            visibleMarkers.tradePoints(), destination);
        renderNavigationMarkers(graphics, font, viewport,
            visibleMarkers.navigation(), destination);
        TradeMapMarkerIconRenderer.drawSource(graphics, viewport,
            sourceBlockX, sourceBlockZ, sourceHeading);
        renderHoveredMarkerInfo(graphics, font, viewport, mouseX, mouseY,
            visibleMarkers);
    }

    boolean mouseClicked(TradeMapViewport viewport,
                         TradeMapVisibleMarkers visibleMarkers,
                         double mouseX, double mouseY, int button) {
        if (button != 0 || !viewport.contains(mouseX, mouseY)) { clicks.clear(); return false; }
        long now = Util.getMillis();
        var clicked = markerAt(viewport, visibleMarkers, mouseX, mouseY);
        // A details card opened by the first click must not swallow the second click on that icon.
        if (clicked != null && clicks.completesDoubleClick(clicked.reference(), mouseX, mouseY, now)) {
            clickMarker(clicked, mouseX, mouseY, now);
            return true;
        }
        var selected = selectedMarker();
        if (selected != null) {
            int[] bounds = selectedPanelBounds(viewport, selected);
            var action = TradeMapMarkerInfoPanel.actionAt(
                (mouseX - bounds[0]) / DETAIL_PANEL_SCALE,
                (mouseY - bounds[1]) / DETAIL_PANEL_SCALE);
            if (action != null) {
                clicks.clear();
                switch (action) {
                    case CLOSE -> this.infoSelection.clear();
                    case CENTER -> this.centerOnMarker.accept(selected);
                    case NAVIGATION -> this.navigateToMarker.accept(selected);
                }
                Minecraft.getInstance().getSoundManager().play(
                    SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                return true;
            }
            if (mouseX >= bounds[0] && mouseX < bounds[0] + bounds[2]
                && mouseY >= bounds[1] && mouseY < bounds[1] + bounds[3]) { clicks.clear(); return true; }
        }
        if (clicked != null) {
            clickMarker(clicked, mouseX, mouseY, now);
            return true;
        }
        clicks.clear();
        return false;
    }

    private TradeMapSelectableMarker markerAt(TradeMapViewport viewport, TradeMapVisibleMarkers visibleMarkers,
                                               double mouseX, double mouseY) {
        var navigation = visibleMarkers.navigation();
        for (int index = navigation.size() - 1; index >= 0; index--) {
            var marker = navigation.get(index);
            if (!navigationContains(viewport, marker, mouseX, mouseY)) continue;
            return marker;
        }
        var tradePoints = visibleMarkers.tradePoints();
        for (int index = tradePoints.size() - 1; index >= 0; index--) {
            TradeMapTradePointMarker marker = tradePoints.get(index);
            if (!markerIconContains(viewport, marker.position().getX(),
                marker.position().getZ(), TRADE_POINT_START_WIDTH,
                TRADE_POINT_START_HEIGHT, TRADE_POINT_ANCHOR_X,
                TRADE_POINT_ANCHOR_Y, mouseX, mouseY)) continue;
            return marker;
        }
        var structures = visibleMarkers.structures();
        for (int index = structures.size() - 1; index >= 0; index--) {
            var marker = structures.get(index);
            if (!markerIconContains(viewport, marker.position().getX(),
                marker.position().getZ(), STRUCTURE_START_WIDTH,
                STRUCTURE_START_HEIGHT, STRUCTURE_ANCHOR_X,
                STRUCTURE_ANCHOR_Y, mouseX, mouseY)) continue;
            return marker;
        }
        return null;
    }

    void cancelPendingClick() { clicks.clear(); }

    private void clickMarker(TradeMapSelectableMarker marker, double x, double y, long now) {
        infoSelection.select(marker);
        if (clicks.click(marker.reference(), x, y, now)) {
            navigateToMarker.accept(marker);
            Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }

    static double markerScreenScale(double mapScale) {
        return TradeMapMarkerIconRenderer.screenScale(mapScale);
    }

    static double markerInfoPanelScale(double mapScale) {
        return 0.5D * markerScreenScale(mapScale);
    }

    private static void renderStructureMarkers(
        GuiGraphics graphics, Font font, TradeMapViewport viewport,
        List<TradeMapStructureMarker> markers, TradeMapSelectableMarker.Reference destination
    ) {
        for (TradeMapStructureMarker marker : markers) {
            int x = viewport.worldToScreenX(marker.position().getX());
            int y = viewport.worldToScreenZ(marker.position().getZ());
            if (!viewport.contains(x, y)) continue;
            TradeMapMarkerIconRenderer.drawStructure(graphics, font, marker,
                x, y, viewport.scale(), isDestination(marker, destination));
        }
    }

    private static void renderTradePointMarkers(
        GuiGraphics graphics, Font font, TradeMapViewport viewport,
        List<TradeMapTradePointMarker> markers, TradeMapSelectableMarker.Reference destination
    ) {
        for (TradeMapTradePointMarker marker : markers) {
            int x = viewport.worldToScreenX(marker.position().getX());
            int y = viewport.worldToScreenZ(marker.position().getZ());
            if (!viewport.contains(x, y)) continue;
            TradeMapMarkerIconRenderer.drawTradePoint(graphics, font, marker,
                x, y, viewport.scale(), isDestination(marker, destination));
        }
    }

    private static void renderNavigationMarkers(
        GuiGraphics graphics, Font font, TradeMapViewport viewport,
        List<TradeMapNavigationMarker> markers, TradeMapSelectableMarker.Reference destination
    ) {
        for (TradeMapNavigationMarker marker : markers) {
            int x = viewport.worldToScreenX(marker.position().getX());
            int y = viewport.worldToScreenZ(marker.position().getZ());
            if (!viewport.contains(x, y)) continue;
            TradeMapMarkerIconRenderer.drawNavigation(graphics, font, marker,
                x, y, viewport.scale(), isDestination(marker, destination));
        }
    }

    private static boolean isDestination(TradeMapSelectableMarker marker, TradeMapSelectableMarker.Reference destination) {
        return destination != null && marker.markerKind() == destination.kind()
            && marker.instanceId().equals(destination.instanceId());
    }

    private void renderHoveredMarkerInfo(
        GuiGraphics graphics, Font font, TradeMapViewport viewport,
        int mouseX, int mouseY, TradeMapVisibleMarkers visibleMarkers
    ) {
        var tradePoints = visibleMarkers.tradePoints();
        TradeMapSelectableMarker selected = selectedMarker();
        if (selected != null) {
            int[] bounds = selectedPanelBounds(viewport, selected);
            double panelScale = DETAIL_PANEL_SCALE;
            graphics.pose().pushPose();
            graphics.pose().translate(bounds[0], bounds[1], 200.0F);
            graphics.pose().scale((float) panelScale, (float) panelScale, 1.0F);
            TradeMapMarkerInfoPanel.render(graphics, font, selected, 0, 0);
            TradeMapMarkerInfoPanel.renderActions(graphics, font,
                (mouseX - bounds[0]) / panelScale,
                (mouseY - bounds[1]) / panelScale);
            graphics.pose().popPose();
            if (TradeMapMarkerInfoPanel.actionAt((mouseX - bounds[0]) / panelScale,
                (mouseY - bounds[1]) / panelScale) != null) return;
            if (mouseX >= bounds[0] && mouseX < bounds[0] + bounds[2]
                && mouseY >= bounds[1] && mouseY < bounds[1] + bounds[3]) return;
        }
        if (!viewport.contains(mouseX, mouseY)) return;
        var navigation = visibleMarkers.navigation();
        for (int index = navigation.size() - 1; index >= 0; index--) {
            var marker = navigation.get(index);
            if (!navigationContains(viewport, marker, mouseX, mouseY)) continue;
            renderInfoBesideMouse(graphics, font, viewport, marker, mouseX, mouseY);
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
        TradeMapSelectableMarker marker, int mouseX, int mouseY
    ) {
        double panelScale = markerInfoPanelScale(viewport.scale());
        int[] position = infoPanelPosition(viewport, mouseX, mouseY,
            TradeMapMarkerInfoPanel.basicHeight(), panelScale);
        graphics.pose().pushPose();
        graphics.pose().translate(position[0], position[1], 200.0F);
        graphics.pose().scale((float) panelScale, (float) panelScale, 1.0F);
        TradeMapMarkerInfoPanel.renderBasic(graphics, font, marker, 0, 0);
        graphics.pose().popPose();
    }

    private static int[] selectedPanelBounds(TradeMapViewport viewport,
                                             TradeMapSelectableMarker marker) {
        double scale = DETAIL_PANEL_SCALE;
        int width = (int) Math.ceil(TradeMapMarkerInfoPanel.WIDTH * scale);
        int height = (int) Math.ceil(TradeMapMarkerInfoPanel.height(marker) * scale);
        return new int[] {viewport.right() - width - PANEL_MARGIN,
            viewport.bottom() - height - PANEL_MARGIN, width, height};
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
            Mth.clamp(requestedX, viewport.left() + PANEL_MARGIN,
                Math.max(viewport.left() + PANEL_MARGIN,
                    viewport.right() - panelWidth - PANEL_MARGIN)),
            Mth.clamp(requestedY, viewport.top() + PANEL_MARGIN,
                Math.max(viewport.top() + PANEL_MARGIN,
                    viewport.bottom() - panelHeight - PANEL_MARGIN))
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

    private boolean navigationContains(TradeMapViewport viewport, TradeMapNavigationMarker marker,
                                        double mouseX, double mouseY) {
        if (markerFont == null) return false;
        var layout = navigationLabelLayout(markerFont.width(marker.mapName()));
        double scale = ARTWORK_SCALE * markerScreenScale(viewport.scale());
        double startX = viewport.worldToScreenX(marker.position().getX()) - NAVIGATION_ANCHOR_X * scale;
        double top = viewport.worldToScreenZ(marker.position().getZ()) - NAVIGATION_ANCHOR_Y * scale;
        double left = startX - (layout.leftExtensionWidth() + NAVIGATION_END_WIDTH) * scale;
        double width = (layout.contentWidth() + NAVIGATION_END_WIDTH * 2) * scale;
        return mouseX >= left && mouseX < left + width && mouseY >= top
            && mouseY < top + NAVIGATION_BAR_HEIGHT * scale
            || markerIconContains(viewport, marker.position().getX(), marker.position().getZ(),
                NAVIGATION_START_WIDTH, NAVIGATION_START_HEIGHT, NAVIGATION_ANCHOR_X,
                NAVIGATION_ANCHOR_Y, mouseX, mouseY);
    }
}
