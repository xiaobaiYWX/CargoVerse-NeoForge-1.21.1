package cn.or15.cargoverse.client.gui.instrument;

import java.util.ArrayList;
import java.util.List;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;

/** Convex half-plane clipping, independent of pixel count and shared by GUI/world renderers. */
final class AttitudeIndicatorGeometry {
    static final double CENTER_X = 64.0D;
    static final double CENTER_Y = 61.0D;
    static final double RADIUS = 55.0D;
    static final double PIXELS_PER_DEGREE = 1.5D;
    static final int SKY = 0xFF328FBD;
    static final int GROUND = 0xFF694419;
    static final int MARK = 0xFFF4D786;
    static final int EMPTY = 0xFF25282A;

    private static final List<Point> CIRCLE = circle();
    private static final Int2ObjectLinkedOpenHashMap<List<Quad>> MESHES = new Int2ObjectLinkedOpenHashMap<>();
    private static final List<Quad> EMPTY_MESH = triangulate(CIRCLE, EMPTY);

    private AttitudeIndicatorGeometry() {}

    static int key(double rollDegrees, double pitchDegrees) {
        if (!Double.isFinite(rollDegrees) || !Double.isFinite(pitchDegrees)) return -1;
        int bank = (int) wrapRoll(Math.round(wrapRoll(rollDegrees)));
        int pitch = (int) Math.round(clampPitch(pitchDegrees));
        return (bank + 180) * 181 + pitch + 90;
    }

    static List<Quad> mesh(double rollDegrees, double pitchDegrees) { return mesh(key(rollDegrees, pitchDegrees)); }

    static synchronized List<Quad> mesh(int key) {
        if (key == -1) return EMPTY_MESH;
        var cached = MESHES.getAndMoveToLast(key);
        if (cached != null) return cached;
        int bank = key / 181 - 180, pitch = key % 181 - 90;
        double roll = Math.toRadians(bank);
        double cosine = Math.cos(roll);
        double sine = Math.sin(roll);
        double offset = pitch * PIXELS_PER_DEGREE;
        List<Quad> result = new ArrayList<>();
        result.addAll(triangulate(clip(CIRCLE, sine, cosine, offset), SKY));
        result.addAll(triangulate(clip(CIRCLE, -sine, -cosine, -offset), GROUND));
        result.addAll(triangulate(band(CIRCLE, sine, cosine, offset, 0.75D), MARK));
        int first = (int) Math.ceil((-RADIUS - offset - 0.6D) / 7.5D);
        int last = (int) Math.floor((RADIUS - offset + 0.6D) / 7.5D);
        for (int step = first; step <= last; step++) {
            if (step == 0) continue;
            var stripe = band(CIRCLE, sine, cosine, offset + step * 7.5D, 0.6D);
            double halfWidth = step % 2 == 0 ? 18.0D : 4.0D;
            stripe = band(stripe, cosine, -sine, 0, halfWidth);
            result.addAll(triangulate(stripe, MARK));
        }
        cached = List.copyOf(result);
        MESHES.putAndMoveToLast(key, cached);
        // Only immutable presentation data may be evicted; animation state is never kept here.
        if (MESHES.size() > 512) MESHES.removeFirst();
        return cached;
    }

    private static List<Point> circle() {
        List<Point> points = new ArrayList<>(64);
        for (int i = 0; i < 64; i++) {
            double angle = -2 * Math.PI * i / 64;
            points.add(new Point(RADIUS * Math.cos(angle), RADIUS * Math.sin(angle)));
        }
        return List.copyOf(points);
    }

    private static List<Point> band(List<Point> polygon, double nx, double ny, double center, double halfWidth) {
        return clip(clip(polygon, nx, ny, center + halfWidth), -nx, -ny, -center + halfWidth);
    }

    /** Clip nx*x + ny*y <= limit. Circle and clips remain convex with outward-facing winding. */
    private static List<Point> clip(List<Point> polygon, double nx, double ny, double limit) {
        if (polygon.isEmpty()) return List.of();
        List<Point> result = new ArrayList<>();
        Point previous = polygon.getLast();
        double previousDistance = nx * previous.x + ny * previous.y - limit;
        for (Point current : polygon) {
            double distance = nx * current.x + ny * current.y - limit;
            if ((distance <= 0) != (previousDistance <= 0)) {
                double t = previousDistance / (previousDistance - distance);
                result.add(new Point(previous.x + (current.x - previous.x) * t,
                    previous.y + (current.y - previous.y) * t));
            }
            if (distance <= 0) result.add(current);
            previous = current;
            previousDistance = distance;
        }
        return result;
    }

    private static List<Quad> triangulate(List<Point> polygon, int color) {
        List<Quad> result = new ArrayList<>();
        for (int i = 1; i + 1 < polygon.size(); i += 2) {
            // Pair adjacent fan triangles; the final odd triangle has a repeated last vertex.
            result.add(new Quad(position(polygon.getFirst()), position(polygon.get(i)),
                position(polygon.get(i + 1)), position(polygon.get(Math.min(i + 2, polygon.size() - 1))), color));
        }
        return List.copyOf(result);
    }

    private static Point position(Point p) { return new Point(p.x + CENTER_X, p.y + CENTER_Y); }

    static double wrapRoll(double degrees) {
        double wrapped = degrees % 360.0D;
        if (wrapped >= 180.0D) wrapped -= 360.0D;
        if (wrapped < -180.0D) wrapped += 360.0D;
        return wrapped;
    }

    static double clampPitch(double degrees) {
        return Math.clamp(degrees, -90.0D, 90.0D);
    }

    record Point(double x, double y) {}
    record Quad(Point a, Point b, Point c, Point d, int color) {}
}
