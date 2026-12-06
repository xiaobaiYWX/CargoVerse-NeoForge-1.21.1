package cn.or15.cargoverse.blockentity;

import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DockingEndpointSpatialTrackerTest {
    @Test
    void oneStructureTransformMovesEveryMemberAcrossChunks() {
        DockingEndpointSpatialTracker<String> tracker = new DockingEndpointSpatialTracker<>();
        UUID structure = UUID.randomUUID();
        tracker.register("first", structure, new Vec3(1, 0, 1), new Vec3(1, 0, 1));
        tracker.register("second", structure, new Vec3(2, 0, 2), new Vec3(2, 0, 2));
        AtomicInteger samples = new AtomicInteger();

        tracker.refreshBudget(10L, 256, ignored -> {
            samples.incrementAndGet();
            return local -> local.add(32, 0, 0);
        });

        assertEquals(1, samples.get(), "A structure pose must be sampled once for all endpoints");
        assertTrue(tracker.inChunk(ChunkPos.asLong(0, 0)).isEmpty());
        assertEquals(2, tracker.inChunk(ChunkPos.asLong(2, 0)).size());
    }

    @Test
    void sourceRefreshAndBudgetRefreshAreDeduplicatedWithinTick() {
        DockingEndpointSpatialTracker<String> tracker = new DockingEndpointSpatialTracker<>();
        UUID structure = UUID.randomUUID();
        tracker.register("endpoint", structure, Vec3.ZERO, Vec3.ZERO);
        AtomicInteger samples = new AtomicInteger();
        DockingEndpointSpatialTracker.TransformResolver resolver = ignored -> {
            samples.incrementAndGet();
            return local -> local.add(16, 0, 0);
        };

        tracker.refreshStructure("endpoint", 20L, resolver);
        tracker.refreshBudget(20L, 256, resolver);

        assertEquals(1, samples.get());
        assertEquals(new Vec3(16, 0, 0), tracker.globalPosition("endpoint"));
    }

    @Test
    void movementPollingHonorsTheEndpointBudgetAcrossStructures() {
        DockingEndpointSpatialTracker<String> tracker = new DockingEndpointSpatialTracker<>();
        tracker.register("first", UUID.randomUUID(), Vec3.ZERO, Vec3.ZERO);
        tracker.register("second", UUID.randomUUID(), Vec3.ZERO, Vec3.ZERO);
        tracker.register("third", UUID.randomUUID(), Vec3.ZERO, Vec3.ZERO);
        AtomicInteger samples = new AtomicInteger();

        tracker.refreshBudget(30L, 1, ignored -> {
            samples.incrementAndGet();
            return local -> local;
        });
        tracker.refreshBudget(30L, 1, ignored -> {
            samples.incrementAndGet();
            return local -> local;
        });

        assertEquals(1, samples.get(), "Multiple searches in one tick must share one movement budget");
    }

    @Test
    void oneLargeStructureCannotExceedTheEndpointBudget() {
        DockingEndpointSpatialTracker<String> tracker = new DockingEndpointSpatialTracker<>();
        UUID structure = UUID.randomUUID();
        tracker.register("first", structure, Vec3.ZERO, Vec3.ZERO);
        tracker.register("second", structure, Vec3.ZERO, Vec3.ZERO);
        tracker.register("third", structure, Vec3.ZERO, Vec3.ZERO);
        AtomicInteger projections = new AtomicInteger();

        tracker.refreshBudget(40L, 2, ignored -> local -> {
            projections.incrementAndGet();
            return local.add(16, 0, 0);
        });

        assertEquals(2, projections.get());
        assertEquals(2, tracker.inChunk(ChunkPos.asLong(1, 0)).size());
        assertEquals(1, tracker.inChunk(ChunkPos.asLong(0, 0)).size());
    }

    @Test
    void unresolvedRegistrationCanBeUpgradedToAMovingStructure() {
        DockingEndpointSpatialTracker<String> tracker = new DockingEndpointSpatialTracker<>();
        UUID structure = UUID.randomUUID();
        tracker.register("endpoint", null, Vec3.ZERO, Vec3.ZERO);

        tracker.register("endpoint", structure, new Vec3(2, 0, 2), Vec3.ZERO);
        tracker.refreshBudget(50L, 1, ignored -> local -> local.add(32, 0, 0));

        assertTrue(tracker.matches("endpoint", structure, new Vec3(2, 0, 2)));
        assertEquals(new Vec3(34, 0, 2), tracker.globalPosition("endpoint"));
    }
}
