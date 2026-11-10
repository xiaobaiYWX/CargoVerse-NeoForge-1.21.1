package cn.or15.cargoverse.client.gui.instrument;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InstrumentStateCacheTest {
    @Test
    void denseContinuousRenderingNeverEvictsActiveStates() {
        AtomicInteger sequence = new AtomicInteger();
        AtomicLong now = new AtomicLong();
        InstrumentStateCache<State> cache = new InstrumentStateCache<>(256,
            ignored -> new State(sequence.incrementAndGet()), now::get);
        State[] states = new State[1024];
        for (int i = 0; i < states.length; i++) states[i] = cache.stateFor(i);
        for (int frame = 0; frame < 1200; frame++) {
            now.addAndGet(16_666_667L);
            for (int i = 0; i < states.length; i++) assertSame(states[i], cache.stateFor(i));
            if (frame % 60 == 0) cache.prune();
        }
        assertEquals(1024, sequence.get());
        assertEquals(1024, cache.size());
    }

    @Test
    void expiresIdleEntriesWithoutEvictingRecentlyVisibleOnes() {
        AtomicLong now = new AtomicLong();
        var cache = new InstrumentStateCache<>(2, State::new, now::get);
        State idle = cache.stateFor(1L);
        State live = cache.stateFor(2L);
        now.set(InstrumentStateCache.IDLE_NANOS - 1L);
        assertSame(live, cache.stateFor(2L));
        now.incrementAndGet();
        cache.prune();
        assertEquals(1, cache.size());
        assertSame(live, cache.stateFor(2L));
        assertNotSame(idle, cache.stateFor(1L));
        now.addAndGet(InstrumentStateCache.IDLE_NANOS);
        cache.prune();
        assertEquals(0, cache.size());
    }

    @Test
    void expiresOnAccessEvenIfPeriodicMaintenanceWasPaused() {
        AtomicLong now = new AtomicLong();
        var cache = new InstrumentStateCache<>(1, State::new, now::get);
        var before = cache.stateFor(7L);
        now.set(InstrumentStateCache.IDLE_NANOS);
        assertNotSame(before, cache.stateFor(7L));
    }

    @Test
    void sessionChangeClearsEveryLiveCache() {
        var first = new InstrumentStateCache<>(State::new);
        var second = new InstrumentStateCache<>(State::new);
        var before = first.stateFor(1L);
        second.stateFor(1L);
        InstrumentStateCache.maintainAll(true);
        assertEquals(0, first.size());
        assertEquals(0, second.size());
        assertNotSame(before, first.stateFor(1L));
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
