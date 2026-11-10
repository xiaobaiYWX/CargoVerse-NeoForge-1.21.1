package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.worldui.SurfaceRect;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MicroficheReaderTest {
    @Test
    void stablePagesAndTheirLayersAndFrameTilesAreReused() {
        var reader = new MicroficheReader();
        var state = reader.createAnimationState();
        var first = content("OLD");
        var second = content("NEW");
        var initial = state.frame(first, 0L);
        org.junit.jupiter.api.Assertions.assertSame(initial, state.frame(first, 1L));
        state.frame(second, 2L);
        var settled = state.frame(second, 3_000_000_000L);
        org.junit.jupiter.api.Assertions.assertSame(settled, state.frame(second, 4_000_000_000L));
        org.junit.jupiter.api.Assertions.assertSame(settled.layers(50), settled.layers(100));
        var pages = reader.<String>createPageAnimationState();
        var stablePage = pages.frame("FIRST", 0L);
        org.junit.jupiter.api.Assertions.assertSame(stablePage, pages.frame("FIRST", 1L));
        org.junit.jupiter.api.Assertions.assertSame(stablePage.layers(50), stablePage.layers(100));
        var bounds = new SurfaceRect(5, 7, 100, 80);
        var layout = MicroficheFrameRenderer.layout(bounds);
        org.junit.jupiter.api.Assertions.assertSame(layout, MicroficheFrameRenderer.layout(new SurfaceRect(5, 7, 100, 80)));
        org.junit.jupiter.api.Assertions.assertNotSame(layout, MicroficheFrameRenderer.layout(new SurfaceRect(5, 7, 101, 80)));
        assertEquals(4 + 2 * layout.horizontalTiles().size() + 2 * layout.verticalTiles().size(), layout.pieces().size());
        var clippedEdge = layout.pieces().stream().filter(piece -> piece.bounds().width() == 12).findFirst().orElseThrow();
        assertEquals(0.6F, clippedEdge.uExtent());
        assertEquals(12, clippedEdge.sourceWidth());
    }

    @Test
    void contentAreaStaysInsideTheAuthoredFrameInsets() {
        SurfaceRect bounds = new SurfaceRect(5, 7, 100, 80);

        assertEquals(new SurfaceRect(15, 13, 80, 68),
            MicroficheReader.contentBounds(bounds));
        assertEquals(0xFFCDCCAB, MicroficheReader.BACKGROUND_COLOR);
        assertEquals(0xFF000000, MicroficheReader.CONTENT_COLOR);
        assertEquals(0xFFFFFFFF, MicroficheReader.ICON_COLOR);
    }

    @Test
    void edgesArePixelTiledAndOnlyTheFinalTileIsClipped() {
        MicroficheFrameRenderer.FrameLayout layout = MicroficheFrameRenderer.layout(
            new SurfaceRect(5, 7, 100, 80));

        assertEquals(List.of(20.0D, 20.0D, 20.0D, 12.0D),
            layout.horizontalTiles().stream().map(SurfaceRect::width).toList());
        assertEquals(List.of(10.0D, 10.0D, 10.0D, 10.0D, 8.0D),
            layout.verticalTiles().stream().map(SurfaceRect::height).toList());
    }

    @Test
    void boundsMustFitFourAuthoredCorners() {
        assertThrows(IllegalArgumentException.class, () ->
            MicroficheFrameRenderer.layout(new SurfaceRect(0, 0,
                MicroficheReader.MIN_WIDTH - 1,
                MicroficheReader.MIN_HEIGHT)));
        assertThrows(IllegalArgumentException.class, () ->
            MicroficheFrameRenderer.layout(new SurfaceRect(0, 0,
                MicroficheReader.MIN_WIDTH,
                MicroficheReader.MIN_HEIGHT - 1)));
        assertThrows(IllegalArgumentException.class, () ->
            MicroficheFrameRenderer.layout(new SurfaceRect(0, 0,
                Double.NaN, MicroficheReader.MIN_HEIGHT)));
    }

    @Test
    void contentChangeSlidesOldPageDownAndNewPageInFromAbove() {
        MicroficheReader reader = new MicroficheReader();
        MicroficheReader.AnimationState state = reader.createAnimationState();
        MicroficheReader.Content first = content("OLD");
        MicroficheReader.Content second = content("NEW");
        long start = 1_000_000_000L;

        assertFalse(state.frame(first, start).transitioning());
        MicroficheReader.DisplayFrame started = state.frame(second, start);
        assertTrue(started.transitioning());
        assertEquals(List.of(
                new MicroficheReader.SlideLayer(first, 0.0D),
                new MicroficheReader.SlideLayer(second, -80.0D)),
            started.layers(80.0D));

        MicroficheReader.DisplayFrame halfway = state.frame(second,
            start + MicroficheReader.SLIDE_DURATION_NANOS / 2L);
        assertEquals(0.5D, halfway.progress());
        assertEquals(List.of(
                new MicroficheReader.SlideLayer(first, 40.0D),
                new MicroficheReader.SlideLayer(second, -40.0D)),
            halfway.layers(80.0D));
        assertFalse(state.frame(second,
            start + MicroficheReader.SLIDE_DURATION_NANOS).transitioning());
    }

    @Test
    void customPagesUseTheReaderOwnedSlideTimeline() {
        MicroficheReader reader = new MicroficheReader();
        MicroficheReader.PageAnimationState<String> state =
            reader.createPageAnimationState();
        long start = 2_000_000_000L;

        assertFalse(state.frame("FIRST", start).transitioning());
        MicroficheReader.PageFrame<String> started =
            state.frame("SECOND", start);
        assertEquals(List.of(
                new MicroficheReader.PageLayer<>("FIRST", 0.0D),
                new MicroficheReader.PageLayer<>("SECOND", -60.0D)),
            started.layers(60.0D));

        MicroficheReader.PageFrame<String> halfway = state.frame("SECOND",
            start + MicroficheReader.SLIDE_DURATION_NANOS / 2L);
        assertEquals(List.of(
                new MicroficheReader.PageLayer<>("FIRST", 30.0D),
                new MicroficheReader.PageLayer<>("SECOND", -30.0D)),
            halfway.layers(60.0D));
    }

    @Test
    void projectionSurfaceDarkensTowardEdgesAndFlickersAsOneLayer() {
        List<MicroficheReader.BackgroundBand> bands =
            MicroficheReader.backgroundBands(new SurfaceRect(10, 20, 80, 40));

        assertEquals(5, bands.size());
        assertEquals(new SurfaceRect(10, 20, 80, 40), bands.getFirst().bounds());
        assertEquals(new SurfaceRect(18, 28, 64, 24), bands.getLast().bounds());
        assertTrue(bands.getFirst().brightness() < bands.getLast().brightness());

        int edge = MicroficheReader.backgroundColorAtTime(
            bands.getFirst().brightness(), 0L);
        int center = MicroficheReader.backgroundColorAtTime(
            bands.getLast().brightness(), 0L);
        int nextFrame = MicroficheReader.backgroundColorAtTime(
            bands.getLast().brightness(), 33_333_333L);
        assertEquals(0xFF, edge >>> 24);
        assertEquals(0xFF, center >>> 24);
        assertTrue((edge & 0x00FFFFFF) < (center & 0x00FFFFFF));
        assertNotEquals(center, nextFrame);
    }

    @Test
    void textRowsUseFixedCompactSpacingOwnedByTheReader() {
        assertEquals(2.0D, MicroficheReader.textLineY(0));
        assertEquals(10.0D, MicroficheReader.textLineY(1));
        assertEquals(18.0D, MicroficheReader.textLineY(2));
        assertThrows(IllegalArgumentException.class,
            () -> MicroficheReader.textLineY(-1));
    }

    @Test
    void contentElementsRejectInvalidLocalGeometry() {
        assertThrows(IllegalArgumentException.class,
            () -> new MicroficheReader.SimpleIcon(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                    "cargoverse", "textures/test.png"),
                16, 16, new SurfaceRect(-1, 0, 8, 8)));
    }

    @Test
    void textFormattingIsStrippedByTheBlackFilter() {
        MicroficheReader.TextLine line = new MicroficheReader.TextLine(
            net.minecraft.network.chat.Component.literal("FILTERED")
                .withColor(0xFF0000));

        assertEquals("FILTERED", line.text().getString());
        assertNull(line.text().getStyle().getColor());
    }

    @Test
    void contentSupportsDecodedAndManuallyEnteredLineBreaks() {
        MicroficheReader.Content content = new MicroficheReader.Content(List.of(
            new MicroficheReader.TextLine("FIRST\nSECOND\\nTHIRD\r\nFOURTH")),
            List.of());

        assertEquals(List.of("FIRST", "SECOND", "THIRD", "FOURTH"),
            content.textLines().stream()
                .map(MicroficheReader.TextLine::plainText).toList());
        assertEquals(List.of("A", "", "B"),
            MicroficheReader.manualLines("A\\n\\nB"));
    }

    private static MicroficheReader.Content content(String text) {
        return new MicroficheReader.Content(List.of(
            new MicroficheReader.TextLine(text)), List.of());
    }
}
