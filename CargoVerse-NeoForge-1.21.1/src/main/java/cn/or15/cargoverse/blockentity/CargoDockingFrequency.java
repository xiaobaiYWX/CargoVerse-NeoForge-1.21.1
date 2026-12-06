package cn.or15.cargoverse.blockentity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** A-Z bands and 0-9 channels, packed as band * 10 + channel for menus and group identity. */
public final class CargoDockingFrequency {
    public static final int BAND_COUNT = 26;
    public static final int CHANNEL_COUNT = 10;
    public static final int MAX = BAND_COUNT * CHANNEL_COUNT - 1;

    private CargoDockingFrequency() {}

    public static boolean isValid(int value) { return value >= 0 && value <= MAX; }
    public static int band(int value) { return value / CHANNEL_COUNT; }
    public static int channel(int value) { return value % CHANNEL_COUNT; }

    public static int encode(int band, int channel) {
        if (band < 0 || band >= BAND_COUNT || channel < 0 || channel >= CHANNEL_COUNT)
            throw new IllegalArgumentException("Invalid docking band/channel");
        return band * CHANNEL_COUNT + channel;
    }

    public static String format(int value) {
        if (!isValid(value)) throw new IllegalArgumentException("Invalid docking frequency");
        return Character.toString((char) ('A' + band(value))) + "-" + channel(value);
    }

    public static void write(CompoundTag tag, int value) {
        if (!isValid(value)) throw new IllegalArgumentException("Invalid docking frequency");
        tag.putInt("DockingBand", band(value));
        tag.putInt("DockingChannel", channel(value));
    }

    public static int read(CompoundTag tag) {
        if (tag.contains("DockingBand") || tag.contains("DockingChannel")) {
            if (!tag.contains("DockingBand", Tag.TAG_INT) || !tag.contains("DockingChannel", Tag.TAG_INT)) return 0;
            int band = tag.getInt("DockingBand"), channel = tag.getInt("DockingChannel");
            return band >= 0 && band < BAND_COUNT && channel >= 0 && channel < CHANNEL_COUNT
                ? encode(band, channel) : 0;
        }
        return 0;
    }
}
