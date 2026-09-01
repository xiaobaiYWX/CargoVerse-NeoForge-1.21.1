package cn.or15.cargoverse.worldui;

import cn.or15.cargoverse.worldui.terminal.WarehouseInformationCabinetSurfaces;
import cn.or15.cargoverse.worldui.terminal.WarehouseInformationCabinetWorldUi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WarehouseInformationCabinetWorldUiTest {
    @Test
    void inventoryFaceRemainsFrontFacingForEveryHorizontalDirection() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            var surfaces = WarehouseInformationCabinetSurfaces.create(
                BlockPos.ZERO, facing);
            assertEquals(6, surfaces.size());
            Set<String> ids = surfaces.stream().map(SurfaceAnchor::surfaceId)
                .collect(Collectors.toSet());
            assertEquals(Set.of("inventory", "page_status", "select_input",
                "select_output", "page_previous", "page_next"), ids);
            SurfaceAnchor surface = surfaces.stream()
                .filter(anchor -> "inventory".equals(anchor.surfaceId()))
                .findFirst().orElseThrow();
            assertEquals("inventory", surface.surfaceId());
            assertEquals(WarehouseInformationCabinetWorldUi.INVENTORY_WIDTH,
                surface.canvasWidth());
            assertEquals(WarehouseInformationCabinetWorldUi.INVENTORY_HEIGHT,
                surface.canvasHeight());
            assertEquals(2.0D, surface.worldWidth());
            assertEquals(2.0D, surface.worldHeight());
            Vec3 expectedNormal = Vec3.atLowerCornerOf(facing.getNormal());
            assertEquals(expectedNormal.x, surface.normal().x, 1.0E-8D);
            assertEquals(expectedNormal.y, surface.normal().y, 1.0E-8D);
            assertEquals(expectedNormal.z, surface.normal().z, 1.0E-8D);
            Vec3 center = surface.point(surface.canvasWidth() / 2.0D,
                surface.canvasHeight() / 2.0D, 0.0D);
            assertTrue(SurfaceTransform.rayHit(surface,
                center.add(surface.normal().scale(2.0D)),
                surface.normal().scale(-1.0D), 3.0D).isPresent());

            SurfaceAnchor status = surfaces.stream()
                .filter(anchor -> "page_status".equals(anchor.surfaceId()))
                .findFirst().orElseThrow();
            assertEquals(WarehouseInformationCabinetWorldUi.STATUS_WIDTH,
                status.canvasWidth());
            assertEquals(WarehouseInformationCabinetWorldUi.STATUS_HEIGHT,
                status.canvasHeight());
            assertEquals(1.0D, status.worldWidth());
            assertEquals(2.0D, status.worldHeight());
        }
    }
}
