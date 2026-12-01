package cn.or15.cargoverse.client.worldui;

import cn.or15.cargoverse.client.gui.CargoUiPalette;
import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.SurfaceRect;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.Objects;

/**
 * Canvas-oriented drawing primitives backed by world-space quads and text.
 * The caller supplies the render origin used by its block-entity renderer.
 */
public final class WorldUiRenderContext {
    private static final ResourceLocation WHITE_TEXTURE =
        ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private final PoseStack poseStack;
    private final MultiBufferSource buffers;
    private final Font font;
    private final SurfaceAnchor anchor;
    private final WorldUiSurfaceGeometry geometry;
    private final Vec3 localOrigin;
    private final WorldUiVisibility visibility;
    private final int packedLight;
    private final int packedOverlay;

    public WorldUiRenderContext(PoseStack poseStack, MultiBufferSource buffers,
                                Font font, SurfaceAnchor anchor,
                                Vec3 renderOrigin, int packedLight,
                                int packedOverlay) {
        this(poseStack, buffers, font, anchor, renderOrigin, packedLight, packedOverlay,
            WorldUiVisibility.capture(anchor, renderOrigin, poseStack));
    }

    WorldUiRenderContext(PoseStack poseStack, MultiBufferSource buffers, Font font, SurfaceAnchor anchor,
                          Vec3 renderOrigin, int packedLight, int packedOverlay, WorldUiVisibility visibility) {
        this.poseStack = Objects.requireNonNull(poseStack, "poseStack");
        this.buffers = Objects.requireNonNull(buffers, "buffers");
        this.font = Objects.requireNonNull(font, "font");
        this.anchor = Objects.requireNonNull(anchor, "anchor");
        this.geometry = WorldUiSurfaceGeometry.of(anchor);
        this.localOrigin = geometry.origin.subtract(Objects.requireNonNull(renderOrigin, "renderOrigin"));
        this.packedLight = packedLight;
        this.packedOverlay = packedOverlay;
        this.visibility = Objects.requireNonNull(visibility, "visibility");
    }

    public boolean visible() { return visibility.visible(); }
    public boolean interactionsVisible() {
        return visible() && Math.max(canvasWidth() * visibility.pixelsPerCanvasX(),
            canvasHeight() * visibility.pixelsPerCanvasY()) >= 4.0;
    }

    public String surfaceId() {
        return this.anchor.surfaceId();
    }

    public int canvasWidth() {
        return this.anchor.canvasWidth();
    }

    public int canvasHeight() {
        return this.anchor.canvasHeight();
    }

    public SurfaceAnchor anchor() {
        return this.anchor;
    }

    public SurfaceRect canvasBounds() {
        return this.geometry.bounds;
    }

    public void fillCanvas(double outward, int argb) {
        fillColor(canvasBounds(), outward, argb);
    }

    /** Preclipped opaque polygon (including degenerate triangle quads), in canvas coordinates. */
    public void fillOpaqueQuad(double ax, double ay, double bx, double by, double cx, double cy,
                                double dx, double dy, double outward, int argb) {
        if (!visible() || argb >>> 24 == 0) return;
        var consumer = textureConsumer(WHITE_TEXTURE, false);
        vertex(consumer, ax, ay, outward, 0, 0, argb);
        vertex(consumer, bx, by, outward, 0, 1, argb);
        vertex(consumer, cx, cy, outward, 1, 1, argb);
        vertex(consumer, dx, dy, outward, 1, 0, argb);
    }

    /** Fills a clipped canvas rectangle without relying on an authored texture. */
    public void fillColor(SurfaceRect rawBounds, double outward, int argb) {
        Objects.requireNonNull(rawBounds, "rawBounds");
        if (!visibility.texture(rawBounds, argb)) return;
        double x0 = Math.max(0.0D, rawBounds.x());
        double y0 = Math.max(0.0D, rawBounds.y());
        double x1 = Math.min(this.anchor.canvasWidth(), rawBounds.right());
        double y1 = Math.min(this.anchor.canvasHeight(), rawBounds.bottom());
        if (x1 <= x0 || y1 <= y0) return;
        VertexConsumer consumer = textureConsumer(WHITE_TEXTURE, argb >>> 24 != 255);
        vertex(consumer, x0, y0, outward, 0.0F, 0.0F, argb);
        vertex(consumer, x0, y1, outward, 0.0F, 1.0F, argb);
        vertex(consumer, x1, y1, outward, 1.0F, 1.0F, argb);
        vertex(consumer, x1, y0, outward, 1.0F, 0.0F, argb);
    }

    public void drawTexture(ResourceLocation texture, SurfaceRect rawBounds,
                            double outward) {
        drawTexture(texture, rawBounds, outward, 0xFFFFFFFF);
    }

    public void drawTexture(ResourceLocation texture, SurfaceRect rawBounds,
                            double outward, int argb) {
        drawTextureRotated(texture, rawBounds, outward, argb, 0);
    }

    /** Draws a texture at full light while leaving the rest of the surface environment-lit. */
    public void drawEmissiveTexture(ResourceLocation texture, SurfaceRect rawBounds,
                                    double outward, int argb) {
        drawTextureRegion(texture, rawBounds, outward, argb,
            0.0F, 0.0F, 1.0F, 1.0F, LightTexture.FULL_BRIGHT);
    }

    /** Draws a tinted sub-region of a texture using normalized UV coordinates. */
    public void drawTextureRegion(ResourceLocation texture, SurfaceRect rawBounds,
                                  double outward, int argb,
                                  float u0, float v0, float u1, float v1) {
        drawTextureRegion(texture, rawBounds, outward, argb,
            u0, v0, u1, v1, this.packedLight);
    }

    /** Draws a full-light sub-region for explicitly luminous instrument content. */
    public void drawEmissiveTextureRegion(ResourceLocation texture,
                                          SurfaceRect rawBounds,
                                          double outward, int argb,
                                          float u0, float v0,
                                          float u1, float v1) {
        drawTextureRegion(texture, rawBounds, outward, argb,
            u0, v0, u1, v1, LightTexture.FULL_BRIGHT);
    }

    private void drawTextureRegion(ResourceLocation texture, SurfaceRect rawBounds,
                                   double outward, int argb,
                                   float u0, float v0, float u1, float v1,
                                   int light) {
        Objects.requireNonNull(texture, "texture");
        Objects.requireNonNull(rawBounds, "rawBounds");
        requireFinite("u0", u0);
        requireFinite("v0", v0);
        requireFinite("u1", u1);
        requireFinite("v1", v1);
        if (!visibility.texture(rawBounds, argb)) return;
        double x0 = Math.max(0.0D, rawBounds.x());
        double y0 = Math.max(0.0D, rawBounds.y());
        double x1 = Math.min(this.anchor.canvasWidth(), rawBounds.right());
        double y1 = Math.min(this.anchor.canvasHeight(), rawBounds.bottom());
        if (x1 <= x0 || y1 <= y0) return;
        float localX0 = (float) ((x0 - rawBounds.x()) / rawBounds.width());
        float localY0 = (float) ((y0 - rawBounds.y()) / rawBounds.height());
        float localX1 = (float) ((x1 - rawBounds.x()) / rawBounds.width());
        float localY1 = (float) ((y1 - rawBounds.y()) / rawBounds.height());
        float clippedU0 = lerp(u0, u1, localX0);
        float clippedV0 = lerp(v0, v1, localY0);
        float clippedU1 = lerp(u0, u1, localX1);
        float clippedV1 = lerp(v0, v1, localY1);
        VertexConsumer consumer = textureConsumer(texture, false);
        vertex(consumer, x0, y0, outward, clippedU0, clippedV0, argb, light);
        vertex(consumer, x0, y1, outward, clippedU0, clippedV1, argb, light);
        vertex(consumer, x1, y1, outward, clippedU1, clippedV1, argb, light);
        vertex(consumer, x1, y0, outward, clippedU1, clippedV0, argb, light);
    }

    /** Draws a texture rotated clockwise in 90-degree steps. */
    public void drawTextureRotated(ResourceLocation texture, SurfaceRect rawBounds,
                                   double outward, int argb, int quarterTurns) {
        Objects.requireNonNull(texture, "texture");
        Objects.requireNonNull(rawBounds, "rawBounds");
        if (!visibility.texture(rawBounds, argb)) return;
        double x0 = Math.max(0.0D, rawBounds.x());
        double y0 = Math.max(0.0D, rawBounds.y());
        double x1 = Math.min(this.anchor.canvasWidth(), rawBounds.right());
        double y1 = Math.min(this.anchor.canvasHeight(), rawBounds.bottom());
        if (x1 <= x0 || y1 <= y0) return;
        float localX0 = (float) ((x0 - rawBounds.x()) / rawBounds.width());
        float localY0 = (float) ((y0 - rawBounds.y()) / rawBounds.height());
        float localX1 = (float) ((x1 - rawBounds.x()) / rawBounds.width());
        float localY1 = (float) ((y1 - rawBounds.y()) / rawBounds.height());
        int turns = Math.floorMod(quarterTurns, 4);
        VertexConsumer consumer = textureConsumer(texture, false);
        vertex(consumer, x0, y0, outward,
            rotatedU(localX0, localY0, turns), rotatedV(localX0, localY0, turns), argb);
        vertex(consumer, x0, y1, outward,
            rotatedU(localX0, localY1, turns), rotatedV(localX0, localY1, turns), argb);
        vertex(consumer, x1, y1, outward,
            rotatedU(localX1, localY1, turns), rotatedV(localX1, localY1, turns), argb);
        vertex(consumer, x1, y0, outward,
            rotatedU(localX1, localY0, turns), rotatedV(localX1, localY0, turns), argb);
    }

    /** Draws a texture quad rotated clockwise around a logical canvas point. */
    public void drawTextureRotatedAround(ResourceLocation texture, SurfaceRect bounds,
                                         double pivotX, double pivotY,
                                         double clockwiseDegrees, double outward) {
        drawTextureRotatedAround(texture, bounds, pivotX, pivotY,
            clockwiseDegrees, outward, 0xFFFFFFFF);
    }

    /** Draws a tinted texture quad rotated clockwise around a logical canvas point. */
    public void drawTextureRotatedAround(ResourceLocation texture, SurfaceRect bounds,
                                         double pivotX, double pivotY,
                                         double clockwiseDegrees, double outward,
                                         int argb) {
        Objects.requireNonNull(texture, "texture");
        Objects.requireNonNull(bounds, "bounds");
        requireFinite("pivotX", pivotX);
        requireFinite("pivotY", pivotY);
        requireFinite("clockwiseDegrees", clockwiseDegrees);
        if (!visibility.texture(bounds, argb)) return;
        double radians = Math.toRadians(clockwiseDegrees);
        double cosine = Math.cos(radians);
        double sine = Math.sin(radians);
        VertexConsumer consumer = textureConsumer(texture, false);
        rotatedVertex(consumer, bounds.x(), bounds.y(), pivotX, pivotY,
            cosine, sine, outward, 0.0F, 0.0F, argb);
        rotatedVertex(consumer, bounds.x(), bounds.bottom(), pivotX, pivotY,
            cosine, sine, outward, 0.0F, 1.0F, argb);
        rotatedVertex(consumer, bounds.right(), bounds.bottom(), pivotX, pivotY,
            cosine, sine, outward, 1.0F, 1.0F, argb);
        rotatedVertex(consumer, bounds.right(), bounds.y(), pivotX, pivotY,
            cosine, sine, outward, 1.0F, 0.0F, argb);
    }

    /** Draws Minecraft font text using logical canvas pixels as its unit. */
    public void drawText(Component text, double canvasX, double canvasY,
                         double outward) {
        drawText(text, canvasX, canvasY, 1.0D, outward,
            CargoUiPalette.DEFAULT_TEXT);
    }

    /** Draws Minecraft font text using the shared default color. */
    public void drawText(Component text, double canvasX, double canvasY,
                         double textScale, double outward) {
        drawText(text, canvasX, canvasY, textScale, outward,
            CargoUiPalette.DEFAULT_TEXT);
    }

    /** Draws Minecraft font text using logical canvas pixels as its unit. */
    public void drawText(Component text, double canvasX, double canvasY,
                         double outward, int argb) {
        drawText(text, canvasX, canvasY, 1.0D, outward, argb);
    }

    /** Draws text with a multiplier expressed in logical canvas pixels. */
    public void drawText(Component text, double canvasX, double canvasY,
                         double textScale, double outward, int argb) {
        drawText(text, canvasX, canvasY, textScale, textScale, outward, argb);
    }

    /**
     * Draws text with independent horizontal and vertical multipliers. Instruments can use this
     * to reproduce narrow mechanical glyphs without supplying a second font implementation.
     */
    public void drawText(Component text, double canvasX, double canvasY,
                         double horizontalScale, double verticalScale,
                         double outward, int argb) {
        drawText(text, canvasX, canvasY, horizontalScale, verticalScale,
            outward, argb, this.packedLight);
    }

    /** Draws explicitly luminous text without forcing the complete surface to full light. */
    public void drawEmissiveText(Component text, double canvasX, double canvasY,
                                 double horizontalScale, double verticalScale,
                                 double outward, int argb) {
        drawText(text, canvasX, canvasY, horizontalScale, verticalScale,
            outward, argb, LightTexture.FULL_BRIGHT);
    }

    private void drawText(Component text, double canvasX, double canvasY,
                          double horizontalScale, double verticalScale,
                          double outward, int argb, int light) {
        Objects.requireNonNull(text, "text");
        requirePositiveScale("horizontalScale", horizontalScale);
        requirePositiveScale("verticalScale", verticalScale);
        if (!visibility.text(this.font.lineHeight, verticalScale, argb)) return;
        drawText(WorldUiTextCache.prepare(this.font, text), canvasX, canvasY,
            horizontalScale, verticalScale, outward, argb, light);
    }

    public WorldUiTextCache.Layout literalText(String value) {
        return WorldUiTextCache.prepare(this.font, value);
    }

    public WorldUiTextCache.Layout fitLiteralText(String value, double available) {
        return WorldUiTextCache.fitLiteral(this.font, value, available);
    }

    public WorldUiTextCache.TextBlock fitWrappedText(String value, Style style, SurfaceRect bounds,
                                                     float preferredScale, float minimumScale) {
        return WorldUiTextCache.fitWrapped(this.font, value, style, (int) bounds.width(), (int) bounds.height(),
            preferredScale, minimumScale);
    }

    public void drawText(WorldUiTextCache.Layout text, double canvasX, double canvasY,
                         double horizontalScale, double verticalScale, double outward, int argb) {
        drawText(text, canvasX, canvasY, horizontalScale, verticalScale, outward, argb, this.packedLight);
    }

    private void drawText(WorldUiTextCache.Layout text, double canvasX, double canvasY,
                          double horizontalScale, double verticalScale, double outward, int argb, int light) {
        requirePositiveScale("horizontalScale", horizontalScale);
        requirePositiveScale("verticalScale", verticalScale);
        if (!visibility.text(this.font.lineHeight, verticalScale, argb)) return;
        this.poseStack.pushPose();
        this.poseStack.translate(geometry.x(localOrigin, canvasX, canvasY, outward),
            geometry.y(localOrigin, canvasX, canvasY, outward), geometry.z(localOrigin, canvasX, canvasY, outward));
        this.poseStack.mulPose(geometry.textBasis);
        this.poseStack.scale(
            (float) (geometry.pixelWidth * horizontalScale),
            (float) (geometry.pixelHeight * verticalScale),
            1.0F);
        this.font.drawInBatch(text.sequence(), 0.0F, 0.0F, argb, false,
            this.poseStack.last().pose(), this.buffers,
            Font.DisplayMode.POLYGON_OFFSET, 0, light);
        this.poseStack.popPose();
    }

    /** Returns the logical canvas width occupied by text at the supplied scale. */
    public double textWidth(Component text, double textScale) {
        Objects.requireNonNull(text, "text");
        requirePositiveScale("textScale", textScale);
        return WorldUiTextCache.prepare(this.font, text).width() * textScale;
    }

    /** Returns the logical canvas height occupied by a font line at the supplied scale. */
    public double textHeight(double textScale) {
        requirePositiveScale("textScale", textScale);
        return this.font.lineHeight * textScale;
    }

    /** Renders a real item model centered inside a world-UI canvas rectangle. */
    public void drawItem(ItemStack stack, SurfaceRect bounds, double outward,
                         int light) {
        Objects.requireNonNull(stack, "stack");
        Objects.requireNonNull(bounds, "bounds");
        if (!visibility.item(bounds)) return;
        if (stack.isEmpty()) return;
        Vec3 center = localPoint(bounds.x() + bounds.width() * 0.5D,
            bounds.y() + bounds.height() * 0.5D, outward);
        double width = this.anchor.worldWidth() / this.anchor.canvasWidth()
            * bounds.width();
        double height = this.anchor.worldHeight() / this.anchor.canvasHeight()
            * bounds.height();
        float scale = (float)(Math.min(width, height) * 0.78D);
        this.poseStack.pushPose();
        this.poseStack.translate(center.x, center.y, center.z);
        this.poseStack.mulPose(geometry.itemBasis);
        this.poseStack.scale(scale, scale, scale);
        Minecraft.getInstance().getItemRenderer().renderStatic(stack,
            ItemDisplayContext.GUI, light, this.packedOverlay, this.poseStack,
            this.buffers, Minecraft.getInstance().level,
            this.anchor.controllerPos().hashCode());
        this.poseStack.popPose();
    }

    /** Draws horizontally centered text without exposing the client font to renderers. */
    public void drawCenteredText(Component text, double centerX, double canvasY,
                                 double textScale, double outward, int argb) {
        Objects.requireNonNull(text, "text");
        requirePositiveScale("textScale", textScale);
        if (!visibility.text(this.font.lineHeight, textScale, argb)) return;
        drawText(text, centerX - textWidth(text, textScale) / 2.0D,
            canvasY, textScale, outward, argb);
    }

    public Vec3 localPoint(double canvasX, double canvasY, double outward) {
        return geometry.point(localOrigin, canvasX, canvasY, outward);
    }

    /** Sprite wrapping remaps existing normalized UVs, including clipped/rotated texture fragments. */
    private VertexConsumer textureConsumer(ResourceLocation texture, boolean translucent) {
        var sprite = WorldUiTextureAtlas.sprite(texture);
        var location = sprite == null ? texture : sprite.atlasLocation();
        var type = translucent ? RenderType.entityTranslucent(location) : RenderType.entityCutoutNoCull(location);
        var consumer = this.buffers.getBuffer(type);
        return sprite == null ? consumer : sprite.wrap(consumer);
    }

    private void vertex(VertexConsumer consumer, double canvasX, double canvasY,
                        double outward, float u, float v, int argb) {
        vertex(consumer, canvasX, canvasY, outward, u, v, argb, this.packedLight);
    }

    private void vertex(VertexConsumer consumer, double canvasX, double canvasY,
                        double outward, float u, float v, int argb, int light) {
        PoseStack.Pose pose = this.poseStack.last();
        int alpha = argb >>> 24 & 0xFF;
        int red = argb >>> 16 & 0xFF;
        int green = argb >>> 8 & 0xFF;
        int blue = argb & 0xFF;
        consumer.addVertex(pose.pose(), (float) geometry.x(localOrigin, canvasX, canvasY, outward),
                (float) geometry.y(localOrigin, canvasX, canvasY, outward),
                (float) geometry.z(localOrigin, canvasX, canvasY, outward))
            .setColor(red, green, blue, alpha)
            .setUv(u, v)
            .setOverlay(this.packedOverlay)
            .setLight(light)
            .setNormal(pose, (float) this.anchor.normal().x,
                (float) this.anchor.normal().y, (float) this.anchor.normal().z);
    }

    private void rotatedVertex(VertexConsumer consumer, double canvasX, double canvasY,
                               double pivotX, double pivotY,
                               double cosine, double sine, double outward,
                               float u, float v, int argb) {
        double deltaX = canvasX - pivotX;
        double deltaY = canvasY - pivotY;
        vertex(consumer,
            pivotX + deltaX * cosine - deltaY * sine,
            pivotY + deltaX * sine + deltaY * cosine,
            outward, u, v, argb);
    }

    private static void requirePositiveScale(String name, double value) {
        if (!Double.isFinite(value) || value <= 0.0D) {
            throw new IllegalArgumentException(name + " must be finite and positive");
        }
    }

    private static void requireFinite(String name, double value) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException(name + " must be finite");
        }
    }

    private static float rotatedU(float x, float y, int quarterTurns) {
        return switch (quarterTurns) {
            case 1 -> y;
            case 2 -> 1.0F - x;
            case 3 -> 1.0F - y;
            default -> x;
        };
    }

    private static float rotatedV(float x, float y, int quarterTurns) {
        return switch (quarterTurns) {
            case 1 -> 1.0F - x;
            case 2 -> 1.0F - y;
            case 3 -> x;
            default -> y;
        };
    }

    private static float lerp(float start, float end, float progress) {
        return start + (end - start) * progress;
    }
}
