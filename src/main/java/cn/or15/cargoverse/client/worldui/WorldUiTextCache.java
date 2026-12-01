package cn.or15.cargoverse.client.worldui;

import cn.or15.cargoverse.client.gui.GuiTextLayout;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.ToIntFunction;
import net.minecraft.client.gui.Font;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.util.FormattedCharSequence;

/** Shared literal/glyph shaping and measurements; mutable or translated components remain live. */
public final class WorldUiTextCache {
    static final int MAX_LAYOUTS = 2048;
    static final int MAX_GLYPHS = 256;
    private static final Map<Font, WorldUiTextCache> FONTS = new WeakHashMap<>();
    private static Language language;
    private final Map<Object, Layout> layouts = bounded(MAX_LAYOUTS);
    private final Map<TextBlockKey, TextBlock> textBlocks = bounded(256);
    // A rotating set of long labels must not evict the tiny working set of split-flap characters.
    private final Map<Object, Layout> glyphs = bounded(MAX_GLYPHS);

    private static <K, V> Map<K, V> bounded(int capacity) {
        return new LinkedHashMap<>(64, 0.75F, true) {
            @Override protected boolean removeEldestEntry(Map.Entry<K, V> entry) {
                return size() > capacity;
            }
        };
    }

    public static Layout prepare(Font font, String value) {
        return of(font).literal(value, Style.EMPTY, font::width);
    }

    public static Layout prepare(Font font, Component text) {
        if (text.getSiblings().isEmpty() && text.getContents() instanceof PlainTextContents plain) {
            return of(font).literal(plain.text(), text.getStyle(), font::width);
        }
        var sequence = text.getVisualOrderText();
        return new Layout(sequence, font.width(sequence));
    }

    public static Layout fitLiteral(Font font, String value, double available) {
        return of(font).fitted(value, (int) Math.max(0, Math.floor(available)), font::width);
    }

    public static TextBlock fitWrapped(Font font, String value, Style style, int width, int height,
                                       float preferredScale, float minimumScale) {
        var key = new TextBlockKey(value, style, width, height, preferredScale, minimumScale);
        return of(font).textBlock(font, key);
    }

    private synchronized TextBlock textBlock(Font font, TextBlockKey key) {
        return textBlocks.computeIfAbsent(key, entry -> {
            var fitted = GuiTextLayout.fitWrapped(font.getSplitter(), font.lineHeight,
                Component.literal(entry.text()).withStyle(entry.style()),
                entry.width(), entry.height(), entry.preferredScale(), entry.minimumScale());
            List<Layout> lines = fitted.lines().stream().map(line -> {
                var sequence = Language.getInstance().getVisualOrder(line);
                return new Layout(sequence, font.width(sequence));
            }).toList();
            return new TextBlock(lines, fitted.scale(), font.lineHeight * fitted.scale(),
                fitted.lineAdvance(font.lineHeight), fitted.textHeight(font.lineHeight));
        });
    }

    private static synchronized WorldUiTextCache of(Font font) {
        Language current = Language.getInstance();
        if (language != current) {
            FONTS.clear();
            language = current;
        }
        return FONTS.computeIfAbsent(font, ignored -> new WorldUiTextCache());
    }

    synchronized Layout literal(String value, Style style, ToIntFunction<FormattedCharSequence> measure) {
        Object key = style.isEmpty() ? value : new StyledLiteral(value, style);
        boolean single = value.length() == 1 || value.length() == 2
            && Character.isSurrogatePair(value.charAt(0), value.charAt(1));
        var cache = single ? glyphs : layouts;
        Layout cached = cache.get(key);
        if (cached == null) {
            var sequence = Component.literal(value).withStyle(style).getVisualOrderText();
            cached = new Layout(sequence, measure.applyAsInt(sequence));
            cache.put(key, cached);
        }
        return cached;
    }

    synchronized Layout fitted(String value, int available, ToIntFunction<FormattedCharSequence> measure) {
        Layout full = literal(value, Style.EMPTY, measure);
        if (full.width() <= available) return full;
        var key = new FittedLiteral(value, available);
        Layout cached = layouts.get(key);
        if (cached != null) return cached;
        int[] codePoints = value.codePoints().toArray();
        int low = 0, high = codePoints.length;
        while (low < high) {
            int middle = (low + high + 1) >>> 1;
            if (literal(new String(codePoints, 0, middle), Style.EMPTY, measure).width() <= available) low = middle;
            else high = middle - 1;
        }
        cached = literal(new String(codePoints, 0, low), Style.EMPTY, measure);
        layouts.put(key, cached);
        return cached;
    }

    public static synchronized void clear() { FONTS.clear(); language = null; }

    public record Layout(FormattedCharSequence sequence, int width) {}
    public record TextBlock(List<Layout> lines, float scale, float lineHeight, float lineAdvance, float height) {}
    private record StyledLiteral(String value, Style style) {}
    private record FittedLiteral(String value, int available) {}
    private record TextBlockKey(String text, Style style, int width, int height, float preferredScale, float minimumScale) {}
}
