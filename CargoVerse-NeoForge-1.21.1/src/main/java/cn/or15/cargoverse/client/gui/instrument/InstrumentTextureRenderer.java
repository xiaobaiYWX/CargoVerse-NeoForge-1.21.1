package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.worldui.SurfaceRect;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

import java.util.Objects;

/** Shared aspect fitting, clipping and tinted texture drawing for instruments. */
final class InstrumentTextureRenderer {
    private InstrumentTextureRenderer() {
    }

    static SurfaceRect fitAspect(SurfaceRect viewport,
                                 int textureWidth, int textureHeight) {
        Objects.requireNonNull(viewport, "viewport");
        if (textureWidth <= 0 || textureHeight <= 0) {
            throw new IllegalArgumentException("Icon texture size must be positive");
        }
        double scale = Math.min(viewport.width() / textureWidth,
            viewport.height() / textureHeight);
        // Keep the fitted result inside the viewport even when multiplication rounds up.
        double width = Math.min(viewport.width(), textureWidth * scale);
        double height = Math.min(viewport.height(), textureHeight * scale);
        return new SurfaceRect(
            viewport.x() + (viewport.width() - width) * 0.5D,
            viewport.y() + (viewport.height() - height) * 0.5D,
            width, height);
    }

    static void drawGuiFragment(GuiGraphics graphics,
                                ResourceLocation texture,
                                int textureWidth, int textureHeight,
                                SurfaceRect fullBounds, SurfaceRect clip,
                                int tint) {
        drawGuiFragment(graphics, texture, textureWidth, textureHeight,
            fullBounds, clip, 0.0D, 0.0D, tint);
    }

    static void drawGuiFragment(GuiGraphics graphics,
                                ResourceLocation texture,
                                int textureWidth, int textureHeight,
                                SurfaceRect fullBounds, SurfaceRect clip,
                                double offsetX, double offsetY,
                                int tint) {
        Objects.requireNonNull(graphics, "graphics");
        Objects.requireNonNull(texture, "texture");
        InstrumentTextureFragment fragment =
            InstrumentTextureFragment.clipTranslated(fullBounds, clip,
                offsetX, offsetY);
        if (fragment == null) return;
        drawGuiFragment(graphics,texture,textureWidth,textureHeight,fragment,tint);
    }

    static void drawGuiIconFragment(GuiGraphics graphics,IconMonitor.Icon icon,
                                   SurfaceRect fullBounds,SurfaceRect clip,int tint) {
        var fragment=InstrumentTextureFragment.clip(fullBounds,clip);
        if(fragment!=null) drawGuiFragment(graphics,icon.texture(),icon.textureWidth(),icon.textureHeight(),
            fragment.within(icon.u(),icon.v(),icon.width(),icon.height(),icon.textureWidth(),icon.textureHeight()),tint);
    }

    private static void drawGuiFragment(GuiGraphics graphics,ResourceLocation texture,
                                       int textureWidth,int textureHeight,InstrumentTextureFragment fragment,int tint) {
        SurfaceRect bounds = fragment.bounds();
        int sourceLeft = fragment.sourceLeft(textureWidth);
        int sourceTop = fragment.sourceTop(textureHeight);
        int sourceRight = fragment.sourceRight(textureWidth);
        int sourceBottom = fragment.sourceBottom(textureHeight);
        int left = (int) Math.round(bounds.x());
        int top = (int) Math.round(bounds.y());
        int right = (int) Math.round(bounds.right());
        int bottom = (int) Math.round(bounds.bottom());
        if (right <= left || bottom <= top
            || sourceRight <= sourceLeft || sourceBottom <= sourceTop) return;
        InstrumentShaderColor.apply(tint);
        try {
            graphics.blit(texture, left, top, right - left, bottom - top,
                sourceLeft, sourceTop, sourceRight - sourceLeft,
                sourceBottom - sourceTop, textureWidth, textureHeight);
        } finally {
            InstrumentShaderColor.reset();
        }
    }

    static void drawWorldFragment(WorldUiRenderContext context,
                                  ResourceLocation texture,
                                  SurfaceRect fullBounds, SurfaceRect clip,
                                  double outward, int tint,
                                  boolean emissive) {
        drawWorldFragment(context, texture, fullBounds, clip,
            0.0D, 0.0D, outward, tint, emissive);
    }

    static void drawWorldFragment(WorldUiRenderContext context,
                                  ResourceLocation texture,
                                  SurfaceRect fullBounds, SurfaceRect clip,
                                  double offsetX, double offsetY,
                                  double outward, int tint,
                                  boolean emissive) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(texture, "texture");
        InstrumentTextureFragment fragment =
            InstrumentTextureFragment.clipTranslated(fullBounds, clip,
                offsetX, offsetY);
        if (fragment == null) return;
        drawWorldFragment(context,texture,fragment,outward,tint,emissive);
    }

    static void drawWorldIconFragment(WorldUiRenderContext context,IconMonitor.Icon icon,
                                     SurfaceRect fullBounds,SurfaceRect clip,double outward,int tint) {
        var fragment=InstrumentTextureFragment.clip(fullBounds,clip);
        if(fragment!=null) drawWorldFragment(context,icon.texture(),
            fragment.within(icon.u(),icon.v(),icon.width(),icon.height(),icon.textureWidth(),icon.textureHeight()),
            outward,tint,true);
    }

    private static void drawWorldFragment(WorldUiRenderContext context,ResourceLocation texture,
                                         InstrumentTextureFragment fragment,double outward,int tint,boolean emissive) {
        if (emissive) {
            context.drawEmissiveTextureRegion(texture, fragment.bounds(), outward, tint,
                fragment.u0(), fragment.v0(), fragment.u1(), fragment.v1());
        } else {
            context.drawTextureRegion(texture, fragment.bounds(), outward, tint,
                fragment.u0(), fragment.v0(), fragment.u1(), fragment.v1());
        }
    }
}
