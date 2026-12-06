package cn.or15.cargoverse.worldui;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorldUiTargetCacheTest {
    private static final ResourceLocation DEFINITION = ResourceLocation.parse("cargoverse:cache_test");

    @Test
    void dataRevisionsReuseGeometryButLayoutChangesRebuildIt() {
        var cache = new WorldUiTargetCache();
        Object layout = new Object();
        AtomicInteger builds = new AtomicInteger();
        Supplier<List<SurfaceAnchor>> build = () -> {
            builds.incrementAndGet();
            return List.of(anchor());
        };
        var initial = cache.get(BlockPos.ZERO, layout, DEFINITION, 1L, 0.0D, build);
        for (int i = 0; i < 1000; i++) assertSame(initial,
            cache.get(BlockPos.ZERO, layout, DEFINITION, 1L, 0.0D, build));
        var revised = cache.get(BlockPos.ZERO, layout, DEFINITION, 2L, 0.0D, build);
        assertEquals(2L, revised.revision());
        assertNotSame(initial, revised);
        assertSame(initial.surfaces().getFirst(), revised.surfaces().getFirst());
        assertEquals(1, builds.get());
        var sliderMoved = cache.get(BlockPos.ZERO, layout, DEFINITION, 2L, 0.5D, build);
        assertNotSame(revised.surfaces().getFirst(), sliderMoved.surfaces().getFirst());
        var rotated = cache.get(BlockPos.ZERO, new Object(), DEFINITION, 2L, 0.5D, build);
        assertNotSame(sliderMoved, rotated);
        cache.get(BlockPos.ZERO, layout, ResourceLocation.parse("cargoverse:other"), 2L, 0.5D, build);
        assertEquals(4, builds.get());
    }

    private static SurfaceAnchor anchor() {
        return new SurfaceAnchor(BlockPos.ZERO, "main", Vec3.ZERO,
            new Vec3(1, 0, 0), new Vec3(0, -1, 0), new Vec3(0, 0, 1),
            1, 1, 100, 100, Direction.SOUTH);
    }
}
