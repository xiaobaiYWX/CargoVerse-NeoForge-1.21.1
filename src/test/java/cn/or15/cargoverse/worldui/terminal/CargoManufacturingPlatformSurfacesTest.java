package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.button.WorldUiButtonInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CargoManufacturingPlatformSurfacesTest {
    @Test
    void everyPackagedButtonUsesTheAuthoredPanelBaseHeight() {
        List<SurfaceAnchor> anchors = CargoManufacturingPlatformSurfaces.create(
            BlockPos.ZERO, Direction.NORTH);

        assertReferenceHeight(anchors, CargoManufacturingPlatformWorldUi.PREVIOUS_STOCK,
            (16.0D + CargoManufacturingPlatformSurfaces.STOCK_BUTTON_BASE_Y) / 16.0D);
        assertReferenceHeight(anchors, CargoManufacturingPlatformWorldUi.NEXT_STOCK,
            (16.0D + CargoManufacturingPlatformSurfaces.STOCK_BUTTON_BASE_Y) / 16.0D);
        assertReferenceHeight(anchors, CargoManufacturingPlatformWorldUi.PREVIOUS_RECIPE,
            (16.0D + CargoManufacturingPlatformSurfaces.RECIPE_BUTTON_BASE_Y) / 16.0D);
        assertReferenceHeight(anchors, CargoManufacturingPlatformWorldUi.NEXT_RECIPE,
            (16.0D + CargoManufacturingPlatformSurfaces.RECIPE_BUTTON_BASE_Y) / 16.0D);
        SurfaceAnchor make = anchor(anchors,
            CargoManufacturingPlatformWorldUi.MAKE.buttonId());
        assertEquals(1.0D, referenceCenter(make,
            CargoManufacturingPlatformWorldUi.MAKE.component().modelFrame()
                .interactionOffsetMcpx()).y, 1.0E-8D);
    }

    private static void assertReferenceHeight(List<SurfaceAnchor> anchors,
                                              WorldUiButtonInstance button,
                                              double expectedY) {
        SurfaceAnchor anchor = anchor(anchors, button.buttonId());
        assertEquals(expectedY, referenceCenter(anchor,
            button.component().modelFrame().interactionOffsetMcpx()).y,
            1.0E-8D);
    }

    private static Vec3 referenceCenter(SurfaceAnchor anchor,
                                        double interactionOffsetMcpx) {
        return anchor.origin()
            .add(anchor.right().scale(anchor.worldWidth() * 0.5D))
            .add(anchor.down().scale(anchor.worldHeight() * 0.5D))
            .subtract(anchor.normal().scale(interactionOffsetMcpx / 16.0D));
    }

    private static SurfaceAnchor anchor(List<SurfaceAnchor> anchors,
                                        String id) {
        return anchors.stream().filter(value -> id.equals(value.surfaceId()))
            .findFirst().orElseThrow();
    }
}
