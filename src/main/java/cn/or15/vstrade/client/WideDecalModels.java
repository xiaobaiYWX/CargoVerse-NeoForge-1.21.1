package cn.or15.vstrade.client;

import cn.or15.vstrade.block.StaticDecalBlock;
import cn.or15.vstrade.registry.ModBlocks;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import net.neoforged.neoforge.client.model.data.ModelData;

import java.util.List;
import java.util.Map;

public final class WideDecalModels {
    private WideDecalModels() {}

    public static void replaceBakedModels(ModelEvent.ModifyBakingResult event) {
        Map<ModelResourceLocation, BakedModel> models = event.getModels();
        for (String id : ModBlocks.MANUFACTURER_LETTER_DECAL_TYPES) {
            Block block = ModBlocks.DECALS.get(id).get();
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                if (state.getValue(StaticDecalBlock.SIZE) != StaticDecalBlock.DecalSize.WIDE_TWO) continue;
                ModelResourceLocation location = BlockModelShaper.stateToModelLocation(ModBlocks.DECALS.get(id).getId(), state);
                BakedModel original = models.get(location);
                if (original != null) models.put(location, new ScaledWideModel(original, state.getValue(StaticDecalBlock.FACING)));
            }
        }
    }

    private static final class ScaledWideModel extends BakedModelWrapper<BakedModel> {
        private final Direction facing;

        private ScaledWideModel(BakedModel original, Direction facing) {
            super(original);
            this.facing = facing;
        }

        @Override
        public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
            return scale(originalModel.getQuads(state, side, random));
        }

        @Override
        public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType renderType) {
            return scale(originalModel.getQuads(state, side, random, data, renderType));
        }

        private List<BakedQuad> scale(List<BakedQuad> source) {
            return source.stream().map(this::scale).toList();
        }

        private BakedQuad scale(BakedQuad source) {
            return ((IQuadTransformer) quad -> {
                int[] vertices = quad.getVertices();
                for (int vertex = 0; vertex < 4; vertex++) {
                    int base = vertex * IQuadTransformer.STRIDE + IQuadTransformer.POSITION;
                    float x = Float.intBitsToFloat(vertices[base]);
                    float y = Float.intBitsToFloat(vertices[base + 1]);
                    float z = Float.intBitsToFloat(vertices[base + 2]);
                    y = 0.5F + (y - 0.5F) * 2.0F;
                    if (facing.getAxis() == Direction.Axis.Z) x = 0.5F + (x - 0.5F) * 2.0F;
                    else z = 0.5F + (z - 0.5F) * 2.0F;
                    vertices[base] = Float.floatToRawIntBits(x);
                    vertices[base + 1] = Float.floatToRawIntBits(y);
                    vertices[base + 2] = Float.floatToRawIntBits(z);
                }
            }).process(source);
        }
    }
}
