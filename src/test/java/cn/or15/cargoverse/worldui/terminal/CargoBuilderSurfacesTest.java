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
    void retainedInstrumentFacesMatchEveryFacingAndNeitherButtonUsesAnInstrumentPlane() {
        var stream =
                getClass()
                        .getResourceAsStream(
                                "/assets/cargoverse/models/block/cargo_builder/body.json");
        assertNotNull(stream);
        var model =
                JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
                        .getAsJsonObject();
        var ids =
                List.of(
                        CargoBuilderWorldUi.NAME,
                        CargoBuilderWorldUi.PRINTING,
                        CargoBuilderWorldUi.MATERIALS,
                        CargoBuilderWorldUi.OBSTRUCTION);
        for (var raw : model.getAsJsonArray("elements")) {
            var e = raw.getAsJsonObject();
            if (!e.has("name")) continue;
            int number = Integer.parseInt(e.get("name").getAsString());
            assertTrue(number >= 1 && number <= 4, "Control guide left in production model");
            var from = e.getAsJsonArray("from");
            var to = e.getAsJsonArray("to");
            var rotation = e.getAsJsonObject("rotation");
            var origin = rotation.getAsJsonArray("origin");
            Vec3 pivot =
                    new Vec3(
                            origin.get(0).getAsDouble(),
                            origin.get(1).getAsDouble(),
                            origin.get(2).getAsDouble());
            double angle = rotation.get("angle").getAsDouble();
            Vec3 center =
                    new Vec3(
                            (from.get(0).getAsDouble() + to.get(0).getAsDouble()) / 2,
                            to.get(1).getAsDouble() + 0.01,
                            (from.get(2).getAsDouble() + to.get(2).getAsDouble()) / 2);
            center = WorldUiSurfaceTransforms.rotateAroundX(center, pivot, angle);
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                var anchors = CargoBuilderSurfaces.create(new BlockPos(9, 40, -7), facing);
                var anchor =
                        anchors.stream()
                                .filter(a -> a.surfaceId().equals(ids.get(number - 1)))
                                .findFirst()
                                .orElseThrow();
                Vec3 actual =
                        anchor.point(anchor.canvasWidth() / 2.0, anchor.canvasHeight() / 2.0, 0);
                assertTrue(
                        actual.distanceTo(
                                        WorldUiSurfaceTransforms.modelPointToWorld(
                                                new BlockPos(9, 40, -7), facing, center))
                                < 1e-8);
                assertEquals(1, anchor.down().cross(anchor.right()).dot(anchor.normal()), 1e-8);
            }
        }
    }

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
