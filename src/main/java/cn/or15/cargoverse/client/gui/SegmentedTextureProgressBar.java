package cn.or15.cargoverse.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * Reusable texture-backed segmented progress bar.
 *
 * <p>The component owns all progress clamping, segment calculation and render
 * state restoration. It is intentionally independent from screens and game
 * data so the same visual can be rendered anywhere with either a ratio or a
 * current/maximum value pair.</p>
 */
public final class SegmentedTextureProgressBar {
    private final ResourceLocation texture;
    private final int segmentCount;
    private final int segmentWidth;
    private final int segmentHeight;
    private final int segmentStep;
    private final int sourceWidth;
    private final int sourceHeight;
    private final float emptyAlpha;

    public SegmentedTextureProgressBar(ResourceLocation texture,
                                       int segmentCount,
                                       int segmentWidth,
                                       int segmentHeight,
                                       int segmentStep,
                                       int sourceWidth,
                                       int sourceHeight,
                                       float emptyAlpha) {
        this.texture = texture;
        this.segmentCount = Math.max(1, segmentCount);
        this.segmentWidth = Math.max(1, segmentWidth);
        this.segmentHeight = Math.max(1, segmentHeight);
        this.segmentStep = Math.max(1, segmentStep);
        this.sourceWidth = Math.max(1, sourceWidth);
        this.sourceHeight = Math.max(1, sourceHeight);
        this.emptyAlpha = Math.max(0.0F, Math.min(1.0F, emptyAlpha));
    }

    public void render(GuiGraphics graphics, int x, int y, double current, double maximum) {
        renderProgress(graphics, x, y, maximum <= 0.0D ? 0.0D : current / maximum);
    }

    public void renderProgress(GuiGraphics graphics, int x, int y, double progress) {
        double clamped = Math.max(0.0D, Math.min(1.0D, progress));
        int filled = (int) Math.round(clamped * this.segmentCount);
        RenderSystem.enableBlend();
        try {
            for (int i = 0; i < this.segmentCount; i++) {
                float alpha = i < filled ? 1.0F : this.emptyAlpha;
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, alpha);
                graphics.blit(
                    this.texture,
                    x + i * this.segmentStep,
                    y,
                    this.segmentWidth,
                    this.segmentHeight,
                    0.0F,
                    0.0F,
                    this.sourceWidth,
                    this.sourceHeight,
                    this.sourceWidth,
                    this.sourceHeight
                );
            }
        } finally {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    public int width() {
        return (this.segmentCount - 1) * this.segmentStep + this.segmentWidth;
    }

    public int height() {
        return this.segmentHeight;
    }
}
