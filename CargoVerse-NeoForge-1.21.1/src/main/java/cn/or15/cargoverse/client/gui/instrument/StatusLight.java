package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.client.gui.CargoUiPalette;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.worldui.SurfaceRect;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.Objects;

/** A left-aligned four-state indicator light with an optional label on its right. */
public final class StatusLight {
    public static final int LIGHT_WIDTH = 8;
    public static final int LIGHT_HEIGHT = 9;
    public static final int LABEL_GAP = 2;

    private static final double LIGHT_LAYER_OFFSET = 0.0002D;
    private static final double TEXT_LAYER_OFFSET = 0.0003D;

    private final int textColor;
    private final InstrumentInfo info;

    public StatusLight() {
        this(CargoUiPalette.DEFAULT_TEXT,
            InstrumentInfo.localized("status_light"));
    }

    public StatusLight(int textColor) {
        this(textColor, InstrumentInfo.localized("status_light"));
    }

    public StatusLight(InstrumentInfo info) {
        this(CargoUiPalette.DEFAULT_TEXT, info);
    }

    public StatusLight(int textColor, InstrumentInfo info) {
        this.textColor = textColor;
        this.info = Objects.requireNonNull(info, "info");
    }

    public void render(GuiGraphics graphics, Font font, State state,
                       int x, int y, int width, int height) {
        render(graphics, font, Component.empty(), state,
            x, y, width, height);
    }

    public void render(GuiGraphics graphics, Font font, Component label, State state,
                       int x, int y, int width, int height) {
        renderAtTime(graphics, font, label, state,
            x, y, width, height, System.nanoTime());
    }

    void renderAtTime(GuiGraphics graphics, Font font, Component label, State state,
                      int x, int y, int width, int height, long nowNanos) {
        Objects.requireNonNull(graphics, "graphics");
        Objects.requireNonNull(font, "font");
        Objects.requireNonNull(label, "label");
        Objects.requireNonNull(state, "state");
        if (width <= 0 || height <= 0) return;
        double labelWidth = font.width(label);
        InstrumentLayout layout = fit(x, y, width, height, labelWidth);
        RenderSystem.enableBlend();
        drawGuiLabel(graphics, font, label, layout, labelWidth);
        layout.drawGuiTexture(graphics, state.texture(),
            0, 0, LIGHT_WIDTH, LIGHT_HEIGHT,
            LIGHT_WIDTH, LIGHT_HEIGHT, lightTint(state, nowNanos));
    }

    public void render(WorldUiRenderContext context, State state,
                       SurfaceRect bounds, double outward) {
        render(context, Component.empty(), state, bounds, outward);
    }

    public void render(WorldUiRenderContext context, Component label, State state,
                       SurfaceRect bounds, double outward) {
        renderAtTime(context, label, state, bounds, outward, System.nanoTime());
    }

    void renderAtTime(WorldUiRenderContext context, Component label, State state,
                      SurfaceRect bounds, double outward, long nowNanos) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(label, "label");
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(bounds, "bounds");
        double labelWidth = context.textWidth(label, 1.0D);
        InstrumentLayout layout = fit(bounds.x(), bounds.y(),
            bounds.width(), bounds.height(), labelWidth);
        drawWorldLabel(context, label, layout, labelWidth,
            outward + TEXT_LAYER_OFFSET);
        SurfaceRect lightBounds = layout.bounds(
            0, 0, LIGHT_WIDTH, LIGHT_HEIGHT);
        int tint = lightTint(state, nowNanos);
        if (state == State.OFF) {
            context.drawTexture(state.texture(), lightBounds,
                outward + LIGHT_LAYER_OFFSET, tint);
        } else {
            context.drawEmissiveTexture(state.texture(), lightBounds,
                outward + LIGHT_LAYER_OFFSET, tint);
        }
        InstrumentHoverFeedback.render(context,
            layout.bounds(0, 0, nativeWidth(labelWidth), LIGHT_HEIGHT), this.info);
    }

    static int lightTint(State state, long nowNanos) {
        Objects.requireNonNull(state, "state");
        return state == State.OFF
            ? 0xFFFFFFFF : InstrumentFlicker.color(0xFFFFFFFF, nowNanos);
    }

    static double nativeWidth(double labelWidth) {
        return LIGHT_WIDTH + (labelWidth > 0.0D ? labelWidth + LABEL_GAP : 0.0D);
    }

    private void drawGuiLabel(GuiGraphics graphics, Font font, Component label,
                              InstrumentLayout layout, double labelWidth) {
        if (labelWidth <= 0.0D) return;
        double y = centeredTextY(layout, font.lineHeight);
        graphics.pose().pushPose();
        graphics.pose().translate(labelX(layout), y, 10.0D);
        graphics.pose().scale((float) layout.scale(),
            (float) layout.scale(), 1.0F);
        graphics.drawString(font, label, 0, 0, this.textColor, false);
        graphics.pose().popPose();
    }

    private void drawWorldLabel(WorldUiRenderContext context, Component label,
                                InstrumentLayout layout, double labelWidth,
                                double outward) {
        if (labelWidth <= 0.0D) return;
        context.drawText(label, labelX(layout),
            centeredTextY(layout, context.textHeight(1.0D)),
            layout.scale(), outward, this.textColor);
    }

    private static double centeredTextY(InstrumentLayout layout,
                                        double lineHeight) {
        return layout.y() + (LIGHT_HEIGHT - lineHeight) * layout.scale() * 0.5D;
    }

    private static double labelX(InstrumentLayout layout) {
        return layout.x() + (LIGHT_WIDTH + LABEL_GAP) * layout.scale();
    }

    private static InstrumentLayout fit(double x, double y,
                                        double width, double height,
                                        double labelWidth) {
        return InstrumentLayout.fitLeft(x, y, width, height,
            nativeWidth(labelWidth), LIGHT_HEIGHT);
    }

    private static ResourceLocation texture(String name) {
        return InstrumentTextures.resolve("status_light", name);
    }

    public enum State {
        OFF("off"),
        GREEN("green"),
        YELLOW("yellow"),
        RED("red");

        private final ResourceLocation texture;

        State(String textureName) {
            this.texture = StatusLight.texture(textureName);
        }

        ResourceLocation texture() {
            return this.texture;
        }
    }
}
