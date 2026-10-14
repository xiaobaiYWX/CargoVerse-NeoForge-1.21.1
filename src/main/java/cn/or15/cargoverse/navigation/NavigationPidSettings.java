package cn.or15.cargoverse.navigation;

import net.minecraft.nbt.CompoundTag;

/** Gains operate on degrees and seconds, and produce a signed fraction of input RPM. */
public record NavigationPidSettings(double p, double i, double d, double deadZone) {
    public static final double MIN_DEAD_ZONE = 0.5D;
    public static final double MAX_DEAD_ZONE = 180.0D;
    public static final double MAX_GAIN = 100.0D;
    public static final NavigationPidSettings DEFAULT = new NavigationPidSettings(0.05D, 0, 0, 1.5D);

    public NavigationPidSettings {
        if (!valid(p, i, d, deadZone)) throw new IllegalArgumentException("Invalid navigation PID settings");
    }

    public static boolean valid(double p, double i, double d, double deadZone) {
        return gain(p) && gain(i) && gain(d) && Double.isFinite(deadZone)
            && deadZone >= MIN_DEAD_ZONE && deadZone <= MAX_DEAD_ZONE;
    }

    private static boolean gain(double value) {
        return Double.isFinite(value) && value >= 0 && value <= MAX_GAIN;
    }

    public CompoundTag toTag() {
        var tag = new CompoundTag();
        tag.putDouble("P", p);
        tag.putDouble("I", i);
        tag.putDouble("D", d);
        tag.putDouble("DeadZone", deadZone);
        return tag;
    }

    public static NavigationPidSettings fromTag(CompoundTag tag) {
        if (!tag.contains("P", net.minecraft.nbt.Tag.TAG_ANY_NUMERIC)
            || !tag.contains("I", net.minecraft.nbt.Tag.TAG_ANY_NUMERIC)
            || !tag.contains("D", net.minecraft.nbt.Tag.TAG_ANY_NUMERIC)
            || !tag.contains("DeadZone", net.minecraft.nbt.Tag.TAG_ANY_NUMERIC)) return DEFAULT;
        double p = tag.getDouble("P"), i = tag.getDouble("I"), d = tag.getDouble("D");
        double deadZone = tag.getDouble("DeadZone");
        return valid(p, i, d, deadZone) ? new NavigationPidSettings(p, i, d, deadZone) : DEFAULT;
    }
}
