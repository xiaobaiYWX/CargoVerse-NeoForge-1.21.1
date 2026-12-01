package cn.or15.cargoverse.client.handbook;

import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static cn.or15.cargoverse.client.handbook.HandbookDocument.Span;

/** Pure glyph measurement and wrapping; independent of Minecraft's window and GL context. */
public final class HandbookTextLayout {
    private HandbookTextLayout() { }

    public interface Metrics {
        int width(String text, boolean bold, boolean code);
        int lineHeight();
        default String noteLabel(boolean warning, boolean continued) {
            return (warning ? "Warning" : "Note") + (continued ? " (cont.)" : "");
        }
    }

    public record Run(Span span, int width) { }
    public record Line(List<Run> runs, int width) {
        public Line { runs = List.copyOf(runs); }
        public String plain() {
            StringBuilder text = new StringBuilder();
            runs.forEach(run -> text.append(run.span().text()));
            return text.toString();
        }
    }
    private record Glyph(String value, Span style, int width) { }

    public static List<Line> wrap(List<Span> spans, int width, Metrics metrics) {
        if (width < 1) throw new IllegalArgumentException("Text has no available width");
        List<Glyph> glyphs = new ArrayList<>();
        BreakIterator iterator = BreakIterator.getCharacterInstance(Locale.ROOT);
        for (Span span : spans) {
            iterator.setText(span.text());
            int start = iterator.first();
            for (int end = iterator.next(); end != BreakIterator.DONE; start = end, end = iterator.next()) {
                String value = span.text().substring(start, end);
                int measured = metrics.width(value, span.bold(), span.code());
                if (measured > width) throw new IllegalArgumentException("A glyph exceeds the text area");
                glyphs.add(new Glyph(value, span, measured));
            }
        }
        List<Line> result = new ArrayList<>();
        for (int start = 0; start < glyphs.size();) {
            while (start < glyphs.size() && glyphs.get(start).value().isBlank()) start++;
            if (start == glyphs.size()) break;
            int end = start, measured = 0, lastBreak = -1;
            while (end < glyphs.size() && measured + glyphs.get(end).width() <= width) {
                Glyph glyph = glyphs.get(end);
                measured += glyph.width();
                if (glyph.value().isBlank() || cjk(glyph.value())) lastBreak = end + 1;
                end++;
            }
            if (end == start) throw new IllegalArgumentException("Text wrapping cannot advance");
            if (end < glyphs.size() && lastBreak > start) end = lastBreak;
            int visibleEnd = end;
            while (visibleEnd > start && glyphs.get(visibleEnd - 1).value().isBlank()) visibleEnd--;
            List<Run> runs = new ArrayList<>();
            StringBuilder text = new StringBuilder();
            Span style = null;
            int lineWidth = 0;
            for (int index = start; index < visibleEnd; index++) {
                Glyph glyph = glyphs.get(index);
                if (style != null && !sameStyle(style, glyph.style())) {
                    int actual = metrics.width(text.toString(), style.bold(), style.code());
                    runs.add(new Run(new Span(text.toString(), style.bold(), style.code(), style.link(), style.ponder()), actual));
                    lineWidth += actual;
                    text.setLength(0);
                }
                style = glyph.style(); text.append(glyph.value());
            }
            if (!text.isEmpty()) {
                int actual = metrics.width(text.toString(), style.bold(), style.code());
                runs.add(new Run(new Span(text.toString(), style.bold(), style.code(), style.link(), style.ponder()), actual));
                lineWidth += actual;
            }
            if (lineWidth > width) throw new IllegalArgumentException("Font measurement exceeds available line width");
            result.add(new Line(runs, lineWidth));
            start = end;
        }
        return List.copyOf(result);
    }

    private static boolean sameStyle(Span first, Span second) {
        return first.bold() == second.bold() && first.code() == second.code()
            && java.util.Objects.equals(first.link(), second.link()) && first.ponder() == second.ponder();
    }

    private static boolean cjk(String value) {
        var script = Character.UnicodeScript.of(value.codePointAt(0));
        return script == Character.UnicodeScript.HAN || script == Character.UnicodeScript.HIRAGANA
            || script == Character.UnicodeScript.KATAKANA || script == Character.UnicodeScript.HANGUL;
    }
}
