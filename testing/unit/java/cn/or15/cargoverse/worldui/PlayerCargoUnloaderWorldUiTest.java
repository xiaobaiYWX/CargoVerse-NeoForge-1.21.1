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
            assertEquals(Set.of("goods_icon","goods_name","price","mass","stock","container_name","preview","amount","start"),
                surfaces.stream().map(SurfaceAnchor::surfaceId).collect(Collectors.toSet()));
            assertEquals(CargoUnloaderSurfaces.create(BlockPos.ZERO,facing,256).size(),surfaces.size());
        }
        assertEquals(256,PlayerCargoTerminalWorldUi.UNLOAD_AMOUNT_SLIDER.quantize(300));
        assertEquals(1,PlayerCargoTerminalWorldUi.UNLOAD_AMOUNT_SLIDER.quantize(0));
    }
}
