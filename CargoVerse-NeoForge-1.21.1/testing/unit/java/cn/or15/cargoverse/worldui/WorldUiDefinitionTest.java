package cn.or15.cargoverse.worldui;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WorldUiDefinitionTest {
    private static final ResourceLocation ACTION = ResourceLocation.parse("cargoverse:test_action");

    @Test
    void regionsUseUnambiguousHalfOpenCanvasBounds() {
        WorldUiRegion left = new WorldUiRegion("left",
            new SurfaceRect(0, 0, 50, 100), ACTION);
        WorldUiRegion right = new WorldUiRegion("right",
            new SurfaceRect(50, 0, 50, 100), ACTION);
        WorldUiSurfaceDefinition surface = WorldUiSurfaceDefinition.display(
            "main", 100, 100, List.of(left, right));

        assertEquals("left", surface.hit(49.999, 50).orElseThrow().elementId());
        assertEquals("right", surface.hit(50, 50).orElseThrow().elementId());
        assertTrue(surface.hit(100, 50).isEmpty());
    }

    @Test
    void surfaceFactoriesMakeDisplayOverlayAndControlRolesExplicit() {
        WorldUiSurfaceDefinition display = WorldUiSurfaceDefinition.display(
            "main", 100, 100);
        WorldUiSurfaceDefinition overlay = WorldUiSurfaceDefinition.overlay(
            "floating", 100, 20);
        WorldUiSurfaceDefinition control = WorldUiSurfaceDefinition.control(
            "confirm", 16, 16, ACTION);

        assertEquals(WorldUiSurfaceKind.DISPLAY, display.kind());
        assertEquals(WorldUiSurfaceKind.OVERLAY, overlay.kind());
        assertTrue(overlay.regions().isEmpty());
        assertEquals(WorldUiSurfaceKind.CONTROL, control.kind());
        assertEquals(ACTION, control.regions().getFirst().actionId());
        assertEquals(new SurfaceRect(0, 0, 16, 16),
            control.regions().getFirst().bounds());
    }

    @Test
    void invalidOrOverlappingRegionsAreRejectedAtRegistrationTime() {
        assertThrows(IllegalArgumentException.class, () -> WorldUiSurfaceDefinition.display(
            "main", 100, 100, List.of(
                new WorldUiRegion("one", new SurfaceRect(0, 0, 60, 60), ACTION),
                new WorldUiRegion("two", new SurfaceRect(50, 50, 20, 20), ACTION))));
        assertThrows(IllegalArgumentException.class, () -> WorldUiSurfaceDefinition.display(
            "main", 100, 100, List.of(
                new WorldUiRegion("outside", new SurfaceRect(90, 0, 20, 20), ACTION))));
    }

    @Test
    void registriesRejectDuplicateDefinitions() {
        WorldUiDefinition definition = new WorldUiDefinition(
            ResourceLocation.parse("cargoverse:test_ui"),
            List.of(WorldUiSurfaceDefinition.display("main", 100, 100)));
        WorldUiDefinitionRegistry registry = new WorldUiDefinitionRegistry();
        assertSame(definition, registry.register(definition));
        assertThrows(IllegalArgumentException.class, () -> registry.register(definition));
        assertEquals(List.of(definition), List.copyOf(registry.values()));
    }
}
