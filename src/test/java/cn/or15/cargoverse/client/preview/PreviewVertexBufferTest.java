package cn.or15.cargoverse.client.preview;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PreviewVertexBufferTest {
    @Test
    void bakedEmissiveLightIsPreservedAcrossHostLightingAndNormalsFollowNonUniformTransforms() {
        var vertices = new PreviewVertexBuffer();
        vertices.addVertex(1, 2, 3).setColor(0xFFFFFFFF).setUv(0, 0).setNormal(1, 0, 0).setUv2(240, 32);
        vertices.seal();
        var poses = new PoseStack();
        poses.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(90));
        poses.scale(2, 3, 4);
        var output = new Capture();
        vertices.render(poses.last(), output, 0xD000E0, 0);
        assertEquals(0xD000F0, output.light);
        assertEquals(0f, output.nx, 1e-6); assertEquals(1f, output.ny, 1e-6);
        assertEquals(-6f, output.x, 1e-5); assertEquals(2f, output.y, 1e-5);
    }

    @Test
    void combinedVerticesKeepTheirColorsUvsNormalsButUseTheCurrentPoseAndLight() {
        var vertices = new PreviewVertexBuffer();
        for (int i = 0; i < 1024; i++) vertices.addVertex(i, 2, 3).setColor(0xFFAABBCC).setUv(0.25f, 0.75f).setNormal(0, 1, 0);
        vertices.seal();
        assertEquals(1024, vertices.vertices());
        assertThrows(IllegalStateException.class, () -> vertices.addVertex(0, 0, 0));
        var pose = new PoseStack();
        pose.translate(10, 20, 30);
        var output = new Capture();
        vertices.render(pose.last(), output, 0xE000D0, 123);
        assertEquals(1024, output.count);
        assertEquals(1033f, output.x);
        assertEquals(22f, output.y);
        assertEquals(33f, output.z);
        assertEquals(0xFFAABBCC, output.color);
        assertEquals(0.25f, output.u); assertEquals(0.75f, output.v);
        assertEquals(0f, output.nx); assertEquals(1f, output.ny); assertEquals(0f, output.nz);
        assertEquals(0xE000D0, output.light); assertEquals(123, output.overlay);
        vertices.render(new PoseStack().last(), output, 0xF000F0, 0);
        assertEquals(1023f, output.x);
        assertEquals(0xF000F0, output.light); assertEquals(0, output.overlay);
    }


    @Test void hologramTintChangesSubmissionWithoutMutatingSharedMesh() {
        var mesh=new PreviewVertexBuffer();mesh.addVertex(0,0,0).setColor(0xFFFFFFFF).setUv(0,0).setNormal(0,1,0);mesh.seal();
        var out=new Capture();mesh.render(new PoseStack().last(),out,0,0,0x6655DDEE);assertEquals(0x6655DDEE,out.color);
        mesh.render(new PoseStack().last(),out,0,0);assertEquals(0xFFFFFFFF,out.color);
    }
    private static final class Capture implements VertexConsumer {
        float x, y, z, u, v, nx, ny, nz;
        int count, color, light, overlay;
        @Override public VertexConsumer addVertex(float x, float y, float z) { this.x=x; this.y=y; this.z=z; count++; return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { color=a<<24|r<<16|g<<8|b; return this; }
        @Override public VertexConsumer setUv(float u, float v) { this.u=u; this.v=v; return this; }
        @Override public VertexConsumer setUv1(int u, int v) { overlay=u|(v<<16); return this; }
        @Override public VertexConsumer setUv2(int u, int v) { light=u|(v<<16); return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { nx=x; ny=y; nz=z; return this; }
    }
}
