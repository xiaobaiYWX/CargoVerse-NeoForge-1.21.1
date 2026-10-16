package cn.or15.cargoverse.client.trademap;

import net.minecraft.resources.ResourceLocation;

/** Single source of truth for map-marker artwork dimensions and locations. */
final class TradeMapMarkerAssets {
    static final ResourceLocation DESTINATION_BADGE = ResourceLocation.fromNamespaceAndPath("cargoverse",
        "textures/gui/trade_map/markers/navigation_target.png");
    static final int DESTINATION_BADGE_SIZE = 38;
    private static final int DESTINATION_BADGE_GAP = 4;

    static NavigationBadgeLayout navigationBadgeLayout(int markerLeft, int iconCenterY) {
        return new NavigationBadgeLayout(markerLeft - DESTINATION_BADGE_GAP - DESTINATION_BADGE_SIZE,
            iconCenterY - DESTINATION_BADGE_SIZE / 2);
    }

    record NavigationBadgeLayout(int left, int top) {}
    static final ResourceLocation STRUCTURE_START = markerBackground("start");
    static final ResourceLocation STRUCTURE_EXTENSION = markerBackground("extension");
    static final ResourceLocation STRUCTURE_END = markerBackground("end");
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

    static final ResourceLocation TRADE_POINT_START =
        tradePointMarkerBackground("start");
    static final ResourceLocation TRADE_POINT_EXTENSION =
        tradePointMarkerBackground("extension");
    static final ResourceLocation TRADE_POINT_END =
        tradePointMarkerBackground("end");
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
    static final ResourceLocation NAVIGATION_END =
        navigationMarkerBackground("end");
    static final ResourceLocation NAVIGATION_EXTENSION =
        navigationMarkerBackground("extension");
    static final ResourceLocation NAVIGATION_START =
        navigationMarkerBackground("start");
    static final ResourceLocation NAVIGATION_END_RIGHT =
        navigationMarkerBackground("end1");
    static final int NAVIGATION_START_WIDTH = 17;
    static final int NAVIGATION_START_HEIGHT = 73;
    static final int NAVIGATION_EXTENSION_SOURCE_WIDTH = 36;
    static final int NAVIGATION_BAR_HEIGHT = 40;
    static final int NAVIGATION_END_WIDTH = 16;
    static final int NAVIGATION_ANCHOR_X = 8;
    static final int NAVIGATION_ANCHOR_Y = 72;
    static final int NAVIGATION_TEXT_PADDING = 10;
    private static final int NAVIGATION_MINIMUM_SIDE_WIDTH = 18;
    static final int MARKER_INK = 0xFF4B3425;

    private static final int[] PROSPERITY_WIDTHS = {17, 26, 37, 35, 35, 64};
    private static final int[] PROSPERITY_HEIGHTS = {21, 33, 30, 30, 43, 44};

    static ProsperityIcon prosperity(int prosperityLevel) {
        int level = Math.max(0, Math.min(5, prosperityLevel));
        return new ProsperityIcon(ResourceLocation.fromNamespaceAndPath("cargoverse",
            "textures/gui/prosperity/level_" + level + ".png"),
            PROSPERITY_WIDTHS[level], PROSPERITY_HEIGHTS[level]);
    }

    record ProsperityIcon(ResourceLocation texture, int width, int height) {
    }

    static NavigationLabelLayout navigationLabelLayout(int textWidth) {
        int remaining = Math.max(NAVIGATION_MINIMUM_SIDE_WIDTH * 2,
            Math.max(0, textWidth) + NAVIGATION_TEXT_PADDING * 2
                - NAVIGATION_START_WIDTH);
        int left = remaining / 2;
        int right = remaining - left;
        return new NavigationLabelLayout(left, right,
            left + NAVIGATION_START_WIDTH + right);
    }

    record NavigationLabelLayout(int leftExtensionWidth,
                                 int rightExtensionWidth,
                                 int contentWidth) {
    }

    private static ResourceLocation markerBackground(String path) {
        return ResourceLocation.fromNamespaceAndPath("cargoverse",
            "textures/gui/trade_map/marker_background/" + path + ".png");
    }

    private static ResourceLocation tradePointMarkerBackground(String path) {
        return ResourceLocation.fromNamespaceAndPath("cargoverse",
            "textures/gui/trade_map/trade_point_marker_background/" + path + ".png");
    }

    private static ResourceLocation navigationMarkerBackground(String path) {
        return ResourceLocation.fromNamespaceAndPath("cargoverse",
            "textures/gui/trade_map/navigation_marker_background/" + path + ".png");
    }

    private TradeMapMarkerAssets() {
    }
}
