package cn.or15.cargoverse.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoRailGroupStateTest {
    @Test
    void indexesConnectedGroupsAndOnlyExposesOuterCaptureEndpoints() {
        CargoRailGroupState state = new CargoRailGroupState();
        BlockPos first = new BlockPos(0, 0, 0);
        BlockPos junction = new BlockPos(1, 0, 0);
        BlockPos last = new BlockPos(2, 0, 0);
        RailGroup left = group(first, junction);
        RailGroup right = group(junction, last);

        state.add(left);
        state.add(right);
        state.rebuildCaptureEndpoints(state.groups());

        assertEquals(Set.of(left.pathId, right.pathId), state.pathIdsConnectedTo(Set.of(junction)));
        assertEquals(2, state.captureEndpoints().size());
        assertEquals(Set.of(first, last), state.captureEndpoints().stream()
            .map(RailEndpoint::node).collect(java.util.stream.Collectors.toSet()));
    }

    @Test
    void removingAPathClearsItsIndexesPowerAndTickState() {
        CargoRailGroupState state = new CargoRailGroupState();
        RailGroup group = group(new BlockPos(0, 0, 0), new BlockPos(1, 0, 0));
        state.add(group);
        state.setPowered(group, true);
        assertTrue(state.beginTick(group, 10L));
        assertFalse(state.beginTick(group, 10L));

        state.remove(Set.of(group.pathId));
        state.removeObsoletePower(Set.of(group.pathId), Set.of());
        state.forgetTicks(Set.of(group.pathId));

        assertEquals(0, state.groupCount());
        assertFalse(state.isPowered(group));
        assertTrue(state.beginTick(group, 10L));
    }

    private static RailGroup group(BlockPos first, BlockPos second) {
        return new RailGroup(null, UUID.randomUUID(), Direction.Axis.X,
            new Vector3d(1, 0, 0), new Vector3d(), 0.0D, 1.0D,
            List.of(first, second), first, null);
    }
}
