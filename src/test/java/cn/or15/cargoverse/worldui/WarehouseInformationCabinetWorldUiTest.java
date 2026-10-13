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
            assertEquals(24, surfaces.size());
            Set<String> ids = surfaces.stream().map(SurfaceAnchor::surfaceId)
                .collect(Collectors.toSet());
            assertTrue(ids.containsAll(Set.of("mode", "page", "entry_0_name",
                "entry_0_capacity", "entry_0_price", "entry_0_trend",
                "entry_0_icon", "page_previous", "page_next")));
            SurfaceAnchor surface = surfaces.stream()
                .filter(anchor -> "entry_0_name".equals(anchor.surfaceId()))
                .findFirst().orElseThrow();
            assertEquals("entry_0_name", surface.surfaceId());
            assertEquals(160, surface.canvasWidth());
            assertEquals(48, surface.canvasHeight());
            assertEquals(10.0D / 16.0D, surface.worldWidth());
            assertEquals(3.0D / 16.0D, surface.worldHeight());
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
                .filter(anchor -> "page".equals(anchor.surfaceId()))
                .findFirst().orElseThrow();
            assertEquals(160, status.canvasWidth());
            assertEquals(48, status.canvasHeight());
            assertEquals(10.0D / 16.0D, status.worldWidth());
            assertEquals(3.0D / 16.0D, status.worldHeight());
        }
    }
}
