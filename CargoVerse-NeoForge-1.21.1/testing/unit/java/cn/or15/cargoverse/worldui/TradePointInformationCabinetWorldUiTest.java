package cn.or15.cargoverse.worldui;

import cn.or15.cargoverse.worldui.terminal.TradePointInformationCabinetSurfaces;
import cn.or15.cargoverse.worldui.terminal.TradePointInformationCabinetWorldUi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradePointInformationCabinetWorldUiTest {
    @Test
    void threeModelFacesRemainFrontFacingForEveryHorizontalDirection() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            var surfaces = TradePointInformationCabinetSurfaces.create(
                BlockPos.ZERO, facing);
            assertEquals(3, surfaces.size());
            Map<String, SurfaceAnchor> indexed = surfaces.stream().collect(
                Collectors.toMap(SurfaceAnchor::surfaceId, Function.identity()));
            assertEquals(TradePointInformationCabinetWorldUi.COUNTDOWN_WIDTH,
                indexed.get("countdown").canvasWidth());
            assertEquals(TradePointInformationCabinetWorldUi.COUNTDOWN_HEIGHT,
                indexed.get("countdown").canvasHeight());
            assertEquals(TradePointInformationCabinetWorldUi.PROSPERITY_WIDTH,
                indexed.get("prosperity").canvasWidth());
            assertEquals(TradePointInformationCabinetWorldUi.METRICS_HEIGHT,
                indexed.get("metrics").canvasHeight());
            Vec3 expectedNormal = Vec3.atLowerCornerOf(facing.getNormal());
            surfaces.forEach(surface -> {
                assertEquals(expectedNormal.x, surface.normal().x, 1.0E-8D);
                assertEquals(expectedNormal.y, surface.normal().y, 1.0E-8D);
                assertEquals(expectedNormal.z, surface.normal().z, 1.0E-8D);
                Vec3 center = surface.point(surface.canvasWidth() / 2.0D,
                    surface.canvasHeight() / 2.0D, 0.0D);
                Vec3 eye = center.add(surface.normal().scale(2.0D));
                assertTrue(SurfaceTransform.rayHit(surface, eye,
                    surface.normal().scale(-1.0D), 3.0D).isPresent());
            });
        }
    }

    @Test
    void physicalDimensionsMatchAuthoredCabinetFaces() {
        Map<String, SurfaceAnchor> indexed = TradePointInformationCabinetSurfaces
            .create(BlockPos.ZERO, Direction.NORTH).stream().collect(
                Collectors.toMap(SurfaceAnchor::surfaceId, Function.identity()));
        assertEquals(15.0D / 16.0D, indexed.get("countdown").worldWidth());
        assertEquals(25.0D / 16.0D, indexed.get("countdown").worldHeight());
        assertEquals(30.0D / 16.0D, indexed.get("prosperity").worldWidth());
        assertEquals(0.5D, indexed.get("prosperity").worldHeight());
        assertEquals(2.0D, indexed.get("metrics").worldWidth());
        assertEquals(14.0D / 16.0D, indexed.get("metrics").worldHeight());
    }
}
