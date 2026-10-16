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
 * Input: signed vertical speed in m/s, positive up and negative down. The pointer saturates at
 * +/-50; the two split-flap digits show rounded absolute speed capped at 99. Nonfinite is no data.
 * Only the arrow matching the current input direction is visible; zero and no data hide both.
 * The host obtains and converts the speed; the instrument only renders and animates it.
 * Pointer targets and readouts use whole m/s; direction arrows retain the original input sign.
 */
public final class VerticalSpeedIndicator {
    public static final int NATIVE_WIDTH = 128;
    public static final int NATIVE_HEIGHT = 122;
    public static final double MAX_POINTER_SPEED = 50.0D;
    public static final int MAX_READOUT_SPEED = 99;
    private static final ResourceLocation DIAL = InstrumentTextures.resolve("vertical_speed_indicator", "vertical_speed_indicator");
    private static final ResourceLocation POINTER = InstrumentTextures.resolve("vertical_speed_indicator", "pointer");
    private static final ResourceLocation UP = InstrumentTextures.resolve("vertical_speed_indicator", "up");
    private static final ResourceLocation DOWN = InstrumentTextures.resolve("vertical_speed_indicator", "down");
    private static final SplitFlapDisplay DIGITS = new SplitFlapDisplay(2, SplitFlapDisplay.Alignment.RIGHT);
    private static final int ARROW_WIDTH = 22;
    private static final int ARROW_HEIGHT = 18;
    private static final double ARROW_X = 25.0D;
    private static final double UP_Y = 28.0D;
    private static final double DOWN_Y = 78.0D;
    private static final int POINTER_WIDTH = 15;
    private static final int POINTER_HEIGHT = 45;
    private static final double POINTER_PIVOT_X = 7.5D;
    private static final double POINTER_PIVOT_Y = 37.5D;
    private static final double CENTER_X = 64.5D;
    private static final double CENTER_Y = 61.5D;
    private static final double DIGIT_FIRST_CENTER_X = 29.0D;
    private static final double DIGIT_CENTER_Y = 62.5D;
    private static final double DIGIT_ADVANCE = 14.0D;
    private static final double DIGIT_WIDTH = 8.0D;
    private static final double DIGIT_HEIGHT = 12.0D;
    private static final double ARROW_LAYER = 0.0001D;
    private static final double TEXT_LAYER = 0.0002D;
    private static final double POINTER_LAYER = 0.0006D;
    static final long TRANSITION_NANOS = 250_000_000L;
    private final int textColor;
    private final InstrumentInfo info;

    public VerticalSpeedIndicator() {
        this(CargoUiPalette.ACCENT, InstrumentInfo.localized("vertical_speed_indicator"));
    }

    public VerticalSpeedIndicator(InstrumentInfo info) {
        this(CargoUiPalette.ACCENT, info);
    }

    public VerticalSpeedIndicator(int textColor, InstrumentInfo info) {
        this.textColor = textColor;
        this.info = Objects.requireNonNull(info, "info");
    }

    public AnimationState createAnimationState() {
        return new AnimationState();
    }

    public void render(GuiGraphics graphics, Font font, double verticalSpeed,
                       int x, int y, int width, int height) {
        renderGui(graphics, font, roundedSpeed(verticalSpeed), directionArrow(verticalSpeed),
            DIGITS.stableFrames(format(verticalSpeed)), x, y, width, height);
    }

    public void renderAnimated(GuiGraphics graphics, Font font, double verticalSpeed,
                               int x, int y, int width, int height, AnimationState state) {
        Objects.requireNonNull(state, "state");
        double pointerSpeed = state.pointerSpeedAt(verticalSpeed, System.nanoTime());
        renderGui(graphics, font, pointerSpeed, directionArrow(verticalSpeed),
            frames(verticalSpeed, state), x, y, width, height);
    }

    public void render(WorldUiRenderContext context, double verticalSpeed,
                       SurfaceRect bounds, double outward) {
        renderWorld(context, roundedSpeed(verticalSpeed), directionArrow(verticalSpeed),
            DIGITS.stableFrames(format(verticalSpeed)), bounds, outward);
    }

    public void renderAnimated(WorldUiRenderContext context, double verticalSpeed,
                               SurfaceRect bounds, double outward, AnimationState state) {
        Objects.requireNonNull(state, "state");
        double pointerSpeed = state.pointerSpeedAt(verticalSpeed, System.nanoTime());
        renderWorld(context, pointerSpeed, directionArrow(verticalSpeed), frames(verticalSpeed, state), bounds, outward);
    }

    /** Native needle points up; zero is right, climb is upper-right, descent is lower-right. */
    public static double pointerDegrees(double verticalSpeed) {
        return Double.isFinite(verticalSpeed)
            ? 90.0D - Math.clamp(verticalSpeed, -MAX_POINTER_SPEED, MAX_POINTER_SPEED)
                / MAX_POINTER_SPEED * 90.0D
            : Double.NaN;
    }

    static String format(double verticalSpeed) {
        if (!Double.isFinite(verticalSpeed)) return "--";
        long magnitude = Math.round(Math.min(MAX_READOUT_SPEED, Math.abs(verticalSpeed)));
        return magnitude < 10 ? "0" + magnitude : Long.toString(magnitude);
    }

    private static double roundedSpeed(double speed) {
        return Double.isFinite(speed)
            ? Math.copySign(Math.round(Math.min(MAX_READOUT_SPEED, Math.abs(speed))), speed) : Double.NaN;
    }

    private static List<SplitFlapDisplay.SlotFrame> frames(double speed, AnimationState state) {
        return Double.isFinite(speed) ? DIGITS.animatedFrames(format(speed), state.digits)
            : DIGITS.stableFrames("--");
    }

    private static ResourceLocation directionArrow(double speed) {
        if (!Double.isFinite(speed) || speed == 0.0D) return null;
        return speed > 0.0D ? UP : DOWN;
    }

    private void renderGui(GuiGraphics graphics, Font font, double pointerSpeed, ResourceLocation arrow,
                           List<SplitFlapDisplay.SlotFrame> frames,
                           int x, int y, int width, int height) {
        Objects.requireNonNull(graphics, "graphics");
        Objects.requireNonNull(font, "font");
        if (width <= 0 || height <= 0) return;
        InstrumentLayout layout = InstrumentLayout.fit(x, y, width, height, NATIVE_WIDTH, NATIVE_HEIGHT);
        RenderSystem.enableBlend();
        layout.drawGuiTexture(graphics, DIAL, 0, 0, NATIVE_WIDTH, NATIVE_HEIGHT,
            NATIVE_WIDTH, NATIVE_HEIGHT);
        if (arrow != null) {
            layout.drawGuiTexture(graphics, arrow, ARROW_X, arrow == UP ? UP_Y : DOWN_Y,
                ARROW_WIDTH, ARROW_HEIGHT, ARROW_WIDTH, ARROW_HEIGHT);
        }
        SplitFlapFrameRenderer.renderGui(graphics, font, frames, this.textColor,
            (index, textWidth, lineHeight, factor) -> glyph(layout, index, textWidth, lineHeight, factor));
        if (Double.isFinite(pointerSpeed)) {
            // SplitFlapFrameRenderer uses Z=10 for characters; the needle must be above them.
            layout.drawGuiTextureRotatedAround(graphics, POINTER,
                CENTER_X - POINTER_PIVOT_X, CENTER_Y - POINTER_PIVOT_Y, POINTER_WIDTH, POINTER_HEIGHT,
                CENTER_X, CENTER_Y, pointerDegrees(pointerSpeed), 11.0D);
        }
    }

    private void renderWorld(WorldUiRenderContext context, double pointerSpeed, ResourceLocation arrow,
                             List<SplitFlapDisplay.SlotFrame> frames,
                             SurfaceRect bounds, double outward) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(bounds, "bounds");
        InstrumentLayout layout = InstrumentLayout.fit(bounds.x(), bounds.y(), bounds.width(), bounds.height(),
            NATIVE_WIDTH, NATIVE_HEIGHT);
        context.drawTexture(DIAL, layout.bounds(0, 0, NATIVE_WIDTH, NATIVE_HEIGHT), outward);
        if (arrow != null) {
            context.drawTexture(arrow, layout.bounds(ARROW_X, arrow == UP ? UP_Y : DOWN_Y,
                ARROW_WIDTH, ARROW_HEIGHT), outward + ARROW_LAYER);
        }
        SplitFlapFrameRenderer.renderWorld(context, frames, this.textColor, outward + TEXT_LAYER,
            (index, textWidth, lineHeight, factor) -> glyph(layout, index, textWidth, lineHeight, factor));
        if (Double.isFinite(pointerSpeed)) {
            context.drawTextureRotatedAround(POINTER, layout.bounds(
                CENTER_X - POINTER_PIVOT_X, CENTER_Y - POINTER_PIVOT_Y, POINTER_WIDTH, POINTER_HEIGHT),
                layout.x() + CENTER_X * layout.scale(), layout.y() + CENTER_Y * layout.scale(),
                pointerDegrees(pointerSpeed), outward + POINTER_LAYER);
        }
        InstrumentHoverFeedback.render(context, layout.bounds(0, 0, NATIVE_WIDTH, NATIVE_HEIGHT), this.info);
    }

    private static SplitFlapFrameRenderer.Glyph glyph(InstrumentLayout layout, int index,
                                                     double textWidth, double lineHeight, double factor) {
        double safeWidth = Math.max(1.0D, textWidth);
        double horizontalScale = Math.min(DIGIT_WIDTH / safeWidth, DIGIT_HEIGHT / lineHeight) * layout.scale();
        double verticalScale = DIGIT_HEIGHT * layout.scale() / lineHeight * factor;
        return new SplitFlapFrameRenderer.Glyph(
            layout.x() + (DIGIT_FIRST_CENTER_X + index * DIGIT_ADVANCE) * layout.scale()
                - safeWidth * horizontalScale * 0.5D,
            layout.y() + DIGIT_CENTER_Y * layout.scale() - lineHeight * verticalScale * 0.5D,
            horizontalScale, verticalScale);
    }

    public static final class AnimationState {
        private SplitFlapDisplay.AnimationState digits = DIGITS.createAnimationState();
        private boolean initialized;
        private double from;
        private double target;
        private long started;

        private AnimationState() {}

        double pointerSpeedAt(double speed, long now) {
            if (!Double.isFinite(speed)) {
                if (this.initialized) this.digits = DIGITS.createAnimationState();
                this.initialized = false;
                return Double.NaN;
            }
            double next = Math.clamp(roundedSpeed(speed), -MAX_POINTER_SPEED, MAX_POINTER_SPEED);
            if (!this.initialized) {
                this.initialized = true;
                this.from = this.target = next;
                this.started = now;
            }
            double progress = Math.clamp((now - this.started) / (double) TRANSITION_NANOS, 0.0D, 1.0D);
            double eased = progress * progress * (3.0D - 2.0D * progress);
            double current = this.from + (this.target - this.from) * eased;
            if (Double.compare(next, this.target) != 0) {
                this.from = current;
                this.target = next;
                this.started = now;
            }
            return current;
        }
    }
}
