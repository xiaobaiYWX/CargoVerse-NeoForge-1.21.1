package cn.or15.cargoverse.client.gui.instrument;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InstrumentStateCacheTest {
    @Test
    void keepsOneStatePerKeyAndEvictsTheLeastRecentlyUsedEntry() {
        AtomicInteger sequence = new AtomicInteger();
        InstrumentStateCache<State> cache = new InstrumentStateCache<>(2,
            ignored -> new State(sequence.incrementAndGet()));

        State first = cache.stateFor(1L);
        State second = cache.stateFor(2L);
        assertSame(first, cache.stateFor(1L));

        cache.stateFor(3L);
        assertEquals(2, cache.size());
        assertNotSame(second, cache.stateFor(2L));
    }

    @Test
    void validatesCapacityAndCanBeCleared() {
        assertThrows(IllegalArgumentException.class,
            () -> new InstrumentStateCache<>(0, ignored -> new State(0)));
        InstrumentStateCache<State> cache = new InstrumentStateCache<>(1,
            State::new);
        cache.stateFor(7L);
        cache.clear();
        assertEquals(0, cache.size());
    }

    private record State(long value) {
    }
}
