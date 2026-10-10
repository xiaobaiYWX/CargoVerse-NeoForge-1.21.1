package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.locator.CargoLocatorType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoLocatorRangeRendererTest {
    private static final AABB AREA = new AABB(0, 0, 0, 16, 8, 16);

    @Test
    void operationalAreasAppearNearTheirActualBounds() {
        Vec3 near = new Vec3(16 + CargoLocatorRangeRenderer.VISIBILITY_DISTANCE,
            4, 8);
        assertTrue(CargoLocatorRangeRenderer.isVisible(
            CargoLocatorType.LOADING, AREA, near));
        assertTrue(CargoLocatorRangeRenderer.isVisible(
            CargoLocatorType.UNLOADING, AREA, near));
        assertTrue(CargoLocatorRangeRenderer.isVisible(
            CargoLocatorType.SPECIAL_ORDER, AREA, near));
    }

    @Test
    void areasHideBeyondTheProximityDistance() {
        Vec3 far = new Vec3(16
            + CargoLocatorRangeRenderer.VISIBILITY_DISTANCE + 0.01D, 4, 8);
        assertFalse(CargoLocatorRangeRenderer.isVisible(
            CargoLocatorType.LOADING, AREA, far));
    }

    @Test
    void spawnPointNeverUsesTheAutomaticBusinessAreaOutline() {
        assertFalse(CargoLocatorRangeRenderer.isVisible(
            CargoLocatorType.SPAWN, AREA, AREA.getCenter()));
    }

    @Test
    void transferDirectionsUseTheRequestedColors() {
        assertEquals(new CargoLocatorRangeRenderer.Color(1.00F, 0.55F, 0.20F),
            CargoLocatorRangeRenderer.colorFor(CargoLocatorType.LOADING));
        assertEquals(new CargoLocatorRangeRenderer.Color(0.25F, 0.78F, 1.00F),
            CargoLocatorRangeRenderer.colorFor(CargoLocatorType.UNLOADING));
        assertEquals(new CargoLocatorRangeRenderer.Color(0.30F, 1.00F, 0.45F),
            CargoLocatorRangeRenderer.colorFor(CargoLocatorType.SPECIAL_ORDER));
    }

    @Test
    void transferDirectionsUseTheirOwnSurfaceTextures() {
        assertEquals("cargoverse:textures/misc/cargo_locator/load.png",
            CargoLocatorRangeRenderer.textureFor(CargoLocatorType.LOADING)
                .toString());
        assertEquals("cargoverse:textures/misc/cargo_locator/unload.png",
            CargoLocatorRangeRenderer.textureFor(CargoLocatorType.UNLOADING)
                .toString());
    }

    @Test
    void transferSurfaceTexturesKeepTheirSourceAspectRatios() {
        assertEquals(54.0F / 73.0F,
            CargoLocatorRangeRenderer.textureAspectFor(
                CargoLocatorType.LOADING));
        assertEquals(89.0F / 70.0F,
            CargoLocatorRangeRenderer.textureAspectFor(
                CargoLocatorType.UNLOADING));

        CargoLocatorRangeRenderer.SurfaceRect portrait =
            CargoLocatorRangeRenderer.fitSurface(0, 16, 0, 8,
                54.0F / 73.0F);
        assertEquals(8.0D, portrait.maxY() - portrait.minY(), 0.0001D);
        assertEquals(8.0D * 54.0D / 73.0D,
            portrait.maxHorizontal() - portrait.minHorizontal(), 0.0001D);

        CargoLocatorRangeRenderer.SurfaceRect landscape =
            CargoLocatorRangeRenderer.fitSurface(0, 4, 0, 8,
                89.0F / 70.0F);
        assertEquals(4.0D,
            landscape.maxHorizontal() - landscape.minHorizontal(), 0.0001D);
        assertEquals(4.0D * 70.0D / 89.0D,
            landscape.maxY() - landscape.minY(), 0.0001D);
    }

    @Test
    void animationScalesEveryAxisAroundTheRangeCenter() {
        AABB half = CargoLocatorRangeRenderer.scaleFromCenter(AREA, 0.5F);
        assertEquals(new AABB(4, 2, 4, 12, 6, 12), half);
        assertEquals(AREA.getCenter(),
            CargoLocatorRangeRenderer.scaleFromCenter(AREA, 0.0F).getCenter());
        assertEquals(AREA,
            CargoLocatorRangeRenderer.scaleFromCenter(AREA, 1.0F));
    }

    @Test
    void animationCurveStartsAndEndsSmoothly() {
        assertEquals(0.0F, CargoLocatorRangeRenderer.easedScale(0.0F));
        assertEquals(0.5F, CargoLocatorRangeRenderer.easedScale(0.5F));
        assertEquals(1.0F, CargoLocatorRangeRenderer.easedScale(1.0F));
        assertTrue(CargoLocatorRangeRenderer.easedScale(0.1F) < 0.1F);
        assertTrue(CargoLocatorRangeRenderer.easedScale(0.9F) > 0.9F);
    }
}
