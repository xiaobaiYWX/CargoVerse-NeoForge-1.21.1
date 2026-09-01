package cn.or15.cargoverse.worldui.slider;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WorldUiSliderInstanceTest {
    private static final WorldUiSliderComponent COMPONENT =
        new WorldUiSliderComponent(id("track"), id("thumb"),
            1.0D, 1.0D, 2.5D, 120.0D);

    @Test
    void normalizesAndQuantizesConfiguredRange() {
        WorldUiSliderInstance slider = COMPONENT.instance("amount", 16.0D,
            -10.0D, 30.0D, 2.0D);

        assertEquals(0.0D, slider.normalize(-99.0D), 1.0E-9D);
        assertEquals(0.5D, slider.normalize(10.0D), 1.0E-9D);
        assertEquals(30.0D, slider.valueAt(1.5D), 1.0E-9D);
        assertEquals(2.0D, slider.quantize(1.1D), 1.0E-9D);
    }

    @Test
    void thumbKeepsOneMcpxEdgePadding() {
        WorldUiSliderInstance slider = COMPONENT.instance("amount", 16.0D,
            0.0D, 100.0D, 1.0D);

        assertEquals(1.0D, slider.thumbStartMcpx(0.0D), 1.0E-9D);
        assertEquals(7.5D, slider.thumbStartMcpx(50.0D), 1.0E-9D);
        assertEquals(14.0D, slider.thumbStartMcpx(100.0D), 1.0E-9D);
    }

    @Test
    void movingHitPlaneFollowsThumbInsteadOfWholeTrack() {
        WorldUiSliderInstance slider = COMPONENT.instance("amount", 16.0D,
            0.0D, 100.0D, 1.0D);
        var anchor = slider.place(BlockPos.ZERO, Vec3.ZERO,
            new Vec3(1.0D, 0.0D, 0.0D),
            new Vec3(0.0D, 0.0D, 1.0D),
            new Vec3(0.0D, 1.0D, 0.0D), Direction.UP, 50.0D);

        assertEquals(7.5D / 16.0D, anchor.origin().x, 1.0E-9D);
        assertEquals(0.5D / 16.0D, anchor.origin().z, 1.0E-9D);
        assertEquals(1.0D / 16.0D, anchor.origin().y, 1.0E-9D);
        assertEquals(1.0D / 16.0D, anchor.worldWidth(), 1.0E-9D);
        assertEquals(2.5D / 16.0D, anchor.worldHeight(), 1.0E-9D);
        assertEquals(WorldUiSliderModelFrame.HORIZONTAL,
            slider.component().modelFrame());
    }

    @Test
    void rejectsInvalidRangesStepsAndShortTracks() {
        assertThrows(IllegalArgumentException.class, () ->
            COMPONENT.instance("amount", 2.0D, 0.0D, 100.0D, 1.0D));
        assertThrows(IllegalArgumentException.class, () ->
            COMPONENT.instance("amount", 16.0D, 5.0D, 5.0D, 1.0D));
        assertThrows(IllegalArgumentException.class, () ->
            COMPONENT.instance("amount", 16.0D, 0.0D, 5.0D, 6.0D));
        assertThrows(IllegalArgumentException.class, () ->
            COMPONENT.instance("amount", 16.0D, 0.0D, 10.0D, 3.0D));
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("cargoverse", path);
    }
}
