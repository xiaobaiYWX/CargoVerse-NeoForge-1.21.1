package cn.or15.cargoverse.playertrade.enclosure;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;

/** Server-timed opening, release, hold and closing for both leaves. */
public record EnclosureDoorMotion(long start, long release, long close, float initialOpening) {
    private static final int OPEN_TICKS = 6;
    private static final int HOLD_TICKS = 10;
    private static final int CLOSE_TICKS = 6;
    private static final int SETTLE_TICKS = 7;
    private static final float OPEN_OVERSHOOT = 0.14F;
    private static final float CLOSE_OVERSHOOT = 0.065F;

    public static EnclosureDoorMotion begin(long now, EnclosureDoorMotion previous) {
        if (previous != null) {
            if (now < previous.release()) return previous;
            if (now < previous.close()) {
                return new EnclosureDoorMotion(previous.start(), previous.release(), now + HOLD_TICKS,
                    previous.initialOpening());
            }
        }
        float initial = previous == null ? 0 : previous.opening(now, 0);
        long release = now + (long) Math.ceil((1 - initial) * OPEN_TICKS);
        return new EnclosureDoorMotion(now, release, release + HOLD_TICKS, initial);
    }

    public float opening(long tick, float partialTick) {
        if (tick < release) {
            return Mth.lerp(swing((tick - start + partialTick) / (release - start)),
                initialOpening, 1 + OPEN_OVERSHOOT);
        }
        if (tick < close) {
            return release == start ? 1 : Mth.lerp(settle(tick - release + partialTick), 1 + OPEN_OVERSHOOT, 1);
        }

        float closing = tick - close + partialTick;
        if (closing < CLOSE_TICKS) return Mth.lerp(swing(closing / CLOSE_TICKS), 1, -CLOSE_OVERSHOOT);
        return Mth.lerp(settle(closing - CLOSE_TICKS), -CLOSE_OVERSHOOT, 0);
    }

    private static float swing(float progress) {
        float time = Mth.clamp(progress, 0, 1);
        float travel = time * time;
        return travel * (2 - travel);
    }

    private static float settle(float elapsed) {
        float progress = Mth.clamp(elapsed / SETTLE_TICKS, 0, 1);
        return progress * progress * (3 - 2 * progress);
    }

    public boolean finished(long tick) {
        return tick >= close + CLOSE_TICKS + SETTLE_TICKS;
    }

    public CompoundTag write() {
        var tag = new CompoundTag();
        tag.putLong("Start", start);
        tag.putLong("Release", release);
        tag.putLong("Close", close);
        tag.putFloat("InitialOpening", initialOpening);
        return tag;
    }

    public static EnclosureDoorMotion read(CompoundTag tag) {
        return new EnclosureDoorMotion(tag.getLong("Start"), tag.getLong("Release"),
            tag.getLong("Close"), tag.getFloat("InitialOpening"));
    }
}
