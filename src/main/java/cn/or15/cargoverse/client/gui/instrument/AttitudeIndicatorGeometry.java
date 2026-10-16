package cn.or15.cargoverse.client.gui.instrument;

import java.util.ArrayList;
import java.util.List;

/** Native-pixel circular mask and horizon geometry shared by GUI and world rendering. */
final class AttitudeIndicatorGeometry {
    static final double CENTER_X = 64.0D;
    static final double CENTER_Y = 61.0D;
    static final double RADIUS = 55.0D;
    static final double PIXELS_PER_DEGREE = 1.5D;
    static final int SKY = 0xFF328FBD;
    static final int GROUND = 0xFF694419;
    static final int MARK = 0xFFF4D786;
    static final int EMPTY = 0xFF25282A;

    private AttitudeIndicatorGeometry() {}

    static List<Span> spans(double rollDegrees, double pitchDegrees) {
        boolean available = Double.isFinite(rollDegrees) && Double.isFinite(pitchDegrees);
        double roll = Math.toRadians(available ? wrapRoll(rollDegrees) : 0.0D);
        double cosine = Math.cos(roll);
        double sine = Math.sin(roll);
        double offset = available ? clampPitch(pitchDegrees) * PIXELS_PER_DEGREE : 0.0D;
        List<Span> result = new ArrayList<>();
        for (int y = (int) (CENTER_Y - RADIUS); y < CENTER_Y + RADIUS; y++) {
            double dy = y + 0.5D - CENTER_Y;
            double extent = Math.sqrt(RADIUS * RADIUS - dy * dy);
            int left = (int) Math.ceil(CENTER_X - extent - 0.5D);
            int right = (int) Math.floor(CENTER_X + extent - 0.5D) + 1;
            int start = left;
            int previous = 0;
            for (int x = left; x < right; x++) {
                double dx = x + 0.5D - CENTER_X;
                int color = available ? colorAt(cosine * dx - sine * dy,
                    sine * dx + cosine * dy - offset) : EMPTY;
                if (x > left && color != previous) {
                    result.add(new Span(start, y, x - start, previous));
                    start = x;
                }
                previous = color;
            }
            if (right > start) result.add(new Span(start, y, right - start, previous));
        }
        return result;
    }

    static int colorAt(double horizontal, double vertical) {
        if (Math.abs(vertical) < 0.75D) return MARK;
        long step = Math.round(vertical / (5.0D * PIXELS_PER_DEGREE));
        if (step != 0 && Math.abs(vertical - step * 5.0D * PIXELS_PER_DEGREE) < 0.6D
            && Math.abs(horizontal) < (step % 2 == 0 ? 18.0D : 4.0D)) return MARK;
        return vertical < 0.0D ? SKY : GROUND;
    }

    static double wrapRoll(double degrees) {
        double wrapped = degrees % 360.0D;
        if (wrapped >= 180.0D) wrapped -= 360.0D;
        if (wrapped < -180.0D) wrapped += 360.0D;
        return wrapped;
    }

    static double clampPitch(double degrees) {
        return Math.clamp(degrees, -90.0D, 90.0D);
    }

    record Span(int x, int y, int width, int color) {}
}
