package cn.or15.cargoverse.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CargoRailTopologyIndexTest {
    @Test
    void returnsOnlyComponentsReachableFromDirtyNodes() {
        CargoRailPathSavedData.Path first = path(new BlockPos(0, 0, 0), new BlockPos(10, 0, 0));
        CargoRailPathSavedData.Path second = path(new BlockPos(10, 0, 0), new BlockPos(20, 0, 0));
        CargoRailPathSavedData.Path unrelated = path(new BlockPos(100, 0, 0), new BlockPos(110, 0, 0));
        CargoRailTopologyIndex index = new CargoRailTopologyIndex(List.of(first, second, unrelated));

        CargoRailTopologyIndex.Component component = index.componentFrom(Set.of(new BlockPos(10, 0, 0)));

        assertEquals(Set.of(first.id(), second.id()), component.pathIds());
        assertEquals(Set.of(first.startNode(), first.endNode(), second.endNode()), component.nodes());
    }

    @Test
    void multipleSeedsCoverComponentsSplitByARemovedPath() {
        CargoRailPathSavedData.Path left = path(new BlockPos(0, 0, 0), new BlockPos(10, 0, 0));
        CargoRailPathSavedData.Path right = path(new BlockPos(20, 0, 0), new BlockPos(30, 0, 0));
        CargoRailTopologyIndex index = new CargoRailTopologyIndex(List.of(left, right));

        CargoRailTopologyIndex.Component component = index.componentFrom(
            Set.of(new BlockPos(10, 0, 0), new BlockPos(20, 0, 0)));

        assertEquals(Set.of(left.id(), right.id()), component.pathIds());
    }

    @Test
    void runtimeReadsAllPathsOnlyDuringInitialIndexBuild() {
        CargoRailTopologyRuntime runtime = new CargoRailTopologyRuntime();
        AtomicInteger fullReads = new AtomicInteger();
        CargoRailTopologyRuntime.Update initial = runtime.poll(() -> {
            fullReads.incrementAndGet();
            return List.of();
        });
        CargoRailPathSavedData.Path path = path(BlockPos.ZERO, new BlockPos(10, 0, 0));
        runtime.addPaths(List.of(path));
        runtime.markDirty(BlockPos.ZERO);

        CargoRailTopologyRuntime.Update incremental = runtime.poll(() -> {
            throw new AssertionError("incremental topology update must not rescan all saved paths");
        });

        assertEquals(1, fullReads.get());
        assertEquals(true, initial.full());
        assertEquals(false, incremental.full());
        assertEquals(Set.of(path.id()), incremental.component().pathIds());
    }

    private static CargoRailPathSavedData.Path path(BlockPos start, BlockPos end) {
        Vec3 startPoint = Vec3.atCenterOf(start);
        Vec3 endPoint = Vec3.atCenterOf(end);
        return new CargoRailPathSavedData.Path(UUID.randomUUID(), start, end, startPoint, endPoint,
            startPoint, endPoint, startPoint, Direction.UP, Direction.UP);
    }
}
