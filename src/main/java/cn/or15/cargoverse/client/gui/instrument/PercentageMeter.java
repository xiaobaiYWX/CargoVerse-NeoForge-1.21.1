package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.client.gui.CargoUiPalette;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.worldui.SurfaceRect;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** A normalized ten-segment vertical meter with an animated three-digit percentage readout. */
public final class PercentageMeter {
    public static final int NATIVE_WIDTH = 70;
    public static final int NATIVE_HEIGHT = 123;
    public static final int SEGMENT_COUNT = 10;

    private static final ResourceLocation FRAME = texture("percentage_meter");
    private static final ResourceLocation SEGMENT = texture("progress_bar");
    private static final ResourceLocation DIGIT_PANEL = texture("digital_display");
    private static final int SEGMENT_WIDTH = 16;
    private static final int SEGMENT_HEIGHT = 7;
    private static final int SEGMENT_X = 15;
    private static final int SEGMENT_BOTTOM = 84;
    private static final int DIGIT_PANEL_X = 13;
    private static final int DIGIT_PANEL_Y = 99;
    private static final int DIGIT_PANEL_WIDTH = 44;
    private static final int DIGIT_PANEL_HEIGHT = 17;
    private static final int DIGIT_SLOT_PADDING = 1;
    private static final int DIGIT_SLOT_WIDTH = 14;
    private static final int DIGIT_TEXT_HEIGHT = 12;
    private static final int DIGIT_TEXT_WIDTH = 8;
    private static final double SEGMENT_LAYER_OFFSET = 0.0002D;
    private static final double PANEL_LAYER_OFFSET = 0.0003D;
    private static final double TEXT_LAYER_OFFSET = 0.0005D;
    private static final SplitFlapDisplay DIGITS = new SplitFlapDisplay(
        3, SplitFlapDisplay.Alignment.RIGHT);

    private final int textColor;
    private final InstrumentInfo info;

    public PercentageMeter() {
        this(CargoUiPalette.ACCENT,
            InstrumentInfo.localized("percentage_meter"));
    }

    public PercentageMeter(int textColor) {
        this(textColor, InstrumentInfo.localized("percentage_meter"));
    }

    public PercentageMeter(InstrumentInfo info) {
        this(CargoUiPalette.ACCENT, info);
    }

    public PercentageMeter(int textColor, InstrumentInfo info) {
        this.textColor = textColor;
        this.info = Objects.requireNonNull(info, "info");
    }

    public AnimationState createAnimationState() {
        return new AnimationState(DIGITS.createAnimationState());
    }

    public void render(GuiGraphics graphics, Font font, double normalizedValue,
                       int x, int y, int width, int height) {
        double normalized = normalize(normalizedValue);
        int percentage = percentage(normalized);
        renderGui(graphics, font, normalized,
            DIGITS.stableFrames(format(percentage)), x, y, width, height);
    }

    public void renderAnimated(GuiGraphics graphics, Font font, double normalizedValue,
                               int x, int y, int width, int height,
                               AnimationState state) {
        Objects.requireNonNull(state, "state");
        double normalized = normalize(normalizedValue);
        int percentage = percentage(normalized);
        renderGui(graphics, font, normalized,
            DIGITS.animatedFrames(format(percentage), state.digits),
            x, y, width, height);
    }

    public void render(WorldUiRenderContext context, double normalizedValue,
                       SurfaceRect bounds, double outward) {
        double normalized = normalize(normalizedValue);
        int percentage = percentage(normalized);
        renderWorld(context, normalized, DIGITS.stableFrames(format(percentage)),
            bounds, outward);
    }

    public void renderAnimated(WorldUiRenderContext context, double normalizedValue,
                               SurfaceRect bounds, double outward,
                               AnimationState state) {
        Objects.requireNonNull(state, "state");
        double normalized = normalize(normalizedValue);
        int percentage = percentage(normalized);
        renderWorld(context, normalized,
            DIGITS.animatedFrames(format(percentage), state.digits),
            bounds, outward);
    }

    /** Renders the instrument housing without implying that an absent value is zero. */
    public void renderEmpty(WorldUiRenderContext context, SurfaceRect bounds,
                            double outward) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(bounds, "bounds");
        InstrumentLayout layout = fit(bounds.x(), bounds.y(), bounds.width(), bounds.height());
        context.drawTexture(FRAME, layout.bounds(
            0, 0, NATIVE_WIDTH, NATIVE_HEIGHT), outward);
        context.drawTexture(DIGIT_PANEL, layout.bounds(
            DIGIT_PANEL_X, DIGIT_PANEL_Y, DIGIT_PANEL_WIDTH, DIGIT_PANEL_HEIGHT),
            outward + PANEL_LAYER_OFFSET);
        InstrumentHoverFeedback.render(context,
            layout.bounds(0, 0, NATIVE_WIDTH, NATIVE_HEIGHT), this.info);
    }

    public static double normalize(double value) {
        return InstrumentPercentages.normalize(value);
    }

    public static int percentage(double normalizedValue) {
        return InstrumentPercentages.percentage(normalizedValue);
    }

    public static int filledSegments(double normalizedValue) {
        return InstrumentPercentages.filledSegments(normalizedValue, SEGMENT_COUNT);
    }

    private void renderGui(GuiGraphics graphics, Font font, double normalized,
                           List<SplitFlapDisplay.SlotFrame> frames,
                           int x, int y, int width, int height) {
        Objects.requireNonNull(graphics, "graphics");
        Objects.requireNonNull(font, "font");
        if (width <= 0 || height <= 0) return;
        InstrumentLayout layout = fit(x, y, width, height);
        RenderSystem.enableBlend();
        layout.drawGuiTexture(graphics, FRAME,
            0, 0, NATIVE_WIDTH, NATIVE_HEIGHT, NATIVE_WIDTH, NATIVE_HEIGHT);
        int litSegments = filledSegments(normalized);
        for (int index = 0; index < litSegments; index++) {
            layout.drawGuiTexture(graphics, SEGMENT,
                SEGMENT_X, SEGMENT_BOTTOM - (index + 1) * SEGMENT_HEIGHT,
                SEGMENT_WIDTH, SEGMENT_HEIGHT, SEGMENT_WIDTH, SEGMENT_HEIGHT);
        }
        layout.drawGuiTexture(graphics, DIGIT_PANEL,
            DIGIT_PANEL_X, DIGIT_PANEL_Y, DIGIT_PANEL_WIDTH, DIGIT_PANEL_HEIGHT,
            DIGIT_PANEL_WIDTH, DIGIT_PANEL_HEIGHT);
        SplitFlapFrameRenderer.renderGui(graphics, font, frames, this.textColor,
            (index, unscaledWidth, lineHeight, verticalFactor) ->
                digitLayout(layout, index, unscaledWidth, lineHeight, verticalFactor));
    }

    private void renderWorld(WorldUiRenderContext context, double normalized,
                             List<SplitFlapDisplay.SlotFrame> frames,
                             SurfaceRect bounds, double outward) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(bounds, "bounds");
        InstrumentLayout layout = fit(bounds.x(), bounds.y(), bounds.width(), bounds.height());
        context.drawTexture(FRAME, layout.bounds(
            0, 0, NATIVE_WIDTH, NATIVE_HEIGHT), outward);
        int litSegments = filledSegments(normalized);
        for (int index = 0; index < litSegments; index++) {
            context.drawTexture(SEGMENT, layout.bounds(
                SEGMENT_X, SEGMENT_BOTTOM - (index + 1) * SEGMENT_HEIGHT,
                SEGMENT_WIDTH, SEGMENT_HEIGHT), outward + SEGMENT_LAYER_OFFSET);
        }
        context.drawTexture(DIGIT_PANEL, layout.bounds(
            DIGIT_PANEL_X, DIGIT_PANEL_Y, DIGIT_PANEL_WIDTH, DIGIT_PANEL_HEIGHT),
            outward + PANEL_LAYER_OFFSET);
        SplitFlapFrameRenderer.renderWorld(context, frames, this.textColor,
            outward + TEXT_LAYER_OFFSET,
            (index, unscaledWidth, lineHeight, verticalFactor) ->
                digitLayout(layout, index, unscaledWidth, lineHeight, verticalFactor));
        InstrumentHoverFeedback.render(context,
            layout.bounds(0, 0, NATIVE_WIDTH, NATIVE_HEIGHT), this.info);
    }

    private static SplitFlapFrameRenderer.Glyph digitLayout(
        InstrumentLayout layout, int index, double unscaledWidth,
        double lineHeight, double verticalFactor) {
        double safeWidth = Math.max(1.0D, unscaledWidth);
        double horizontalScale = Math.min(
            DIGIT_TEXT_WIDTH * layout.scale() / safeWidth,
            DIGIT_TEXT_HEIGHT * layout.scale() / lineHeight);
        double verticalScale = DIGIT_TEXT_HEIGHT * layout.scale()
            / lineHeight * verticalFactor;
        double centerX = layout.x() + (DIGIT_PANEL_X + DIGIT_SLOT_PADDING
            + (index + 0.5D) * DIGIT_SLOT_WIDTH) * layout.scale();
        double centerY = layout.y() + (DIGIT_PANEL_Y
            + DIGIT_PANEL_HEIGHT * 0.5D) * layout.scale();
        return new SplitFlapFrameRenderer.Glyph(
            centerX - safeWidth * horizontalScale * 0.5D,
            centerY - lineHeight * verticalScale * 0.5D,
            horizontalScale, verticalScale);
    }

    private static InstrumentLayout fit(double x, double y,
                                        double width, double height) {
        return InstrumentLayout.fit(x, y, width, height,
            NATIVE_WIDTH, NATIVE_HEIGHT);
    }

    private static String format(int percentage) {
        return String.format(Locale.ROOT, "%03d", percentage);
    }

    private static ResourceLocation texture(String name) {
        return InstrumentTextures.resolve("percentage_meter", name);
    }

    public static final class AnimationState {
        private final SplitFlapDisplay.AnimationState digits;

        private AnimationState(SplitFlapDisplay.AnimationState digits) {
            this.digits = digits;
        }
    }

}
