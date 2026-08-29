package cn.or15.cargoverse.client.trademap;

import java.util.List;

/** Holds a trade-point panel still while the pointer crosses into its cargo-good icons. */
final class TradeMapInfoHoverState {
    private String instanceId;
    private TradeMapViewport viewport;
    private int left, top, right, bottom;
    private int originX, originY;

    void open(TradeMapTradePointMarker marker, TradeMapViewport viewport,
              int left, int top, int width, int height, int mouseX, int mouseY) {
        this.instanceId = marker.instanceId();
        this.viewport = viewport;
        this.left = left;
        this.top = top;
        this.right = left + width;
        this.bottom = top + height;
        this.originX = mouseX;
        this.originY = mouseY;
    }

    TradeMapTradePointMarker retain(TradeMapViewport viewport, List<TradeMapTradePointMarker> markers,
                                    int mouseX, int mouseY) {
        if (instanceId == null || !viewport.equals(this.viewport) || !viewport.contains(mouseX, mouseY)
            || mouseX < Math.min(left, originX) - 2 || mouseX >= Math.max(right, originX + 1) + 2
            || mouseY < Math.min(top, originY) - 2 || mouseY >= Math.max(bottom, originY + 1) + 2) {
            clear();
            return null;
        }
        for (var marker : markers) {
            if (marker.instanceId().equals(instanceId)) return marker;
        }
        clear();
        return null;
    }

    int left() { return left; }
    int top() { return top; }
    void clear() { instanceId = null; viewport = null; }
}
