package cn.or15.cargoverse.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public final class AffixDecalMarkerBlock extends StaticDecalBlock {
    public static final int MAX_SLOT = 4;
    public static final IntegerProperty SLOT = IntegerProperty.create("slot", 0, MAX_SLOT);

    public AffixDecalMarkerBlock() {
        registerDefaultState(defaultBlockState().setValue(SLOT, 0));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return simpleCodec(properties -> new AffixDecalMarkerBlock());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SLOT);
    }
}
