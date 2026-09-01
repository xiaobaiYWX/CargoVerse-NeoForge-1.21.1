package cn.or15.cargoverse.worldui;

import cn.or15.cargoverse.worldui.terminal.CargoUnloaderSurfaces;
import cn.or15.cargoverse.worldui.terminal.CargoUnloaderWorldUi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoUnloaderWorldUiTest {
    @Test
    void namedPanelsAndPackagedControlsFollowEveryFacing() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            var surfaces = CargoUnloaderSurfaces.create(BlockPos.ZERO, facing, 42);
            assertEquals(Set.of("cargo_icon", "good_name", "total_price",
                    "price_delta", "container_name", "cargo_name",
                    "capacity", "integrity", "amount", "unload"),
                surfaces.stream().map(SurfaceAnchor::surfaceId)
                    .collect(Collectors.toSet()));
            SurfaceAnchor top = surfaces.stream()
                .filter(value -> "good_name".equals(value.surfaceId()))
                .findFirst().orElseThrow();
            assertEquals(184, top.canvasWidth());
            assertEquals(23.0D / 16.0D, top.worldWidth(), 1.0E-8D);
            SurfaceAnchor console = surfaces.stream()
                .filter(value -> "container_name".equals(value.surfaceId()))
                .findFirst().orElseThrow();
            assertEquals(24, console.canvasHeight());
            assertEquals(28.0D / 16.0D, console.worldWidth(), 1.0E-8D);
            assertTrue(console.normal().y > 0.0D);
            assertTrue(console.down().y < 0.0D);
            SurfaceAnchor slider = surfaces.stream()
                .filter(value -> "amount".equals(value.surfaceId()))
                .findFirst().orElseThrow();
            assertEquals(1.0D / 16.0D, slider.worldWidth(), 1.0E-8D);
            SurfaceAnchor button = surfaces.stream()
                .filter(value -> "unload".equals(value.surfaceId()))
                .findFirst().orElseThrow();
            assertEquals(4.0D / 16.0D, button.worldWidth(), 1.0E-8D);
            assertEquals(3.0D / 16.0D, button.worldHeight(), 1.0E-8D);
        }
    }

    @Test
    void unloadHitPlaneCenterMatchesTheRenderedButtonCenter() {
        SurfaceAnchor button = CargoUnloaderSurfaces.create(BlockPos.ZERO,
                Direction.NORTH, 1).stream()
            .filter(value -> "unload".equals(value.surfaceId()))
            .findFirst().orElseThrow();
        Vec3 actual = button.origin()
            .add(button.right().scale(button.worldWidth() * 0.5D))
            .add(button.down().scale(button.worldHeight() * 0.5D));
        Vec3 expected = CargoUnloaderSurfaces.rotateAroundX(
            CargoUnloaderSurfaces.UNLOAD_BUTTON_CENTER,
            CargoUnloaderSurfaces.LOWER_PANEL_PIVOT,
            CargoUnloaderSurfaces.LOWER_PANEL_ANGLE).scale(1.0D / 16.0D);
        assertEquals(expected.x, actual.x, 1.0E-8D);
        assertEquals(expected.y, actual.y, 1.0E-8D);
        assertEquals(expected.z, actual.z, 1.0E-8D);
    }
}
