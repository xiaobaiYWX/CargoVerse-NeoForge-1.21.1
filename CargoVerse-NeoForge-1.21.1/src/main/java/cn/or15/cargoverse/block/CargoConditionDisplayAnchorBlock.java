package cn.or15.cargoverse.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/** Blank runtime warning slot. Its number is persistent metadata, never the default world artwork. */
public final class CargoConditionDisplayAnchorBlock extends CargoDecalAnchorBlock {
    public CargoConditionDisplayAnchorBlock() {
        registerDefaultState(defaultBlockState().setValue(AffixDecalMarkerBlock.SLOT,0));
    }
    @Override protected MapCodec<? extends Block> codec() {
        return simpleCodec(properties->new CargoConditionDisplayAnchorBlock());
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(AffixDecalMarkerBlock.SLOT);
    }
}
