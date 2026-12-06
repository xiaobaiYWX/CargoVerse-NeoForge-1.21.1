package cn.or15.cargoverse.maintenance;

import net.minecraft.nbt.CompoundTag;

public final class SavedDataLimits {
    public static final int FORMAT_VERSION = 1;
    public static final int MAX_ENTRIES = 100_000;
    public static final int MAX_ORPHANS = 100_000;
    public static final int MAX_STRING_LENGTH = 1_024;
    public static final int MAX_AFFIX_STATE_CHARS = 65_536;

    private SavedDataLimits() {}

    public static String string(CompoundTag tag, String key) {
        String value = tag.getString(key);
        return value.length() <= MAX_STRING_LENGTH ? value : value.substring(0, MAX_STRING_LENGTH);
    }

    public static CompoundTag compound(CompoundTag tag, String key) {
        if (!tag.contains(key, net.minecraft.nbt.Tag.TAG_COMPOUND)) return new CompoundTag();
        CompoundTag value = tag.getCompound(key);
        return value.toString().length() <= MAX_AFFIX_STATE_CHARS ? value.copy() : new CompoundTag();
    }
}
