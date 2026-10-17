package cn.or15.cargoverse.client.preview;

import cn.or15.cargoverse.client.worldui.WorldUiPerformanceEvaluation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

/** Isolates cached vertex transformation from model lookup, BufferBuilder and GPU upload. */
public final class PreviewPerformanceScenarios {
    private PreviewPerformanceScenarios() {}

    public static void run() {
        for (int vertices : new int[] {4096, 65_536, 262_144}) {
            var mesh = new PreviewVertexBuffer();
            for (int i = 0; i < vertices; i++) mesh.addVertex(i % 64, i % 32, i % 16)
                .setColor(0xFFDDCCAA).setUv(.25f, .75f).setNormal(0, 1, 0).setUv2(0, 0);
            mesh.seal();
            var pose = new PoseStack();
            pose.translate(2, 3, 4);
            pose.scale(.5f, .75f, .25f);
            var output = new CountingConsumer();
            var row = WorldUiPerformanceEvaluation.measure("preview/cached-vertex-transform", vertices, () -> {
                output.checksum = 0;
                mesh.render(pose.last(), output, 0xF000F0, 0);
                return output.checksum;
            });
            row.put("meshCapacityBytes", mesh.bytes());
            row.put("quadCount", vertices / 4);
        }
    }

    private static final class CountingConsumer implements VertexConsumer {
        long checksum;
        @Override public VertexConsumer addVertex(float x, float y, float z) { checksum += Float.floatToRawIntBits(x + y + z); return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { checksum += r + g + b + a; return this; }
        @Override public VertexConsumer setUv(float u, float v) { checksum += Float.floatToRawIntBits(u + v); return this; }
        @Override public VertexConsumer setUv1(int u, int v) { checksum += u + v; return this; }
        @Override public VertexConsumer setUv2(int u, int v) { checksum += u + v; return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { checksum += Float.floatToRawIntBits(x + y + z); return this; }
    }
}
