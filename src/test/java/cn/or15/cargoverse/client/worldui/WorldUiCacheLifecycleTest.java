package cn.or15.cargoverse.client.worldui;

import cn.or15.cargoverse.client.gui.instrument.InstrumentStateCache;
import cn.or15.cargoverse.worldui.SurfaceAnchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorldUiCacheLifecycleTest {
    @Test void logoutImmediatelyReleasesAnimationsEvenWithoutAnotherClientTick() {
        var animation = new InstrumentStateCache<>(key -> new Object());
        var state = animation.stateFor(10);
        WorldUiCacheLifecycle.logout(null);
        assertEquals(0, animation.size());
        assertNotSame(state, animation.stateFor(10));
    }

    @Test void resourceReloadInvalidatesGeometryWithoutRestartingAnimationInstances() {
        var animation = new InstrumentStateCache<>(key -> new Object());
        var state = animation.stateFor(10);
        var anchor = new SurfaceAnchor(BlockPos.ZERO, "main", Vec3.ZERO,
            new Vec3(1, 0, 0), new Vec3(0, -1, 0), new Vec3(0, 0, 1), 1, 1, 16, 16, Direction.SOUTH);
        var geometry = WorldUiSurfaceGeometry.of(anchor);
        WorldUiCacheLifecycle.RELOAD_LISTENER.onResourceManagerReload(null);
        assertSame(state, animation.stateFor(10));
        assertNotSame(geometry, WorldUiSurfaceGeometry.of(anchor));
    }
}
