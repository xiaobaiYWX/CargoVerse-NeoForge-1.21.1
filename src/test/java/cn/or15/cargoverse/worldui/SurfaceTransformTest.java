package cn.or15.cargoverse.worldui;

import cn.or15.cargoverse.block.TradeMapTableOrientation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SurfaceTransformTest {
    @Test
    void projectsVerticalAndHorizontalFacesIntoTheSameCanvasSpace() {
        List<Case> cases = List.of(
            new Case(Direction.NORTH, new Vec3(1, 1, 0), axis(Direction.WEST), axis(Direction.DOWN), new Vec3(.75, .75, 0)),
            new Case(Direction.SOUTH, new Vec3(0, 1, 1), axis(Direction.EAST), axis(Direction.DOWN), new Vec3(.25, .75, 1)),
            new Case(Direction.EAST, new Vec3(1, 1, 1), axis(Direction.NORTH), axis(Direction.DOWN), new Vec3(1, .75, .75)),
            new Case(Direction.WEST, new Vec3(0, 1, 0), axis(Direction.SOUTH), axis(Direction.DOWN), new Vec3(0, .75, .25)),
            new Case(Direction.UP, new Vec3(0, 1, 0), axis(Direction.EAST), axis(Direction.SOUTH), new Vec3(.25, 1, .25)),
            new Case(Direction.DOWN, new Vec3(1, 0, 0), axis(Direction.WEST), axis(Direction.SOUTH), new Vec3(.75, 0, .25))
        );

        for (Case testCase : cases) {
            SurfaceAnchor anchor = anchor(testCase);
            SurfaceHit hit = SurfaceTransform.hit(anchor, testCase.hit,
                testCase.face, 0.0001).orElseThrow();
            assertEquals(25.0, hit.canvasX(), 0.0001, testCase.face.toString());
            assertEquals(25.0, hit.canvasY(), 0.0001, testCase.face.toString());
            assertEquals(testCase.hit, SurfaceTransform.canvasToWorld(anchor,
                hit.canvasX(), hit.canvasY(), 0.0));
        }
    }

    @Test
    void acceptsTheSharedScreenOrientationForEveryBlockFace() {
        for (Direction face : Direction.values()) {
            assertDoesNotThrow(() -> new SurfaceAnchor(BlockPos.ZERO, "main",
                Vec3.ZERO, axis(TradeMapTableOrientation.right(face)),
                axis(TradeMapTableOrientation.down(face)), axis(face),
                1, 1, 16, 16, face), face.toString());
        }
    }

    @Test
    void rejectsWrongFaceOffPlaneAndInvalidAxes() {
        Case north = new Case(Direction.NORTH, new Vec3(1, 1, 0),
            axis(Direction.WEST), axis(Direction.DOWN), new Vec3(.75, .75, 0));
        SurfaceAnchor anchor = anchor(north);
        assertTrue(SurfaceTransform.hit(anchor, north.hit, Direction.SOUTH, .01).isEmpty());
        assertTrue(SurfaceTransform.hit(anchor, north.hit.add(0, 0, .2),
            Direction.NORTH, .01).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> new SurfaceAnchor(
            BlockPos.ZERO, "main", Vec3.ZERO, new Vec3(2, 0, 0),
            axis(Direction.DOWN), axis(Direction.NORTH), 1, 1,
            100, 100, Direction.NORTH));
    }

    private static SurfaceAnchor anchor(Case value) {
        Vec3 normal = axis(value.face);
        return new SurfaceAnchor(BlockPos.ZERO, "main", value.origin,
            value.right, value.down, normal, 1, 1, 100, 100, value.face);
    }

    private static Vec3 axis(Direction direction) {
        return new Vec3(direction.getStepX(), direction.getStepY(), direction.getStepZ());
    }

    private record Case(Direction face, Vec3 origin, Vec3 right,
                        Vec3 down, Vec3 hit) {
    }
}
