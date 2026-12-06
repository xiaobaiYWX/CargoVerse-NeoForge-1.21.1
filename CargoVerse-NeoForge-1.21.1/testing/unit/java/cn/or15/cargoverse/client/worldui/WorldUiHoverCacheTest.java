package cn.or15.cargoverse.client.worldui;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.SurfaceRect;
import dev.ryanhcode.sable.companion.math.Pose3d;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorldUiHoverCacheTest {
    private static SurfaceAnchor anchor(String id, Vec3 origin, double width) {
        return new SurfaceAnchor(BlockPos.ZERO, id, origin, new Vec3(1, 0, 0),
            new Vec3(0, -1, 0), new Vec3(0, 0, 1), width, 1, 128, 128, Direction.SOUTH);
    }
    private static final SurfaceAnchor PANEL = anchor("main", Vec3.ZERO, 1);

    @Test void frameResetReusesStorageWithoutKeepingOldRaysHitsOrStructurePoses() {
        var pose = new Pose3d();
        var lookups = new AtomicInteger();
        var cache = new WorldUiHoverCache(new Vec3(.25, -.25, 2), new Vec3(0, 0, -1), pos -> {
            lookups.incrementAndGet();
            return new WorldUiHoverCache.Space(pose, false);
        });
        assertTrue(cache.hit(PANEL, 5).isPresent());
        pose.position().set(100, 0, 0);
        cache.reset(new Vec3(100.75, -.75, 2), new Vec3(0, 0, -1));
        assertEquals(0, cache.intersections());
        var moved = cache.hit(PANEL, 5).orElseThrow();
        assertEquals(96, moved.canvasX(), 1e-8);
        assertEquals(96, moved.canvasY(), 1e-8);
        assertEquals(2, lookups.get());
        cache.reset(new Vec3(.25, -.25, 2), new Vec3(0, 0, -1));
        assertTrue(cache.hit(PANEL, 5).isEmpty());
    }

    @Test void thousandsOfComponentsShareTheSameHitAndControllerTransform() {
        var lookups = new AtomicInteger();
        var cache = new WorldUiHoverCache(new Vec3(.25, -.25, 2), new Vec3(0, 0, -1), pos -> {
            lookups.incrementAndGet();
            return new WorldUiHoverCache.Space(null, false);
        });
        var first = cache.hit(PANEL, 5);
        for (int i = 0; i < 4096; i++) assertSame(first, cache.hit(PANEL, 5));
        var hit = first.orElseThrow();
        assertTrue(new SurfaceRect(0, 0, 64, 64).contains(hit.canvasX(), hit.canvasY()));
        assertFalse(new SurfaceRect(64, 64, 64, 64).contains(hit.canvasX(), hit.canvasY()));
        cache.hit(anchor("second", new Vec3(0, 0, -.1), 1), 5);
        assertEquals(1, lookups.get());
        assertEquals(2, cache.intersections());
    }

    @Test void missesAreAlsoCachedButTheNextFrameUsesTheNewRay() {
        var cache = new WorldUiHoverCache(new Vec3(.5, -.5, 2), new Vec3(1, 0, 0),
            pos -> new WorldUiHoverCache.Space(null, false));
        for (int i = 0; i < 4096; i++) assertTrue(cache.hit(PANEL, 5).isEmpty());
        assertEquals(1, cache.intersections());
        var nextFrame = new WorldUiHoverCache(new Vec3(.5, -.5, 2), new Vec3(0, 0, -1),
            pos -> new WorldUiHoverCache.Space(null, false));
        assertTrue(nextFrame.hit(PANEL, 5).isPresent());
    }

    @Test void distantBackFacingRemovedAndInvalidRaysDoNotIntersect() {
        for (Vec3 eye : new Vec3[] {new Vec3(.5, -.5, 20), new Vec3(.5, -.5, -2), new Vec3(20, 0, 1)}) {
            var cache = new WorldUiHoverCache(eye, new Vec3(0, 0, -1),
                pos -> new WorldUiHoverCache.Space(null, false));
            assertTrue(cache.hit(PANEL, 5).isEmpty());
            assertEquals(0, cache.intersections());
        }
        var removed = new WorldUiHoverCache(new Vec3(.5, -.5, 2), new Vec3(0, 0, -1),
            pos -> new WorldUiHoverCache.Space(null, true));
        assertTrue(removed.hit(PANEL, 5).isEmpty());
        assertEquals(0, removed.intersections());
        var invalid = new WorldUiHoverCache(new Vec3(.5, -.5, 2), Vec3.ZERO,
            pos -> { fail("Invalid ray must not look up structure space"); return null; });
        assertTrue(invalid.hit(PANEL, 5).isEmpty());
    }

    @Test void reachChangesAreNotHiddenByPreviouslyCachedMisses() {
        var cache = new WorldUiHoverCache(new Vec3(.5, -.5, 2), new Vec3(0, 0, -1),
            pos -> new WorldUiHoverCache.Space(null, false));
        assertTrue(cache.hit(PANEL, 1).isEmpty());
        assertTrue(cache.hit(PANEL, 3).isPresent());
        assertTrue(cache.hit(PANEL, 1).isEmpty());
        assertEquals(1, cache.intersections());
    }

    @Test void broadPhaseUsesTheActualOverhangingRectangleRatherThanControllerDistance() {
        var overhang = anchor("wide", new Vec3(100, 0, 0), 20);
        assertTrue(WorldUiHoverCache.mayReach(overhang, new Vec3(119, -.5, 2), 3));
        assertFalse(WorldUiHoverCache.mayReach(overhang, new Vec3(124, -.5, 2), 3));
    }

    @Test void tiltedScaledMovingStructuresKeepWorldReachAndCanvasCoordinates() {
        for (double angle : new double[] {0, .7, Math.PI, -1.2}) {
            var pose = new Pose3d();
            pose.position().set(120, 70, -39);
            pose.orientation().rotateXYZ(angle, .9, angle);
            pose.scale().set(2, 3, .5);
            Vec3 localEye = new Vec3(.25, -.75, 4);
            Vec3 worldEye = pose.transformPosition(localEye);
            Vec3 worldHit = pose.transformPosition(new Vec3(.25, -.75, 0));
            var cache = new WorldUiHoverCache(worldEye, worldHit.subtract(worldEye),
                pos -> new WorldUiHoverCache.Space(pose, false));
            assertTrue(cache.hit(PANEL, 1.9).isEmpty());
            var hit = cache.hit(PANEL, 2.1).orElseThrow();
            assertEquals(32, hit.canvasX(), 1e-8);
            assertEquals(96, hit.canvasY(), 1e-8);
            assertEquals(0, worldHit.distanceTo(hit.worldLocation()), 1e-8);
        }
    }
}
