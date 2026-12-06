package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.client.gui.CargoUiPalette;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.worldui.SurfaceRect;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.List;
import java.util.Objects;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * General-purpose value-only meter. Pointer: 0..100 across the authored 250-degree arc;
 * three split-flap digits: rounded 0..999. Negative values clamp to zero; nonfinite is no data.
 * The caller owns acquisition/units and retains one animation state per displayed instance.
 */
public final class ClampedDialMeter {
    public static final int NATIVE_WIDTH = 126;
    public static final int NATIVE_HEIGHT = 118;
    public static final int MAX_POINTER_VALUE = 100;
    public static final int MAX_READOUT_VALUE = 999;
    private static final ResourceLocation BASE = InstrumentTextures.resolve("clamped_dial_meter", "base");
    private static final ResourceLocation POINTER = InstrumentTextures.resolve("clamped_dial_meter", "pointer");
    private static final SplitFlapDisplay DIGITS = new SplitFlapDisplay(3, SplitFlapDisplay.Alignment.RIGHT);
    private static final int POINTER_WIDTH = 19;
    private static final int POINTER_HEIGHT = 47;
    private static final double POINTER_PIVOT_X = 9.5D;
    private static final double POINTER_PIVOT_Y = 37.5D;
    private static final double CENTER_X = 64.5D;
    private static final double CENTER_Y = 62.5D;
    private static final double DIGIT_FIRST_CENTER_X = 49.5D;
    private static final double DIGIT_CENTER_Y = 98.5D;
    private static final double DIGIT_ADVANCE = 14.0D;
    private static final double DIGIT_WIDTH = 8.0D;
    private static final double DIGIT_HEIGHT = 12.0D;
    private static final double TEXT_LAYER = 0.0002D;
    private static final double POINTER_LAYER = 0.0006D;
    static final long TRANSITION_NANOS = 250_000_000L;
    private final int textColor;
    private final InstrumentInfo info;

    public ClampedDialMeter() {
        this(CargoUiPalette.ACCENT, InstrumentInfo.localized("clamped_dial_meter"));
    }

    public ClampedDialMeter(InstrumentInfo info) {
        this(CargoUiPalette.ACCENT, info);
    }

    public ClampedDialMeter(int textColor, InstrumentInfo info) {
        this.textColor = textColor;
        this.info = Objects.requireNonNull(info, "info");
    }

    public AnimationState createAnimationState() {
        return new AnimationState();
    }

    public void render(GuiGraphics graphics, Font font, double value,
                       int x, int y, int width, int height) {
        renderGui(graphics, font, pointerValue(value), DIGITS.stableFrames(formatValue(value)), x, y, width, height);
    }

    public void renderAnimated(GuiGraphics graphics, Font font, double value,
                               int x, int y, int width, int height, AnimationState state) {
        Objects.requireNonNull(state, "state");
        double pointer = state.pointerValueAt(value, System.nanoTime());
        renderGui(graphics, font, pointer, frames(value, state), x, y, width, height);
    }

    public void render(WorldUiRenderContext context, double value, SurfaceRect bounds, double outward) {
        renderWorld(context, pointerValue(value), DIGITS.stableFrames(formatValue(value)), bounds, outward);
    }

    public void renderAnimated(WorldUiRenderContext context, double value, SurfaceRect bounds,
                               double outward, AnimationState state) {
        Objects.requireNonNull(state, "state");
        double pointer = state.pointerValueAt(value, System.nanoTime());
        renderWorld(context, pointer, frames(value, state), bounds, outward);
    }

    /** Native pointer faces up: zero is lower-left, 50 is up and 100 is lower-right. */
    public static double pointerDegrees(double value) {
        return Double.isFinite(value) ? Math.clamp(value, 0.0D, MAX_POINTER_VALUE) * 2.5D - 125.0D : Double.NaN;
    }

    static String formatValue(double value) {
        if (!Double.isFinite(value)) return "---";
        long integer = Math.round(Math.clamp(value, 0.0D, MAX_READOUT_VALUE));
        return integer < 10 ? "00" + integer : integer < 100 ? "0" + integer : Long.toString(integer);
    }

    private static double pointerValue(double value) {
        return Double.isFinite(value) ? Math.round(Math.clamp(value, 0.0D, MAX_POINTER_VALUE)) : Double.NaN;
    }

    private static List<SplitFlapDisplay.SlotFrame> frames(double value, AnimationState state) {
        return Double.isFinite(value) ? DIGITS.animatedFrames(formatValue(value), state.digits) : DIGITS.stableFrames("---");
    }

    private void renderGui(GuiGraphics graphics, Font font, double pointer,
                           List<SplitFlapDisplay.SlotFrame> frames, int x, int y, int width, int height) {
        Objects.requireNonNull(graphics, "graphics");
        Objects.requireNonNull(font, "font");
        if (width <= 0 || height <= 0) return;
        InstrumentLayout layout = InstrumentLayout.fit(x, y, width, height, NATIVE_WIDTH, NATIVE_HEIGHT);
        RenderSystem.enableBlend();
        layout.drawGuiTexture(graphics, BASE, 0, 0, NATIVE_WIDTH, NATIVE_HEIGHT, NATIVE_WIDTH, NATIVE_HEIGHT);
        SplitFlapFrameRenderer.renderGui(graphics, font, frames, this.textColor,
            (index, textWidth, lineHeight, factor) -> glyph(layout, index, textWidth, lineHeight, factor));
        if (Double.isFinite(pointer)) {
            // Characters use GUI Z=10; the pointer is always drawn above them.
            layout.drawGuiTextureRotatedAround(graphics, POINTER,
                CENTER_X - POINTER_PIVOT_X, CENTER_Y - POINTER_PIVOT_Y, POINTER_WIDTH, POINTER_HEIGHT,
                CENTER_X, CENTER_Y, pointerDegrees(pointer), 11.0D);
        }
    }

    private void renderWorld(WorldUiRenderContext context, double pointer, List<SplitFlapDisplay.SlotFrame> frames,
                             SurfaceRect bounds, double outward) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(bounds, "bounds");
        InstrumentLayout layout = InstrumentLayout.fit(bounds.x(), bounds.y(), bounds.width(), bounds.height(),
            NATIVE_WIDTH, NATIVE_HEIGHT);
        context.drawTexture(BASE, layout.bounds(0, 0, NATIVE_WIDTH, NATIVE_HEIGHT), outward);
        SplitFlapFrameRenderer.renderWorld(context, frames, this.textColor, outward + TEXT_LAYER,
            (index, textWidth, lineHeight, factor) -> glyph(layout, index, textWidth, lineHeight, factor));
        if (Double.isFinite(pointer)) {
            context.drawTextureRotatedAround(POINTER, layout.bounds(
                CENTER_X - POINTER_PIVOT_X, CENTER_Y - POINTER_PIVOT_Y, POINTER_WIDTH, POINTER_HEIGHT),
                layout.x() + CENTER_X * layout.scale(), layout.y() + CENTER_Y * layout.scale(),
                pointerDegrees(pointer), outward + POINTER_LAYER);
        }
        InstrumentHoverFeedback.render(context, layout.bounds(0, 0, NATIVE_WIDTH, NATIVE_HEIGHT), this.info);
    }

    private static SplitFlapFrameRenderer.Glyph glyph(InstrumentLayout layout, int index,
                                                     double textWidth, double lineHeight, double factor) {
        double safeWidth = Math.max(1.0D, textWidth);
        double horizontalScale = Math.min(DIGIT_WIDTH / safeWidth, DIGIT_HEIGHT / lineHeight) * layout.scale();
        double verticalScale = DIGIT_HEIGHT * layout.scale() / lineHeight * factor;
        return new SplitFlapFrameRenderer.Glyph(
            layout.x() + (DIGIT_FIRST_CENTER_X + index * DIGIT_ADVANCE) * layout.scale() - safeWidth * horizontalScale * 0.5D,
            layout.y() + DIGIT_CENTER_Y * layout.scale() - lineHeight * verticalScale * 0.5D,
            horizontalScale, verticalScale);
    }

    public static final class AnimationState {
        private SplitFlapDisplay.AnimationState digits = DIGITS.createAnimationState();
        private boolean initialized;
        private double from;
        private double target;
        private long started;
        private boolean settled;

        private AnimationState() {}

        double pointerValueAt(double value, long now) {
            double next = pointerValue(value);
            if (!Double.isFinite(next)) {
                if (this.initialized) this.digits = DIGITS.createAnimationState();
                this.initialized = false;
                return Double.NaN;
            }
            if (!this.initialized) {
                this.initialized = true;
                this.from = this.target = next;
                this.started = now;
                this.settled = true;
            }
            double current = this.target;
            if (!this.settled) {
                double progress = Math.clamp((now - this.started) / (double) TRANSITION_NANOS, 0.0D, 1.0D);
                double eased = progress * progress * (3.0D - 2.0D * progress);
                current = this.from + (this.target - this.from) * eased;
                if (progress >= 1.0D) this.settled = true;
            }
            if (Double.compare(next, this.target) != 0) {
                this.from = current;
                this.target = next;
                this.started = now;
                this.settled = false;
            }
            return current;
        }
    }
}
