package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CargoManufacturingPlatformSurfacesTest {
    @Test
    void inclinedButtonsMatchAuthoredReferencePoints() {
        var anchors = CargoManufacturingPlatformSurfaces.create(BlockPos.ZERO,Direction.NORTH);
        var button = CargoManufacturingPlatformWorldUi.PREVIOUS_RECIPE;
        var anchor = anchors.stream().filter(a -> a.surfaceId().equals(button.buttonId())).findFirst().orElseThrow();
        Vec3 center=anchor.origin().add(anchor.right().scale(anchor.worldWidth()/2)).add(anchor.down().scale(anchor.worldHeight()/2))
            .subtract(anchor.normal().scale(button.component().modelFrame().interactionOffsetMcpx()/16));
        double angle=Math.toRadians(-22.5);
        assertEquals(-3.5/16,center.x,1e-8);
        assertEquals((16+0.5-0.5*Math.cos(angle)+7*Math.sin(angle))/16,center.y,1e-8);
        assertEquals((11-0.5*Math.sin(angle)-7*Math.cos(angle))/16,center.z,1e-8);
        assertEquals(Math.cos(angle),anchor.normal().y,1e-8);
    }

    @Test
    void arrowsPointAwayFromEachOther() {
        var anchors=CargoManufacturingPlatformSurfaces.create(BlockPos.ZERO,Direction.NORTH);
        var previous=anchors.stream().filter(a->a.surfaceId().equals(CargoManufacturingPlatformWorldUi.PREVIOUS_RECIPE.buttonId())).findFirst().orElseThrow();
        var next=anchors.stream().filter(a->a.surfaceId().equals(CargoManufacturingPlatformWorldUi.NEXT_RECIPE.buttonId())).findFirst().orElseThrow();
        assertTrue(previous.origin().z < next.origin().z);
    }

    @Test
    void fuserAndFiveMetricsHaveIndependentSurfaces() {
        var anchors=CargoManufacturingPlatformSurfaces.create(BlockPos.ZERO,Direction.NORTH);
        for(String id:java.util.List.of("fuser","capacity","empty_mass","dispatch_points","cargo_class","currency"))
            assertEquals(1,anchors.stream().filter(a->a.surfaceId().equals(id)).count());
        assertFalse(anchors.stream().anyMatch(a->a.surfaceId().startsWith("stock_")));
    }
}
