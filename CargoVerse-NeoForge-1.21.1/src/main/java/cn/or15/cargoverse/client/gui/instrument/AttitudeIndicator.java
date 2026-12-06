package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.worldui.SurfaceRect;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.Objects;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.renderer.RenderType;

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
    // Analytic tick/horizon strips overlap the sky/ground polygons. Draw order alone
    // cannot resolve their coplanar depth values in the opaque world render pass.
    static final double MARK_LAYER = 0.0001D;
    static final double SCALE_LAYER = 0.0002D;
    static final double FRAME_LAYER = 0.0004D;
    static final double POINTER_LAYER = 0.0006D;
    static final long TRANSITION_NANOS = 250_000_000L;
    private static final Attitude UNAVAILABLE = new Attitude(Double.NaN, Double.NaN);
    private final InstrumentInfo info;

    public AttitudeIndicator() {
        this(InstrumentInfo.localized("attitude_indicator"));
    }

    public AttitudeIndicator(InstrumentInfo info) {
        this.info = Objects.requireNonNull(info, "info");
    }

    public AnimationState createAnimationState() {
        return new AnimationState();
    }

    /** Retain one per displayed instance; no animation or world/vehicle references. */
    public RenderState createRenderState() { return new RenderState(); }

    public void render(GuiGraphics graphics, double rollDegrees, double pitchDegrees,
                       int x, int y, int width, int height) {
        renderGui(graphics, Attitude.reading(rollDegrees, pitchDegrees), x, y, width, height, null);
    }

    public void render(GuiGraphics graphics, double rollDegrees, double pitchDegrees,
                       int x, int y, int width, int height, RenderState state) {
        renderGui(graphics, Attitude.reading(rollDegrees, pitchDegrees), x, y, width, height,
            Objects.requireNonNull(state, "state"));
    }

    public void renderAnimated(GuiGraphics graphics, double rollDegrees, double pitchDegrees,
                               int x, int y, int width, int height, AnimationState state) {
        Objects.requireNonNull(state, "state");
        renderGui(graphics, state.sample(rollDegrees, pitchDegrees, System.nanoTime()),
            x, y, width, height, state.geometry);
    }

    public void render(WorldUiRenderContext context, double rollDegrees, double pitchDegrees,
                       SurfaceRect bounds, double outward) {
        renderWorld(context, Attitude.reading(rollDegrees, pitchDegrees), bounds, outward, null);
    }

    public void render(WorldUiRenderContext context, double rollDegrees, double pitchDegrees,
                       SurfaceRect bounds, double outward, RenderState state) {
        renderWorld(context, Attitude.reading(rollDegrees, pitchDegrees), bounds, outward,
            Objects.requireNonNull(state, "state"));
    }

    public void renderAnimated(WorldUiRenderContext context, double rollDegrees, double pitchDegrees,
                               SurfaceRect bounds, double outward, AnimationState state) {
        Objects.requireNonNull(state, "state");
        renderWorld(context, state.sample(rollDegrees, pitchDegrees, System.nanoTime()), bounds, outward, state.geometry);
    }

    private void renderGui(GuiGraphics graphics, Attitude attitude,
                           int x, int y, int width, int height, RenderState state) {
        Objects.requireNonNull(graphics, "graphics");
        if (width <= 0 || height <= 0) return;
        InstrumentLayout layout = InstrumentLayout.fit(x, y, width, height, NATIVE_WIDTH, NATIVE_HEIGHT);
        RenderSystem.enableBlend();
        var consumer = graphics.bufferSource().getBuffer(RenderType.gui());
        var pose = graphics.pose().last().pose();
        for (var quad : mesh(attitude, state)) {
            guiVertex(consumer, pose, layout, quad.a(), quad.color());
            guiVertex(consumer, pose, layout, quad.b(), quad.color());
            guiVertex(consumer, pose, layout, quad.c(), quad.color());
            guiVertex(consumer, pose, layout, quad.d(), quad.color());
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
                             SurfaceRect bounds, double outward, RenderState state) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(bounds, "bounds");
        InstrumentLayout layout = InstrumentLayout.fit(bounds.x(), bounds.y(), bounds.width(), bounds.height(),
            NATIVE_WIDTH, NATIVE_HEIGHT);
        for (var quad : mesh(attitude, state)) {
            context.fillOpaqueQuad(
                layout.x() + quad.a().x() * layout.scale(), layout.y() + quad.a().y() * layout.scale(),
                layout.x() + quad.b().x() * layout.scale(), layout.y() + quad.b().y() * layout.scale(),
                layout.x() + quad.c().x() * layout.scale(), layout.y() + quad.c().y() * layout.scale(),
                layout.x() + quad.d().x() * layout.scale(), layout.y() + quad.d().y() * layout.scale(),
                fillOutward(outward, quad.color()), quad.color());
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

    private static List<AttitudeIndicatorGeometry.Quad> mesh(Attitude attitude, RenderState state) {
        return state == null ? AttitudeIndicatorGeometry.mesh(attitude.roll(), attitude.pitch())
            : state.mesh(attitude.roll(), attitude.pitch());
    }

    /** One immutable mesh reference per instance; shared cache eviction cannot invalidate it. */
    public static final class RenderState {
        private int key = Integer.MIN_VALUE;
        private List<AttitudeIndicatorGeometry.Quad> mesh;

        private RenderState() {}

        List<AttitudeIndicatorGeometry.Quad> mesh(double roll, double pitch) {
            int requested = AttitudeIndicatorGeometry.key(roll, pitch);
            if (mesh == null || key != requested) {
                mesh = AttitudeIndicatorGeometry.mesh(requested);
                key = requested;
            }
            return mesh;
        }
    }

    private static void guiVertex(com.mojang.blaze3d.vertex.VertexConsumer consumer, org.joml.Matrix4f pose,
                                   InstrumentLayout layout, AttitudeIndicatorGeometry.Point point, int color) {
        consumer.addVertex(pose, (float) (layout.x() + point.x() * layout.scale()),
            (float) (layout.y() + point.y() * layout.scale()), color == AttitudeIndicatorGeometry.MARK ? 0.5F : 0F)
            .setColor(color);
    }

    /** Offsets use the canvas normal, so tilted and inverted instruments keep the same ordering. */
    static double fillOutward(double outward, int color) {
        return outward + (color == AttitudeIndicatorGeometry.MARK ? MARK_LAYER : 0);
    }

    record Attitude(double roll, double pitch) {
        static Attitude reading(double roll, double pitch) {
            if (!Double.isFinite(roll) || !Double.isFinite(pitch)) return UNAVAILABLE;
            return new Attitude(AttitudeIndicatorGeometry.wrapRoll(Math.round(AttitudeIndicatorGeometry.wrapRoll(roll))),
                Math.round(AttitudeIndicatorGeometry.clampPitch(pitch)));
        }

        boolean available() {
            return Double.isFinite(this.roll) && Double.isFinite(this.pitch);
        }
    }

    public static final class AnimationState {
        private final RenderState geometry = new RenderState();
        private Attitude from;
        private Attitude target;
        private long started;

        private AnimationState() {}

        Attitude sample(double roll, double pitch, long now) {
            if (!Double.isFinite(roll) || !Double.isFinite(pitch)) {
                this.from = this.target = null;
                return UNAVAILABLE;
            }
            double normalizedRoll = AttitudeIndicatorGeometry.wrapRoll(Math.round(AttitudeIndicatorGeometry.wrapRoll(roll)));
            double normalizedPitch = Math.round(AttitudeIndicatorGeometry.clampPitch(pitch));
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
            if (this.from == this.target || now - this.started >= TRANSITION_NANOS) return this.target;
            double progress = Math.clamp((now - this.started) / (double) TRANSITION_NANOS, 0.0D, 1.0D);
            double eased = progress * progress * (3.0D - 2.0D * progress);
            return new Attitude(this.from.roll() + (this.target.roll() - this.from.roll()) * eased,
                this.from.pitch() + (this.target.pitch() - this.from.pitch()) * eased);
        }
    }
}
