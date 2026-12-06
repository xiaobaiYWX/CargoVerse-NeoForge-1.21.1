package cn.or15.cargoverse.client.renderer;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class TradePointScreenGlyphClipTest {
    @Test void clipsItalicGlyphAtBothEdgesAndKeepsItsAtlasCoordinates() {
        var captured = new Capture();
        var output = new TradePointScreenGlyphClip(type -> captured, 2, 6);
        var glyph = new BakedGlyph(null, 0.2F, 0.4F, 0.5F, 0.75F, 0, 4, 0, 8);
        glyph.render(true, 0, 0, new Matrix4f().translation(10, 20, 0),
            output.getBuffer(null), 1, 1, 1, 1, 15728880);

        assertEquals(4, captured.points.size());
        assertPoint(captured.points.get(0), 10.5F, 22, 0.2F, 0.5625F);
        assertPoint(captured.points.get(1), 9.5F, 26, 0.2F, 0.6875F);
        assertPoint(captured.points.get(2), 13.5F, 26, 0.4F, 0.6875F);
        assertPoint(captured.points.get(3), 14.5F, 22, 0.4F, 0.5625F);

        glyph.render(false, 0, 8, new Matrix4f(), output.getBuffer(null), 1, 1, 1, 1, 15728880);
        assertEquals(4, captured.points.size());
    }

    private static void assertPoint(Point point, float x, float y, float u, float v) {
        assertEquals(x, point.x(), 0.0001F);
        assertEquals(y, point.y(), 0.0001F);
        assertEquals(u, point.u(), 0.0001F);
        assertEquals(v, point.v(), 0.0001F);
    }

    private record Point(float x, float y, float u, float v) {}

    private static final class Capture implements VertexConsumer {
        private final List<Point> points = new ArrayList<>();
        private float x;
        private float y;

        @Override public VertexConsumer addVertex(float x, float y, float z) {
            this.x = x;
            this.y = y;
            return this;
        }

        @Override public VertexConsumer setUv(float u, float v) {
            points.add(new Point(x, y, u, v));
            return this;
        }

        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    }
}
