package cn.or15.cargoverse.client;

import cn.or15.cargoverse.block.StaticDecalBlock;
import cn.or15.cargoverse.registry.ModBlocks;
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
        for (String id : ModBlocks.DECALS.keySet()) {
            Block block = ModBlocks.DECALS.get(id).get();
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                StaticDecalBlock.DecalSize size = state.getValue(StaticDecalBlock.SIZE);
                if (size == StaticDecalBlock.DecalSize.ONE) continue;
                ModelResourceLocation location = BlockModelShaper.stateToModelLocation(ModBlocks.DECALS.get(id).getId(), state);
                BakedModel original = models.get(location);
                if (original != null) models.put(location, new AnchoredDecalModel(original, state.getValue(StaticDecalBlock.FACING), size));
            }
        }
        for(var holder:List.of(ModBlocks.CARGO_CLASS_DECAL_MARKER,ModBlocks.AFFIX_DECAL_MARKER)) {
        Block marker = holder.get();
        for (BlockState state : marker.getStateDefinition().getPossibleStates()) {
            StaticDecalBlock.DecalSize size = state.getValue(StaticDecalBlock.SIZE);
            if (size != StaticDecalBlock.DecalSize.TWO && size != StaticDecalBlock.DecalSize.THREE) continue;
            ModelResourceLocation location = BlockModelShaper.stateToModelLocation(holder.getId(), state);
            BakedModel original = models.get(location);
            if (original != null) models.put(location, new AnchoredDecalModel(original, state.getValue(StaticDecalBlock.FACING), size));
        }
        }
    }

    private static final class AnchoredDecalModel extends BakedModelWrapper<BakedModel> {
        private final Direction facing;
        private final StaticDecalBlock.DecalSize size;

        private AnchoredDecalModel(BakedModel original, Direction facing, StaticDecalBlock.DecalSize size) {
            super(original);
            this.facing = facing;
            this.size = size;
        }

        @Override
        public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
            return scale(originalModel.getQuads(state, side, random, ModelData.EMPTY, null));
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
                    float horizontal = facing.getAxis() == Direction.Axis.Z ? x : z;
                    switch (size) {
                        case TWO -> { horizontal += 0.5F; y -= 0.5F; }
                        case THREE -> { horizontal += 1.0F; y -= 1.0F; }
                        case WIDE_ONE -> horizontal += 1.0F;
                        case WIDE_TWO -> {
                            horizontal = (horizontal + 1.0F) * 2.0F;
                            y = 1.0F + (y - 1.0F) * 2.0F;
                        }
                        default -> { }
                    }
                    if (facing.getAxis() == Direction.Axis.Z) x = horizontal;
                    else z = horizontal;
                    vertices[base] = Float.floatToRawIntBits(x);
                    vertices[base + 1] = Float.floatToRawIntBits(y);
                    vertices[base + 2] = Float.floatToRawIntBits(z);
                }
            }).process(source);
        }
    }
}
