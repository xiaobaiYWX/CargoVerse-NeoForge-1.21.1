package cn.or15.cargoverse.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

import java.util.Objects;

/** Independent, fixed-size bar assembled from complete filled and empty tile textures. */
public final class SegmentedTextureProgressBar {
    private static final ResourceLocation GREEN = ResourceLocation.fromNamespaceAndPath(
        "cargoverse", "textures/gui/elements/progress_filled.png");
    private static final ResourceLocation GRAY = ResourceLocation.fromNamespaceAndPath(
        "cargoverse", "textures/gui/elements/progress_empty.png");
    private final ResourceLocation filledTexture;
    private final ResourceLocation emptyTexture;
    private final int segmentCount, segmentWidth, segmentHeight, gap, sourceWidth, sourceHeight;

    /** Standard green/gray artwork. Sizes and gap are in GUI pixels, independent of GUI scale. */
    public SegmentedTextureProgressBar(int segmentCount, int segmentWidth, int segmentHeight, int gap) {
        this(GREEN, GRAY, segmentCount, segmentWidth, segmentHeight, gap, 57, 96);
    }

    /** Custom tile pair; both textures share the specified source dimensions. */
    public SegmentedTextureProgressBar(ResourceLocation filledTexture, ResourceLocation emptyTexture,
                                       int segmentCount, int segmentWidth, int segmentHeight, int gap,
                                       int sourceWidth, int sourceHeight) {
        this.filledTexture = Objects.requireNonNull(filledTexture);
        this.emptyTexture = Objects.requireNonNull(emptyTexture);
        if (segmentCount <= 0 || segmentWidth <= 0 || segmentHeight <= 0 || gap < 0
            || sourceWidth <= 0 || sourceHeight <= 0) throw new IllegalArgumentException("Invalid progress bar geometry");
        this.segmentCount = segmentCount;
        this.segmentWidth = segmentWidth;
        this.segmentHeight = segmentHeight;
        this.gap = gap;
        this.sourceWidth = sourceWidth;
        this.sourceHeight = sourceHeight;
    }

    public void render(GuiGraphics graphics, int x, int y, double current, double maximum) {
        renderProgress(graphics, x, y, Double.isFinite(maximum) && maximum > 0 ? current / maximum : 0);
    }

    public void renderProgress(GuiGraphics graphics, int x, int y, double progress) {
        int filled = filledSegments(progress);
        RenderSystem.enableBlend();
        for (int index = 0; index < this.segmentCount; index++) {
            // Empty tiles have their own gray texture, never an alpha-dimmed green tile.
            graphics.blit(index < filled ? this.filledTexture : this.emptyTexture,
                x + index * (this.segmentWidth + this.gap), y, this.segmentWidth, this.segmentHeight,
                0.0F, 0.0F, this.sourceWidth, this.sourceHeight, this.sourceWidth, this.sourceHeight);
        }
    }

    /** Round to the closest complete tile; never partially crop a tile. */
    public int filledSegments(double progress) {
        double clamped = Double.isNaN(progress) ? 0 : Math.max(0, Math.min(1, progress));
        return (int) Math.round(clamped * this.segmentCount);
    }

    public int width() { return this.segmentCount * this.segmentWidth + (this.segmentCount - 1) * this.gap; }
    public int height() { return this.segmentHeight; }
}
