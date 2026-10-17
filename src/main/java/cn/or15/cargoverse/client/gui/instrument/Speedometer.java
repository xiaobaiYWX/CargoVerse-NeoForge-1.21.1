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

/** Render-only half-circle speed gauge. Input is already in the selected unit, not normalized. */
public final class Speedometer {
    public enum Unit {
        METERS_PER_SECOND("mps", 100, 1.0D),
        KILOMETERS_PER_HOUR("kph", 300, 3.6D),
        KNOTS("knots", 200, 3600.0D / 1852.0D);

        private final String id;
        private final int maximum;
        private final double perMeterPerSecond;

        Unit(String id, int maximum, double perMeterPerSecond) {
            this.id = id;
            this.maximum = maximum;
            this.perMeterPerSecond = perMeterPerSecond;
        }

        public int maximum() { return this.maximum; }
        public double fromMetersPerSecond(double value) { return value * this.perMeterPerSecond; }
    }

    public static final int NATIVE_WIDTH = 126;
    public static final int NATIVE_HEIGHT = 121;
    private static final ResourceLocation POINTER = InstrumentTextures.resolve("speedometer", "pointer");
    private static final SplitFlapDisplay DIGITS = new SplitFlapDisplay(3, SplitFlapDisplay.Alignment.RIGHT);
    private static final double CENTER_X = 64.5D;
    private static final double CENTER_Y = 60.5D;
    private static final int POINTER_WIDTH = 9;
    private static final int POINTER_HEIGHT = 46;
    private static final double POINTER_PIVOT_X = 4.5D;
    private static final double POINTER_PIVOT_Y = 41.5D;
    private static final double TEXT_LAYER = 0.0002D;
    private static final double POINTER_LAYER = 0.0006D;
    static final long TRANSITION_NANOS = 250_000_000L;
    private final Unit unit;
    private final ResourceLocation base;
    private final InstrumentInfo info;

    public Speedometer(Unit unit) {
        this.unit = Objects.requireNonNull(unit, "unit");
        this.base = InstrumentTextures.resolve("speedometer", unit.id);
        this.info = InstrumentInfo.localized("vehicle_speedometer_" + unit.id);
    }

    public AnimationState createAnimationState() { return new AnimationState(); }

    /** Converts an up-facing sprite: zero points left, half-range up, full-range right. */
    public double pointerDegrees(double value) {
        return Double.isFinite(value) ? -90.0D + Math.clamp(value, 0.0D, this.unit.maximum) / this.unit.maximum * 180.0D : Double.NaN;
    }

    static String formatValue(double value) {
        if (!Double.isFinite(value)) return "---";
        long integer = Math.round(Math.clamp(value, 0.0D, 999.0D));
        return integer < 10 ? "00" + integer : integer < 100 ? "0" + integer : Long.toString(integer);
    }

    public void render(GuiGraphics graphics, Font font, double value, int x, int y, int width, int height) {
        renderGui(graphics, font, value, DIGITS.stableFrames(formatValue(value)), x, y, width, height);
    }

    public void renderAnimated(GuiGraphics graphics, Font font, double value, int x, int y, int width, int height,
                               AnimationState state) {
        double pointer = Objects.requireNonNull(state, "state").pointerValueAt(value, this.unit, System.nanoTime());
        renderGui(graphics, font, pointer, frames(value, state), x, y, width, height);
    }

    public void render(WorldUiRenderContext context, double value, SurfaceRect bounds, double outward) {
        renderWorld(context, value, DIGITS.stableFrames(formatValue(value)), bounds, outward);
    }

    public void renderAnimated(WorldUiRenderContext context, double value, SurfaceRect bounds, double outward,
                               AnimationState state) {
        double pointer = Objects.requireNonNull(state, "state").pointerValueAt(value, this.unit, System.nanoTime());
        renderWorld(context, pointer, frames(value, state), bounds, outward);
    }

    private static List<SplitFlapDisplay.SlotFrame> frames(double value, AnimationState state) {
        return Double.isFinite(value) ? DIGITS.animatedFrames(formatValue(value), state.digits) : DIGITS.stableFrames("---");
    }

    private void renderGui(GuiGraphics graphics, Font font, double pointer, List<SplitFlapDisplay.SlotFrame> frames,
                           int x, int y, int width, int height) {
        if (width <= 0 || height <= 0) return;
        var layout = InstrumentLayout.fit(x, y, width, height, NATIVE_WIDTH, NATIVE_HEIGHT);
        RenderSystem.enableBlend();
        layout.drawGuiTexture(graphics, this.base, 0, 0, NATIVE_WIDTH, NATIVE_HEIGHT, NATIVE_WIDTH, NATIVE_HEIGHT);
        SplitFlapFrameRenderer.renderGui(graphics, font, frames, CargoUiPalette.ACCENT,
            (index, textWidth, lineHeight, factor) -> glyph(layout, index, textWidth, lineHeight, factor));
        if (Double.isFinite(pointer)) layout.drawGuiTextureRotatedAround(graphics, POINTER,
            CENTER_X - POINTER_PIVOT_X, CENTER_Y - POINTER_PIVOT_Y, POINTER_WIDTH, POINTER_HEIGHT,
            CENTER_X, CENTER_Y, pointerDegrees(pointer), 11.0D);
    }

    private void renderWorld(WorldUiRenderContext context, double pointer, List<SplitFlapDisplay.SlotFrame> frames,
                             SurfaceRect bounds, double outward) {
        var layout = InstrumentLayout.fit(bounds.x(), bounds.y(), bounds.width(), bounds.height(), NATIVE_WIDTH, NATIVE_HEIGHT);
        context.drawTexture(this.base, layout.bounds(0, 0, NATIVE_WIDTH, NATIVE_HEIGHT), outward);
        SplitFlapFrameRenderer.renderWorld(context, frames, CargoUiPalette.ACCENT, outward + TEXT_LAYER,
            (index, textWidth, lineHeight, factor) -> glyph(layout, index, textWidth, lineHeight, factor));
        if (Double.isFinite(pointer)) context.drawTextureRotatedAround(POINTER,
            layout.bounds(CENTER_X - POINTER_PIVOT_X, CENTER_Y - POINTER_PIVOT_Y, POINTER_WIDTH, POINTER_HEIGHT),
            layout.x() + CENTER_X * layout.scale(), layout.y() + CENTER_Y * layout.scale(),
            pointerDegrees(pointer), outward + POINTER_LAYER);
        InstrumentHoverFeedback.render(context, layout.bounds(0, 0, NATIVE_WIDTH, NATIVE_HEIGHT), this.info);
    }

    private static SplitFlapFrameRenderer.Glyph glyph(InstrumentLayout layout, int index, double textWidth,
                                                     double lineHeight, double factor) {
        double safeWidth = Math.max(1, textWidth);
        double horizontal = Math.min(8.0D / safeWidth, 12.0D / lineHeight) * layout.scale();
        double vertical = 12.0D * layout.scale() / lineHeight * factor;
        return new SplitFlapFrameRenderer.Glyph(
            layout.x() + (51.0D + index * 14.0D) * layout.scale() - safeWidth * horizontal * 0.5D,
            layout.y() + 90.5D * layout.scale() - lineHeight * vertical * 0.5D, horizontal, vertical);
    }

    public static final class AnimationState {
        private SplitFlapDisplay.AnimationState digits = DIGITS.createAnimationState();
        private Unit unit;
        private boolean initialized;
        private double from;
        private double target;
        private long started;

        private AnimationState() {}

        double pointerValueAt(double value, Unit unit, long now) {
            if (this.unit != unit) {
                this.unit = unit;
                this.initialized = false;
                this.digits = DIGITS.createAnimationState();
            }
            if (!Double.isFinite(value)) {
                if (this.initialized) this.digits = DIGITS.createAnimationState();
                this.initialized = false;
                return Double.NaN;
            }
            double next = Math.round(Math.clamp(value, 0.0D, unit.maximum));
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
