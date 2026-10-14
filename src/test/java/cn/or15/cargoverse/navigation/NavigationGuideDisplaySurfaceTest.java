package cn.or15.cargoverse.navigation;

import cn.or15.cargoverse.worldui.NavigationGuideDisplaySurface;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NavigationGuideDisplaySurfaceTest {
    @Test void canvasMatchesTheRetainedAuthoredBaseTopFace() throws Exception {
        var body = JsonParser.parseString(Files.readString(Path.of(
            "src/main/resources/assets/cargoverse/models/block/navigation_guide/body.json"))).getAsJsonObject();
        var base = body.getAsJsonArray("elements").get(7).getAsJsonObject();
        assertEquals("Instrument_base", base.get("name").getAsString());
        assertEquals(2, base.getAsJsonArray("from").get(0).getAsDouble());
        assertEquals(13.5, base.getAsJsonArray("to").get(1).getAsDouble());
        assertEquals(18.5, base.getAsJsonArray("to").get(2).getAsDouble());
        assertEquals(22.5, base.getAsJsonObject("rotation").get("angle").getAsDouble());

        var anchor = NavigationGuideDisplaySurface.create(BlockPos.ZERO, Direction.NORTH);
        double c = Math.cos(Math.toRadians(22.5)), s = Math.sin(Math.toRadians(22.5));
        assertPoint(new Vec3(2.0 / 16, (13 + 0.5 * c - 0.5 * s) / 16,
            (16 + 0.5 * s + 0.5 * c) / 16), anchor.origin());
        assertPoint(new Vec3(14.0 / 16, (13 + 0.5 * c - 2.5 * s) / 16,
            (16 + 0.5 * s + 2.5 * c) / 16),
            anchor.point(NavigationGuideDisplaySurface.WIDTH, NavigationGuideDisplaySurface.HEIGHT, 0));
        assertEquals(12.0 / 16, anchor.worldWidth());
        assertEquals(2.0 / 16, anchor.worldHeight());
        assertTrue(anchor.point(96, 16, 0.0005).subtract(anchor.point(96, 16, 0))
            .dot(anchor.normal()) > 0);
    }

    @Test void allFourFacingsRotateTheDisplayWithoutChangingItsSize() {
        BlockPos pos = new BlockPos(12, 20, -30);
        double radius = NavigationGuideDisplaySurface.create(pos, Direction.NORTH).origin()
            .distanceToSqr(Vec3.atLowerCornerOf(pos).add(0.5, 0, 0.5));
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            var anchor = NavigationGuideDisplaySurface.create(pos, facing);
            assertEquals(radius, anchor.origin().distanceToSqr(
                Vec3.atLowerCornerOf(pos).add(0.5, 0, 0.5)), 1e-10);
            assertEquals(1, anchor.down().cross(anchor.right()).dot(anchor.normal()), 1e-10);
            assertEquals(12.0 / 16, anchor.worldWidth());
            assertEquals(2.0 / 16, anchor.worldHeight());
        }
    }

    private static void assertPoint(Vec3 expected, Vec3 actual) {
        assertEquals(expected.x, actual.x, 1e-10);
        assertEquals(expected.y, actual.y, 1e-10);
        assertEquals(expected.z, actual.z, 1e-10);
    }
}
