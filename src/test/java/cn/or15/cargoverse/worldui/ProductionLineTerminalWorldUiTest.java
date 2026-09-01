package cn.or15.cargoverse.worldui;

import cn.or15.cargoverse.worldui.terminal.ProductionLineTerminalSurfaces;
import cn.or15.cargoverse.worldui.terminal.ProductionLineTerminalWorldUi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProductionLineTerminalWorldUiTest {
    @Test
    void authoredModelControlsKeepTheirExactResponsibilities() {
        ProductionLineTerminalWorldUi.bootstrap();
        var definition = WorldUiDefinitionRegistry.GLOBAL.get(
            ProductionLineTerminalWorldUi.DEFINITION_ID).orElseThrow();

        assertEquals(List.of("main","slots","up","down","slot_up","slot_down","confirm"),
            definition.surfaces().stream().map(WorldUiSurfaceDefinition::id).toList());
        assertTrue(definition.surface("main").orElseThrow().regions().isEmpty());
        var slots = definition.surface("slots").orElseThrow();
        assertTrue(slots.regions().isEmpty());
        assertEquals(80,slots.canvasWidth());
        assertEquals(120,slots.canvasHeight());
        for (String id : List.of("up","down","slot_up","slot_down","confirm")) {
            assertEquals(1,definition.surface(id).orElseThrow().regions().size());
        }
    }

    @Test
    void allSevenAuthoredSurfacesRemainValidForEveryHorizontalFacing() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            var anchors = ProductionLineTerminalSurfaces.create(BlockPos.ZERO,facing);
            assertEquals(7,anchors.size());
            assertEquals(List.of("main","slots","up","down","slot_up","slot_down","confirm"),
                anchors.stream().map(SurfaceAnchor::surfaceId).toList());
            var slots = anchors.stream().filter(anchor -> anchor.surfaceId().equals("slots"))
                .findFirst().orElseThrow();
            assertEquals(10D/16D,slots.worldWidth(),1.0E-9D);
            assertEquals(15D/16D,slots.worldHeight(),1.0E-9D);
        }
    }
}
