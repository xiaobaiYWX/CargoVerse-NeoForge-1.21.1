package cn.or15.cargoverse.worldui;

import cn.or15.cargoverse.worldui.terminal.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class CargoUnloaderWorldUiTest {
    @Test void acquisitionControlsAndFrontFacesMatchTheNewModelInAllRotations() {
        WorldUiBootstrap.bootstrap();
        var expected=Set.of("goods_icon","goods_name","price","mass","stock","container_name","preview","amount","start","scan_cargo");
        var definition=WorldUiDefinitionRegistry.GLOBAL.get(CargoUnloaderWorldUi.DEFINITION_ID).orElseThrow();
        assertEquals(expected,definition.surfaces().stream().map(WorldUiSurfaceDefinition::id).collect(java.util.stream.Collectors.toSet()));
        assertEquals(256,CargoUnloaderWorldUi.AMOUNT_SLIDER.quantize(1000));
        assertEquals(256,CargoUnloaderDisplaySnapshot.read(CargoUnloaderDisplaySnapshot.empty(256).write()).requestedUnits());
        for(var facing:Direction.Plane.HORIZONTAL) {
            var surfaces=CargoUnloaderSurfaces.create(BlockPos.ZERO,facing,256);
            assertEquals(expected,surfaces.stream().map(SurfaceAnchor::surfaceId).collect(java.util.stream.Collectors.toSet()));
            for(String id:Set.of("container_name","start","scan_cargo")) {
                var face=surfaces.stream().filter(a->a.surfaceId().equals(id)).findFirst().orElseThrow();
                assertTrue(face.normal().dot(new Vec3(facing.getStepX(),0,facing.getStepZ()))>.9);
            }
            var lever=surfaces.stream().filter(a->a.surfaceId().equals("start")).findFirst().orElseThrow();
            assertEquals(6d/16,lever.worldWidth(),1e-8);assertEquals(7d/16,lever.worldHeight(),1e-8);
            for(var face:surfaces)assertEquals(1,face.down().cross(face.right()).dot(face.normal()),1e-8);
        }
    }
}
