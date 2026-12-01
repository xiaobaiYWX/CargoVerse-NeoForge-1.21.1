package cn.or15.cargoverse.client.handbook;

import net.minecraft.resources.ResourceLocation;

import java.util.List;

import static cn.or15.cargoverse.client.handbook.HandbookTextLayout.Line;

/** Page-local, immutable drawing commands. All body coordinates include BODY_TOP. */
public record HandbookLayout(List<Page> pages, List<String> diagnostics) {
    public static final int WIDTH = 130;
    public static final int BODY_TOP = 28;
    public static final int BODY_HEIGHT = 158;
    public static final int MAX_PAGES = 256;
    public HandbookLayout {
        pages = List.copyOf(pages); diagnostics = List.copyOf(diagnostics);
    }

    public record Anchor(int line, int fragment, String contentKey) {
        public Anchor(int line, int fragment) { this(line, fragment, ""); }
    }
    public record Page(List<Element> elements) {
        public Page { elements = List.copyOf(elements); }
        public Anchor anchor() {
            return elements.isEmpty() ? new Anchor(1, 0) : elements.getFirst().anchor();
        }
        public Hit hit(double x, double y) {
            Hit result = null;
            for (Element element : elements) {
                if (x < element.x() || x >= element.x() + element.width()
                    || y < element.y() || y >= element.y() + element.height()) continue;
                ResourceLocation link = null;
                boolean ponder = false;
                if (element instanceof Text text) {
                    int left = text.x();
                    for (var run : text.line().runs()) {
                        if (x >= left && x < left + run.width()) {
                            link = run.span().link(); ponder = run.span().ponder(); break;
                        }
                        left += run.width();
                    }
                }
                result = new Hit(element, link, ponder);
            }
            return result;
        }
    }
    public record Hit(Element element, ResourceLocation link, boolean ponder) { }
    public sealed interface Element permits Text, Picture, Box {
        int x(); int y(); int width(); int height(); Anchor anchor();
    }
    public record Text(int x, int y, int width, int height, Line line, Anchor anchor) implements Element { }
    public record Picture(int x, int y, int width, int height, ResourceLocation texture,
                          String caption, ImageInfo info, Anchor anchor) implements Element { }
    public record Box(int x, int y, int width, int height, boolean warning, Anchor anchor) implements Element { }
    public record ImageInfo(int width, int height, boolean missing) {
        public static final ImageInfo MISSING = new ImageInfo(64, 48, true);
        public ImageInfo { if (width < 1 || height < 1) throw new IllegalArgumentException("Invalid picture dimensions"); }
    }

    public int pageFor(Anchor anchor, int fallback) {
        if (anchor == null) return Math.clamp(fallback, 0, pages.size() - 1);
        if (!anchor.contentKey().isEmpty()) {
            int matching = -1;
            for (int page = 0; page < pages.size(); page++) {
                for (Element element : pages.get(page).elements()) {
                    Anchor candidate = element.anchor();
                    if (!candidate.contentKey().equals(anchor.contentKey())) continue;
                    if (candidate.fragment() == anchor.fragment()) return page;
                    if (matching < 0 || candidate.fragment() <= anchor.fragment()) matching = page;
                }
            }
            if (matching >= 0) return matching;
        }
        int nearest = -1;
        for (int page = 0; page < pages.size(); page++) {
            for (Element element : pages.get(page).elements()) {
                if (element.anchor().equals(anchor)) return page;
                if (element.anchor().line() <= anchor.line()) nearest = page;
            }
        }
        return nearest < 0 ? Math.clamp(fallback, 0, pages.size() - 1) : nearest;
    }
}
