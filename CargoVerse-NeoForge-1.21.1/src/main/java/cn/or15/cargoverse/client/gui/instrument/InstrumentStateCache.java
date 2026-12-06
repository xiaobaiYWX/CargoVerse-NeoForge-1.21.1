package cn.or15.cargoverse.client.gui.instrument;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.LongFunction;
import java.util.function.LongSupplier;

/**
 * Retains recently rendered targets, rather than evicting active animations at a fixed LRU limit.
 * Idle entries expire and the client lifecycle clears all states when the world changes.
 */
public final class InstrumentStateCache<S> {
    public static final long IDLE_NANOS = 10_000_000_000L;
    private static final List<WeakReference<InstrumentStateCache<?>>> CACHES = new ArrayList<>();

    private final LongFunction<? extends S> factory;
    private final LongSupplier clock;
    private final Long2ObjectLinkedOpenHashMap<Entry<S>> states;

    public InstrumentStateCache(LongFunction<? extends S> factory) {
        this(256, factory);
    }

    /** Capacity is an allocation hint, not a limit on simultaneously visible instruments. */
    public InstrumentStateCache(int initialCapacity, LongFunction<? extends S> factory) {
        this(initialCapacity, factory, System::nanoTime);
    }

    InstrumentStateCache(int initialCapacity, LongFunction<? extends S> factory, LongSupplier clock) {
        if (initialCapacity < 1) throw new IllegalArgumentException("initialCapacity must be positive");
        this.factory = Objects.requireNonNull(factory, "factory");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.states = new Long2ObjectLinkedOpenHashMap<>(initialCapacity);
        synchronized (CACHES) { CACHES.add(new WeakReference<>(this)); }
    }

    public synchronized S stateFor(long key) {
        long now = clock.getAsLong();
        Entry<S> entry = states.getAndMoveToLast(key);
        if (entry == null || now - entry.lastAccess >= IDLE_NANOS || now - entry.lastAccess < 0) {
            entry = new Entry<>(Objects.requireNonNull(factory.apply(key), "factory result"), now);
            states.putAndMoveToLast(key, entry);
        } else entry.lastAccess = now;
        return entry.value;
    }

    public synchronized int size() {
        return this.states.size();
    }

    public synchronized void clear() {
        this.states.clear();
    }

    synchronized void prune() {
        long now = clock.getAsLong();
        var entries = states.values().iterator();
        while (entries.hasNext()) {
            long elapsed = now - entries.next().lastAccess;
            if (elapsed >= 0 && elapsed < IDLE_NANOS) break;
            entries.remove();
        }
    }

    /** Once-per-second maintenance also runs when no instruments are being rendered. */
    public static void maintainAll(boolean clear) {
        synchronized (CACHES) {
            CACHES.removeIf(reference -> {
                var cache = reference.get();
                if (cache == null) return true;
                if (clear) cache.clear(); else cache.prune();
                return false;
            });
        }
    }

    private static final class Entry<S> {
        final S value;
        long lastAccess;
        Entry(S value, long lastAccess) { this.value = value; this.lastAccess = lastAccess; }
    }
}
