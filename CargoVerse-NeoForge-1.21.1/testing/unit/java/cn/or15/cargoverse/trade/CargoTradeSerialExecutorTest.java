package cn.or15.cargoverse.trade;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoTradeSerialExecutorTest {
    @Test
    void sameServerNeverRunsTwoCargoTradesAtOnce() throws Exception {
        Object server = new Object();
        AtomicInteger active = new AtomicInteger();
        AtomicInteger maximum = new AtomicInteger();
        CountDownLatch start = new CountDownLatch(1);
        List<Integer> results = new ArrayList<>();
        List<Future<Integer>> futures = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(4)) {
            for (int i = 0; i < 12; i++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return CargoTradeSerialExecutor.executeFor(server, () -> {
                        int now = active.incrementAndGet();
                        maximum.accumulateAndGet(now, Math::max);
                        try {
                            return results.size();
                        } finally {
                            results.add(1);
                            active.decrementAndGet();
                        }
                    });
                }));
            }
            start.countDown();
            executor.shutdown();
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS));
        }
        for (Future<Integer> future : futures) assertTrue(future.get() >= 0);
        assertEquals(1, maximum.get());
        assertEquals(12, results.size());
    }
}
