package cn.or15.cargoverse.client.gui.instrument;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Integer course quantization and immutable native-pixel sectors, shared by both render paths. */
final class TrackDeviationIndicatorGeometry {
    static final double CENTER_X = 64.5D;
    static final double CENTER_Y = 61.5D;
    private static final int RADIUS = 42;
    private static final int EDGE_SCALE = 1_000_000;
    private static final int BOW_LEFT = 63;
    private static final int BOW_RIGHT = 65;
    private static final int BOW_TOP = 20;
    private static final int BOW_BOTTOM = 43;
    // Keys are restricted to [-180, 180]; geometry never retains a world or instrument instance.
    private static final Map<Integer, List<Span>> SECTORS = new ConcurrentHashMap<>();

    private TrackDeviationIndicatorGeometry() {}

    static int angle(double degrees) {
        if (!Double.isFinite(degrees)) return 0;
        double wrapped = degrees % 360.0D;
        if (wrapped > 180.0D) wrapped -= 360.0D;
        if (wrapped < -180.0D) wrapped += 360.0D;
        int angle = (int) Math.copySign(Math.round(Math.abs(wrapped)), wrapped);
        // Only exact alignment hides the sector, including for sub-degree deviations.
        return angle == 0 && wrapped != 0.0D ? (wrapped > 0 ? 1 : -1) : angle;
    }

    static List<Span> spans(int angle) {
        angle %= 360;
        if (angle > 180) angle -= 360;
        if (angle < -180) angle += 360;
        return angle == 0 ? List.of() : SECTORS.computeIfAbsent(angle, TrackDeviationIndicatorGeometry::buildSector);
    }

    private static List<Span> buildSector(int angle) {
        int side = Integer.signum(angle);
        double radians = Math.toRadians(angle);
        int cosine = (int) Math.round(Math.cos(radians) * EDGE_SCALE);
        int sine = (int) Math.round(Math.sin(radians) * EDGE_SCALE);
        List<Span> spans = new ArrayList<>();
        int centerX = (int) CENTER_X;
        int centerY = (int) CENTER_Y;
        for (int y = centerY - RADIUS; y <= centerY + RADIUS; y++) {
            int dy = y - centerY;
            int extent = (int) Math.sqrt(RADIUS * RADIUS - dy * dy);
            int left = centerX - extent;
            int right = centerX + extent;
            int start = -1;
            for (int x = left; x <= right; x++) {
                int dx = x - centerX;
                boolean inside = side * dx >= 0 && side * (cosine * dx + sine * dy) <= 0
                    && !(x >= BOW_LEFT && x <= BOW_RIGHT && y >= BOW_TOP && y <= BOW_BOTTOM);
                if (inside && start < 0) start = x;
                if (!inside && start >= 0) {
                    spans.add(new Span(start, y, x - start));
                    start = -1;
                }
            }
            if (start >= 0) spans.add(new Span(start, y, right + 1 - start));
        }
        return List.copyOf(spans);
    }

    record Span(int x, int y, int width) {}
}
