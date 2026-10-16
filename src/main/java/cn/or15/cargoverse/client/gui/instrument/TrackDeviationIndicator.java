package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.worldui.SurfaceRect;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.Objects;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * Input: horizontal course relative to the bow, in degrees, clockwise/right positive.
 * Zero is forward, +/-90 is sideways, 180 is astern. Nonfinite falls back to zero so the
 * pointer always remains visible. The host derives the angle and supplies zero when stationary.
 * Rendering uses whole degrees, with nonzero sub-degree deviations preserved as +/-1 degree.
 */
public final class TrackDeviationIndicator {
    public static final int NATIVE_WIDTH = 128;
    public static final int NATIVE_HEIGHT = 122;
    private static final ResourceLocation DIAL = InstrumentTextures.resolve("track_deviation_indicator", "track_deviation_indicator");
    private static final ResourceLocation POINTER = InstrumentTextures.resolve("track_deviation_indicator", "pointer");
    private static final ResourceLocation VEHICLE = InstrumentTextures.resolve("track_deviation_indicator", "vehicle");
    private static final double CENTER_X = TrackDeviationIndicatorGeometry.CENTER_X;
    private static final double CENTER_Y = TrackDeviationIndicatorGeometry.CENTER_Y;
    private static final int POINTER_WIDTH = 15;
    private static final int POINTER_HEIGHT = 51;
    private static final double POINTER_PIVOT_X = 7.5D;
    private static final double POINTER_PIVOT_Y = 43.5D;
    private static final int VEHICLE_WIDTH = 21;
    private static final int VEHICLE_HEIGHT = 34;
    private static final int WHITE = 0xFFFFFFFF;
    private static final double FILL_LAYER = 0.0001D;
    private static final double POINTER_LAYER = 0.0002D;
    private static final double VEHICLE_LAYER = 0.0004D;
    private final InstrumentInfo info;

    public TrackDeviationIndicator() {
        this(InstrumentInfo.localized("track_deviation_indicator"));
    }

    public TrackDeviationIndicator(InstrumentInfo info) {
        this.info = Objects.requireNonNull(info, "info");
    }

    public void render(GuiGraphics graphics, double deviationDegrees,
                       int x, int y, int width, int height) {
        Objects.requireNonNull(graphics, "graphics");
        if (width <= 0 || height <= 0) return;
        int angle = TrackDeviationIndicatorGeometry.angle(deviationDegrees);
        InstrumentLayout layout = InstrumentLayout.fit(x, y, width, height, NATIVE_WIDTH, NATIVE_HEIGHT);
        RenderSystem.enableBlend();
        layout.drawGuiTexture(graphics, DIAL, 0, 0, NATIVE_WIDTH, NATIVE_HEIGHT, NATIVE_WIDTH, NATIVE_HEIGHT);
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 1);
        for (var span : TrackDeviationIndicatorGeometry.spans(angle)) {
            SurfaceRect bounds = layout.bounds(span.x(), span.y(), span.width(), 1);
            graphics.fill((int) Math.round(bounds.x()), (int) Math.round(bounds.y()),
                (int) Math.round(bounds.right()), (int) Math.round(bounds.bottom()), WHITE);
        }
        // Filled GUI rectangles are buffered; submit them before the immediate texture draws.
        graphics.flush();
        graphics.pose().popPose();
        layout.drawGuiTextureRotatedAround(graphics, POINTER,
            CENTER_X - POINTER_PIVOT_X, CENTER_Y - POINTER_PIVOT_Y, POINTER_WIDTH, POINTER_HEIGHT,
            CENTER_X, CENTER_Y, angle, 2.0D);
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 3);
        layout.drawGuiTexture(graphics, VEHICLE, CENTER_X - VEHICLE_WIDTH * 0.5D,
            CENTER_Y - VEHICLE_HEIGHT * 0.5D, VEHICLE_WIDTH, VEHICLE_HEIGHT, VEHICLE_WIDTH, VEHICLE_HEIGHT);
        graphics.pose().popPose();
    }

    public void render(WorldUiRenderContext context, double deviationDegrees,
                       SurfaceRect bounds, double outward) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(bounds, "bounds");
        int angle = TrackDeviationIndicatorGeometry.angle(deviationDegrees);
        InstrumentLayout layout = InstrumentLayout.fit(bounds.x(), bounds.y(), bounds.width(), bounds.height(),
            NATIVE_WIDTH, NATIVE_HEIGHT);
        context.drawTexture(DIAL, layout.bounds(0, 0, NATIVE_WIDTH, NATIVE_HEIGHT), outward);
        for (var span : TrackDeviationIndicatorGeometry.spans(angle)) {
            context.fillColor(layout.bounds(span.x(), span.y(), span.width(), 1), outward + FILL_LAYER, WHITE);
        }
        context.drawTextureRotatedAround(POINTER, layout.bounds(
            CENTER_X - POINTER_PIVOT_X, CENTER_Y - POINTER_PIVOT_Y, POINTER_WIDTH, POINTER_HEIGHT),
            layout.x() + CENTER_X * layout.scale(), layout.y() + CENTER_Y * layout.scale(),
            angle, outward + POINTER_LAYER);
        // The bow marker never follows the velocity arrow and must cover its central pivot.
        context.drawTexture(VEHICLE, layout.bounds(CENTER_X - VEHICLE_WIDTH * 0.5D,
            CENTER_Y - VEHICLE_HEIGHT * 0.5D, VEHICLE_WIDTH, VEHICLE_HEIGHT), outward + VEHICLE_LAYER);
        InstrumentHoverFeedback.render(context, layout.bounds(0, 0, NATIVE_WIDTH, NATIVE_HEIGHT), this.info);
    }
}
