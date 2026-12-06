package cn.or15.cargoverse.client.renderer;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** Clips font quads in text-local space before their world transform. */
final class TradePointScreenGlyphClip implements MultiBufferSource, VertexConsumer {
    private final MultiBufferSource buffers;
    private final float minY;
    private final float maxY;
    private final float[] x = new float[4];
    private final float[] y = new float[4];
    private final float[] z = new float[4];
    private final float[] u = new float[4];
    private final float[] v = new float[4];
    private Matrix4f matrix;
    private VertexConsumer target;
    private int index;
    private int color;

    TradePointScreenGlyphClip(MultiBufferSource buffers, float minY, float maxY) {
        this.buffers = buffers;
        this.minY = minY;
        this.maxY = maxY;
    }

    @Override public VertexConsumer getBuffer(RenderType type) {
        target = buffers.getBuffer(type);
        return this;
    }

    @Override public VertexConsumer addVertex(Matrix4f pose, float x, float y, float z) {
        matrix = pose;
        return addVertex(x, y, z);
    }

    @Override public VertexConsumer addVertex(float x, float y, float z) {
        this.x[index] = x;
        this.y[index] = y;
        this.z[index] = z;
        return this;
    }

    @Override public VertexConsumer setColor(int red, int green, int blue, int alpha) {
        color = alpha << 24 | red << 16 | green << 8 | blue;
        return this;
    }

    @Override public VertexConsumer setUv(float u, float v) {
        this.u[index] = u;
        this.v[index] = v;
        return this;
    }

    @Override public VertexConsumer setUv2(int lightU, int lightV) {
        // Font completes each vertex by writing its light coordinates.
        if (++index == 4) {
            drawQuad(lightU, lightV);
            index = 0;
        }
        return this;
    }

    private void drawQuad(int lightU, int lightV) {
        if (Math.min(y[0], y[2]) >= maxY || Math.max(y[0], y[2]) <= minY) return;
        for (int i = 0; i < 4; i++) {
            float clippedY = Math.clamp(y[i], minY, maxY);
            if (clippedY == y[i]) {
                target.addVertex(matrix, x[i], y[i], z[i]).setColor(color).setUv(u[i], v[i]).setUv2(lightU, lightV);
                continue;
            }
            // Glyphs and font effects wind from different edges. Follow the edge that changes Y.
            int opposite = y[0] == y[1] ? 3 - i : i ^ 1;
            float t = (clippedY - y[i]) / (y[opposite] - y[i]);
            target.addVertex(matrix, Mth.lerp(t, x[i], x[opposite]), clippedY, z[i]).setColor(color)
                .setUv(Mth.lerp(t, u[i], u[opposite]), Mth.lerp(t, v[i], v[opposite])).setUv2(lightU, lightV);
        }
    }

    @Override public VertexConsumer setUv1(int u, int v) { return this; }
    @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
}
