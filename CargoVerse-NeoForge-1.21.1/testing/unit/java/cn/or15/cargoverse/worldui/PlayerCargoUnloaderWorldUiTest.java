package cn.or15.cargoverse.worldui;

import cn.or15.cargoverse.worldui.terminal.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;
import java.util.Set;
import java.util.stream.Collectors;
import static org.junit.jupiter.api.Assertions.*;

class PlayerCargoUnloaderWorldUiTest {
    @Test void allFacingsUseTheNewAcquisitionFacesAndOwnControlDefinitions() {
        PlayerCargoTerminalWorldUi.bootstrap();
        for (var facing : Direction.Plane.HORIZONTAL) {
            var surfaces=PlayerCargoUnloaderSurfaces.create(BlockPos.ZERO,facing,256);
            assertEquals(Set.of("goods_icon","goods_name","price","mass","stock","container_name","preview","amount","start","area_visibility","scan_cargo"),
                surfaces.stream().map(SurfaceAnchor::surfaceId).collect(Collectors.toSet()));
            assertEquals(CargoUnloaderSurfaces.create(BlockPos.ZERO,facing,256).size() + 1, surfaces.size());
            var natural = CargoUnloaderSurfaces.create(BlockPos.ZERO,facing,256);
            var axis = new net.minecraft.world.phys.Vec3(facing.getClockWise().getStepX(),0,facing.getClockWise().getStepZ());
            for (String id : Set.of("goods_icon","goods_name","price","mass","stock","container_name")) {
                var first = natural.stream().filter(a->a.surfaceId().equals(id)).findFirst().orElseThrow();
                var second = surfaces.stream().filter(a->a.surfaceId().equals(id)).findFirst().orElseThrow();
                var a = first.point(first.canvasWidth()/2d,first.canvasHeight()/2d,0);
                var b = second.point(second.canvasWidth()/2d,second.canvasHeight()/2d,0);
                assertEquals(0,a.add(b).subtract(net.minecraft.world.phys.Vec3.atCenterOf(BlockPos.ZERO).scale(2)).dot(axis),1e-8);
                assertEquals(first.right(),second.right(),"Mirrored instrument text must stay readable");
                assertEquals(first.normal(),second.normal());
            }
        }
        assertEquals(256,PlayerCargoTerminalWorldUi.UNLOAD_AMOUNT_SLIDER.quantize(300));
        assertEquals(1,PlayerCargoTerminalWorldUi.UNLOAD_AMOUNT_SLIDER.quantize(0));
    }
}
