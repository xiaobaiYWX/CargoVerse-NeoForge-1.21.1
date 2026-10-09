package cn.or15.cargoverse.block;

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** Common authoring behavior for downward-resolved foundation markers. */
public abstract class FoundationMarkerBlock extends Block {
    public static final DirectionProperty FACING = DirectionProperty.create(
        "facing", Direction.Plane.VERTICAL);

    protected FoundationMarkerBlock(MapColor mapColor) {
        super(Properties.of()
            .mapColor(mapColor)
            .strength(1.0F, 3.0F)
            .sound(SoundType.METAL)
            .noLootTable()
            .pushReaction(PushReaction.BLOCK));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.DOWN));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction clicked = context.getClickedFace();
        Direction facing = clicked.getAxis().isVertical() ? clicked : Direction.DOWN;
        return defaultBlockState().setValue(FACING, facing);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }
}
