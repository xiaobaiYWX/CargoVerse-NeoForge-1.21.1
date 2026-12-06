package cn.or15.cargoverse.client.renderer;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CargoPdaTextTest {
    @Test
    void glyphsAreClippedBeforeTheHandTransformAndKeepTheirTextureCoordinates() {
        var clip = new CargoPdaText.GlyphClip();
        var output = new Capture();
        var pose = new Matrix4f().translation(10, 20, 0).rotateZ((float) Math.PI / 2).scale(-1, 1, 1);
        clip.begin(type -> output, pose, -1, 1, -1);
        var glyphs = clip.getBuffer(null);
        glyph(glyphs, -2, 2);
        glyph(glyphs, 2, 4);
        clip.end();

        assertEquals(List.of(21.0F, 21.0F, 19.0F, 19.0F), output.y);
        assertEquals(List.of(0.25F, 0.25F, 0.75F, 0.75F), output.u);
    }

    private static void glyph(VertexConsumer vertices, float left, float right) {
        vertices.addVertex(left, 0, 0).setUv(0, 0);
        vertices.addVertex(left, 1, 0).setUv(0, 1);
        vertices.addVertex(right, 1, 0).setUv(1, 1);
        vertices.addVertex(right, 0, 0).setUv(1, 0);
    }

    private static final class Capture implements VertexConsumer {
        private final List<Float> y = new ArrayList<>(), u = new ArrayList<>();
        @Override public VertexConsumer addVertex(float x, float y, float z) { this.y.add(y); return this; }
        @Override public VertexConsumer setUv(float u, float v) { this.u.add(u); return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    }
}
