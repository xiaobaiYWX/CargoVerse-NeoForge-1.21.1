package cn.or15.cargoverse.physics;

import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Linear mapping from a redstone interval to an integer mass interval in Kpg. */
public record MassTrimSettings(int minSignal, int maxSignal, int minMass, int maxMass) {
    public static final int SIGNAL_LIMIT = 15;
    public static final int MASS_LIMIT = 150;
    public static final MassTrimSettings DEFAULT = new MassTrimSettings(0, SIGNAL_LIMIT, 0, SIGNAL_LIMIT);
    public static final StreamCodec<ByteBuf, MassTrimSettings> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, MassTrimSettings::minSignal,
        ByteBufCodecs.VAR_INT, MassTrimSettings::maxSignal,
        ByteBufCodecs.VAR_INT, MassTrimSettings::minMass,
        ByteBufCodecs.VAR_INT, MassTrimSettings::maxMass, MassTrimSettings::new);

    public MassTrimSettings {
        if (!valid(minSignal, maxSignal, minMass, maxMass)) {
            throw new IllegalArgumentException("Invalid mass trim mapping");
        }
    }

    public int massAt(int signal) {
        if (signal >= maxSignal) return maxMass;
        if (signal <= minSignal) return minMass;
        int span = maxSignal - minSignal;
        int offset = (signal - minSignal) * (maxMass - minMass);
        return minMass + (offset + span - 1) / span;
    }

    public CompoundTag save() {
        var tag = new CompoundTag();
        tag.putInt("MinSignal", minSignal);
        tag.putInt("MaxSignal", maxSignal);
        tag.putInt("MinMass", minMass);
        tag.putInt("MaxMass", maxMass);
        return tag;
    }

    public static MassTrimSettings load(CompoundTag tag) {
        if (tag.isEmpty()) return DEFAULT;
        int minSignal = tag.getInt("MinSignal"), maxSignal = tag.getInt("MaxSignal");
        int minMass = tag.getInt("MinMass"), maxMass = tag.getInt("MaxMass");
        return valid(minSignal, maxSignal, minMass, maxMass)
            ? new MassTrimSettings(minSignal, maxSignal, minMass, maxMass) : DEFAULT;
    }

    private static boolean valid(int minSignal, int maxSignal, int minMass, int maxMass) {
        return 0 <= minSignal && minSignal <= maxSignal && maxSignal <= SIGNAL_LIMIT
            && 0 <= minMass && minMass <= maxMass && maxMass <= MASS_LIMIT;
    }
}
