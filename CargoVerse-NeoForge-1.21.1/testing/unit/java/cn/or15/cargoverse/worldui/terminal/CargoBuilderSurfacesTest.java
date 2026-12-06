package cn.or15.cargoverse.worldui.terminal;

import static org.junit.jupiter.api.Assertions.*;

import cn.or15.cargoverse.worldui.*;

import com.google.gson.*;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

class CargoBuilderSurfacesTest {
    @Test
    void onlyTheTwoControlsAreActionableAndBackFacingRaysAreRejected() {
        CargoBuilderWorldUi.bootstrap();
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            var target =
                    new WorldUiTargetSnapshot(
                            BlockPos.ZERO,
                            CargoBuilderWorldUi.ID,
                            0,
                            CargoBuilderSurfaces.create(BlockPos.ZERO, facing));
            for (var anchor : target.surfaces()) {
                Vec3 center =
                        anchor.point(anchor.canvasWidth() / 2.0, anchor.canvasHeight() / 2.0, 0);
                var hit =
                        WorldUiHitResolver.resolveRay(
                                WorldUiDefinitionRegistry.GLOBAL,
                                target,
                                center.add(anchor.normal().scale(2)),
                                anchor.normal().reverse(),
                                4);
                boolean control =
                        anchor.surfaceId().equals("start") || anchor.surfaceId().equals("open");
                assertEquals(control, hit.isPresent(), anchor.surfaceId());
                if (control) assertEquals(anchor.surfaceId(), hit.orElseThrow().surface().id());
                assertTrue(
                        WorldUiHitResolver.resolveRay(
                                        WorldUiDefinitionRegistry.GLOBAL,
                                        target,
                                        center.subtract(anchor.normal().scale(2)),
                                        anchor.normal(),
                                        4)
                                .isEmpty());
            }
        }
    }
}
