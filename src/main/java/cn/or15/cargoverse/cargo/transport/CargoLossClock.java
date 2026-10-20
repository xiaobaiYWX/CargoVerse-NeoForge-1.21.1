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

    public Settlement settle(long gameTime, int remainingItems) {
        if (gameTime < refreshedAt || remainingItems < 0) {
            throw new IllegalArgumentException("Invalid cargo clock settlement");
        }
        long elapsed = gameTime - refreshedAt;
        long due = elapsed <= schedule.protectionTicks() ? 0
            : (elapsed - schedule.protectionTicks()) / schedule.intervalTicks();
        if (due < settledIntervals) throw new IllegalArgumentException("Cargo time moved backwards");
        long unpaid = due - settledIntervals;
        // Bound before multiplying: arbitrarily long chunk unloads cannot overflow or loop.
        long intervalsToEmpty = (remainingItems + (long)schedule.itemsPerInterval() - 1)
            / schedule.itemsPerInterval();
        int lost = unpaid >= intervalsToEmpty ? remainingItems
            : Math.toIntExact(unpaid * schedule.itemsPerInterval());
        return new Settlement(new CargoLossClock(schedule, refreshedAt, due),
            remainingItems - lost, lost);
    }

    /** Settle OLD items first; an actual successful positive append alone starts fresh protection. */
    public Replenishment replenish(long gameTime, int remainingItems, int addedItems, int capacity) {
        if (addedItems <= 0 || capacity < 0) throw new IllegalArgumentException("Not an actual replenishment");
        Settlement settled = settle(gameTime, remainingItems);
        int combined = Math.addExact(settled.remainingItems(), addedItems);
        if (combined > capacity) throw new IllegalArgumentException("Cargo capacity exceeded");
        return new Replenishment(schedule.start(gameTime), combined, settled.lostItems());
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putLong("ProtectionTicks", schedule.protectionTicks());
        tag.putLong("IntervalTicks", schedule.intervalTicks());
        tag.putInt("ItemsPerInterval", schedule.itemsPerInterval());
        tag.putLong("RefreshedAt", refreshedAt);
        tag.putLong("SettledIntervals", settledIntervals);
        return tag;
    }

    public static CargoLossClock load(CompoundTag tag) {
        for (String field : new String[]{"ProtectionTicks", "IntervalTicks", "RefreshedAt", "SettledIntervals"}) {
            if (!tag.contains(field, Tag.TAG_LONG)) throw new IllegalArgumentException("Missing cargo clock " + field);
        }
        if (!tag.contains("ItemsPerInterval", Tag.TAG_INT)) throw new IllegalArgumentException("Missing loss count");
        return new CargoLossClock(new CargoLossSchedule(tag.getLong("ProtectionTicks"),
            tag.getLong("IntervalTicks"), tag.getInt("ItemsPerInterval")),
            tag.getLong("RefreshedAt"), tag.getLong("SettledIntervals"));
    }

    public record Settlement(CargoLossClock clock, int remainingItems, int lostItems) {}
    public record Replenishment(CargoLossClock clock, int remainingItems, int lostItems) {}
}
