package cn.or15.cargoverse.worldui;

import cn.or15.cargoverse.worldui.terminal.CargoUnloaderSurfaces;
import cn.or15.cargoverse.worldui.terminal.CargoUnloaderWorldUi;
import cn.or15.cargoverse.worldui.button.WorldUiButtonInstance;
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
                    "capacity", "integrity", "amount", "unload",
                    "previous_container", "next_container"),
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
        Vec3 interactionCenter = center(button);
        Vec3 modelCenter = CargoUnloaderSurfaces.rotateAroundX(
            CargoUnloaderSurfaces.UNLOAD_BUTTON_CENTER,
            CargoUnloaderSurfaces.CONTROL_PANEL_PIVOT,
            CargoUnloaderSurfaces.LOWER_PANEL_ANGLE).scale(1.0D / 16.0D);
        double offset = CargoUnloaderWorldUi.UNLOAD_BUTTON.component()
            .modelFrame().interactionOffsetMcpx() / 16.0D;
        assertVec(modelCenter.add(button.normal().scale(offset)),
            interactionCenter);
        assertVec(modelCenter, interactionCenter.subtract(
            button.normal().scale(offset)));
        assertTrue(CargoUnloaderSurfaces.UNLOAD_BUTTON_CENTER.z > 0.5D);
    }

    @Test
    void sliderHighlightRecoversTheAuthoredMovingThumbPose() {
        double requestedUnits = 61.0D;
        SurfaceAnchor slider = CargoUnloaderSurfaces.create(BlockPos.ZERO,
                Direction.NORTH, requestedUnits).stream()
            .filter(value -> "amount".equals(value.surfaceId()))
            .findFirst().orElseThrow();
        var instance = CargoUnloaderWorldUi.AMOUNT_SLIDER;
        var frame = instance.component().modelFrame();
        Vec3 recoveredModelOrigin = slider.origin()
            .subtract(slider.right().scale(
                instance.thumbStartMcpx(requestedUnits) / 16.0D))
            .subtract(slider.down().scale(
                frame.thumbDownOffsetMcpx() / 16.0D))
            .subtract(slider.normal().scale(
                frame.thumbFaceHeightMcpx() / 16.0D));
        Vec3 expectedModelOrigin = CargoUnloaderSurfaces.rotateAroundX(
            CargoUnloaderSurfaces.SLIDER_MODEL_ORIGIN,
            CargoUnloaderSurfaces.CONTROL_PANEL_PIVOT,
            CargoUnloaderSurfaces.LOWER_PANEL_ANGLE).scale(1.0D / 16.0D);

        assertVec(expectedModelOrigin, recoveredModelOrigin);
        assertEquals(instance.component().thumbWidthMcpx() / 16.0D,
            slider.worldWidth(), 1.0E-8D);
        assertEquals(instance.component().thumbDepthMcpx() / 16.0D,
            slider.worldHeight(), 1.0E-8D);
    }

    @Test
    void containerSelectorHitPlanesMatchTheirRenderedCenters() {
        var surfaces = CargoUnloaderSurfaces.create(BlockPos.ZERO,
            Direction.NORTH, 1);
        assertButtonCenter(surfaces, "previous_container",
            CargoUnloaderSurfaces.PREVIOUS_CONTAINER_BUTTON_CENTER,
            CargoUnloaderWorldUi.PREVIOUS_CONTAINER_BUTTON);
        assertButtonCenter(surfaces, "next_container",
            CargoUnloaderSurfaces.NEXT_CONTAINER_BUTTON_CENTER,
            CargoUnloaderWorldUi.NEXT_CONTAINER_BUTTON);
        assertEquals(2.5D,
            CargoUnloaderSurfaces.CONTAINER_SELECTOR_UP_OFFSET_MCPX,
            1.0E-8D);
        assertEquals(11.0D,
            CargoUnloaderSurfaces.PREVIOUS_CONTAINER_BUTTON_CENTER.z,
            1.0E-8D);
        assertEquals(7.0D,
            CargoUnloaderSurfaces.NEXT_CONTAINER_BUTTON_CENTER.z,
            1.0E-8D);
    }

    private static void assertButtonCenter(java.util.List<SurfaceAnchor> surfaces,
                                           String id, Vec3 rawCenter,
                                           WorldUiButtonInstance instance) {
        SurfaceAnchor button = surfaces.stream()
            .filter(value -> id.equals(value.surfaceId()))
            .findFirst().orElseThrow();
        Vec3 modelCenter = CargoUnloaderSurfaces.rotateAroundX(rawCenter,
            CargoUnloaderSurfaces.CONTROL_PANEL_PIVOT,
            CargoUnloaderSurfaces.LOWER_PANEL_ANGLE).scale(1.0D / 16.0D);
        double offset = instance.component().modelFrame()
            .interactionOffsetMcpx() / 16.0D;
        Vec3 interactionCenter = center(button);
        assertVec(modelCenter.add(button.normal().scale(offset)),
            interactionCenter);
        assertVec(modelCenter, interactionCenter.subtract(
            button.normal().scale(offset)));
    }

    private static Vec3 center(SurfaceAnchor anchor) {
        return anchor.origin()
            .add(anchor.right().scale(anchor.worldWidth() * 0.5D))
            .add(anchor.down().scale(anchor.worldHeight() * 0.5D));
    }

    private static void assertVec(Vec3 expected, Vec3 actual) {
        assertEquals(expected.x, actual.x, 1.0E-8D);
        assertEquals(expected.y, actual.y, 1.0E-8D);
        assertEquals(expected.z, actual.z, 1.0E-8D);
    }
}
