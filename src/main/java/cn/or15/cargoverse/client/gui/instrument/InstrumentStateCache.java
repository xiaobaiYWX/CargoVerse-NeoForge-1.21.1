package cn.or15.cargoverse.client.gui.instrument;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.LongFunction;

/**
 * Small access-ordered cache for per-target instrument state. Renderers can keep animation state
 * independent for each block without retaining entries for every block seen during the session.
 */
public final class InstrumentStateCache<S> {
    public static final int DEFAULT_MAXIMUM_SIZE = 256;

    private final LongFunction<? extends S> factory;
    private final Map<Long, S> states;

    public InstrumentStateCache(LongFunction<? extends S> factory) {
        this(DEFAULT_MAXIMUM_SIZE, factory);
    }

    public InstrumentStateCache(int maximumSize, LongFunction<? extends S> factory) {
        if (maximumSize < 1) {
            throw new IllegalArgumentException("maximumSize must be positive");
        }
        this.factory = Objects.requireNonNull(factory, "factory");
        this.states = new LinkedHashMap<>(16, 0.75F, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Long, S> eldest) {
                return size() > maximumSize;
            }
        };
    }

    public synchronized S stateFor(long key) {
        return this.states.computeIfAbsent(key, ignored -> Objects.requireNonNull(
            this.factory.apply(key), "factory result"));
    }

    public synchronized int size() {
        return this.states.size();
    }

    public synchronized void clear() {
        this.states.clear();
    }
}
