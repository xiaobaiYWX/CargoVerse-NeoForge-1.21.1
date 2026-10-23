package cn.or15.cargoverse.cargo.transport;

import java.util.Objects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Persistable game-time clock; protection expires before the first complete loss interval. */
public record CargoLossClock(CargoLossSchedule schedule, long refreshedAt, long settledIntervals) {
    public CargoLossClock {
        Objects.requireNonNull(schedule, "schedule");
        if (refreshedAt < 0 || settledIntervals < 0) throw new IllegalArgumentException("Negative cargo clock");
    }

    public Settlement settle(long gameTime, int remainingAmount) {
        if (gameTime < refreshedAt || remainingAmount < 0) {
            throw new IllegalArgumentException("Invalid cargo clock settlement");
        }
        long elapsed = gameTime - refreshedAt;
        long due = elapsed <= schedule.protectionTicks() ? 0
            : (elapsed - schedule.protectionTicks()) / schedule.intervalTicks();
        if (due < settledIntervals) throw new IllegalArgumentException("Cargo time moved backwards");
        long unpaid = due - settledIntervals;
        // Bound before multiplying: arbitrarily long chunk unloads cannot overflow or loop.
        long intervalsToEmpty = (remainingAmount + (long)schedule.amountPerInterval() - 1)
            / schedule.amountPerInterval();
        int lost = unpaid >= intervalsToEmpty ? remainingAmount
            : Math.toIntExact(unpaid * schedule.amountPerInterval());
        return new Settlement(new CargoLossClock(schedule, refreshedAt, due),
            remainingAmount - lost, lost);
    }

    /** Settle the old native amount first; an actual successful append alone starts fresh protection. */
    public Replenishment replenish(long gameTime, int remainingAmount, int addedAmount, int capacity) {
        if (addedAmount <= 0 || capacity < 0) throw new IllegalArgumentException("Not an actual replenishment");
        Settlement settled = settle(gameTime, remainingAmount);
        int combined = Math.addExact(settled.remainingAmount(), addedAmount);
        if (combined > capacity) throw new IllegalArgumentException("Cargo capacity exceeded");
        return new Replenishment(schedule.start(gameTime), combined, settled.lostAmount());
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putLong("ProtectionTicks", schedule.protectionTicks());
        tag.putLong("IntervalTicks", schedule.intervalTicks());
        tag.putInt("AmountPerInterval", schedule.amountPerInterval());
        tag.putLong("RefreshedAt", refreshedAt);
        tag.putLong("SettledIntervals", settledIntervals);
        return tag;
    }

    public static CargoLossClock load(CompoundTag tag) {
        for (String field : new String[]{"ProtectionTicks", "IntervalTicks", "RefreshedAt", "SettledIntervals"}) {
            if (!tag.contains(field, Tag.TAG_LONG)) throw new IllegalArgumentException("Missing cargo clock " + field);
        }
        if (!tag.contains("AmountPerInterval", Tag.TAG_INT)) throw new IllegalArgumentException("Missing loss count");
        return new CargoLossClock(new CargoLossSchedule(tag.getLong("ProtectionTicks"),
            tag.getLong("IntervalTicks"), tag.getInt("AmountPerInterval")),
            tag.getLong("RefreshedAt"), tag.getLong("SettledIntervals"));
    }

    public record Settlement(CargoLossClock clock, int remainingAmount, int lostAmount) {}
    public record Replenishment(CargoLossClock clock, int remainingAmount, int lostAmount) {}
}
