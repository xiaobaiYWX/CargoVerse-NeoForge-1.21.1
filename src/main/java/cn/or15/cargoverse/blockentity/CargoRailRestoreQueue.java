package cn.or15.cargoverse.blockentity;

import net.minecraft.core.BlockPos;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Bounded retry queue with exponential backoff for persisted rail attachments. */
final class CargoRailRestoreQueue<T> {
    private final Map<BlockPos, Entry<T>> entries = new HashMap<>();

    void enqueue(BlockPos key, T value, long gameTime) {
        this.entries.putIfAbsent(key.immutable(), new Entry<>(value, gameTime));
    }

    List<Map.Entry<BlockPos, Entry<T>>> snapshot() {
        return List.copyOf(this.entries.entrySet());
    }

    void remove(BlockPos key) {
        this.entries.remove(key);
    }

    void remove(BlockPos key, Entry<T> expected) {
        this.entries.remove(key, expected);
    }

    void expedite(BlockPos key) {
        Entry<T> entry = this.entries.get(key);
        if (entry != null) entry.nextAttemptTick = 0L;
    }

    void expediteAll() {
        for (Entry<T> entry : this.entries.values()) entry.nextAttemptTick = 0L;
    }

    static final class Entry<T> {
        final T value;
        long nextAttemptTick;
        int attempts;

        private Entry(T value, long nextAttemptTick) {
            this.value = value;
            this.nextAttemptTick = nextAttemptTick;
        }

        void backoff(long gameTime, long maximumDelay) {
            this.attempts++;
            this.nextAttemptTick = gameTime + Math.min(maximumDelay, 1L << Math.min(this.attempts, 7));
        }
    }
}
