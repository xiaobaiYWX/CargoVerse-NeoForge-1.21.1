package cn.or15.cargoverse.client.renderer;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;

/** One PDA text field, with horizontal clipping in the plane of the display. */
final class CargoPdaText {
    private static final Matrix4f IDENTITY = new Matrix4f();
    private static final float GAP = 12;
    private static final double PIXELS_PER_MILLISECOND = 0.028;
    private static final long START_DELAY_MILLIS = 450;

    private final GlyphClip clip = new GlyphClip();
    private Font font;
    private Language language;
    private String text;
    private FormattedCharSequence glyphs;
    private int textWidth;
    private long startedAt;

    void restart(long now) {
        startedAt = now;
    }

    void draw(Font font, Matrix4f pose, MultiBufferSource buffers, String value,
              float available, int color, long now) {
        var currentLanguage = Language.getInstance();
        if (this.font != font || language != currentLanguage || !value.equals(text)) {
            this.font = font;
            language = currentLanguage;
            text = value;
            var visual = Component.literal(value).getVisualOrderText();
            // These screens use plain glyphs, so each glyph is an axis-aligned rectangle before posing.
            glyphs = sink -> visual.accept((index, style, codePoint) -> sink.accept(index, Style.EMPTY, codePoint));
            textWidth = font.width(glyphs);
            restart(now);
        }

        float y = -font.lineHeight / 2.0F;
        if (textWidth <= available) {
            drawGlyphs(font, -textWidth / 2.0F, y, color, pose, buffers);
            return;
        }

        float edge = available / 2.0F;
        float period = textWidth + GAP;
        float offset = (float) (Math.max(0, now - startedAt - START_DELAY_MILLIS) * PIXELS_PER_MILLISECOND % period);
        float x = -edge - offset;
        clip.begin(buffers, pose, -edge, edge, color);
        try {
            if (offset < textWidth) drawGlyphs(font, x, y, color, IDENTITY, clip);
            if (x + period < edge) drawGlyphs(font, x + period, y, color, IDENTITY, clip);
        } finally {
            clip.end();
        }
    }

    private void drawGlyphs(Font font, float x, float y, int color, Matrix4f pose, MultiBufferSource buffers) {
        font.drawInBatch(glyphs, x, y, color, false, pose, buffers,
            Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
    }

    /** Vanilla baked glyphs arrive as four vertices in top-left, bottom-left, bottom-right, top-right order. */
    static final class GlyphClip implements MultiBufferSource, VertexConsumer {
        private final float[] x = new float[4], y = new float[4], u = new float[4], v = new float[4];
        private MultiBufferSource buffers;
        private Matrix4f pose;
        private RenderType type;
        private float minX, maxX;
        private int color, index;

        void begin(MultiBufferSource buffers, Matrix4f pose, float minX, float maxX, int color) {
            this.buffers = buffers;
            this.pose = pose;
            this.minX = minX;
            this.maxX = maxX;
            this.color = color;
            index = 0;
        }

        void end() {
            buffers = null;
            pose = null;
            type = null;
        }

        @Override public VertexConsumer getBuffer(RenderType type) {
            this.type = type;
            return this;
        }

        @Override public VertexConsumer addVertex(float x, float y, float z) {
            this.x[index] = x;
            this.y[index] = y;
            return this;
        }

        @Override public VertexConsumer addVertex(Matrix4f identity, float x, float y, float z) {
            return addVertex(x, y, z);
        }

        @Override public VertexConsumer setUv(float u, float v) {
            this.u[index] = u;
            this.v[index++] = v;
            if (index == 4) {
                index = 0;
                emitGlyph();
            }
            return this;
        }

        private void emitGlyph() {
            float left = Math.max(minX, x[0]);
            float right = Math.min(maxX, x[3]);
            if (right <= left) return;
            // Crop the texture along with the vertices, preserving the shape of a partially visible glyph.
            float uvPerPixel = (u[3] - u[0]) / (x[3] - x[0]);
            float leftU = u[0] + (left - x[0]) * uvPerPixel;
            float rightU = u[3] - (x[3] - right) * uvPerPixel;
            var out = buffers.getBuffer(type);
            vertex(out, left, y[0], leftU, v[0]);
            vertex(out, left, y[1], leftU, v[1]);
            vertex(out, right, y[2], rightU, v[2]);
            vertex(out, right, y[3], rightU, v[3]);
        }

        private void vertex(VertexConsumer out, float x, float y, float u, float v) {
            out.addVertex(pose, x, y, 0).setColor(color).setUv(u, v).setLight(LightTexture.FULL_BRIGHT);
        }

        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    }
}
