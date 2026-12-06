package cn.or15.cargoverse.client.preview;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Arrays;
import org.joml.Vector3f;

/** Baked model-space vertices. Light, overlay and the host's world/vehicle pose stay dynamic. */
final class PreviewVertexBuffer implements VertexConsumer {
    private static final int STRIDE = 10;
    private float[] data = new float[STRIDE * 256];
    private int size;
    private int current;
    private boolean sealed;

    @Override public VertexConsumer addVertex(float x, float y, float z) {
        if (sealed) throw new IllegalStateException("Preview mesh is immutable");
        if (size + STRIDE > data.length) data = Arrays.copyOf(data, data.length * 2);
        current = size;
        size += STRIDE;
        data[current] = x; data[current + 1] = y; data[current + 2] = z;
        data[current + 3] = Float.intBitsToFloat(0xFFFFFFFF);
        return this;
    }

    @Override public VertexConsumer setColor(int r, int g, int b, int a) {
        data[current + 3] = Float.intBitsToFloat(a << 24 | r << 16 | g << 8 | b);
        return this;
    }
    @Override public VertexConsumer setUv(float u, float v) { data[current + 4] = u; data[current + 5] = v; return this; }
    @Override public VertexConsumer setNormal(float x, float y, float z) {
        data[current + 6] = x; data[current + 7] = y; data[current + 8] = z; return this;
    }
    @Override public VertexConsumer setUv1(int u, int v) { return this; }
    @Override public VertexConsumer setUv2(int u, int v) {
        data[current + 9] = Float.intBitsToFloat(u | v << 16);
        return this;
    }

    void seal() { sealed = true; }
    long bytes() { return (long) data.length * Float.BYTES; }
    int vertices() { return size / STRIDE; }

    void render(PoseStack.Pose pose, VertexConsumer out, int light, int overlay){render(pose,out,light,overlay,0xFFFFFFFF);}

    void render(PoseStack.Pose pose, VertexConsumer out, int light, int overlay,int tint) {
        if (!sealed) throw new IllegalStateException("Preview mesh is not complete");
        // VertexConsumer's matrix overloads allocate vectors per vertex. Reuse two for this layer.
        Vector3f position = new Vector3f(), normal = new Vector3f();
        for (int i = 0; i < size; i += STRIDE) {
            pose.pose().transformPosition(data[i], data[i + 1], data[i + 2], position);
            pose.transformNormal(data[i + 6], data[i + 7], data[i + 8], normal);
            int baked = Float.floatToRawIntBits(data[i + 9]);
            int combinedLight = Math.max(light & 0xFFFF, baked & 0xFFFF)
                | Math.max(light >>> 16 & 0xFFFF, baked >>> 16 & 0xFFFF) << 16;
            int color=Float.floatToRawIntBits(data[i+3]);
            int mixed=(((color>>>24)&255)*((tint>>>24)&255)/255)<<24|(((color>>>16)&255)*((tint>>>16)&255)/255)<<16
                |(((color>>>8)&255)*((tint>>>8)&255)/255)<<8|(color&255)*(tint&255)/255;
            out.addVertex(position.x, position.y, position.z)
                .setColor(mixed).setUv(data[i + 4], data[i + 5])
                .setOverlay(overlay).setLight(combinedLight)
                .setNormal(normal.x, normal.y, normal.z);
        }
    }
}
