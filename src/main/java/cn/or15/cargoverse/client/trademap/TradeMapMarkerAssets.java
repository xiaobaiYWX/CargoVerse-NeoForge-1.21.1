package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.client.gui.GuiAtlasRegion;
import net.minecraft.resources.ResourceLocation;

/** Single source of truth for map-marker artwork dimensions and locations. */
final class TradeMapMarkerAssets {
    static final ResourceLocation MARKER_ATLAS = ResourceLocation.parse("cargoverse:textures/gui/trade_map/marker_widgets.png");
    static final GuiAtlasRegion STRUCTURE_START = new GuiAtlasRegion(2, 2, 65, 89);
    static final GuiAtlasRegion STRUCTURE_EXTENSION = new GuiAtlasRegion(72, 2, 50, 43);
    static final GuiAtlasRegion STRUCTURE_END = new GuiAtlasRegion(126, 2, 16, 43);
    static final GuiAtlasRegion TRADE_POINT_START = new GuiAtlasRegion(2, 96, 62, 96);
    static final GuiAtlasRegion TRADE_POINT_EXTENSION = new GuiAtlasRegion(72, 96, 50, 35);
    static final GuiAtlasRegion TRADE_POINT_END = new GuiAtlasRegion(126, 96, 27, 47);
    static final GuiAtlasRegion DESTINATION_BADGE = new GuiAtlasRegion(157, 2, 38, 38);
    static final int DESTINATION_BADGE_SIZE = DESTINATION_BADGE.width();
    private static final int DESTINATION_BADGE_GAP = 4;

    static NavigationBadgeLayout navigationBadgeLayout(int markerLeft, int iconCenterY) {
        return new NavigationBadgeLayout(markerLeft - DESTINATION_BADGE_GAP - DESTINATION_BADGE_SIZE,
            iconCenterY - DESTINATION_BADGE_SIZE / 2);
    }

    record NavigationBadgeLayout(int left, int top) {}
    static final int STRUCTURE_START_WIDTH = 65;
    static final int STRUCTURE_START_HEIGHT = 89;
    static final int STRUCTURE_EXTENSION_WIDTH = 50;
    static final int STRUCTURE_BAR_HEIGHT = 43;
    static final int STRUCTURE_END_WIDTH = 16;
    static final int STRUCTURE_ANCHOR_X = 28;
    static final int STRUCTURE_ANCHOR_Y = 84;
    static final int STRUCTURE_BAR_X = 65;
    static final int STRUCTURE_BAR_Y = 8;
    static final int STRUCTURE_ICON_CENTER_X = 28;
    static final int STRUCTURE_ICON_CENTER_Y = 29;
    static final int STRUCTURE_TEXT_PADDING = 10;

    static final int TRADE_POINT_START_WIDTH = 62;
    static final int TRADE_POINT_START_HEIGHT = 96;
    static final int TRADE_POINT_EXTENSION_WIDTH = 50;
    static final int TRADE_POINT_EXTENSION_HEIGHT = 35;
    static final int TRADE_POINT_END_WIDTH = 27;
    static final int TRADE_POINT_END_HEIGHT = 47;
    static final int TRADE_POINT_ANCHOR_X = 27;
    static final int TRADE_POINT_ANCHOR_Y = 91;
    static final int TRADE_POINT_JOIN_X = TRADE_POINT_START_WIDTH;
    static final int TRADE_POINT_JOIN_Y = 10;
    static final int TRADE_POINT_ICON_CENTER_X = 27;
    static final int TRADE_POINT_ICON_CENTER_Y = 27;
    static final int TRADE_POINT_TEXT_PADDING = 10;
}
