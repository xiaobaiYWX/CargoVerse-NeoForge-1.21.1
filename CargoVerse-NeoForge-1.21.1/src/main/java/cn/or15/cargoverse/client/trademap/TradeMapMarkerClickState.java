package cn.or15.cargoverse.client.trademap;

/** Double-click identity/timing independent of rendering and server navigation state. */
final class TradeMapMarkerClickState {
    private static final long DOUBLE_CLICK_MILLIS = 250;
    private static final double MAX_DISTANCE_SQUARED = 16;
    private TradeMapSelectableMarker.Reference previous;
    private long previousTime;
    private double previousX;
    private double previousY;

    boolean click(TradeMapSelectableMarker.Reference marker, double x, double y, long nowMillis) {
        if (completesDoubleClick(marker, x, y, nowMillis)) {
            clear();
            return true;
        }
        previous = marker;
        previousTime = nowMillis;
        previousX = x;
        previousY = y;
        return false;
    }

    boolean completesDoubleClick(TradeMapSelectableMarker.Reference marker, double x, double y, long nowMillis) {
        double dx = x - previousX, dy = y - previousY;
        long elapsed = nowMillis - previousTime;
        return marker != null && marker.equals(previous) && elapsed >= 0 && elapsed <= DOUBLE_CLICK_MILLIS
            && dx * dx + dy * dy <= MAX_DISTANCE_SQUARED;
    }

    void clear() { previous = null; }
}
