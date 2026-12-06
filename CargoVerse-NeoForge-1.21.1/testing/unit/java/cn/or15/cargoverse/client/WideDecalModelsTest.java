package cn.or15.cargoverse.client;

import cn.or15.cargoverse.block.StaticDecalBlock.DecalSize;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WideDecalModelsTest {
    @Test
    void everyFacingKeepsTheTopRightCornerAndExpandsLeftAndDown() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            for (DecalSize size : List.of(DecalSize.ONE, DecalSize.TWO, DecalSize.THREE,
                    DecalSize.WIDE_ONE, DecalSize.WIDE_TWO, DecalSize.WIDE_THREE)) {
                boolean wide = size == DecalSize.WIDE_ONE || size == DecalSize.WIDE_TWO || size == DecalSize.WIDE_THREE;
                int height = switch (size) {
                    case TWO, WIDE_TWO -> 2;
                    case THREE, WIDE_THREE -> 3;
                    default -> 1;
                };
                float sourceWidth = wide ? 3 : height;
                float sourceHeight = wide ? 1 : height;
                int[] vertices = new int[IQuadTransformer.STRIDE * 4];
                for (int i = 0; i < 4; i++) {
                    float horizontal = 0.5F + (i < 2 ? -1 : 1) * sourceWidth / 2;
                    float y = 0.5F + (i % 2 == 0 ? -1 : 1) * sourceHeight / 2;
                    int base = i * IQuadTransformer.STRIDE + IQuadTransformer.POSITION;
                    vertices[base] = Float.floatToRawIntBits(facing.getAxis() == Direction.Axis.Z ? horizontal : 0.9375F);
                    vertices[base + 1] = Float.floatToRawIntBits(y);
                    vertices[base + 2] = Float.floatToRawIntBits(facing.getAxis() == Direction.Axis.X ? horizontal : 0.9375F);
                }
                int[] original = vertices.clone();
                var quad = new BakedQuad(vertices, -1, facing, null, true);
                var source = (BakedModel) Proxy.newProxyInstance(BakedModel.class.getClassLoader(), new Class<?>[]{BakedModel.class},
                    (proxy, method, args) -> {
                        if (method.getName().equals("getQuads")) return List.of(quad);
                        throw new AssertionError(method.getName());
                    });
                var model = new WideDecalModels.AnchoredDecalModel(source, facing, size);
                var first = model.getQuads(null, null, RandomSource.create()).getFirst();
                var second = model.getQuads(null, null, RandomSource.create(), ModelData.EMPTY, null).getFirst();
                assertArrayEquals(first.getVertices(), second.getVertices());
                assertArrayEquals(original, vertices, "Shared source geometry must remain unchanged");
                float min = Float.POSITIVE_INFINITY, max = Float.NEGATIVE_INFINITY;
                float minY = Float.POSITIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY;
                int axis = facing.getAxis() == Direction.Axis.Z ? 0 : 2;
                for (int i = 0; i < 4; i++) {
                    int base = i * IQuadTransformer.STRIDE + IQuadTransformer.POSITION;
                    float h = Float.intBitsToFloat(first.getVertices()[base + axis]);
                    float y = Float.intBitsToFloat(first.getVertices()[base + 1]);
                    min = Math.min(min, h); max = Math.max(max, h);
                    minY = Math.min(minY, y); maxY = Math.max(maxY, y);
                    assertEquals(0.9375F, Float.intBitsToFloat(first.getVertices()[base + 2 - axis]));
                }
                int width = wide ? height * 3 : height;
                boolean positive = facing == Direction.NORTH || facing == Direction.EAST;
                assertEquals(positive ? 0 : 1 - width, min);
                assertEquals(positive ? width : 1, max);
                assertEquals(1 - height, minY);
                assertEquals(1, maxY);
            }
        }
    }
}
