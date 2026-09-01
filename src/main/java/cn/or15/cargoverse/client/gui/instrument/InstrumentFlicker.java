package cn.or15.cargoverse.client.gui.instrument;

/** Shared high-frequency, low-amplitude brightness modulation for luminous instruments. */
final class InstrumentFlicker {
    private static final long INTERVAL_NANOS = 33_333_333L;
    private static final double MIN_BRIGHTNESS = 0.88D;

    private InstrumentFlicker() {
    }

    static int color(int color, long nowNanos) {
        long frame = Math.floorDiv(nowNanos, INTERVAL_NANOS);
        long mixed = frame * 0x9E3779B97F4A7C15L + 0x632BE59BD9B4E019L;
        double sample = ((mixed >>> 56) & 0xFFL) / 255.0D;
        double brightness = MIN_BRIGHTNESS + (1.0D - MIN_BRIGHTNESS) * sample;
        int alpha = color >>> 24;
        int red = scaleChannel(color >>> 16, brightness);
        int green = scaleChannel(color >>> 8, brightness);
        int blue = scaleChannel(color, brightness);
        return alpha << 24 | red << 16 | green << 8 | blue;
    }

    private static int scaleChannel(int shiftedColor, double brightness) {
        return (int) Math.round((shiftedColor & 0xFF) * brightness);
    }
}
