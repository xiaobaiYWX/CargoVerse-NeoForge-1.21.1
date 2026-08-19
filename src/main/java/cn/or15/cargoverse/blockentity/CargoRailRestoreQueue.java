package cn.or15.cargoverse.blockentity;

import net.minecraft.core.BlockPos;

import java.util.AbstractMap;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.PriorityQueue;

/** Bounded retry queue with exponential backoff for persisted rail attachments. */
final class CargoRailRestoreQueue<T> {
    private final Map<BlockPos, Entry<T>> entries = new HashMap<>();
    private final PriorityQueue<Scheduled<T>> schedule = new PriorityQueue<>(
        Comparator.comparingLong((Scheduled<T> queued) -> queued.nextAttemptTick)
            .thenComparingLong(queued -> queued.sequence));
    private long nextSequence;

    void enqueue(BlockPos key, T value, long gameTime) {
        BlockPos immutableKey = key.immutable();
        if (this.entries.containsKey(immutableKey)) return;
        Entry<T> entry = new Entry<>(value, gameTime);
        this.entries.put(immutableKey, entry);
        this.schedule(immutableKey, entry);
    }

    Map.Entry<BlockPos, Entry<T>> pollDue(long gameTime) {
        while (!this.schedule.isEmpty()) {
            Scheduled<T> queued = this.schedule.peek();
            Entry<T> current = this.entries.get(queued.key);
            if (current != queued.entry || current.revision != queued.revision) {
                this.schedule.remove();
                continue;
            }
            if (queued.nextAttemptTick > gameTime) return null;
            this.schedule.remove();
            return new AbstractMap.SimpleImmutableEntry<>(queued.key, current);
        }
        return null;
    }

    void remove(BlockPos key) {
        this.entries.remove(key);
    }

    void remove(BlockPos key, Entry<T> expected) {
        this.entries.remove(key, expected);
    }

    void expedite(BlockPos key) {
        Entry<T> entry = this.entries.get(key);
        if (entry != null && entry.nextAttemptTick != 0L) {
            entry.nextAttemptTick = 0L;
            this.reschedule(key, entry);
        }
    }

    void expediteAll() {
        for (Map.Entry<BlockPos, Entry<T>> queued : this.entries.entrySet()) {
            Entry<T> entry = queued.getValue();
            if (entry.nextAttemptTick == 0L) continue;
            entry.nextAttemptTick = 0L;
            this.reschedule(queued.getKey(), entry);
        }
    }

    void retry(BlockPos key, Entry<T> expected, long gameTime, long maximumDelay) {
        if (this.entries.get(key) != expected) return;
        expected.backoff(gameTime, maximumDelay);
        this.reschedule(key, expected);
    }

    int size() {
        return this.entries.size();
    }

    private void reschedule(BlockPos key, Entry<T> entry) {
        entry.revision++;
        this.schedule(key, entry);
    }

    private void schedule(BlockPos key, Entry<T> entry) {
        this.schedule.add(new Scheduled<>(key, entry, entry.nextAttemptTick,
            entry.revision, this.nextSequence++));
    }

    static final class Entry<T> {
        final T value;
        long nextAttemptTick;
        int attempts;
        long revision;

        private Entry(T value, long nextAttemptTick) {
            this.value = value;
            this.nextAttemptTick = nextAttemptTick;
        }

        void backoff(long gameTime, long maximumDelay) {
            this.attempts++;
            this.nextAttemptTick = gameTime + Math.min(maximumDelay, 1L << Math.min(this.attempts, 7));
        }
    }

    private record Scheduled<T>(BlockPos key, Entry<T> entry, long nextAttemptTick,
                                long revision, long sequence) {
    }
}
