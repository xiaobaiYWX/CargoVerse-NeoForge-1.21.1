package cn.or15.cargoverse.client;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.block.TradeMapTableBlock;
import cn.or15.cargoverse.registry.ModBlocks;
import com.simibubi.create.foundation.block.connected.AllCTTypes;
import com.simibubi.create.foundation.block.connected.CTModel;
import com.simibubi.create.foundation.block.connected.CTSpriteShiftEntry;
import com.simibubi.create.foundation.block.connected.CTSpriteShifter;
import com.simibubi.create.foundation.block.connected.ConnectedTextureBehaviour;
import java.util.Map;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;

/** Applies Create-style connected textures only to the two broad chart-table faces. */
public final class TradeMapTableConnectedTextures {
    private static final String TEXTURE_ROOT = "block/trade_map_table/";
    private static final CTSpriteShiftEntry NORTH_SHIFT = shift("map_block_north");
    private static final CTSpriteShiftEntry SOUTH_SHIFT = shift("map_block_south");

    private TradeMapTableConnectedTextures() {
    }

    public static void replaceBakedModels(ModelEvent.ModifyBakingResult event) {
        Map<ModelResourceLocation, BakedModel> models = event.getModels();
        ConnectedTextureBehaviour behaviour = new FaceBehaviour();
        ResourceLocation blockId = ModBlocks.TRADE_MAP_TABLE.getId();
        for (BlockState state : ModBlocks.TRADE_MAP_TABLE.get()
            .getStateDefinition().getPossibleStates()) {
            ModelResourceLocation location = BlockModelShaper.stateToModelLocation(blockId, state);
            BakedModel original = models.get(location);
            if (original != null) models.put(location, new CTModel(original, behaviour));
        }
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            TEXTURE_ROOT + name);
    }

    private static CTSpriteShiftEntry shift(String name) {
        return CTSpriteShifter.getCT(AllCTTypes.OMNIDIRECTIONAL,
            texture(name), texture(name + "_connected"));
    }

    private static final class FaceBehaviour extends ConnectedTextureBehaviour.Base {
        @Override
        public CTSpriteShiftEntry getShift(BlockState state, Direction direction,
                                           TextureAtlasSprite sprite) {
            Direction front = state.getValue(TradeMapTableBlock.FACING);
            if (direction == front) return NORTH_SHIFT;
            if (direction == front.getOpposite()) return SOUTH_SHIFT;
            return null;
        }

        @Override
        public boolean connectsTo(BlockState state, BlockState other,
                                  BlockAndTintGetter level, BlockPos pos,
                                  BlockPos otherPos, Direction face) {
            return state.getBlock() == other.getBlock()
                && other.hasProperty(TradeMapTableBlock.FACING)
                && state.getValue(TradeMapTableBlock.FACING)
                    == other.getValue(TradeMapTableBlock.FACING)
                && super.connectsTo(state, other, level, pos, otherPos, face);
        }

        /*
         * The base model is authored on the north face. Rotating that face
         * onto the ceiling or floor reverses both of its texture-plane axes
         * relative to Create's default horizontal-face neighbour lookup.
         */
        @Override
        protected boolean reverseUVsHorizontally(BlockState state, Direction face) {
            return isVerticallyRotatedNorthFace(state, face);
        }

        @Override
        protected boolean reverseUVsVertically(BlockState state, Direction face) {
            return isVerticallyRotatedNorthFace(state, face);
        }

        private static boolean isVerticallyRotatedNorthFace(BlockState state,
                                                             Direction face) {
            Direction front = state.getValue(TradeMapTableBlock.FACING);
            return front.getAxis().isVertical() && face == front;
        }
    }
}
