package cn.or15.cargoverse.client.trademap;

import net.minecraft.client.gui.GuiGraphics;

import java.util.List;

/** Draws bounded structure and trade-point coverage independently of marker icons. */
final class TradeMapMarkerRangeRenderer {
    private static final int RANGE_LINE = 0xB34B3425;
    private static final int RANGE_HATCH = 0x4D4B3425;
    private static final int DASH = 4;
    private static final int GAP = 3;
    private static final int HATCH_SPACING = 7;
    private static final double MIN_VISIBLE_SCALE = 0.125D;

    private TradeMapMarkerRangeRenderer() {
    }

    static void render(GuiGraphics graphics, TradeMapViewport viewport,
                       List<TradeMapStructureMarker> structures,
                       List<TradeMapTradePointMarker> tradePoints) {
        if (viewport.scale() <= MIN_VISIBLE_SCALE + 1.0E-9D) return;
        for (TradeMapStructureMarker marker : structures) {
            renderBounds(graphics, viewport, marker.minX(), marker.minZ(),
                marker.maxX(), marker.maxZ(), false);
        }
        for (TradeMapTradePointMarker marker : tradePoints) {
            renderBounds(graphics, viewport, marker.minX(), marker.minZ(),
                marker.maxX(), marker.maxZ(), true);
        }
    }

    private static void renderBounds(GuiGraphics graphics,
                                     TradeMapViewport viewport,
                                     int minX, int minZ, int maxX, int maxZ,
                                     boolean crossHatch) {
        int x0 = viewport.worldToScreenX(minX);
        int z0 = viewport.worldToScreenZ(minZ);
        int x1 = viewport.worldToScreenX((double) maxX + 1.0D);
        int z1 = viewport.worldToScreenZ((double) maxZ + 1.0D);
        int left = Math.max(viewport.left(), Math.min(x0, x1));
        int top = Math.max(viewport.top(), Math.min(z0, z1));
        int right = Math.min(viewport.right(), Math.max(x0, x1));
        int bottom = Math.min(viewport.bottom(), Math.max(z0, z1));
        if (right <= left || bottom <= top) return;
        drawForwardHatch(graphics, left, top, right, bottom);
        if (crossHatch) {
            drawReverseHatch(graphics, left, top, right, bottom);
        }
        drawDashedRectangle(graphics, left, top, right, bottom);
    }

    private static void drawForwardHatch(GuiGraphics graphics, int left,
                                         int top, int right, int bottom) {
        int width = right - left;
        int height = bottom - top;
        for (int offset = -height; offset < width; offset += HATCH_SPACING) {
            int x = left + Math.max(0, offset);
            int y = top + Math.max(0, -offset);
            int length = Math.min(right - x, bottom - y);
            for (int pixel = 0; pixel < length; pixel++) {
                graphics.fill(x + pixel, y + pixel,
                    x + pixel + 1, y + pixel + 1, RANGE_HATCH);
            }
        }
    }

    private static void drawReverseHatch(GuiGraphics graphics, int left,
                                         int top, int right, int bottom) {
        int width = right - left;
        int height = bottom - top;
        for (int offset = -height; offset < width; offset += HATCH_SPACING) {
            int x = left + Math.max(0, offset);
            int y = bottom - 1 - Math.max(0, -offset);
            int length = Math.min(right - x, y - top + 1);
            for (int pixel = 0; pixel < length; pixel++) {
                graphics.fill(x + pixel, y - pixel,
                    x + pixel + 1, y - pixel + 1, RANGE_HATCH);
            }
        }
    }

    private static void drawDashedRectangle(GuiGraphics graphics, int left,
                                            int top, int right, int bottom) {
        int stride = DASH + GAP;
        for (int x = left; x < right; x += stride) {
            int end = Math.min(right, x + DASH);
            graphics.fill(x, top, end, top + 1, RANGE_LINE);
            graphics.fill(x, bottom - 1, end, bottom, RANGE_LINE);
        }
        for (int y = top; y < bottom; y += stride) {
            int end = Math.min(bottom, y + DASH);
            graphics.fill(left, y, left + 1, end, RANGE_LINE);
            graphics.fill(right - 1, y, right, end, RANGE_LINE);
        }
    }
}
