package cn.or15.cargoverse.worldui;

import cn.or15.cargoverse.worldui.test.InstrumentTestWorldUi;
import cn.or15.cargoverse.worldui.test.VehicleInstrumentTestWorldUi;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class InstrumentTestWorldUiTest {
    @Test
    void expandedTestSurfaceKeepsTheStandardCanvasDensity() {
        InstrumentTestWorldUi.bootstrap();
        WorldUiDefinition definition = WorldUiDefinitionRegistry.GLOBAL.get(
            InstrumentTestWorldUi.DEFINITION_ID).orElseThrow();
        WorldUiSurfaceDefinition surface = definition.surface("main").orElseThrow();
        assertEquals(592, surface.canvasWidth());
        assertEquals(192, surface.canvasHeight());
        assertEquals(128.0D,
            surface.canvasWidth() / InstrumentTestWorldUi.WORLD_WIDTH);
        assertEquals(128.0D,
            surface.canvasHeight() / InstrumentTestWorldUi.WORLD_HEIGHT);
        assertEquals(java.util.List.of(), surface.regions());
        WorldUiSurfaceDefinition button = definition.surface(
            InstrumentTestWorldUi.NORMAL_BUTTON_ID).orElseThrow();
        assertEquals(WorldUiSurfaceKind.CONTROL, button.kind());
        assertEquals(3, button.canvasWidth());
        assertEquals(2, button.canvasHeight());
    }

    @Test
    void vehicleFixtureHasItsOwnDisplayOnlyDefinitionAtTheSameDensity() {
        VehicleInstrumentTestWorldUi.bootstrap();
        var definition = WorldUiDefinitionRegistry.GLOBAL.get(VehicleInstrumentTestWorldUi.DEFINITION_ID).orElseThrow();
        assertEquals(1, definition.surfaces().size());
        var display = definition.surface("main").orElseThrow();
        assertEquals(WorldUiSurfaceKind.DISPLAY, display.kind());
        assertEquals(java.util.List.of(), display.regions());
        assertEquals(128.0D, display.canvasWidth() / VehicleInstrumentTestWorldUi.WORLD_WIDTH);
        assertEquals(128.0D, display.canvasHeight() / VehicleInstrumentTestWorldUi.WORLD_HEIGHT);
    }
}
