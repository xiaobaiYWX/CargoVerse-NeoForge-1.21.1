package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.client.gui.CargoUiPalette;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.worldui.SurfaceRect;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.Locale;
import java.util.Objects;

/** Compact continuous percentage bar with a subtly flickering fixed readout. */
public final class CompactPercentageBar {
    public static final int NATIVE_WIDTH = 128;
    public static final int NATIVE_HEIGHT = 36;
    public static final int SEGMENT_COUNT = 10;

    private static final ResourceLocation BACKGROUND = texture("background");
    private static final ResourceLocation PROGRESS_BAR = texture("progress_bar");
    private static final int SEGMENT_WIDTH = 7;
    private static final int SEGMENT_HEIGHT = 16;
    private static final int BAR_X = 18;
    private static final int BAR_Y = 10;
    private static final int DIGIT_SLOT_X = 92;
    private static final int DIGIT_SLOT_Y = 11;
    private static final int DIGIT_SLOT_WIDTH = 8;
    private static final int DIGIT_SLOT_HEIGHT = 16;
    private static final int DIGIT_SLOT_GAP = 3;
    private static final double DIGIT_TEXT_WIDTH = 6.0D;
    private static final double DIGIT_TEXT_HEIGHT = 14.0D;
    private static final double PROGRESS_LAYER_OFFSET = 0.0002D;
    private static final double TEXT_LAYER_OFFSET = 0.0004D;

    private final int readoutColor;
    private final InstrumentInfo info;

    public CompactPercentageBar() {
        this(CargoUiPalette.INSTRUMENT_READOUT,
            InstrumentInfo.localized("compact_percentage_bar"));
    }

    public CompactPercentageBar(int readoutColor) {
        this(readoutColor, InstrumentInfo.localized("compact_percentage_bar"));
    }

    public CompactPercentageBar(InstrumentInfo info) {
        this(CargoUiPalette.INSTRUMENT_READOUT, info);
    }

    public CompactPercentageBar(int readoutColor, InstrumentInfo info) {
        this.readoutColor = readoutColor;
        this.info = Objects.requireNonNull(info, "info");
    }

    public void render(GuiGraphics graphics, Font font, double normalizedValue,
                       int x, int y, int width, int height) {
        renderAtTime(graphics, font, normalizedValue, x, y, width, height,
            System.nanoTime());
    }

    void renderAtTime(GuiGraphics graphics, Font font, double normalizedValue,
                      int x, int y, int width, int height, long nowNanos) {
        Objects.requireNonNull(graphics, "graphics");
        Objects.requireNonNull(font, "font");
        if (width <= 0 || height <= 0) return;
        double normalized = normalize(normalizedValue);
        InstrumentLayout layout = fit(x, y, width, height);
        RenderSystem.enableBlend();
        layout.drawGuiTexture(graphics, BACKGROUND,
            0, 0, NATIVE_WIDTH, NATIVE_HEIGHT, NATIVE_WIDTH, NATIVE_HEIGHT);
        int litSegments = filledSegments(normalized);
        for (int index = 0; index < litSegments; index++) {
            layout.drawGuiTexture(graphics, PROGRESS_BAR,
                BAR_X + index * SEGMENT_WIDTH, BAR_Y,
                SEGMENT_WIDTH, SEGMENT_HEIGHT,
                SEGMENT_WIDTH, SEGMENT_HEIGHT);
        }
        drawGuiReadout(graphics, font, readoutPercentage(normalized), layout,
            flickerColor(this.readoutColor, nowNanos));
    }

    public void render(WorldUiRenderContext context, double normalizedValue,
                       SurfaceRect bounds, double outward) {
        renderAtTime(context, normalizedValue, bounds, outward, System.nanoTime());
    }

    void renderAtTime(WorldUiRenderContext context, double normalizedValue,
                      SurfaceRect bounds, double outward, long nowNanos) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(bounds, "bounds");
        double normalized = normalize(normalizedValue);
        InstrumentLayout layout = fit(bounds.x(), bounds.y(),
            bounds.width(), bounds.height());
        context.drawTexture(BACKGROUND,
            layout.bounds(0, 0, NATIVE_WIDTH, NATIVE_HEIGHT), outward);
        int litSegments = filledSegments(normalized);
        for (int index = 0; index < litSegments; index++) {
            context.drawTexture(PROGRESS_BAR,
                layout.bounds(BAR_X + index * SEGMENT_WIDTH, BAR_Y,
                    SEGMENT_WIDTH, SEGMENT_HEIGHT),
                outward + PROGRESS_LAYER_OFFSET);
        }
        drawWorldReadout(context, readoutPercentage(normalized), layout,
            outward + TEXT_LAYER_OFFSET,
            flickerColor(this.readoutColor, nowNanos));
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

    static int readoutPercentage(double normalizedValue) {
        return Math.min(99, percentage(normalizedValue));
    }

    static int flickerColor(int color, long nowNanos) {
        return InstrumentFlicker.color(color, nowNanos);
    }

    private static void drawGuiReadout(GuiGraphics graphics, Font font,
                                       int percentage, InstrumentLayout layout,
                                       int color) {
        String digits = formatReadout(percentage);
        for (int index = 0; index < digits.length(); index++) {
            Component text = Component.literal(digits.substring(index, index + 1));
            DigitPlacement placement = digitPlacement(layout, index,
                font.width(text), font.lineHeight);
            graphics.pose().pushPose();
            graphics.pose().translate(placement.x(), placement.y(), 10.0D);
            graphics.pose().scale((float) placement.horizontalScale(),
                (float) placement.verticalScale(), 1.0F);
            graphics.drawString(font, text, 0, 0, color, false);
            graphics.pose().popPose();
        }
    }

    private static void drawWorldReadout(WorldUiRenderContext context,
                                         int percentage, InstrumentLayout layout,
                                         double outward, int color) {
        String digits = formatReadout(percentage);
        for (int index = 0; index < digits.length(); index++) {
            Component text = Component.literal(digits.substring(index, index + 1));
            DigitPlacement placement = digitPlacement(layout, index,
                context.textWidth(text, 1.0D), context.textHeight(1.0D));
            context.drawEmissiveText(text, placement.x(), placement.y(),
                placement.horizontalScale(), placement.verticalScale(),
                outward, color);
        }
    }

    private static DigitPlacement digitPlacement(InstrumentLayout layout,
                                                 int index, double textWidth,
                                                 double lineHeight) {
        double horizontalScale = DIGIT_TEXT_WIDTH * layout.scale()
            / Math.max(1.0D, textWidth);
        double verticalScale = DIGIT_TEXT_HEIGHT * layout.scale()
            / Math.max(1.0D, lineHeight);
        double centerX = layout.x() + (DIGIT_SLOT_X
            + index * (DIGIT_SLOT_WIDTH + DIGIT_SLOT_GAP)
            + DIGIT_SLOT_WIDTH * 0.5D) * layout.scale();
        double centerY = layout.y() + (DIGIT_SLOT_Y
            + DIGIT_SLOT_HEIGHT * 0.5D) * layout.scale();
        return new DigitPlacement(
            centerX - textWidth * horizontalScale * 0.5D,
            centerY - lineHeight * verticalScale * 0.5D,
            horizontalScale, verticalScale);
    }

    private static String formatReadout(int percentage) {
        return String.format(Locale.ROOT, "%02d", percentage);
    }

    private static InstrumentLayout fit(double x, double y,
                                        double width, double height) {
        return InstrumentLayout.fit(x, y, width, height,
            NATIVE_WIDTH, NATIVE_HEIGHT);
    }

    private static ResourceLocation texture(String name) {
        return InstrumentTextures.resolve("compact_percentage_bar", name);
    }

    private record DigitPlacement(double x, double y,
                                  double horizontalScale,
                                  double verticalScale) {
    }
}
