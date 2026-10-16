package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.worldui.SurfaceRect;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.List;
import java.util.Objects;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * Artificial horizon. Inputs are degrees: positive roll banks right, positive pitch raises the
 * nose. Roll wraps at 360 degrees, pitch is limited to [-90, 90]. Nonfinite inputs mean no data.
 * The host supplies both values; this component never reads a world, player or physics engine.
 * Readings/animation targets use whole degrees; fractional values are only animation intermediates.
 */
public final class AttitudeIndicator {
    public static final int NATIVE_WIDTH = 128;
    public static final int NATIVE_HEIGHT = 122;
    private static final ResourceLocation FRAME = InstrumentTextures.resolve("attitude_indicator", "attitude_frame");
    private static final ResourceLocation SCALE = InstrumentTextures.resolve("attitude_indicator", "scale");
    private static final ResourceLocation POINTER = InstrumentTextures.resolve("attitude_indicator", "pointer");
    private static final int SCALE_WIDTH = 102;
    private static final int SCALE_HEIGHT = 73;
    private static final int POINTER_WIDTH = 102;
    private static final int POINTER_HEIGHT = 16;
    private static final double SCALE_X = 13.0D;
    private static final double SCALE_Y = 10.0D;
    private static final double POINTER_X = 13.0D;
    private static final double POINTER_Y = 59.0D;
    private static final double SCALE_LAYER = 0.0002D;
    private static final double FRAME_LAYER = 0.0004D;
    private static final double POINTER_LAYER = 0.0006D;
    static final long TRANSITION_NANOS = 250_000_000L;
    private final InstrumentInfo info;
    private Attitude cachedFillAttitude;
    private List<AttitudeIndicatorGeometry.Span> cachedFillSpans = List.of();

    public AttitudeIndicator() {
        this(InstrumentInfo.localized("attitude_indicator"));
    }

    public AttitudeIndicator(InstrumentInfo info) {
        this.info = Objects.requireNonNull(info, "info");
    }

    public AnimationState createAnimationState() {
        return new AnimationState();
    }

    public void render(GuiGraphics graphics, double rollDegrees, double pitchDegrees,
                       int x, int y, int width, int height) {
        renderGui(graphics, Attitude.reading(rollDegrees, pitchDegrees), x, y, width, height);
    }

    public void renderAnimated(GuiGraphics graphics, double rollDegrees, double pitchDegrees,
                               int x, int y, int width, int height, AnimationState state) {
        Objects.requireNonNull(state, "state");
        renderGui(graphics, state.sample(rollDegrees, pitchDegrees, System.nanoTime()),
            x, y, width, height);
    }

    public void render(WorldUiRenderContext context, double rollDegrees, double pitchDegrees,
                       SurfaceRect bounds, double outward) {
        renderWorld(context, Attitude.reading(rollDegrees, pitchDegrees), bounds, outward);
    }

    public void renderAnimated(WorldUiRenderContext context, double rollDegrees, double pitchDegrees,
                               SurfaceRect bounds, double outward, AnimationState state) {
        Objects.requireNonNull(state, "state");
        renderWorld(context, state.sample(rollDegrees, pitchDegrees, System.nanoTime()), bounds, outward);
    }

    private void renderGui(GuiGraphics graphics, Attitude attitude,
                           int x, int y, int width, int height) {
        Objects.requireNonNull(graphics, "graphics");
        if (width <= 0 || height <= 0) return;
        InstrumentLayout layout = InstrumentLayout.fit(x, y, width, height, NATIVE_WIDTH, NATIVE_HEIGHT);
        RenderSystem.enableBlend();
        for (var span : fillSpans(attitude)) {
            SurfaceRect bounds = layout.bounds(span.x(), span.y(), span.width(), 1);
            graphics.fill((int) Math.round(bounds.x()), (int) Math.round(bounds.y()),
                (int) Math.round(bounds.right()), (int) Math.round(bounds.bottom()), span.color());
        }
        // GuiGraphics.fill is buffered while blit draws immediately; flush before the texture layers.
        graphics.flush();
        if (attitude.available()) {
            layout.drawGuiTextureRotatedAround(graphics, SCALE, SCALE_X, SCALE_Y, SCALE_WIDTH, SCALE_HEIGHT,
                AttitudeIndicatorGeometry.CENTER_X, AttitudeIndicatorGeometry.CENTER_Y,
                -AttitudeIndicatorGeometry.wrapRoll(attitude.roll()), 1.0D);
        }
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 2);
        layout.drawGuiTexture(graphics, FRAME, 0, 0, NATIVE_WIDTH, NATIVE_HEIGHT,
            NATIVE_WIDTH, NATIVE_HEIGHT);
        graphics.pose().translate(0, 0, 1);
        layout.drawGuiTexture(graphics, POINTER, POINTER_X, POINTER_Y,
            POINTER_WIDTH, POINTER_HEIGHT, POINTER_WIDTH, POINTER_HEIGHT);
        graphics.pose().popPose();
    }

    private void renderWorld(WorldUiRenderContext context, Attitude attitude,
                             SurfaceRect bounds, double outward) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(bounds, "bounds");
        InstrumentLayout layout = InstrumentLayout.fit(bounds.x(), bounds.y(), bounds.width(), bounds.height(),
            NATIVE_WIDTH, NATIVE_HEIGHT);
        for (var span : fillSpans(attitude)) {
            context.fillColor(layout.bounds(span.x(), span.y(), span.width(), 1), outward, span.color());
        }
        if (attitude.available()) {
            context.drawTextureRotatedAround(SCALE, layout.bounds(SCALE_X, SCALE_Y, SCALE_WIDTH, SCALE_HEIGHT),
                layout.x() + AttitudeIndicatorGeometry.CENTER_X * layout.scale(),
                layout.y() + AttitudeIndicatorGeometry.CENTER_Y * layout.scale(),
                -AttitudeIndicatorGeometry.wrapRoll(attitude.roll()), outward + SCALE_LAYER);
        }
        context.drawTexture(FRAME, layout.bounds(0, 0, NATIVE_WIDTH, NATIVE_HEIGHT), outward + FRAME_LAYER);
        context.drawTexture(POINTER, layout.bounds(POINTER_X, POINTER_Y, POINTER_WIDTH, POINTER_HEIGHT),
            outward + POINTER_LAYER);
        InstrumentHoverFeedback.render(context, layout.bounds(0, 0, NATIVE_WIDTH, NATIVE_HEIGHT), this.info);
    }

    private List<AttitudeIndicatorGeometry.Span> fillSpans(Attitude attitude) {
        // Pixel geometry changes only at whole-degree steps, even while the scale animates smoothly.
        Attitude key = Attitude.reading(attitude.roll(), attitude.pitch());
        if (!key.equals(this.cachedFillAttitude)) {
            this.cachedFillSpans = AttitudeIndicatorGeometry.spans(key.roll(), key.pitch());
            this.cachedFillAttitude = key;
        }
        return this.cachedFillSpans;
    }

    record Attitude(double roll, double pitch) {
        static Attitude reading(double roll, double pitch) {
            if (!Double.isFinite(roll) || !Double.isFinite(pitch)) return new Attitude(Double.NaN, Double.NaN);
            return new Attitude(AttitudeIndicatorGeometry.wrapRoll(Math.round(AttitudeIndicatorGeometry.wrapRoll(roll))),
                Math.round(AttitudeIndicatorGeometry.clampPitch(pitch)));
        }

        boolean available() {
            return Double.isFinite(this.roll) && Double.isFinite(this.pitch);
        }
    }

    public static final class AnimationState {
        private Attitude from;
        private Attitude target;
        private long started;

        private AnimationState() {}

        Attitude sample(double roll, double pitch, long now) {
            if (!Double.isFinite(roll) || !Double.isFinite(pitch)) {
                this.from = this.target = null;
                return new Attitude(Double.NaN, Double.NaN);
            }
            Attitude reading = Attitude.reading(roll, pitch);
            double normalizedRoll = reading.roll();
            double normalizedPitch = reading.pitch();
            if (this.target == null) {
                this.from = this.target = new Attitude(normalizedRoll, normalizedPitch);
                this.started = now;
            }
            Attitude current = interpolate(now);
            double delta = AttitudeIndicatorGeometry.wrapRoll(normalizedRoll - this.target.roll());
            if (Math.abs(delta) > 1.0e-9D || normalizedPitch != this.target.pitch()) {
                this.from = current;
                this.target = new Attitude(current.roll()
                    + AttitudeIndicatorGeometry.wrapRoll(normalizedRoll - current.roll()), normalizedPitch);
                this.started = now;
            }
            return current;
        }

        private Attitude interpolate(long now) {
            double progress = Math.clamp((now - this.started) / (double) TRANSITION_NANOS, 0.0D, 1.0D);
            double eased = progress * progress * (3.0D - 2.0D * progress);
            return new Attitude(this.from.roll() + (this.target.roll() - this.from.roll()) * eased,
                this.from.pitch() + (this.target.pitch() - this.from.pitch()) * eased);
        }
    }
}
