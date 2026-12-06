package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiTextCache;
import cn.or15.cargoverse.worldui.SurfaceRect;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Stretchable microfiche-reader filter composed from pixel-art frame tiles and
 * a projected reading surface. It fits text to the viewport, preserves simple-icon
 * colors, flickers the projected surface and slides vertically between pages.
 */
public final class MicroficheReader {
    public static final int BACKGROUND_COLOR = 0xFFCDCCAB;
    public static final int CONTENT_COLOR = 0xFF000000;
    public static final int ICON_COLOR = 0xFFFFFFFF;
    public static final int CORNER_WIDTH = MicroficheFrameRenderer.CORNER_WIDTH;
    public static final int CORNER_HEIGHT = MicroficheFrameRenderer.CORNER_HEIGHT;
    public static final int SIDE_WIDTH = MicroficheFrameRenderer.SIDE_WIDTH;
    public static final int SIDE_TILE_HEIGHT = MicroficheFrameRenderer.SIDE_TILE_HEIGHT;
    public static final int EDGE_TILE_WIDTH = MicroficheFrameRenderer.EDGE_TILE_WIDTH;
    public static final int EDGE_HEIGHT = MicroficheFrameRenderer.EDGE_HEIGHT;
    public static final int MIN_WIDTH = MicroficheFrameRenderer.MIN_WIDTH;
    public static final int MIN_HEIGHT = MicroficheFrameRenderer.MIN_HEIGHT;
    public static final float TEXT_SCALE = 0.65F;
    private static final float MIN_TEXT_SCALE = 0.32F;
    private static final double TEXT_INSET_X = 5.0D;
    private static final double TEXT_INSET_Y = 4.0D;
    private static final Style BOLD = Style.EMPTY.withBold(true);
    static final long SLIDE_DURATION_NANOS = 350_000_000L;

    // Keep the whole reader clear of the terminal model along the surface normal.
    private static final double WORLD_SURFACE_OFFSET = 0.05D;
    private static final double FRAME_LAYER_OFFSET = 0.0001D;
    private static final double CONTENT_LAYER_OFFSET = 0.00005D;
    private static final double BACKGROUND_LAYER_STEP = 0.000001D;
    private static final double MAX_BACKGROUND_BAND_WIDTH = 2.0D;
    private static final double[] BACKGROUND_BRIGHTNESS = {
        0.62D, 0.72D, 0.82D, 0.91D, 1.0D
    };
    private final InstrumentInfo info;

    public MicroficheReader() {
        this(InstrumentInfo.localized("microfiche_reader"));
    }

    public MicroficheReader(InstrumentInfo info) {
        this.info = Objects.requireNonNull(info, "info");
    }

    public AnimationState createAnimationState() {
        return new AnimationState();
    }

    /**
     * Creates a retained slide state for callers that provide their own page layout.
     * The reader continues to own transition timing and movement while the caller
     * only draws one page at the translated content bounds supplied by the callback.
     */
    public <T> PageAnimationState<T> createPageAnimationState() {
        return new PageAnimationState<>();
    }

    /** Draws the filter into an ordinary GUI rectangle at authored pixel size. */
    public void render(GuiGraphics graphics, int x, int y,
                       int width, int height) {
        renderGui(graphics, null, DisplayFrame.stable(Content.empty()),
            x, y, width, height, System.nanoTime());
    }

    /** Draws stable black text and original-color icons through this filter. */
    public void render(GuiGraphics graphics, Font font, Content content,
                       int x, int y, int width, int height) {
        renderGui(graphics, Objects.requireNonNull(font, "font"),
            DisplayFrame.stable(content), x, y, width, height,
            System.nanoTime());
    }

    /** Draws content with a downward slide whenever the requested content changes. */
    public void renderAnimated(GuiGraphics graphics, Font font, Content content,
                               int x, int y, int width, int height,
                               AnimationState state) {
        renderAnimatedAtTime(graphics, font, content, x, y, width, height,
            state, System.nanoTime());
    }

    void renderAnimatedAtTime(GuiGraphics graphics, Font font, Content content,
                              int x, int y, int width, int height,
                              AnimationState state, long nowNanos) {
        Objects.requireNonNull(state, "state");
        renderGui(graphics, Objects.requireNonNull(font, "font"),
            state.frame(content, nowNanos), x, y, width, height, nowNanos);
    }

    private static void renderGui(GuiGraphics graphics, Font font,
                                  DisplayFrame frame,
                                  int x, int y, int width, int height,
                                  long nowNanos) {
        Objects.requireNonNull(graphics, "graphics");
        MicroficheFrameRenderer.FrameLayout layout =
            MicroficheFrameRenderer.layout(new SurfaceRect(x, y, width, height));
        SurfaceRect content = layout.contentBounds();
        drawGuiBackground(graphics, content, nowNanos);
        RenderSystem.enableBlend();
        if (font != null) {
            drawGuiContent(graphics, font, frame, content);
        }
        MicroficheFrameRenderer.drawGui(graphics, layout);
    }

    /** Draws the same filter on a world-surface canvas. */
    public void render(WorldUiRenderContext context, SurfaceRect bounds,
                       double outward) {
        renderWorld(context, DisplayFrame.stable(Content.empty()), bounds,
            outward, System.nanoTime());
    }

    /** Draws stable black text and original-color icons through this filter. */
    public void render(WorldUiRenderContext context, Content content,
                       SurfaceRect bounds, double outward) {
        renderWorld(context, DisplayFrame.stable(content), bounds,
            outward, System.nanoTime());
    }

    /** Draws content with a downward slide whenever the requested content changes. */
    public void renderAnimated(WorldUiRenderContext context, Content content,
                               SurfaceRect bounds, double outward,
                               AnimationState state) {
        renderAnimatedAtTime(context, content, bounds, outward, state,
            System.nanoTime());
    }

    /**
     * Draws a world-space reader whose page has a custom layout. Page changes use
     * the same downward slide as ordinary {@link Content}; the callback receives
     * translated content bounds plus the fixed viewport for visibility clipping.
     */
    public <T> void renderAnimatedPage(WorldUiRenderContext context, T page,
                                       SurfaceRect bounds, double outward,
                                       PageAnimationState<T> state,
                                       WorldPageRenderer<T> renderer) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(page, "page");
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(renderer, "renderer");
        long nowNanos = System.nanoTime();
        MicroficheFrameRenderer.FrameLayout layout =
            MicroficheFrameRenderer.layout(bounds);
        SurfaceRect viewport = layout.contentBounds();
        double surfaceOutward = outward + WORLD_SURFACE_OFFSET;
        drawWorldBackground(context, viewport, surfaceOutward, nowNanos);
        for (PageLayer<T> layer : state.frame(page, nowNanos)
            .layers(viewport.height())) {
            renderer.render(context, layer.page(), viewport, layer.offsetY(),
                surfaceOutward + CONTENT_LAYER_OFFSET);
        }
        MicroficheFrameRenderer.drawWorld(context, layout,
            surfaceOutward + FRAME_LAYER_OFFSET);
        InstrumentHoverFeedback.render(context, bounds, this.info, surfaceOutward);
    }

    void renderAnimatedAtTime(WorldUiRenderContext context, Content content,
                              SurfaceRect bounds, double outward,
                              AnimationState state, long nowNanos) {
        Objects.requireNonNull(state, "state");
        renderWorld(context, state.frame(content, nowNanos), bounds,
            outward, nowNanos);
    }

    private void renderWorld(WorldUiRenderContext context,
                             DisplayFrame frame,
                             SurfaceRect bounds, double outward,
                             long nowNanos) {
        Objects.requireNonNull(context, "context");
        MicroficheFrameRenderer.FrameLayout layout =
            MicroficheFrameRenderer.layout(bounds);
        double surfaceOutward = outward + WORLD_SURFACE_OFFSET;
        drawWorldBackground(context, layout.contentBounds(), surfaceOutward, nowNanos);
        drawWorldContent(context, frame, layout.contentBounds(),
            surfaceOutward + CONTENT_LAYER_OFFSET);
        MicroficheFrameRenderer.drawWorld(context, layout,
            surfaceOutward + FRAME_LAYER_OFFSET);
        InstrumentHoverFeedback.render(context, bounds, this.info, surfaceOutward);
    }

    /** Returns the area reserved for future text and diagram content. */
    public static SurfaceRect contentBounds(SurfaceRect bounds) {
        return MicroficheFrameRenderer.layout(bounds).contentBounds();
    }

    private static void drawGuiContent(GuiGraphics graphics, Font font,
                                       DisplayFrame frame,
                                       SurfaceRect viewport) {
        graphics.enableScissor(round(viewport.x()), round(viewport.y()),
            round(viewport.right()), round(viewport.bottom()));
        try {
            for (SlideLayer layer : frame.layers(viewport.height())) {
                drawGuiContentLayer(graphics, font, layer, viewport);
            }
        } finally {
            graphics.disableScissor();
        }
    }

    private static void drawGuiContentLayer(GuiGraphics graphics, Font font,
                                            SlideLayer layer,
                                            SurfaceRect viewport) {
        if (!layer.content().textLines().isEmpty()) {
            SurfaceRect bounds = textBounds(viewport);
            var text = WorldUiTextCache.fitWrapped(font, layer.content().plainText(), Style.EMPTY,
                (int) bounds.width(), (int) bounds.height(), TEXT_SCALE, MIN_TEXT_SCALE);
            graphics.pose().pushPose();
            graphics.pose().translate(bounds.x(), bounds.y() + layer.offsetY(), 0.0D);
            graphics.pose().scale(text.scale(), text.scale(), 1.0F);
            int y = 0;
            for (var line : text.lines()) {
                graphics.drawString(font, line.sequence(), 0, y, CONTENT_COLOR, false);
                y += font.lineHeight + 1;
            }
            graphics.pose().popPose();
        }
        for (SimpleIcon icon : layer.content().icons()) {
            SurfaceRect box = positioned(viewport, icon.bounds());
            InstrumentTextureRenderer.drawGuiFragment(graphics, icon.texture(),
                icon.textureWidth(), icon.textureHeight(),
                InstrumentTextureRenderer.fitAspect(box,
                    icon.textureWidth(), icon.textureHeight()),
                viewport, 0.0D, layer.offsetY(), ICON_COLOR);
        }
    }

    private static void drawWorldContent(WorldUiRenderContext context,
                                         DisplayFrame frame,
                                         SurfaceRect viewport, double outward) {
        for (SlideLayer layer : frame.layers(viewport.height())) {
            drawWorldContentLayer(context, layer, viewport, outward);
        }
    }

    private static void drawWorldContentLayer(WorldUiRenderContext context,
                                              SlideLayer layer,
                                              SurfaceRect viewport,
                                              double outward) {
        if (!layer.content().textLines().isEmpty()) {
            drawTextPage(context, viewport, layer.content().plainText(),
                TEXT_SCALE, false, false, layer.offsetY(), outward);
        }
        for (SimpleIcon icon : layer.content().icons()) {
            SurfaceRect box = positioned(viewport, icon.bounds());
            InstrumentTextureRenderer.drawWorldFragment(context, icon.texture(),
                InstrumentTextureRenderer.fitAspect(box,
                    icon.textureWidth(), icon.textureHeight()),
                viewport, 0.0D, layer.offsetY(), outward, ICON_COLOR, false);
        }
    }

    /** Draws plain text supplied by the caller through the reader's padded viewport. */
    public static void drawTextPage(WorldUiRenderContext context, SurfaceRect viewport, String value,
                                    float preferredScale, boolean centered, boolean bold, double offsetY, double outward) {
        if (value.isBlank()) return;
        SurfaceRect bounds = textBounds(viewport);
        var text = context.fitWrappedText(value, bold ? BOLD : Style.EMPTY, bounds, preferredScale, MIN_TEXT_SCALE);
        drawTextBlock(context, bounds, bounds, text, centered, centered, offsetY, outward);
    }

    /** Separates the first authored line as a heading and fits the remaining paragraphs below it. */
    public static void drawDocumentPage(WorldUiRenderContext context, SurfaceRect viewport, String value,
                                        float titleScale, float bodyScale, double offsetY, double outward) {
        SurfaceRect bounds = textBounds(viewport);
        int separator = value.indexOf('\n');
        String heading = separator >= 0 ? value.substring(0, separator) : value;
        String body = separator >= 0 ? value.substring(separator + 1) : "";
        SurfaceRect titleBounds = new SurfaceRect(bounds.x(), bounds.y(), bounds.width(),
            body.isBlank() ? bounds.height() : bounds.height() / 3.0D);
        var title = context.fitWrappedText(heading, BOLD, titleBounds, titleScale, MIN_TEXT_SCALE);
        drawTextBlock(context, bounds, titleBounds, title, true, false, offsetY, outward);
        if (!body.isBlank()) {
            double titleSpace = title.height() + 2.0D;
            SurfaceRect bodyBounds = new SurfaceRect(bounds.x(), bounds.y() + titleSpace,
                bounds.width(), bounds.height() - titleSpace);
            var text = context.fitWrappedText(body, Style.EMPTY, bodyBounds, bodyScale, MIN_TEXT_SCALE);
            drawTextBlock(context, bounds, bodyBounds, text, false, false, offsetY, outward);
        }
    }

    private static void drawTextBlock(WorldUiRenderContext context, SurfaceRect viewport, SurfaceRect bounds,
                                      WorldUiTextCache.TextBlock text, boolean centerX, boolean centerY,
                                      double offsetY, double outward) {
        double y = bounds.y() + offsetY;
        if (centerY) y += (bounds.height() - text.height()) / 2.0D;
        for (var line : text.lines()) {
            if (y + text.lineHeight() > viewport.bottom() + 0.0001D) break;
            if (line.width() > 0 && y >= viewport.y()) {
                double x = bounds.x();
                if (centerX) x += (bounds.width() - line.width() * text.scale()) / 2.0D;
                context.drawText(line, x, y, text.scale(), text.scale(), outward, CONTENT_COLOR);
            }
            y += text.lineAdvance();
        }
    }

    static SurfaceRect textBounds(SurfaceRect viewport) {
        // The corner tiles extend farther into the viewport than the straight edges.
        double insetX = Math.min(TEXT_INSET_X, viewport.width() / 4.0D);
        return new SurfaceRect(viewport.x() + insetX, viewport.y() + TEXT_INSET_Y,
            viewport.width() - insetX * 2, viewport.height() - TEXT_INSET_Y * 2);
    }

    static List<BackgroundBand> backgroundBands(SurfaceRect viewport) {
        Objects.requireNonNull(viewport, "viewport");
        requireFinite(viewport);
        double bandWidth = Math.min(MAX_BACKGROUND_BAND_WIDTH,
            Math.min(viewport.width(), viewport.height())
                / (BACKGROUND_BRIGHTNESS.length * 2.0D));
        List<BackgroundBand> bands = new ArrayList<>(BACKGROUND_BRIGHTNESS.length);
        for (int index = 0; index < BACKGROUND_BRIGHTNESS.length; index++) {
            double inset = bandWidth * index;
            bands.add(new BackgroundBand(new SurfaceRect(
                viewport.x() + inset,
                viewport.y() + inset,
                viewport.width() - inset * 2.0D,
                viewport.height() - inset * 2.0D),
                BACKGROUND_BRIGHTNESS[index]));
        }
        return List.copyOf(bands);
    }

    static int backgroundColorAtTime(double brightness, long nowNanos) {
        if (!Double.isFinite(brightness) || brightness < 0.0D
            || brightness > 1.0D) {
            throw new IllegalArgumentException(
                "brightness must be finite and between 0 and 1");
        }
        return InstrumentFlicker.color(BACKGROUND_COLOR, nowNanos, brightness);
    }

    private static void drawGuiBackground(GuiGraphics graphics,
                                          SurfaceRect viewport,
                                          long nowNanos) {
        for (BackgroundBand band : backgroundBands(viewport)) {
            graphics.fill(round(band.bounds().x()), round(band.bounds().y()),
                round(band.bounds().right()), round(band.bounds().bottom()),
                backgroundColorAtTime(band.brightness(), nowNanos));
        }
    }

    private static void drawWorldBackground(WorldUiRenderContext context,
                                            SurfaceRect viewport,
                                            double outward,
                                            long nowNanos) {
        List<BackgroundBand> bands = backgroundBands(viewport);
        for (int index = 0; index < bands.size(); index++) {
            BackgroundBand band = bands.get(index);
            context.fillColor(band.bounds(),
                outward + index * BACKGROUND_LAYER_STEP,
                backgroundColorAtTime(band.brightness(), nowNanos));
        }
    }

    private static SurfaceRect positioned(SurfaceRect viewport,
                                          SurfaceRect local) {
        return new SurfaceRect(viewport.x() + local.x(),
            viewport.y() + local.y(),
            local.width(), local.height());
    }

    private static int round(double value) {
        return (int) Math.round(value);
    }

    private static void requireFinite(SurfaceRect bounds) {
        if (!Double.isFinite(bounds.x()) || !Double.isFinite(bounds.y())
            || !Double.isFinite(bounds.width())
            || !Double.isFinite(bounds.height())) {
            throw new IllegalArgumentException(
                "Microfiche reader bounds must be finite");
        }
    }

    public record Content(List<TextLine> textLines, List<SimpleIcon> icons) {
        private static final Content EMPTY = new Content(List.of(), List.of());

        public Content {
            List<TextLine> expanded = new ArrayList<>();
            for (TextLine line : Objects.requireNonNull(textLines, "textLines")) {
                Objects.requireNonNull(line, "text line");
                manualLines(line.plainText()).forEach(value ->
                    expanded.add(new TextLine(value)));
            }
            textLines = List.copyOf(expanded);
            icons = List.copyOf(Objects.requireNonNull(icons, "icons"));
        }

        public static Content empty() {
            return EMPTY;
        }

        String plainText() {
            return String.join("\n", textLines.stream().map(TextLine::plainText).toList());
        }
    }

    /** Splits both decoded line breaks and user-entered \n escape sequences. */
    public static List<String> manualLines(String text) {
        return List.of(normalizeLineBreaks(text).split("\n", -1));
    }

    public static String normalizeLineBreaks(String text) {
        return text
            .replace("\\r\\n", "\n")
            .replace("\\n", "\n")
            .replace("\\r", "\n")
            .replace("\r\n", "\n")
            .replace('\r', '\n');
    }

    public record TextLine(Component text) {
        public TextLine {
            Objects.requireNonNull(text, "text");
            text = Component.literal(text.getString());
        }

        public TextLine(String text) {
            this(Component.literal(Objects.requireNonNull(text, "text")));
        }

        String plainText() {
            return this.text.getString();
        }
    }

    public record SimpleIcon(ResourceLocation texture,
                             int textureWidth, int textureHeight,
                             SurfaceRect bounds) {
        public SimpleIcon {
            Objects.requireNonNull(texture, "texture");
            Objects.requireNonNull(bounds, "bounds");
            if (textureWidth <= 0 || textureHeight <= 0) {
                throw new IllegalArgumentException(
                    "Icon dimensions must be positive");
            }
            requireLocalPosition("icon x", bounds.x());
            requireLocalPosition("icon y", bounds.y());
        }
    }

    public static final class AnimationState {
        private Content target;
        private Transition transition;
        private DisplayFrame settled;

        private AnimationState() {
        }

        synchronized DisplayFrame frame(Content requested, long nowNanos) {
            Objects.requireNonNull(requested, "content");
            if (this.target == null) {
                this.target = requested;
                this.settled = DisplayFrame.stable(requested);
                return settled;
            }
            if (!this.target.equals(requested)) {
                this.transition = new Transition(this.target, requested, nowNanos);
                this.target = requested;
                this.settled = DisplayFrame.stable(requested);
            }
            if (this.transition == null) return settled;
            long elapsed = Math.max(0L, nowNanos - this.transition.startedNanos());
            if (elapsed >= SLIDE_DURATION_NANOS) {
                this.transition = null;
                return settled;
            }
            double linear = elapsed / (double) SLIDE_DURATION_NANOS;
            double eased = linear * linear * (3.0D - 2.0D * linear);
            return new DisplayFrame(this.transition.from(),
                this.transition.to(), eased, true);
        }
    }

    /** Retained transition state for a caller-defined immutable page value. */
    public static final class PageAnimationState<T> {
        private T target;
        private PageTransition<T> transition;
        private PageFrame<T> settled;

        private PageAnimationState() {
        }

        synchronized PageFrame<T> frame(T requested, long nowNanos) {
            Objects.requireNonNull(requested, "page");
            if (this.target == null) {
                this.target = requested;
                this.settled = PageFrame.stable(requested);
                return settled;
            }
            if (!this.target.equals(requested)) {
                this.transition = new PageTransition<>(this.target, requested,
                    nowNanos);
                this.target = requested;
                this.settled = PageFrame.stable(requested);
            }
            if (this.transition == null) return settled;
            long elapsed = Math.max(0L,
                nowNanos - this.transition.startedNanos());
            if (elapsed >= SLIDE_DURATION_NANOS) {
                this.transition = null;
                return settled;
            }
            double linear = elapsed / (double) SLIDE_DURATION_NANOS;
            double eased = linear * linear * (3.0D - 2.0D * linear);
            return new PageFrame<>(this.transition.from(),
                this.transition.to(), eased, true);
        }
    }

    @FunctionalInterface
    public interface WorldPageRenderer<T> {
        void render(WorldUiRenderContext context, T page,
                    SurfaceRect viewport, double offsetY, double outward);
    }

    record PageFrame<T>(T from, T to, double progress,
                        boolean transitioning, List<PageLayer<T>> stableLayers) {
        PageFrame(T from, T to, double progress, boolean transitioning) {
            this(from, to, progress, transitioning,
                transitioning ? List.of() : List.of(new PageLayer<>(to, 0.0D)));
        }
        private static <T> PageFrame<T> stable(T page) {
            return new PageFrame<>(page, page, 1.0D, false);
        }

        List<PageLayer<T>> layers(double viewportHeight) {
            if (!this.transitioning) {
                return stableLayers;
            }
            return List.of(
                new PageLayer<>(this.from, viewportHeight * this.progress),
                new PageLayer<>(this.to,
                    viewportHeight * (this.progress - 1.0D)));
        }
    }

    record PageLayer<T>(T page, double offsetY) {
    }

    private record PageTransition<T>(T from, T to, long startedNanos) {
    }

    record DisplayFrame(Content from, Content to,
                        double progress, boolean transitioning, List<SlideLayer> stableLayers) {
        DisplayFrame(Content from, Content to, double progress, boolean transitioning) {
            this(from, to, progress, transitioning,
                transitioning ? List.of() : List.of(new SlideLayer(to, 0.0D)));
        }
        DisplayFrame {
            Objects.requireNonNull(from, "from");
            Objects.requireNonNull(to, "to");
        }

        private static DisplayFrame stable(Content content) {
            Objects.requireNonNull(content, "content");
            return new DisplayFrame(content, content, 1.0D, false);
        }

        List<SlideLayer> layers(double viewportHeight) {
            if (!this.transitioning) return stableLayers;
            return List.of(
                new SlideLayer(this.from, viewportHeight * this.progress),
                new SlideLayer(this.to, viewportHeight * (this.progress - 1.0D)));
        }
    }

    record SlideLayer(Content content, double offsetY) {
    }

    record BackgroundBand(SurfaceRect bounds, double brightness) {
    }

    private record Transition(Content from, Content to, long startedNanos) {
    }

    private static void requireLocalPosition(String name, double value) {
        if (!Double.isFinite(value) || value < 0.0D) {
            throw new IllegalArgumentException(
                name + " must be finite and non-negative");
        }
    }
}
