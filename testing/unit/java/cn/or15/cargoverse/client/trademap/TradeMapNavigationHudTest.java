package cn.or15.cargoverse.client.trademap;

import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class TradeMapNavigationHudTest {
    private final Matrix4f projection = new Matrix4f().perspective((float) Math.PI / 2.0F,
        2.0F, 0.05F, 64.0F);

    @Test
    void projectsFartherThanTerrainAndRespectsViewportAspectRatio() {
        var point = TradeMapNavigationHud.project(new Quaternionf(), projection,
            new Vec3(1_000, 500, -1_000));

        assertEquals(0.75F, point.x(), 0.0001F);
        assertEquals(0.25F, point.y(), 0.0001F);
    }

    @Test
    void projectsWithTheCurrentCameraRotation() {
        Quaternionf view = new Quaternionf().rotateY((float) Math.PI / 2.0F);
        var point = TradeMapNavigationHud.project(view, projection, new Vec3(-12, 0, 0));

        assertEquals(0.5F, point.x(), 0.0001F);
        assertEquals(0.5F, point.y(), 0.0001F);
    }

    @Test
    void keepsFractionalMarkerMotionWhileClampingAnEdgeLabelSeparately() {
        var point = TradeMapNavigationHud.project(new Quaternionf(), projection, new Vec3(-19.1, 0, -10));
        float screenX = point.x() * 500.5F;

        assertEquals(11.26125F, screenX, 0.0001F);
        assertEquals(15.0F, TradeMapNavigationHud.clampCenterX(screenX, 500.5F, 22));
        assertEquals(44.0F, TradeMapNavigationHud.clampCenterX(screenX, 500.5F, 80));
        assertEquals(49.0F, TradeMapNavigationHud.clampCenterX(screenX, 500.5F, 90));
        assertEquals(100.25F, TradeMapNavigationHud.clampCenterX(100.25F, 500.5F, 22));
    }

    @Test
    void hidesWaypointsBehindTheCameraOrOutsideTheViewport() {
        Quaternionf view = new Quaternionf();

        assertNull(TradeMapNavigationHud.project(view, projection, new Vec3(0, 0, 30)));
        assertNull(TradeMapNavigationHud.project(view, projection, Vec3.ZERO));
        assertNull(TradeMapNavigationHud.project(view, projection, new Vec3(0, 0, -0.01)));
        assertNull(TradeMapNavigationHud.project(view, projection, new Vec3(30, 0, -10)));
        assertNull(TradeMapNavigationHud.project(view, projection, new Vec3(0, 20, -10)));
    }
}
