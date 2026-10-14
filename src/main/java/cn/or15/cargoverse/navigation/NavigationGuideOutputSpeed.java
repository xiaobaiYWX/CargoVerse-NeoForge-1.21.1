package cn.or15.cargoverse.navigation;

/** Quantize the PID demand to practical Create RPM steps; actual gear ratios remain Create's job. */
public final class NavigationGuideOutputSpeed {
    public static final int MAX_RPM = 256;

    public static int quantize(float requested, float input) {
        if (!Float.isFinite(requested) || !Float.isFinite(input)) return 0;
        int limit = (int) Math.min(MAX_RPM, Math.floor(Math.abs(input)));
        int magnitude = Math.min(limit, Math.round(Math.abs(requested)));
        return requested < 0 ? -magnitude : magnitude;
    }

    private NavigationGuideOutputSpeed() {}
}
