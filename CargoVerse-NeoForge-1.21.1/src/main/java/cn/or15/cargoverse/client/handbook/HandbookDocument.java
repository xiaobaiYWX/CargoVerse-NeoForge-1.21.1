package cn.or15.cargoverse.client.handbook;

import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** Immutable, source-located content. No rendering or live game data belongs here. */
public record HandbookDocument(ResourceLocation id, ResourceLocation source,
                               HandbookCategory category, String title, int order,
                               ResourceLocation icon, List<Block> blocks,
                               List<Diagnostic> diagnostics) {
    public HandbookDocument {
        blocks = List.copyOf(blocks);
        diagnostics = List.copyOf(diagnostics);
    }

    public boolean hasErrors() { return diagnostics.stream().anyMatch(Diagnostic::error); }

    public record Diagnostic(int line, boolean error, String message) { }

    public record Span(String text, boolean bold, boolean code, ResourceLocation link, boolean ponder) {
        public Span(String text, boolean bold, boolean code, ResourceLocation link) {
            this(text, bold, code, link, false);
        }
        public static Span plain(String text) { return new Span(text, false, false, null); }
    }

    public sealed interface Block permits Text, Image, PageBreak { int line(); }
    public enum Kind { PARAGRAPH, HEADING, LIST_ITEM, NOTE, WARNING }

    /** List indentation is measured from the widest prefix of its list, not a fixed number. */
    public record Text(int line, Kind kind, List<Span> spans, String prefix,
                       String widestPrefix) implements Block {
        public Text { spans = List.copyOf(spans); }
    }

    public record Image(int line, ResourceLocation texture, String caption,
                        int width, int maxHeight) implements Block { }
    public record PageBreak(int line) implements Block { }
}
