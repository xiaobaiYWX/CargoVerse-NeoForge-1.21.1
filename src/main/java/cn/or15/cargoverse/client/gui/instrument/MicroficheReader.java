package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.worldui.SurfaceRect;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Stretchable microfiche-reader filter composed from pixel-art frame tiles and
 * a projected reading surface. It owns fixed text rows, preserves simple-icon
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
    public static final double TEXT_LEFT = 2.0D;
    public static final double TEXT_TOP = 2.0D;
    public static final double TEXT_SCALE = 0.65D;
    public static final double LINE_ADVANCE = 8.0D;
    static final long SLIDE_DURATION_NANOS = 350_000_000L;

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
        drawWorldBackground(context, viewport, outward, nowNanos);
        for (PageLayer<T> layer : state.frame(page, nowNanos)
            .layers(viewport.height())) {
            renderer.render(context, layer.page(), viewport, layer.offsetY(),
                outward + CONTENT_LAYER_OFFSET);
        }
        MicroficheFrameRenderer.drawWorld(context, layout,
            outward + FRAME_LAYER_OFFSET);
        InstrumentHoverFeedback.render(context, bounds, this.info);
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
        drawWorldBackground(context, layout.contentBounds(), outward, nowNanos);
        drawWorldContent(context, frame, layout.contentBounds(),
            outward + CONTENT_LAYER_OFFSET);
        MicroficheFrameRenderer.drawWorld(context, layout,
            outward + FRAME_LAYER_OFFSET);
        InstrumentHoverFeedback.render(context, bounds, this.info);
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
        List<TextLine> lines = layer.content().textLines();
        for (int index = 0; index < lines.size(); index++) {
            TextLine line = lines.get(index);
            double available = viewport.width() - TEXT_LEFT;
            if (available <= 0.0D) continue;
            String text = font.plainSubstrByWidth(line.plainText(),
                Math.max(0, (int) Math.floor(available / TEXT_SCALE)));
            if (text.isEmpty()) continue;
            graphics.pose().pushPose();
            graphics.pose().translate(viewport.x() + TEXT_LEFT,
                viewport.y() + textLineY(index) + layer.offsetY(), 0.0D);
            graphics.pose().scale((float) TEXT_SCALE,
                (float) TEXT_SCALE, 1.0F);
            graphics.drawString(font, text, 0, 0, CONTENT_COLOR, false);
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
        List<TextLine> lines = layer.content().textLines();
        for (int index = 0; index < lines.size(); index++) {
            TextLine line = lines.get(index);
            double x = viewport.x() + TEXT_LEFT;
            double y = viewport.y() + textLineY(index) + layer.offsetY();
            double available = viewport.right() - x;
            double textHeight = context.textHeight(TEXT_SCALE);
            if (available <= 0.0D || y < viewport.y()
                || y + textHeight > viewport.bottom()) continue;
            String text = fitWorldText(context, line.plainText(),
                available, TEXT_SCALE);
            if (!text.isEmpty()) {
                context.drawText(Component.literal(text), x, y,
                    TEXT_SCALE, outward, CONTENT_COLOR);
            }
        }
        for (SimpleIcon icon : layer.content().icons()) {
            SurfaceRect box = positioned(viewport, icon.bounds());
            InstrumentTextureRenderer.drawWorldFragment(context, icon.texture(),
                InstrumentTextureRenderer.fitAspect(box,
                    icon.textureWidth(), icon.textureHeight()),
                viewport, 0.0D, layer.offsetY(), outward, ICON_COLOR, false);
        }
    }

    static double textLineY(int index) {
        if (index < 0) {
            throw new IllegalArgumentException("line index must be non-negative");
        }
        return TEXT_TOP + index * LINE_ADVANCE;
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

    private static String fitWorldText(WorldUiRenderContext context,
                                       String text, double available,
                                       double scale) {
        if (context.textWidth(Component.literal(text), scale) <= available) {
            return text;
        }
        int[] codePoints = text.codePoints().toArray();
        int low = 0;
        int high = codePoints.length;
        while (low < high) {
            int middle = (low + high + 1) >>> 1;
            String candidate = new String(codePoints, 0, middle);
            if (context.textWidth(Component.literal(candidate), scale) <= available) {
                low = middle;
            } else {
                high = middle - 1;
            }
        }
        return new String(codePoints, 0, low);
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
    }

    /** Splits both decoded line breaks and user-entered \n escape sequences. */
    public static List<String> manualLines(String text) {
        String normalized = Objects.requireNonNull(text, "text")
            .replace("\\r\\n", "\n")
            .replace("\\n", "\n")
            .replace("\\r", "\n")
            .replace("\r\n", "\n")
            .replace('\r', '\n');
        return List.of(normalized.split("\n", -1));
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

        private AnimationState() {
        }

        synchronized DisplayFrame frame(Content requested, long nowNanos) {
            Objects.requireNonNull(requested, "content");
            if (this.target == null) {
                this.target = requested;
                return DisplayFrame.stable(requested);
            }
            if (!this.target.equals(requested)) {
                this.transition = new Transition(this.target, requested, nowNanos);
                this.target = requested;
            }
            if (this.transition == null) return DisplayFrame.stable(this.target);
            long elapsed = Math.max(0L, nowNanos - this.transition.startedNanos());
            if (elapsed >= SLIDE_DURATION_NANOS) {
                this.transition = null;
                return DisplayFrame.stable(this.target);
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

        private PageAnimationState() {
        }

        synchronized PageFrame<T> frame(T requested, long nowNanos) {
            Objects.requireNonNull(requested, "page");
            if (this.target == null) {
                this.target = requested;
                return PageFrame.stable(requested);
            }
            if (!this.target.equals(requested)) {
                this.transition = new PageTransition<>(this.target, requested,
                    nowNanos);
                this.target = requested;
            }
            if (this.transition == null) return PageFrame.stable(this.target);
            long elapsed = Math.max(0L,
                nowNanos - this.transition.startedNanos());
            if (elapsed >= SLIDE_DURATION_NANOS) {
                this.transition = null;
                return PageFrame.stable(this.target);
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
                        boolean transitioning) {
        private static <T> PageFrame<T> stable(T page) {
            return new PageFrame<>(page, page, 1.0D, false);
        }

        List<PageLayer<T>> layers(double viewportHeight) {
            if (!this.transitioning) {
                return List.of(new PageLayer<>(this.to, 0.0D));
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
                        double progress, boolean transitioning) {
        DisplayFrame {
            Objects.requireNonNull(from, "from");
            Objects.requireNonNull(to, "to");
        }

        private static DisplayFrame stable(Content content) {
            Objects.requireNonNull(content, "content");
            return new DisplayFrame(content, content, 1.0D, false);
        }

        List<SlideLayer> layers(double viewportHeight) {
            if (!this.transitioning) return List.of(new SlideLayer(this.to, 0.0D));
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
