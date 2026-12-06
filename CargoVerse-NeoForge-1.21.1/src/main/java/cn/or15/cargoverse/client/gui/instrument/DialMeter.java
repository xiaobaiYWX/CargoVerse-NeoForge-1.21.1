package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.client.gui.CargoUiPalette;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.worldui.SurfaceRect;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.Locale;
import java.util.Objects;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Circular analog meter with a three-digit luminous readout and 100 units per revolution. */
public final class DialMeter {
    public static final int NATIVE_WIDTH = 126;
    public static final int NATIVE_HEIGHT = 121;
    public static final double UNITS_PER_REVOLUTION = 100.0D;

    private static final ResourceLocation BASE = InstrumentTextures.resolve("dial_meter", "base");
    private static final ResourceLocation POINTER = InstrumentTextures.resolve("dial_meter", "pointer");
    private static final int POINTER_WIDTH = 15;
    private static final int POINTER_HEIGHT = 45;
    private static final double POINTER_PIVOT_X = 7.5D;
    private static final double POINTER_PIVOT_Y = 37.5D;
    private static final double DIAL_CENTER_X = 64.5D;
    private static final double DIAL_CENTER_Y = 60.5D;
    private static final int DIGIT_FIRST_CENTER_X = 51;
    private static final int DIGIT_CENTER_Y = 79;
    private static final int DIGIT_ADVANCE = 14;
    private static final int DIGIT_WIDTH = 8;
    private static final int DIGIT_HEIGHT = 12;
    private static final double TEXT_LAYER_OFFSET = 0.0002D;
    private static final double POINTER_LAYER_OFFSET = 0.0006D;
    static final long TRANSITION_NANOS = 250_000_000L;

    private final int textColor;
    private final InstrumentInfo info;

    public DialMeter() {
        this(CargoUiPalette.INSTRUMENT_READOUT, InstrumentInfo.localized("dial_meter"));
    }

    public DialMeter(int textColor) {
        this(textColor, InstrumentInfo.localized("dial_meter"));
    }

    public DialMeter(InstrumentInfo info) {
        this(CargoUiPalette.INSTRUMENT_READOUT, info);
    }

    public DialMeter(int textColor, InstrumentInfo info) {
        this.textColor = textColor;
        this.info = Objects.requireNonNull(info, "info");
    }

    public AnimationState createAnimationState() {
        return new AnimationState();
    }

    public void render(GuiGraphics graphics, Font font, double value,
                       int x, int y, int width, int height) {
        renderGui(graphics, font, value, value, x, y, width, height, System.nanoTime());
    }

    public void renderAnimated(GuiGraphics graphics, Font font, double value,
                               int x, int y, int width, int height,
                               AnimationState state) {
        Objects.requireNonNull(state, "state");
        long now = System.nanoTime();
        renderGui(graphics, font, value, state.valueAt(value, now),
            x, y, width, height, now);
    }

    public void render(WorldUiRenderContext context, double value,
                       SurfaceRect bounds, double outward) {
        renderWorld(context, value, value, bounds, outward, System.nanoTime());
    }

    public void renderAnimated(WorldUiRenderContext context, double value,
                               SurfaceRect bounds, double outward,
                               AnimationState state) {
        Objects.requireNonNull(state, "state");
        long now = System.nanoTime();
        renderWorld(context, value, state.valueAt(value, now), bounds, outward, now);
    }

    /** Zero points left; 25, 50 and 75 point up, right and down respectively. */
    public static double pointerDegrees(double value) {
        if (!Double.isFinite(value)) return -90.0D;
        return value % UNITS_PER_REVOLUTION / UNITS_PER_REVOLUTION * 360.0D - 90.0D;
    }

    /** Readout rounds to integers; overflow is explicit instead of dropping leading digits. */
    static String formatValue(double value) {
        if (!Double.isFinite(value)) return "---";
        long integer = Math.round(value);
        return integer < -99L || integer > 999L ? "---"
            : String.format(Locale.ROOT, "%03d", integer);
    }

    private void renderGui(GuiGraphics graphics, Font font, double value,
                           double pointerValue, int x, int y, int width, int height,
                           long now) {
        Objects.requireNonNull(graphics, "graphics");
        Objects.requireNonNull(font, "font");
        if (width <= 0 || height <= 0) return;
        InstrumentLayout layout = InstrumentLayout.fit(x, y, width, height,
            NATIVE_WIDTH, NATIVE_HEIGHT);
        RenderSystem.enableBlend();
        layout.drawGuiTexture(graphics, BASE, 0, 0, NATIVE_WIDTH, NATIVE_HEIGHT,
            NATIVE_WIDTH, NATIVE_HEIGHT);
        String digits = formatValue(value);
        int color = InstrumentFlicker.color(this.textColor, now);
        for (int index = 0; index < digits.length(); index++) {
            String digit = digits.substring(index, index + 1);
            Glyph glyph = digitLayout(layout, index, font.width(digit), font.lineHeight);
            graphics.pose().pushPose();
            graphics.pose().translate(glyph.x(), glyph.y(), 3.0D);
            graphics.pose().scale((float)glyph.scaleX(), (float)glyph.scaleY(), 1.0F);
            graphics.drawString(font, digit, 0, 0, color, false);
            graphics.pose().popPose();
        }
        if (Double.isFinite(value)) {
            layout.drawGuiTextureRotatedAround(graphics, POINTER,
                DIAL_CENTER_X - POINTER_PIVOT_X, DIAL_CENTER_Y - POINTER_PIVOT_Y,
                POINTER_WIDTH, POINTER_HEIGHT, DIAL_CENTER_X, DIAL_CENTER_Y,
                pointerDegrees(pointerValue), 4.0D);
        }
    }

    private void renderWorld(WorldUiRenderContext context, double value,
                             double pointerValue, SurfaceRect bounds,
                             double outward, long now) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(bounds, "bounds");
        InstrumentLayout layout = InstrumentLayout.fit(bounds.x(), bounds.y(),
            bounds.width(), bounds.height(), NATIVE_WIDTH, NATIVE_HEIGHT);
        context.drawTexture(BASE, layout.bounds(0, 0, NATIVE_WIDTH, NATIVE_HEIGHT), outward);
        String digits = formatValue(value);
        int color = InstrumentFlicker.color(this.textColor, now);
        for (int index = 0; index < digits.length(); index++) {
            Component digit = Component.literal(digits.substring(index, index + 1));
            Glyph glyph = digitLayout(layout, index,
                context.textWidth(digit, 1.0D), context.textHeight(1.0D));
            context.drawEmissiveText(digit, glyph.x(), glyph.y(),
                glyph.scaleX(), glyph.scaleY(), outward + TEXT_LAYER_OFFSET, color);
        }
        // The needle is the topmost instrument layer, including above the luminous digits.
        if (Double.isFinite(value)) {
            context.drawTextureRotatedAround(POINTER, layout.bounds(
                DIAL_CENTER_X - POINTER_PIVOT_X, DIAL_CENTER_Y - POINTER_PIVOT_Y,
                POINTER_WIDTH, POINTER_HEIGHT),
                layout.x() + DIAL_CENTER_X * layout.scale(),
                layout.y() + DIAL_CENTER_Y * layout.scale(), pointerDegrees(pointerValue),
                outward + POINTER_LAYER_OFFSET);
        }
        InstrumentHoverFeedback.render(context,
            layout.bounds(0, 0, NATIVE_WIDTH, NATIVE_HEIGHT), this.info);
    }

    private static Glyph digitLayout(InstrumentLayout layout, int index,
                                     double glyphWidth, double lineHeight) {
        double width = Math.max(1.0D, glyphWidth);
        double scaleX = DIGIT_WIDTH * layout.scale() / width;
        double scaleY = DIGIT_HEIGHT * layout.scale() / lineHeight;
        return new Glyph(layout.x() + (DIGIT_FIRST_CENTER_X + index * DIGIT_ADVANCE)
            * layout.scale() - width * scaleX * 0.5D,
            layout.y() + DIGIT_CENTER_Y * layout.scale() - lineHeight * scaleY * 0.5D,
            scaleX, scaleY);
    }

    private record Glyph(double x, double y, double scaleX, double scaleY) {}

    /** Retain one state per instrument; interpolation keeps whole revolutions before wrapping. */
    public static final class AnimationState {
        private boolean initialized;
        private double from;
        private double target;
        private long startedNanos;
        private boolean settled;

        private AnimationState() {}

        double valueAt(double value, long now) {
            if (!Double.isFinite(value)) {
                initialized = false;
                return 0.0D;
            }
            if (!initialized) {
                initialized = true;
                from = target = value;
                startedNanos = now;
                settled = true;
            }
            double current = interpolate(now);
            if (Double.compare(target, value) != 0) {
                from = current;
                target = value;
                startedNanos = now;
                settled = false;
            }
            return current;
        }

        private double interpolate(long now) {
            if (settled) return target;
            if (now - startedNanos >= TRANSITION_NANOS) {
                settled = true;
                return target;
            }
            double progress = Math.clamp((now - startedNanos) / (double)TRANSITION_NANOS,
                0.0D, 1.0D);
            double eased = progress * progress * (3.0D - 2.0D * progress);
            return from * (1.0D - eased) + target * eased;
        }
    }
}
