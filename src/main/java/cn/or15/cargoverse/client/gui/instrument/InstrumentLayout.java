package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.worldui.SurfaceRect;
import com.mojang.math.Axis;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** Shared aspect-fit and texture placement for composable instruments. */
record InstrumentLayout(double x, double y, double scale) {
    static InstrumentLayout fit(double x, double y, double width, double height,
                                double nativeWidth, double nativeHeight) {
        return fit(x, y, width, height, nativeWidth, nativeHeight, true);
    }

    static InstrumentLayout fitLeft(double x, double y, double width, double height,
                                    double nativeWidth, double nativeHeight) {
        return fit(x, y, width, height, nativeWidth, nativeHeight, false);
    }

    private static InstrumentLayout fit(double x, double y, double width, double height,
                                        double nativeWidth, double nativeHeight,
                                        boolean centerHorizontally) {
        if (nativeWidth <= 0.0D || nativeHeight <= 0.0D) {
            throw new IllegalArgumentException("Native instrument size must be positive");
        }
        double scale = Math.max(0.0D,
            Math.min(width / nativeWidth, height / nativeHeight));
        double drawWidth = nativeWidth * scale;
        double drawHeight = nativeHeight * scale;
        // A fitted dimension can exceed its container by an ULP after multiplication.
        // Padding cannot be negative; do not round the scale or valid fractional origins.
        double horizontalPadding = Math.max(0.0D, width - drawWidth) * 0.5D;
        double verticalPadding = Math.max(0.0D, height - drawHeight) * 0.5D;
        return new InstrumentLayout(centerHorizontally
            ? x + horizontalPadding : x,
            y + verticalPadding, scale);
    }

    SurfaceRect bounds(double nativeX, double nativeY,
                       double nativeWidth, double nativeHeight) {
        return new SurfaceRect(this.x + nativeX * this.scale,
            this.y + nativeY * this.scale,
            nativeWidth * this.scale, nativeHeight * this.scale);
    }

    /** Rotates an authored texture around a native-canvas pivot without leaking pose or tint. */
    void drawGuiTextureRotatedAround(GuiGraphics graphics, ResourceLocation texture,
                                     double nativeX, double nativeY, int width, int height,
                                     double pivotX, double pivotY, double degrees, double layer) {
        if (this.scale <= 0.0D) return;
        graphics.pose().pushPose();
        InstrumentShaderColor.reset();
        try {
            graphics.pose().translate(this.x + pivotX * this.scale, this.y + pivotY * this.scale, layer);
            graphics.pose().mulPose(Axis.ZP.rotationDegrees((float) degrees));
            graphics.pose().scale((float) this.scale, (float) this.scale, 1.0F);
            graphics.pose().translate(nativeX - pivotX, nativeY - pivotY, 0.0D);
            graphics.blit(texture, 0, 0, width, height, 0.0F, 0.0F, width, height, width, height);
        } finally {
            graphics.pose().popPose();
            InstrumentShaderColor.reset();
        }
    }

    void drawGuiTexture(GuiGraphics graphics, ResourceLocation texture,
                        double nativeX, double nativeY,
                        double nativeWidth, double nativeHeight,
                        int textureWidth, int textureHeight) {
        drawGuiTexture(graphics, texture, nativeX, nativeY,
            nativeWidth, nativeHeight, textureWidth, textureHeight, 0xFFFFFFFF);
    }

    void drawGuiTexture(GuiGraphics graphics, ResourceLocation texture,
                        double nativeX, double nativeY,
                        double nativeWidth, double nativeHeight,
                        int textureWidth, int textureHeight, int argb) {
        SurfaceRect bounds = bounds(nativeX, nativeY, nativeWidth, nativeHeight);
        int left = (int) Math.round(bounds.x());
        int right = (int) Math.round(bounds.right());
        int top = (int) Math.round(bounds.y());
        int bottom = (int) Math.round(bounds.bottom());
        if (right <= left || bottom <= top) return;
        InstrumentShaderColor.apply(argb);
        try {
            graphics.blit(texture, left, top, right - left, bottom - top,
                0.0F, 0.0F, textureWidth, textureHeight,
                textureWidth, textureHeight);
        } finally {
            InstrumentShaderColor.reset();
        }
    }
}
