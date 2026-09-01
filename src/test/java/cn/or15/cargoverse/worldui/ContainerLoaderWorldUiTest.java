package cn.or15.cargoverse.worldui;

import cn.or15.cargoverse.worldui.terminal.ContainerLoaderSurfaces;
import cn.or15.cargoverse.worldui.terminal.ContainerLoaderWorldUi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ContainerLoaderWorldUiTest {
    @Test
    void authoredVerticalAndAngledPanelsRemainFacingThePlayer() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            var surfaces = ContainerLoaderSurfaces.create(BlockPos.ZERO, facing);
            assertEquals(8, surfaces.size());
            assertEquals(Set.of("top", "console", "previous_cargo",
                "next_cargo", "amount", "previous_container",
                "next_container", "load"), surfaces.stream()
                .map(SurfaceAnchor::surfaceId).collect(Collectors.toSet()));

            SurfaceAnchor top = surfaces.stream()
                .filter(value -> "top".equals(value.surfaceId()))
                .findFirst().orElseThrow();
            assertEquals(ContainerLoaderWorldUi.TOP_WIDTH, top.canvasWidth());
            assertEquals(ContainerLoaderWorldUi.TOP_HEIGHT, top.canvasHeight());
            assertEquals(44.0D / 16.0D, top.worldWidth(), 1.0E-8D);
            assertEquals(11.0D / 16.0D, top.worldHeight(), 1.0E-8D);
            Vec3 expectedNormal = Vec3.atLowerCornerOf(facing.getNormal());
            assertEquals(expectedNormal.x, top.normal().x, 1.0E-8D);
            assertEquals(expectedNormal.y, top.normal().y, 1.0E-8D);
            assertEquals(expectedNormal.z, top.normal().z, 1.0E-8D);

            SurfaceAnchor console = surfaces.stream()
                .filter(value -> "console".equals(value.surfaceId()))
                .findFirst().orElseThrow();
            assertEquals(ContainerLoaderWorldUi.CONSOLE_WIDTH,
                console.canvasWidth());
            assertEquals(ContainerLoaderWorldUi.CONSOLE_HEIGHT,
                console.canvasHeight());
            assertEquals(40.0D / 16.0D, console.worldWidth(), 1.0E-8D);
            assertEquals(11.0D / 16.0D, console.worldHeight(), 1.0E-8D);
            assertTrue(console.normal().y > 0.0D);
            assertTrue(console.down().y < 0.0D);

            SurfaceAnchor previousContainer = surfaces.stream()
                .filter(value -> "previous_container".equals(value.surfaceId()))
                .findFirst().orElseThrow();
            Vec3 expectedButtonCenter = rotateFacing(
                new Vec3(29.0D / 16.0D, 28.5D / 16.0D,
                    ContainerLoaderWorldUi.TOP_BUTTON_FACE_Z_MCPX / 16.0D),
                facing);
            Vec3 actualButtonCenter = previousContainer.origin()
                .add(previousContainer.right().scale(
                    previousContainer.worldWidth() * 0.5D))
                .add(previousContainer.down().scale(
                    previousContainer.worldHeight() * 0.5D));
            assertEquals(expectedButtonCenter.x, actualButtonCenter.x, 1.0E-8D);
            assertEquals(expectedButtonCenter.y, actualButtonCenter.y, 1.0E-8D);
            assertEquals(expectedButtonCenter.z, actualButtonCenter.z, 1.0E-8D);
            assertVec(rotateFacingVector(new Vec3(1.0D, 0.0D, 0.0D),
                facing), previousContainer.right());
            assertVec(new Vec3(0.0D, 1.0D, 0.0D),
                previousContainer.down());
            assertEquals(0.26D,
                15.5D - ContainerLoaderWorldUi.TOP_BUTTON_FACE_Z_MCPX,
                1.0E-8D);

            SurfaceAnchor slider = surfaces.stream()
                .filter(value -> "amount".equals(value.surfaceId()))
                .findFirst().orElseThrow();
            assertEquals(1.0D / 16.0D, slider.worldWidth(), 1.0E-8D);
            assertEquals(2.5D / 16.0D, slider.worldHeight(), 1.0E-8D);
            assertTrue(slider.normal().y > 0.0D);

            SurfaceAnchor previousCargo = surfaces.stream()
                .filter(value -> "previous_cargo".equals(value.surfaceId()))
                .findFirst().orElseThrow();
            assertVec(rotateFacingVector(new Vec3(1.0D, 0.0D, 0.0D),
                facing), previousCargo.right());
            assertVec(rotateFacingVector(rotateX(
                new Vec3(0.0D, 0.0D, 1.0D), -22.5D), facing),
                previousCargo.down());

            SurfaceAnchor load = surfaces.stream()
                .filter(value -> "load".equals(value.surfaceId()))
                .findFirst().orElseThrow();
            assertEquals(4.0D / 16.0D, load.worldWidth(), 1.0E-8D);
            assertEquals(3.0D / 16.0D, load.worldHeight(), 1.0E-8D);
            assertTrue(load.normal().y > 0.0D);
            assertVec(rotateFacingVector(new Vec3(-1.0D, 0.0D, 0.0D),
                facing), load.right());
            assertVec(rotateFacingVector(rotateX(
                new Vec3(0.0D, 0.0D, -1.0D), -22.5D), facing),
                load.down());
        }
    }

    private static void assertVec(Vec3 expected, Vec3 actual) {
        assertEquals(expected.x, actual.x, 1.0E-8D);
        assertEquals(expected.y, actual.y, 1.0E-8D);
        assertEquals(expected.z, actual.z, 1.0E-8D);
    }

    private static Vec3 rotateFacing(Vec3 point, Direction facing) {
        Vec3 pivot = new Vec3(0.5D, 0.0D, 0.5D);
        Vec3 relative = point.subtract(pivot);
        double angle = Math.toRadians(switch (facing) {
            case EAST -> 270.0D;
            case SOUTH -> 180.0D;
            case WEST -> 90.0D;
            default -> 0.0D;
        });
        double cosine = Math.cos(angle);
        double sine = Math.sin(angle);
        return pivot.add(new Vec3(
            relative.x * cosine + relative.z * sine,
            relative.y,
            -relative.x * sine + relative.z * cosine));
    }

    private static Vec3 rotateFacingVector(Vec3 vector, Direction facing) {
        return rotateFacing(vector.add(0.5D, 0.0D, 0.5D), facing)
            .subtract(0.5D, 0.0D, 0.5D);
    }

    private static Vec3 rotateX(Vec3 vector, double degrees) {
        double angle = Math.toRadians(degrees);
        double cosine = Math.cos(angle);
        double sine = Math.sin(angle);
        return new Vec3(vector.x,
            vector.y * cosine - vector.z * sine,
            vector.y * sine + vector.z * cosine);
    }
}
