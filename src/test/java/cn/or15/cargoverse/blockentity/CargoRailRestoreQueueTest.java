package cn.or15.cargoverse.blockentity;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoRailRestoreQueueTest {
    @Test
    void usesBoundedExponentialBackoff() {
        CargoRailRestoreQueue<String> queue = new CargoRailRestoreQueue<>();
        queue.enqueue(BlockPos.ZERO, "attachment", 100L);
        CargoRailRestoreQueue.Entry<String> entry = queue.snapshot().getFirst().getValue();

        entry.backoff(100L, 32L);
        assertEquals(102L, entry.nextAttemptTick);
        for (int i = 0; i < 10; i++) entry.backoff(100L, 32L);
        assertEquals(132L, entry.nextAttemptTick);
    }

    @Test
    void enqueueIsIdempotentAndExpeditePreservesPayload() {
        CargoRailRestoreQueue<String> queue = new CargoRailRestoreQueue<>();
        queue.enqueue(BlockPos.ZERO, "first", 50L);
        queue.enqueue(BlockPos.ZERO, "second", 70L);
        queue.expedite(BlockPos.ZERO);

        assertEquals(1, queue.snapshot().size());
        assertEquals("first", queue.snapshot().getFirst().getValue().value);
        assertEquals(0L, queue.snapshot().getFirst().getValue().nextAttemptTick);
        queue.remove(BlockPos.ZERO);
        assertTrue(queue.snapshot().isEmpty());
    }
}
