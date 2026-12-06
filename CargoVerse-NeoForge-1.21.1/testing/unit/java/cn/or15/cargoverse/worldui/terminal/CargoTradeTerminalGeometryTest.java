package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.worldui.*;
import cn.or15.cargoverse.worldui.slider.WorldUiSliderInstance;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CargoTradeTerminalGeometryTest {
    private static SurfaceAnchor find(List<SurfaceAnchor> surfaces, String id) {
        return surfaces.stream().filter(anchor -> anchor.surfaceId().equals(id)).findFirst().orElseThrow();
    }
    private static Vec3 trackOrigin(SurfaceAnchor anchor, WorldUiSliderInstance slider, double value) {
        var frame = slider.component().modelFrame();
        return anchor.origin().subtract(anchor.right().scale(slider.thumbStartMcpx(value) / 16))
            .subtract(anchor.down().scale(frame.thumbDownOffsetMcpx() / 16))
            .subtract(anchor.normal().scale(frame.thumbFaceHeightMcpx() / 16));
    }
    @Test void mirroredTracksStayFixedAndInsideTheMirroredDeskAcrossTheirWholeRange() {
        var pos = new BlockPos(10, 20, -30);
        var slider = PlayerCargoTerminalWorldUi.AMOUNT_SLIDER;
        for (var facing : Direction.Plane.HORIZONTAL) {
            var original = find(ContainerLoaderSurfaces.create(pos, facing, 1), "amount");
            Vec3 originalOrigin = trackOrigin(original, slider, 1);
            Vec3 end = originalOrigin.add(original.right().scale(slider.trackLengthMcpx() / 16));
            Vec3 axis = original.right();
            Vec3 expectedOrigin = end.add(axis.scale(2 * Vec3.atCenterOf(pos).subtract(end).dot(axis)));
            for (double value : new double[]{1, 64, 128, 256}) {
                var sales = find(PlayerContainerLoaderSurfaces.create(pos, facing, value), "amount");
                var acquisition = find(CargoUnloaderSurfaces.create(pos, facing, value), "amount");
                assertEquals(0, expectedOrigin.distanceTo(trackOrigin(sales, slider, value)), 1e-8);
                assertEquals(0, expectedOrigin.distanceTo(trackOrigin(acquisition, slider, value)), 1e-8);
                assertEquals(0, originalOrigin.distanceTo(trackOrigin(find(PlayerCargoUnloaderSurfaces.create(pos, facing, value), "amount"), slider, value)), 1e-8);
            }
        }
    }
    @Test void playerSalesPreviousAndNextButtonsKeepTheirLeftToRightOrderAfterMirroring() {
        for (var facing : Direction.Plane.HORIZONTAL) {
            var surfaces = PlayerContainerLoaderSurfaces.create(BlockPos.ZERO, facing, 1);
            var previous = find(surfaces, "previous_cargo");
            var next = find(surfaces, "next_cargo");
            var readingDirection = find(surfaces, "goods_name").right();
            assertTrue(next.origin().subtract(previous.origin()).dot(readingDirection) > 0,
                "Previous must remain left of next when viewed from the console");
        }
    }
    @Test void correctedThumbPositionsRemainTheInteractiveTargetsForEveryTerminalAndFacing() {
        WorldUiBootstrap.bootstrap();
        for (var facing : Direction.Plane.HORIZONTAL) for (double value : new double[]{1, 128, 256}) {
            assertThumbHit(ContainerLoaderSurfaces.create(BlockPos.ZERO, facing, value), ContainerLoaderWorldUi.DEFINITION_ID);
            assertThumbHit(PlayerContainerLoaderSurfaces.create(BlockPos.ZERO, facing, value), PlayerCargoTerminalWorldUi.LOADER_DEFINITION_ID);
            assertThumbHit(CargoUnloaderSurfaces.create(BlockPos.ZERO, facing, value), CargoUnloaderWorldUi.DEFINITION_ID);
            assertThumbHit(PlayerCargoUnloaderSurfaces.create(BlockPos.ZERO, facing, value), PlayerCargoTerminalWorldUi.UNLOADER_DEFINITION_ID);
        }
    }
    @Test void packagedScanButtonsRemainClickableBelowTheLeverOnEveryTerminal() {
        WorldUiBootstrap.bootstrap();
        for (var facing : Direction.Plane.HORIZONTAL) {
            assertScanHit(ContainerLoaderSurfaces.create(BlockPos.ZERO, facing), ContainerLoaderWorldUi.DEFINITION_ID);
            assertScanHit(PlayerContainerLoaderSurfaces.create(BlockPos.ZERO, facing, 1), PlayerCargoTerminalWorldUi.LOADER_DEFINITION_ID);
            assertScanHit(CargoUnloaderSurfaces.create(BlockPos.ZERO, facing, 1), CargoUnloaderWorldUi.DEFINITION_ID);
            assertScanHit(CargoUnloaderSurfaces.createSupply(BlockPos.ZERO, facing, 1), CargoUnloaderWorldUi.DEFINITION_ID);
            assertScanHit(PlayerCargoUnloaderSurfaces.create(BlockPos.ZERO, facing, 1), PlayerCargoTerminalWorldUi.UNLOADER_DEFINITION_ID);
        }
    }

    private static void assertScanHit(List<SurfaceAnchor> surfaces, ResourceLocation definition) {
        var scan = find(surfaces, "scan_cargo");
        var lever = find(surfaces, "start");
        assertEquals(4.0 / 16, scan.worldWidth(), 1e-8);
        assertEquals(3.0 / 16, scan.worldHeight(), 1e-8);
        assertTrue(scan.origin().subtract(lever.origin()).dot(lever.down()) >= lever.worldHeight() - 1e-8);
        assertControlHit(surfaces, definition, scan);
    }

    private static void assertThumbHit(List<SurfaceAnchor> surfaces, ResourceLocation definition) {
        assertControlHit(surfaces, definition, find(surfaces, "amount"));
    }

    private static void assertControlHit(List<SurfaceAnchor> surfaces, ResourceLocation definition, SurfaceAnchor control) {
        Vec3 center = control.point(control.canvasWidth() / 2d, control.canvasHeight() / 2d, 0);
        var hit = WorldUiHitResolver.resolveRay(WorldUiDefinitionRegistry.GLOBAL,
            new WorldUiTargetSnapshot(BlockPos.ZERO, definition, 0, surfaces),
            center.add(control.normal().scale(2)), control.normal().reverse(), 4);
        assertEquals(control.surfaceId(), hit.orElseThrow().surface().id());
    }
}
