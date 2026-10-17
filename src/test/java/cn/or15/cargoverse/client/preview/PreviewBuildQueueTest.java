package cn.or15.cargoverse.client.preview;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PreviewBuildQueueTest {
    @Test
    void workBudgetIsGlobalFairAndCompletionIsNotRepeated() {
        var queue = new PreviewBuildQueue();
        List<Integer> order = new ArrayList<>();
        AtomicInteger first = new AtomicInteger(), second = new AtomicInteger();
        queue.add(() -> { order.add(1); return first.incrementAndGet() == 3; });
        queue.add(() -> { order.add(2); return second.incrementAndGet() == 2; });
        assertEquals(3, queue.pump(3, 100, () -> 0));
        assertEquals(List.of(1, 2, 1), order);
        assertEquals(2, queue.pump(3, 100, () -> 0));
        assertEquals(List.of(1, 2, 1, 2, 1), order);
        assertEquals(0, queue.size());
        assertEquals(0, queue.pump(512, 100, () -> 0));
    }

    @Test
    void elapsedTimeStopsSchedulingAndClearDropsPendingWork() {
        var queue = new PreviewBuildQueue();
        AtomicLong clock = new AtomicLong();
        AtomicInteger steps = new AtomicInteger();
        queue.add(() -> { clock.addAndGet(10); steps.incrementAndGet(); return false; });
        assertEquals(3, queue.pump(1000, 30, clock::get));
        assertEquals(3, steps.get());
        assertEquals(1, queue.size());
        queue.clear();
        assertEquals(0, queue.pump(1000, 30, clock::get));
    }
}
