package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.worldui.SurfaceRect;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Framed icon monitor with aspect fitting, phosphor flicker and scan-cell transitions. */
public final class IconMonitor {
    public static final int NATIVE_WIDTH = 48;
    public static final int NATIVE_HEIGHT = 42;
    private static final ResourceLocation MONITOR =
        InstrumentTextures.resolve("icon_monitor", "monitor");
    private static final int VIEWPORT_X = 9;
    private static final int VIEWPORT_Y = 9;
    private static final int VIEWPORT_WIDTH = 30;
    private static final int VIEWPORT_HEIGHT = 24;
    private static final int VIEWPORT_PADDING = 2;
    private static final int CONTENT_X = VIEWPORT_X + VIEWPORT_PADDING;
    private static final int CONTENT_Y = VIEWPORT_Y + VIEWPORT_PADDING;
    private static final int CONTENT_WIDTH = VIEWPORT_WIDTH - VIEWPORT_PADDING * 2;
    private static final int CONTENT_HEIGHT = VIEWPORT_HEIGHT - VIEWPORT_PADDING * 2;
    static final int SCAN_CELL_SIZE = 2;
    static final int SCAN_COLUMNS = CONTENT_WIDTH / SCAN_CELL_SIZE;
    static final int SCAN_ROWS = CONTENT_HEIGHT / SCAN_CELL_SIZE;
    static final int SCAN_CELL_COUNT = SCAN_COLUMNS * SCAN_ROWS;
    static final long SCAN_STEP_NANOS = 4_000_000L;
    static final long SCAN_DURATION_NANOS = SCAN_CELL_COUNT * SCAN_STEP_NANOS;
    private static final double ICON_LAYER_OFFSET = 0.0003D;
    private static final double SCAN_MASK_LAYER_OFFSET = 0.0004D;
    private static final double SCAN_ICON_LAYER_OFFSET = 0.0005D;
    private final InstrumentInfo info;

    public IconMonitor() {
        this(InstrumentInfo.localized("icon_monitor"));
    }

    public IconMonitor(InstrumentInfo info) {
        this.info = Objects.requireNonNull(info, "info");
    }

    public AnimationState createAnimationState() {
        return new AnimationState();
    }

    public void render(GuiGraphics graphics, Icon icon,
                       int x, int y, int width, int height) {
        renderGui(graphics, DisplayFrame.stable(icon), x, y, width, height,
            System.nanoTime());
    }

    /** Draws the monitor housing without an icon for an unused display slot. */
    public void renderEmpty(GuiGraphics graphics,
                            int x, int y, int width, int height) {
        Objects.requireNonNull(graphics, "graphics");
        if (width <= 0 || height <= 0) return;
        InstrumentLayout layout = fit(x, y, width, height);
        RenderSystem.enableBlend();
        layout.drawGuiTexture(graphics, MONITOR,
            0, 0, NATIVE_WIDTH, NATIVE_HEIGHT, NATIVE_WIDTH, NATIVE_HEIGHT);
    }

    public void renderEmpty(GuiGraphics graphics,
                            int x, int y, int width, int height,
                            AnimationState state) {
        Objects.requireNonNull(state, "state").reset();
        renderEmpty(graphics, x, y, width, height);
    }

    public void renderAnimated(GuiGraphics graphics, Icon icon,
                               int x, int y, int width, int height,
                               AnimationState state) {
        renderAnimatedAtTime(graphics, icon, x, y, width, height,
            state, System.nanoTime());
    }

    void renderAnimatedAtTime(GuiGraphics graphics, Icon icon,
                              int x, int y, int width, int height,
                              AnimationState state, long nowNanos) {
        Objects.requireNonNull(state, "state");
        renderGui(graphics, state.frame(icon, nowNanos),
            x, y, width, height, nowNanos);
    }

    private static void renderGui(GuiGraphics graphics, DisplayFrame frame,
                                  int x, int y, int width, int height,
                                  long nowNanos) {
        Objects.requireNonNull(graphics, "graphics");
        Objects.requireNonNull(frame, "frame");
        if (width <= 0 || height <= 0) return;
        InstrumentLayout layout = fit(x, y, width, height);
        SurfaceRect monitorBounds = layout.bounds(
            0, 0, NATIVE_WIDTH, NATIVE_HEIGHT);
        SurfaceRect viewport = contentViewport(layout);
        int tint = InstrumentFlicker.color(0xFFFFFFFF, nowNanos);
        RenderSystem.enableBlend();
        layout.drawGuiTexture(graphics, MONITOR,
            0, 0, NATIVE_WIDTH, NATIVE_HEIGHT, NATIVE_WIDTH, NATIVE_HEIGHT);
        drawGuiIcon(graphics, frame.from(), viewport, viewport, tint);
        if (!frame.transitioning()) return;
        for (SurfaceRect updated : scanRegions(viewport, frame.completedCells())) {
            InstrumentTextureRenderer.drawGuiFragment(graphics, MONITOR,
                NATIVE_WIDTH, NATIVE_HEIGHT, monitorBounds, updated, 0xFFFFFFFF);
            drawGuiIcon(graphics, frame.to(), viewport, updated, tint);
        }
    }

    public void render(WorldUiRenderContext context, Icon icon,
                       SurfaceRect bounds, double outward) {
        renderWorld(context, DisplayFrame.stable(icon), bounds, outward,
            System.nanoTime());
    }

    /** Draws the monitor housing without an icon for an unused display slot. */
    public void renderEmpty(WorldUiRenderContext context,
                            SurfaceRect bounds, double outward) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(bounds, "bounds");
        InstrumentLayout layout = fit(bounds.x(), bounds.y(),
            bounds.width(), bounds.height());
        context.drawTexture(MONITOR,
            layout.bounds(0, 0, NATIVE_WIDTH, NATIVE_HEIGHT), outward);
        InstrumentHoverFeedback.render(context,
            layout.bounds(0, 0, NATIVE_WIDTH, NATIVE_HEIGHT), this.info);
    }

    public void renderEmpty(WorldUiRenderContext context,
                            SurfaceRect bounds, double outward,
                            AnimationState state) {
        Objects.requireNonNull(state, "state").reset();
        renderEmpty(context, bounds, outward);
    }

    public void renderAnimated(WorldUiRenderContext context, Icon icon,
                               SurfaceRect bounds, double outward,
                               AnimationState state) {
        renderAnimatedAtTime(context, icon, bounds, outward,
            state, System.nanoTime());
    }

    void renderAnimatedAtTime(WorldUiRenderContext context, Icon icon,
                              SurfaceRect bounds, double outward,
                              AnimationState state, long nowNanos) {
        Objects.requireNonNull(state, "state");
        renderWorld(context, state.frame(icon, nowNanos),
            bounds, outward, nowNanos);
    }

    private void renderWorld(WorldUiRenderContext context, DisplayFrame frame,
                             SurfaceRect bounds, double outward,
                             long nowNanos) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(frame, "frame");
        Objects.requireNonNull(bounds, "bounds");
        InstrumentLayout layout = fit(bounds.x(), bounds.y(),
            bounds.width(), bounds.height());
        SurfaceRect monitorBounds = layout.bounds(
            0, 0, NATIVE_WIDTH, NATIVE_HEIGHT);
        SurfaceRect viewport = contentViewport(layout);
        int tint = InstrumentFlicker.color(0xFFFFFFFF, nowNanos);
        context.drawTexture(MONITOR, monitorBounds, outward);
        drawWorldIcon(context, frame.from(), viewport, viewport,
            outward + ICON_LAYER_OFFSET, tint);
        if (frame.transitioning()) {
            for (SurfaceRect updated : scanRegions(viewport, frame.completedCells())) {
                InstrumentTextureRenderer.drawWorldFragment(context, MONITOR,
                    monitorBounds, updated, outward + SCAN_MASK_LAYER_OFFSET,
                    0xFFFFFFFF, false);
                drawWorldIcon(context, frame.to(), viewport, updated,
                    outward + SCAN_ICON_LAYER_OFFSET, tint);
            }
        }
        InstrumentHoverFeedback.render(context, monitorBounds, this.info);
    }

    static List<SurfaceRect> scanRegions(SurfaceRect viewport, int completedCells) {
        int completed = Math.clamp(completedCells, 0, SCAN_CELL_COUNT);
        int fullRows = completed / SCAN_COLUMNS;
        int partialColumns = completed % SCAN_COLUMNS;
        double cellWidth = SCAN_CELL_SIZE * viewport.width() / CONTENT_WIDTH;
        double cellHeight = SCAN_CELL_SIZE * viewport.height() / CONTENT_HEIGHT;
        List<SurfaceRect> regions = new ArrayList<>(2);
        if (fullRows > 0) {
            regions.add(new SurfaceRect(viewport.x(), viewport.y(), viewport.width(),
                Math.min(viewport.height(), fullRows * cellHeight)));
        }
        if (partialColumns > 0 && fullRows < SCAN_ROWS) {
            regions.add(new SurfaceRect(viewport.x(),
                viewport.y() + fullRows * cellHeight,
                partialColumns * cellWidth, cellHeight));
        }
        return List.copyOf(regions);
    }

    private static SurfaceRect contentViewport(InstrumentLayout layout) {
        return layout.bounds(CONTENT_X, CONTENT_Y, CONTENT_WIDTH, CONTENT_HEIGHT);
    }

    private static void drawGuiIcon(GuiGraphics graphics, Icon icon,
                                    SurfaceRect viewport, SurfaceRect clip,
                                    int tint) {
        icon=MonitorIconTextures.resolve(icon);
        if(icon==null) return;
        InstrumentTextureRenderer.drawGuiIconFragment(graphics, icon,
            InstrumentTextureRenderer.fitAspect(viewport,
                icon.width(), icon.height()),
            clip, tint);
    }

    private static void drawWorldIcon(WorldUiRenderContext context, Icon icon,
                                      SurfaceRect viewport, SurfaceRect clip,
                                      double outward, int tint) {
        icon=MonitorIconTextures.resolve(icon);
        if(icon==null) return;
        InstrumentTextureRenderer.drawWorldIconFragment(context, icon,
            InstrumentTextureRenderer.fitAspect(viewport,
                icon.width(), icon.height()),
            clip, outward, tint);
    }

    private static InstrumentLayout fit(double x, double y,
                                        double width, double height) {
        return InstrumentLayout.fit(x, y, width, height,
            NATIVE_WIDTH, NATIVE_HEIGHT);
    }

    /** Immutable texture reference with the dimensions needed for aspect fitting. */
    public record Icon(ResourceLocation texture, int width, int height, ResourceLocation itemId, MonitorIconSource source,
                       int u,int v,int textureWidth,int textureHeight) {
        public Icon(ResourceLocation texture,int width,int height,ResourceLocation itemId,MonitorIconSource source) {
            this(texture,width,height,itemId,source,0,0,width,height);
        }
        public static Icon region(ResourceLocation texture,int u,int v,int width,int height,int textureWidth,int textureHeight) {
            return new Icon(texture,width,height,null,null,u,v,textureWidth,textureHeight);
        }
        public Icon(ResourceLocation texture,int width,int height,ResourceLocation itemId) {
            this(texture,width,height,itemId,itemId==null?null:new MonitorIconSource.Item(new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(itemId))));
        }
        public static Icon content(MonitorIconSource source) { return new Icon(null,16,16,null,java.util.Objects.requireNonNull(source)); }
        public Icon(ResourceLocation texture,int width,int height) { this(texture,width,height,null); }
        public Icon {
            if(texture==null && source==null) throw new IllegalArgumentException("Icon content required");
            if (width <= 0 || height <= 0 || u<0 || v<0 || (long)u+width>textureWidth || (long)v+height>textureHeight) {
                throw new IllegalArgumentException("Icon region must fit its texture");
            }
        }
    }

    /** Mutable transition state; keep one instance for every independently changing monitor. */
    public static final class AnimationState {
        private Icon target;
        private Transition transition;
        private DisplayFrame settled;

        private AnimationState() {
        }

        synchronized void reset() {
            this.target = null;
            this.transition = null;
            this.settled = null;
        }

        synchronized DisplayFrame frame(Icon requested, long nowNanos) {
            Objects.requireNonNull(requested, "icon");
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
            if (elapsed >= SCAN_DURATION_NANOS) {
                this.transition = null;
                return settled;
            }
            int completedCells = (int) Math.min(SCAN_CELL_COUNT,
                elapsed / SCAN_STEP_NANOS);
            return new DisplayFrame(this.transition.from(),
                this.transition.to(), completedCells, true);
        }
    }

    record DisplayFrame(Icon from, Icon to,
                        int completedCells, boolean transitioning) {
        private static DisplayFrame stable(Icon icon) {
            Objects.requireNonNull(icon, "icon");
            return new DisplayFrame(icon, icon, SCAN_CELL_COUNT, false);
        }
    }

    private record Transition(Icon from, Icon to, long startedNanos) {
    }
}
