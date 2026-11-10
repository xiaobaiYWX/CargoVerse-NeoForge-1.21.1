package cn.or15.cargoverse.client.worldui;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.ToIntFunction;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorldUiTextCacheTest {
    @Test void unicodeGlyphsAndStylesSurviveAnOversizedRotatingLabelWorkingSet() {
        var cache = new WorldUiTextCache();
        var normal = cache.literal("A", Style.EMPTY, ignored -> 6);
        var bold = cache.literal("A", Style.EMPTY.withBold(true), ignored -> 7);
        var chinese = cache.literal("货", Style.EMPTY, ignored -> 9);
        var ship = cache.literal("🚢", Style.EMPTY, ignored -> 10);
        for (int frame = 0; frame < 3; frame++) {
            for (int i = 0; i < 4096; i++) cache.literal("name-" + i, Style.EMPTY, ignored -> 24);
            assertSame(normal, cache.literal("A", Style.EMPTY, ignored -> { fail("Glyph reshaped"); return 0; }));
            assertSame(bold, cache.literal("A", Style.EMPTY.withBold(true), ignored -> 0));
            assertSame(chinese, cache.literal("货", Style.EMPTY, ignored -> 0));
            assertSame(ship, cache.literal("🚢", Style.EMPTY, ignored -> 0));
        }
    }

    @Test void theIndependentGlyphCacheIsAlsoBounded() {
        var cache = new WorldUiTextCache();
        var first = cache.literal("A", Style.EMPTY, ignored -> 6);
        for (int i = 0; i < WorldUiTextCache.MAX_GLYPHS; i++)
            cache.literal(Character.toString(0x4e00 + i), Style.EMPTY, ignored -> 9);
        assertNotSame(first, cache.literal("A", Style.EMPTY, ignored -> 6));
    }

    @Test
    void repeatedUnicodeGlyphsAndLiteralLabelsAreShapedAndMeasuredOncePerStyle() {
        var cache = new WorldUiTextCache();
        AtomicInteger measurements = new AtomicInteger();
        ToIntFunction<FormattedCharSequence> measure = sequence -> { measurements.incrementAndGet(); return 9; };
        var layout = cache.literal("货物🚢", Style.EMPTY, measure);
        for (int i = 0; i < 1000; i++) assertSame(layout, cache.literal(new String("货物🚢"), Style.EMPTY, measure));
        assertEquals(1, measurements.get());
        assertNotSame(layout, cache.literal("货物🚢", Style.EMPTY.withBold(true), measure));
        assertEquals(2, measurements.get());
        assertEquals(9, layout.width());
    }

    @Test
    void longLiteralClippingIsCachedAndNeverSplitsASupplementaryCharacter() {
        var cache = new WorldUiTextCache();
        AtomicInteger measurements = new AtomicInteger();
        ToIntFunction<FormattedCharSequence> measure = sequence -> {
            measurements.incrementAndGet();
            AtomicInteger width = new AtomicInteger();
            sequence.accept((index, style, codePoint) -> { width.incrementAndGet(); return true; });
            return width.get();
        };
        var fit = cache.fitted("A🚢B", 2, measure);
        assertEquals(2, fit.width());
        var codePoints = new java.util.ArrayList<Integer>();
        fit.sequence().accept((index, style, codePoint) -> { codePoints.add(codePoint); return true; });
        assertEquals(java.util.List.of((int) 'A', 0x1f6a2), codePoints);
        int firstMeasurements = measurements.get();
        for (int i = 0; i < 1000; i++) assertSame(fit, cache.fitted("A🚢B", 2, measure));
        assertEquals(firstMeasurements, measurements.get());
        assertNotSame(fit, cache.fitted("A🚢B", 1, measure));
    }

    @Test
    void changingLabelsCannotGrowThePresentationCacheWithoutLimit() {
        var cache = new WorldUiTextCache();
        var first = cache.literal("first", Style.EMPTY, ignored -> 1);
        for (int i = 0; i < WorldUiTextCache.MAX_LAYOUTS; i++) cache.literal("name" + i, Style.EMPTY, ignored -> 1);
        assertNotSame(first, cache.literal("first", Style.EMPTY, ignored -> 1));
    }
}
