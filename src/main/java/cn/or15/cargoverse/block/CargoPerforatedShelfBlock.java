package cn.or15.cargoverse.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;

/** A wall-oriented horizontal shelf which connects only to other horizontal shelves. */
public final class CargoPerforatedShelfBlock extends Block implements SimpleWaterloggedBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    public static final BooleanProperty EAST = BlockStateProperties.EAST;
    public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    public static final BooleanProperty WEST = BlockStateProperties.WEST;
    public static final BooleanProperty UP = BlockStateProperties.UP;
    public static final BooleanProperty DOWN = BlockStateProperties.DOWN;
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    private static final Map<Direction, BooleanProperty> CONNECTION_BY_DIRECTION = Map.of(
        Direction.NORTH, NORTH,
        Direction.EAST, EAST,
        Direction.SOUTH, SOUTH,
        Direction.WEST, WEST,
        Direction.UP, UP,
        Direction.DOWN, DOWN
    );
    private static final MapCodec<CargoPerforatedShelfBlock> CODEC = simpleCodec(CargoPerforatedShelfBlock::new);
    public CargoPerforatedShelfBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
            .setValue(FACING, Direction.NORTH)
            .setValue(NORTH, false)
            .setValue(EAST, false)
            .setValue(SOUTH, false)
            .setValue(WEST, false)
            .setValue(UP, false)
            .setValue(DOWN, false)
            .setValue(WATERLOGGED, false));
    }

    @Override
    protected MapCodec<? extends CargoPerforatedShelfBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        BlockGetter level = context.getLevel();
        BlockState state = defaultBlockState()
            .setValue(FACING, context.getHorizontalDirection().getClockWise())
            .setValue(WATERLOGGED, level.getFluidState(pos).getType() == Fluids.WATER);

        for (Direction direction : Direction.values()) {
            BlockPos neighbourPos = pos.relative(direction);
            state = state.setValue(CONNECTION_BY_DIRECTION.get(direction),
                connectsTo(state, level.getBlockState(neighbourPos), level, neighbourPos, direction));
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbourState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (state.getValue(WATERLOGGED)) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        return state.setValue(CONNECTION_BY_DIRECTION.get(direction),
            connectsTo(state, neighbourState, level, neighbourPos, direction));
    }

    private boolean connectsTo(BlockState state, BlockState neighbourState, BlockGetter level,
                               BlockPos neighbourPos, Direction direction) {
        if (direction.getAxis() == state.getValue(FACING).getAxis()) {
            return false;
        }
        if (neighbourState.getBlock() instanceof CargoPerforatedShelfBlock) {
            return neighbourState.getValue(FACING).getAxis() == state.getValue(FACING).getAxis();
        }
        return neighbourState.is(BlockTags.WALLS)
            || neighbourState.isFaceSturdy(level, neighbourPos, direction.getOpposite());
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos,
                                  CollisionContext context) {
        return shapeFor(state);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos,
                                           CollisionContext context) {
        return shapeFor(state);
    }

    /**
     * Mirrors {@link net.minecraft.world.level.block.IronBarsBlock}'s connected-face culling.
     * Without this, the model's capped connection face remains visible between two shelves.
     */
    @Override
    protected boolean skipRendering(BlockState state, BlockState adjacentState, Direction direction) {
        if (adjacentState.getBlock() instanceof CargoPerforatedShelfBlock
            && adjacentState.getValue(FACING).getAxis() == state.getValue(FACING).getAxis()
            && state.getValue(CONNECTION_BY_DIRECTION.get(direction))
            && adjacentState.getValue(CONNECTION_BY_DIRECTION.get(direction.getOpposite()))) {
            return true;
        }
        return super.skipRendering(state, adjacentState, direction);
    }

    private static VoxelShape shapeFor(BlockState state) {
        boolean planeNormalOnZ = state.getValue(FACING).getAxis() == Direction.Axis.Z;
        VoxelShape shape = planeNormalOnZ
            ? Block.box(7.0D, 7.0D, 0.0D, 9.0D, 9.0D, 16.0D)
            : Block.box(0.0D, 7.0D, 7.0D, 16.0D, 9.0D, 9.0D);

        if (state.getValue(UP)) shape = Shapes.or(shape, planeNormalOnZ
            ? Block.box(7.0D, 9.0D, 0.0D, 9.0D, 16.0D, 16.0D)
            : Block.box(0.0D, 9.0D, 7.0D, 16.0D, 16.0D, 9.0D));
        if (state.getValue(DOWN)) shape = Shapes.or(shape, planeNormalOnZ
            ? Block.box(7.0D, 0.0D, 0.0D, 9.0D, 7.0D, 16.0D)
            : Block.box(0.0D, 0.0D, 7.0D, 16.0D, 7.0D, 9.0D));

        if (planeNormalOnZ) {
            if (state.getValue(EAST)) shape = Shapes.or(shape,
                Block.box(9.0D, 7.0D, 0.0D, 16.0D, 9.0D, 16.0D));
            if (state.getValue(WEST)) shape = Shapes.or(shape,
                Block.box(0.0D, 7.0D, 0.0D, 7.0D, 9.0D, 16.0D));
        } else {
            if (state.getValue(SOUTH)) shape = Shapes.or(shape,
                Block.box(0.0D, 7.0D, 9.0D, 16.0D, 9.0D, 16.0D));
            if (state.getValue(NORTH)) shape = Shapes.or(shape,
                Block.box(0.0D, 7.0D, 0.0D, 16.0D, 9.0D, 7.0D));
        }
        return shape;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState result = state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            result = result.setValue(CONNECTION_BY_DIRECTION.get(rotation.rotate(direction)),
                state.getValue(CONNECTION_BY_DIRECTION.get(direction)));
        }
        return result;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, NORTH, EAST, SOUTH, WEST, UP, DOWN, WATERLOGGED);
    }
}
