package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.client.gui.CargoUiPalette;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.worldui.SurfaceRect;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

import java.math.BigInteger;
import java.util.List;
import java.util.Objects;

/**
 * Signed change meter. A normalized value drives the analog pointer while a caller-provided
 * signed value and unit occupy a composable row of animated split-flap slots.
 */
public final class DeltaIndicator {
    public static final int NATIVE_HEIGHT = 44;
    public static final int START_WIDTH = 51;
    public static final int SLOT_WIDTH = 14;
    public static final int END_WIDTH = 14;
    public static final int MAX_VALUE_DIGITS = 16;
    public static final int MAX_UNIT_SLOTS = 8;

    private static final ResourceLocation START_DIAL = texture("start_dial");
    private static final ResourceLocation MIDDLE = texture("middle");
    private static final ResourceLocation END = texture("end");
    private static final ResourceLocation POINTER = texture("pointer");
    private static final int POINTER_X = 27;
    private static final int POINTER_Y = 12;
    private static final int POINTER_WIDTH = 8;
    private static final int POINTER_HEIGHT = 20;
    private static final int POINTER_PIVOT_X = 4;
    private static final int POINTER_PIVOT_Y = 16;
    private static final double POINTER_SWEEP_DEGREES = 90.0D;
    private static final double POINTER_LAYER_OFFSET = 0.0004D;
    private static final double TEXT_LAYER_OFFSET = 0.0006D;
    private static final double GLYPH_WIDTH = 9.0D;
    private static final double GLYPH_HEIGHT_SCALE = 2.45D;
    private static final double GLYPH_X_OFFSET = 1.0D;
    private static final double GLYPH_Y_OFFSET = 2.0D;
    private final int valueDigits;
    private final int unitSlots;
    private final int slotCount;
    private final int textColor;
    private final SplitFlapDisplay characters;
    private final InstrumentInfo info;

    public DeltaIndicator(int valueDigits, int unitSlots) {
        this(valueDigits, unitSlots, CargoUiPalette.ACCENT,
            InstrumentInfo.localized("delta_indicator"));
    }

    public DeltaIndicator(int valueDigits, int unitSlots, int textColor) {
        this(valueDigits, unitSlots, textColor,
            InstrumentInfo.localized("delta_indicator"));
    }

    public DeltaIndicator(int valueDigits, int unitSlots,
                          InstrumentInfo info) {
        this(valueDigits, unitSlots, CargoUiPalette.ACCENT, info);
    }

    public DeltaIndicator(int valueDigits, int unitSlots, int textColor,
                          InstrumentInfo info) {
        if (valueDigits < 1 || valueDigits > MAX_VALUE_DIGITS) {
            throw new IllegalArgumentException(
                "valueDigits must be between 1 and " + MAX_VALUE_DIGITS);
        }
        if (unitSlots < 0 || unitSlots > MAX_UNIT_SLOTS) {
            throw new IllegalArgumentException(
                "unitSlots must be between 0 and " + MAX_UNIT_SLOTS);
        }
        this.valueDigits = valueDigits;
        this.unitSlots = unitSlots;
        this.slotCount = 1 + valueDigits + unitSlots;
        this.textColor = textColor;
        this.info = Objects.requireNonNull(info, "info");
        this.characters = new SplitFlapDisplay(
            this.slotCount, SplitFlapDisplay.Alignment.LEFT, textColor);
    }

    public int nativeWidth() {
        return START_WIDTH + this.slotCount * SLOT_WIDTH + END_WIDTH;
    }

    public int slotCount() {
        return this.slotCount;
    }

    public AnimationState createAnimationState() {
        return new AnimationState(this.characters.createAnimationState());
    }

    public void render(GuiGraphics graphics, Font font, double normalizedValue,
                       long signedValue, String unit,
                       int x, int y, int width, int height) {
        renderGui(graphics, font, normalizedValue,
            this.characters.stableFrames(formatDisplay(signedValue, unit)),
            x, y, width, height);
    }

    public void renderAnimated(GuiGraphics graphics, Font font,
                               double normalizedValue, long signedValue, String unit,
                               int x, int y, int width, int height,
                               AnimationState state) {
        Objects.requireNonNull(state, "state");
        renderGui(graphics, font, normalizedValue,
            this.characters.animatedFrames(formatDisplay(signedValue, unit),
                state.characters), x, y, width, height);
    }

    public void render(WorldUiRenderContext context, double normalizedValue,
                       long signedValue, String unit,
                       SurfaceRect bounds, double outward) {
        renderWorld(context, normalizedValue,
            this.characters.stableFrames(formatDisplay(signedValue, unit)),
            bounds, outward);
    }

    public void renderAnimated(WorldUiRenderContext context,
                               double normalizedValue, long signedValue, String unit,
                               SurfaceRect bounds, double outward,
                               AnimationState state) {
        Objects.requireNonNull(state, "state");
        renderWorld(context, normalizedValue,
            this.characters.animatedFrames(formatDisplay(signedValue, unit),
                state.characters), bounds, outward);
    }

    /** Renders a centered status word while retaining the analog dial and flip animation. */
    public void renderAnimatedMessage(WorldUiRenderContext context,
                                      double normalizedValue, String message,
                                      SurfaceRect bounds, double outward,
                                      AnimationState state) {
        Objects.requireNonNull(state, "state");
        renderWorld(context, normalizedValue,
            this.characters.animatedFrames(formatMessage(message),
                state.characters), bounds, outward);
    }

    public static double normalize(double value) {
        if (Double.isNaN(value)) return 0.0D;
        return Math.clamp(value, -1.0D, 1.0D);
    }

    public static double pointerDegrees(double normalizedValue) {
        return normalize(normalizedValue) * POINTER_SWEEP_DEGREES;
    }

    String formatDisplay(long signedValue, String unit) {
        String sign = signedValue < 0L ? "-" : "+";
        String magnitude = BigInteger.valueOf(signedValue).abs().toString();
        if (magnitude.length() > this.valueDigits) {
            magnitude = magnitude.substring(magnitude.length() - this.valueDigits);
        } else {
            magnitude = "0".repeat(this.valueDigits - magnitude.length()) + magnitude;
        }
        return sign + magnitude + fitUnit(unit);
    }

    String formatMessage(String message) {
        List<String> source = SplitFlapDisplay.codePoints(
            message == null ? "" : message.trim());
        if (source.size() > this.slotCount) {
            source = source.subList(0, this.slotCount);
        }
        int left = (this.slotCount - source.size()) / 2;
        return " ".repeat(left) + String.join("", source)
            + " ".repeat(this.slotCount - source.size() - left);
    }

    private String fitUnit(String unit) {
        if (this.unitSlots == 0) return "";
        List<String> source = SplitFlapDisplay.codePoints(unit == null ? "" : unit);
        if (source.size() > this.unitSlots) {
            source = source.subList(0, this.unitSlots);
        }
        return String.join("", source) + " ".repeat(this.unitSlots - source.size());
    }

    private void renderGui(GuiGraphics graphics, Font font, double normalizedValue,
                           List<SplitFlapDisplay.SlotFrame> frames,
                           int x, int y, int width, int height) {
        Objects.requireNonNull(graphics, "graphics");
        Objects.requireNonNull(font, "font");
        if (width <= 0 || height <= 0) return;
        InstrumentLayout layout = fit(x, y, width, height);
        RenderSystem.enableBlend();
        drawGuiTexture(graphics, START_DIAL, layout, 0, START_WIDTH);
        for (int index = 0; index < this.slotCount; index++) {
            drawGuiTexture(graphics, MIDDLE, layout,
                START_WIDTH + index * SLOT_WIDTH, SLOT_WIDTH);
        }
        drawGuiTexture(graphics, END, layout,
            START_WIDTH + this.slotCount * SLOT_WIDTH, END_WIDTH);
        drawGuiPointer(graphics, layout, pointerDegrees(normalizedValue));
        SplitFlapFrameRenderer.renderGui(graphics, font, frames, this.textColor,
            (index, unscaledWidth, lineHeight, verticalFactor) ->
                glyphLayout(layout, index, unscaledWidth, lineHeight, verticalFactor));
    }

    private void renderWorld(WorldUiRenderContext context, double normalizedValue,
                             List<SplitFlapDisplay.SlotFrame> frames,
                             SurfaceRect bounds, double outward) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(bounds, "bounds");
        InstrumentLayout layout = fit(bounds.x(), bounds.y(), bounds.width(), bounds.height());
        context.drawTexture(START_DIAL,
            layout.bounds(0, 0, START_WIDTH, NATIVE_HEIGHT), outward);
        for (int index = 0; index < this.slotCount; index++) {
            context.drawTexture(MIDDLE, layout.bounds(
                START_WIDTH + index * SLOT_WIDTH, 0, SLOT_WIDTH, NATIVE_HEIGHT), outward);
        }
        context.drawTexture(END, layout.bounds(
            START_WIDTH + this.slotCount * SLOT_WIDTH, 0, END_WIDTH, NATIVE_HEIGHT), outward);
        double pointerX = layout.x() + POINTER_X * layout.scale();
        double pointerY = layout.y() + POINTER_Y * layout.scale();
        double pivotX = layout.x()
            + (POINTER_X + POINTER_PIVOT_X) * layout.scale();
        double pivotY = layout.y()
            + (POINTER_Y + POINTER_PIVOT_Y) * layout.scale();
        context.drawTextureRotatedAround(POINTER,
            new SurfaceRect(pointerX, pointerY,
                POINTER_WIDTH * layout.scale(), POINTER_HEIGHT * layout.scale()),
            pivotX, pivotY, pointerDegrees(normalizedValue),
            outward + POINTER_LAYER_OFFSET);
        SplitFlapFrameRenderer.renderWorld(context, frames, this.textColor,
            outward + TEXT_LAYER_OFFSET,
            (index, unscaledWidth, lineHeight, verticalFactor) ->
                glyphLayout(layout, index, unscaledWidth, lineHeight, verticalFactor));
        InstrumentHoverFeedback.render(context,
            layout.bounds(0, 0, nativeWidth(), NATIVE_HEIGHT), this.info);
    }

    private static void drawGuiTexture(GuiGraphics graphics, ResourceLocation texture,
                                       InstrumentLayout layout,
                                       int sourceX, int sourceWidth) {
        layout.drawGuiTexture(graphics, texture, sourceX, 0,
            sourceWidth, NATIVE_HEIGHT, sourceWidth, NATIVE_HEIGHT);
    }

    private static void drawGuiPointer(GuiGraphics graphics, InstrumentLayout layout,
                                       double clockwiseDegrees) {
        double pointerX = layout.x() + POINTER_X * layout.scale();
        double pointerY = layout.y() + POINTER_Y * layout.scale();
        double pivotX = layout.x()
            + (POINTER_X + POINTER_PIVOT_X) * layout.scale();
        double pivotY = layout.y()
            + (POINTER_Y + POINTER_PIVOT_Y) * layout.scale();
        int left = (int) Math.round(pointerX);
        int right = (int) Math.round(pointerX + POINTER_WIDTH * layout.scale());
        int top = (int) Math.round(pointerY);
        int bottom = (int) Math.round(pointerY + POINTER_HEIGHT * layout.scale());
        graphics.pose().pushPose();
        graphics.pose().translate(pivotX, pivotY, 10.0D);
        graphics.pose().mulPose(Axis.ZP.rotationDegrees((float) clockwiseDegrees));
        graphics.pose().translate(-pivotX, -pivotY, 0.0D);
        graphics.blit(POINTER, left, top, right - left, bottom - top,
            0.0F, 0.0F, POINTER_WIDTH, POINTER_HEIGHT,
            POINTER_WIDTH, POINTER_HEIGHT);
        graphics.pose().popPose();
    }

    private static SplitFlapFrameRenderer.Glyph glyphLayout(
        InstrumentLayout layout, int index, double unscaledWidth,
        double lineHeight, double verticalFactor) {
        double safeWidth = Math.max(1.0D, unscaledWidth);
        double horizontalScale = Math.min(GLYPH_WIDTH * layout.scale() / safeWidth,
            GLYPH_HEIGHT_SCALE * layout.scale());
        double verticalScale = GLYPH_HEIGHT_SCALE * layout.scale() * verticalFactor;
        double centerX = layout.x() + (START_WIDTH
            + (index + 0.5D) * SLOT_WIDTH + GLYPH_X_OFFSET) * layout.scale();
        double top = layout.y() + (NATIVE_HEIGHT * layout.scale()
            - lineHeight * verticalScale) * 0.5D
            + GLYPH_Y_OFFSET * layout.scale();
        return new SplitFlapFrameRenderer.Glyph(
            centerX - safeWidth * horizontalScale * 0.5D,
            top, horizontalScale, verticalScale);
    }

    private InstrumentLayout fit(double x, double y,
                                 double width, double height) {
        return InstrumentLayout.fit(x, y, width, height,
            nativeWidth(), NATIVE_HEIGHT);
    }

    private static ResourceLocation texture(String name) {
        return InstrumentTextures.resolve("delta_indicator", name);
    }

    public static final class AnimationState {
        private final SplitFlapDisplay.AnimationState characters;

        private AnimationState(SplitFlapDisplay.AnimationState characters) {
            this.characters = characters;
        }
    }

}
