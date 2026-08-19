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
        CargoRailRestoreQueue.Entry<String> entry = queue.pollDue(100L).getValue();

        queue.retry(BlockPos.ZERO, entry, 100L, 32L);
        assertEquals(102L, entry.nextAttemptTick);
        for (int i = 0; i < 10; i++) queue.retry(BlockPos.ZERO, entry, 100L, 32L);
        assertEquals(132L, entry.nextAttemptTick);
    }

    @Test
    void enqueueIsIdempotentAndExpeditePreservesPayload() {
        CargoRailRestoreQueue<String> queue = new CargoRailRestoreQueue<>();
        queue.enqueue(BlockPos.ZERO, "first", 50L);
        queue.enqueue(BlockPos.ZERO, "second", 70L);
        queue.expedite(BlockPos.ZERO);

        assertEquals(1, queue.size());
        assertEquals("first", queue.pollDue(0L).getValue().value);
        queue.remove(BlockPos.ZERO);
        assertEquals(0, queue.size());
    }

    @Test
    void onlyDueEntriesAreVisitedInScheduleOrder() {
        CargoRailRestoreQueue<String> queue = new CargoRailRestoreQueue<>();
        BlockPos late = new BlockPos(1, 0, 0);
        BlockPos early = new BlockPos(2, 0, 0);
        queue.enqueue(late, "late", 100L);
        queue.enqueue(early, "early", 20L);

        assertEquals("early", queue.pollDue(20L).getValue().value);
        assertTrue(queue.pollDue(20L) == null);
        assertEquals("late", queue.pollDue(100L).getValue().value);
    }
}
