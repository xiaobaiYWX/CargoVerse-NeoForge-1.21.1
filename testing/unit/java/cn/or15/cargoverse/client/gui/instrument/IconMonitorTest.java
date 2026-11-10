package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.worldui.SurfaceRect;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IconMonitorTest {
    @Test void changingRegionsWithinOneAtlasStillStartsAScan() {
        var atlas=ResourceLocation.parse("cargoverse:textures/gui/transport/icons.png");
        var first=IconMonitor.Icon.region(atlas,0,67,28,27,252,126);
        var second=IconMonitor.Icon.region(atlas,32,67,28,27,252,126);
        var state=new IconMonitor().createAnimationState();
        assertFalse(state.frame(first,0).transitioning());
        assertTrue(state.frame(second,1).transitioning());
        assertThrows(IllegalArgumentException.class,()->IconMonitor.Icon.region(atlas,240,0,28,27,252,126));
    }
    @Test void nonTextureSourcesUseTheSameScanAnimationAndValueIdentity() {
        var state=new IconMonitor().createAnimationState();
        var first=IconMonitor.Icon.content(new MonitorIconSource.Entity(ResourceLocation.parse("minecraft:cow")));
        var same=IconMonitor.Icon.content(new MonitorIconSource.Entity(ResourceLocation.parse("minecraft:cow")));
        var second=IconMonitor.Icon.content(new MonitorIconSource.Entity(ResourceLocation.parse("minecraft:pig")));
        assertEquals(first,same);
        assertFalse(state.frame(first,0).transitioning());
        assertFalse(state.frame(same,1).transitioning());
        assertTrue(state.frame(second,2).transitioning());
        assertFalse(state.frame(second,2+IconMonitor.SCAN_DURATION_NANOS).transitioning());
    }
    @Test
    void settledFramesAreReusedAndResetStillInvalidatesThem() {
        var state = new IconMonitor().createAnimationState();
        var first = icon("activity", 28, 17);
        var second = icon("trade_value", 27, 26);
        var initial = state.frame(first, 0L);
        org.junit.jupiter.api.Assertions.assertSame(initial, state.frame(first, 1L));
        state.frame(second, 2L);
        var settled = state.frame(second, 3_000_000_000L);
        org.junit.jupiter.api.Assertions.assertSame(settled, state.frame(second, 4_000_000_000L));
        state.reset();
        org.junit.jupiter.api.Assertions.assertNotSame(settled, state.frame(second, 5_000_000_000L));
    }

    @Test
    void iconDimensionsMustBePositive() {
        ResourceLocation texture = ResourceLocation.fromNamespaceAndPath(
            "cargoverse", "textures/gui/cargo_goods/none.png");
        assertThrows(IllegalArgumentException.class,
            () -> new IconMonitor.Icon(texture, 0, 16));
    }

    @Test
    void scanAdvancesInTwoPixelCellsFromLeftToRightThenDown() {
        SurfaceRect viewport = new SurfaceRect(10, 20, 26, 20);

        assertEquals(java.util.List.of(), IconMonitor.scanRegions(viewport, 0));
        assertEquals(java.util.List.of(new SurfaceRect(10, 20, 2, 2)),
            IconMonitor.scanRegions(viewport, 1));
        assertEquals(java.util.List.of(new SurfaceRect(10, 20, 26, 2)),
            IconMonitor.scanRegions(viewport, 13));
        assertEquals(java.util.List.of(
                new SurfaceRect(10, 20, 26, 2),
                new SurfaceRect(10, 22, 2, 2)),
            IconMonitor.scanRegions(viewport, 14));
        assertEquals(java.util.List.of(new SurfaceRect(10, 20, 26, 20)),
            IconMonitor.scanRegions(viewport, IconMonitor.SCAN_CELL_COUNT));
    }

    @Test
    void iconChangeRunsOneCompleteScanBeforeSettling() {
        IconMonitor monitor = new IconMonitor();
        IconMonitor.AnimationState state = monitor.createAnimationState();
        IconMonitor.Icon first = icon("activity", 28, 17);
        IconMonitor.Icon second = icon("trade_value", 27, 26);
        long start = 1_000_000_000L;

        assertFalse(state.frame(first, start).transitioning());
        IconMonitor.DisplayFrame started = state.frame(second, start);
        assertTrue(started.transitioning());
        assertEquals(0, started.completedCells());
        assertEquals(1, state.frame(second,
            start + IconMonitor.SCAN_STEP_NANOS).completedCells());
        assertFalse(state.frame(second,
            start + IconMonitor.SCAN_DURATION_NANOS).transitioning());
    }

    @Test
    void clearingAnUnusedMonitorPreventsAHiddenIconFromLeakingBackIn() {
        IconMonitor monitor = new IconMonitor();
        IconMonitor.AnimationState state = monitor.createAnimationState();
        IconMonitor.Icon first = icon("activity", 28, 17);
        IconMonitor.Icon second = icon("trade_value", 27, 26);

        assertFalse(state.frame(first, 100L).transitioning());
        state.reset();
        IconMonitor.DisplayFrame afterEmpty = state.frame(second, 200L);
        assertFalse(afterEmpty.transitioning());
        assertEquals(second, afterEmpty.to());
    }

    private static IconMonitor.Icon icon(String name, int width, int height) {
        return new IconMonitor.Icon(ResourceLocation.fromNamespaceAndPath(
            "cargoverse", "textures/gui/elements/" + name + ".png"), width, height);
    }
}
