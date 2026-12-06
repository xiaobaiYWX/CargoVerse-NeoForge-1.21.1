package cn.or15.cargoverse.worldui.button;

import cn.or15.cargoverse.worldui.WorldUiController;
import cn.or15.cargoverse.worldui.SurfaceRect;
import cn.or15.cargoverse.worldui.WorldUiSurfaceKind;
import cn.or15.cargoverse.worldui.action.WorldUiActionRegistry;
import cn.or15.cargoverse.worldui.action.WorldUiActionResult;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldUiButtonSetTest {
    private static final ResourceLocation DEFINITION =
        ResourceLocation.parse("cargoverse:test_buttons");
    private static final ResourceLocation PREVIOUS =
        ResourceLocation.parse("cargoverse:test_previous");
    private static final ResourceLocation NEXT =
        ResourceLocation.parse("cargoverse:test_next");
    private static final ResourceLocation DETAILS =
        ResourceLocation.parse("cargoverse:test_details");

    @Test
    void setBuildsFullFaceControlsAndRegistersAnimationMetadata() {
        WorldUiButtonSet<WorldUiController> set = WorldUiButtonSet.builder(
                DEFINITION, WorldUiController.class)
            .button("previous", 8, 4, PREVIOUS,
                (context, controller) -> WorldUiActionResult.success())
            .button("next", 8, 4, NEXT,
                (context, controller) -> WorldUiActionResult.success())
            .region("display", 64, 32, "details",
                new SurfaceRect(4, 4, 20, 12), DETAILS,
                (context, controller) -> WorldUiActionResult.success())
            .build();

        assertEquals(2, set.surfaces().size());
        assertTrue(set.surfaces().stream()
            .allMatch(surface -> surface.kind() == WorldUiSurfaceKind.CONTROL));
        assertTrue(set.surfaces().stream()
            .allMatch(surface -> surface.regions().size() == 1));
        assertEquals(1, set.regions("display").size());
        assertEquals(new SurfaceRect(4, 4, 20, 12),
            set.regions("display").getFirst().bounds());

        WorldUiButtonRegistry buttons = new WorldUiButtonRegistry();
        set.register(buttons, new WorldUiActionRegistry());
        WorldUiButtonSpec previous = buttons.get(new WorldUiButtonRegistry.Key(
            DEFINITION, "previous", "previous")).orElseThrow();
        assertEquals(PREVIOUS, previous.actionId());
        assertEquals(WorldUiButtonAnimationSpec.DEFAULT, previous.animation());
    }

    @Test
    void duplicateSurfacesActionsAndRegistrationsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> WorldUiButtonSet.builder(
                DEFINITION, WorldUiController.class)
            .button("same", 8, 4, PREVIOUS,
                (context, controller) -> WorldUiActionResult.success())
            .button("same", 8, 4, NEXT,
                (context, controller) -> WorldUiActionResult.success()));
        assertThrows(IllegalArgumentException.class, () -> WorldUiButtonSet.builder(
                DEFINITION, WorldUiController.class)
            .button("one", 8, 4, PREVIOUS,
                (context, controller) -> WorldUiActionResult.success())
            .button("two", 8, 4, PREVIOUS,
                (context, controller) -> WorldUiActionResult.success()));

        WorldUiButtonSet<WorldUiController> set = WorldUiButtonSet.builder(
                DEFINITION, WorldUiController.class)
            .button("only", 8, 4, PREVIOUS,
                (context, controller) -> WorldUiActionResult.success())
            .build();
        WorldUiButtonRegistry buttons = new WorldUiButtonRegistry();
        set.register(buttons, new WorldUiActionRegistry());
        assertThrows(IllegalStateException.class,
            () -> set.register(buttons, new WorldUiActionRegistry()));
    }

    @Test
    void displayRegionsRejectInvalidGeometryAndSurfaceMixing() {
        assertThrows(IllegalArgumentException.class, () -> WorldUiButtonSet.builder(
                DEFINITION, WorldUiController.class)
            .region("display", 32, 32, "outside",
                new SurfaceRect(24, 24, 16, 16), PREVIOUS,
                (context, controller) -> WorldUiActionResult.success()));

        assertThrows(IllegalArgumentException.class, () -> WorldUiButtonSet.builder(
                DEFINITION, WorldUiController.class)
            .region("display", 32, 32, "one",
                new SurfaceRect(0, 0, 20, 20), PREVIOUS,
                (context, controller) -> WorldUiActionResult.success())
            .region("display", 32, 32, "two",
                new SurfaceRect(16, 16, 12, 12), NEXT,
                (context, controller) -> WorldUiActionResult.success()));

        assertThrows(IllegalArgumentException.class, () -> WorldUiButtonSet.builder(
                DEFINITION, WorldUiController.class)
            .button("shared", 16, 16, PREVIOUS,
                (context, controller) -> WorldUiActionResult.success())
            .region("shared", 16, 16, "inside",
                new SurfaceRect(0, 0, 8, 8), NEXT,
                (context, controller) -> WorldUiActionResult.success()));

        assertThrows(IllegalArgumentException.class, () -> WorldUiButtonSet.builder(
                DEFINITION, WorldUiController.class)
            .region("display", 32, 32, "one",
                new SurfaceRect(0, 0, 8, 8), PREVIOUS,
                (context, controller) -> WorldUiActionResult.success())
            .region("display", 64, 32, "two",
                new SurfaceRect(16, 0, 8, 8), NEXT,
                (context, controller) -> WorldUiActionResult.success()));
    }
}
