package cn.or15.cargoverse.block;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A real straight rail cell: ordinary block placement and bounded redstone propagation only. */
public final class CargoRailBlock extends Block implements IWrenchable {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.AXIS;
    /** Outward normal of the supporting face, not the authored model's +Y direction. */
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    private static final int POWER_RANGE = 8;
    private static final VoxelShape FLOOR_BASE = Block.box(0, 0, 0, 16, 3, 16);
    private static final VoxelShape CEILING_BASE = Block.box(0, 13, 0, 16, 16, 16);
    private static final VoxelShape NORTH_BASE = Block.box(0, 0, 13, 16, 16, 16);
    private static final VoxelShape SOUTH_BASE = Block.box(0, 0, 0, 16, 16, 3);
    private static final VoxelShape EAST_BASE = Block.box(0, 0, 0, 3, 16, 16);
    private static final VoxelShape WEST_BASE = Block.box(13, 0, 0, 16, 16, 16);

    public CargoRailBlock() {
        super(Properties.of().mapColor(MapColor.METAL).strength(2.0F, 6.0F)
            .sound(SoundType.METAL).noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.Z)
            .setValue(FACING, Direction.UP).setValue(POWERED, false));
    }

    @Override protected MapCodec<? extends CargoRailBlock> codec() {
        return simpleCodec(properties -> new CargoRailBlock());
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = CargoRailMount.placementFace(context);
        BlockPos pos = context.getClickedPos();
        BlockState state = defaultBlockState().setValue(FACING, face)
            .setValue(AXIS, CargoRailMount.placementAxis(context, face));
        return state.canSurvive(context.getLevel(), pos) ? state : null;
    }

    private static boolean matches(BlockState state, Direction.Axis axis, Direction face) {
        return state.getBlock() instanceof CargoRailBlock && state.getValue(AXIS) == axis
            && state.getValue(FACING) == face;
    }

    private static boolean loaded(Level level, BlockPos pos) {
        return level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4);
    }

    /** Read real signal sources, never a neighbouring POWERED bit, so powered loops cannot latch. */
    private static boolean shouldPower(Level level, BlockPos pos, BlockState state) {
        if (level.hasNeighborSignal(pos)) return true;
        Direction.Axis axis = state.getValue(AXIS);
        Direction face = state.getValue(FACING);
        if (axis == face.getAxis()) return false;
        Direction positive = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE);
        for (Direction step : new Direction[]{positive, positive.getOpposite()}) {
            for (int distance = 1; distance <= POWER_RANGE; distance++) {
                BlockPos next = pos.relative(step, distance);
                if (!loaded(level, next) || !matches(level.getBlockState(next), axis, face)) break;
                if (level.hasNeighborSignal(next)) return true;
            }
        }
        return false;
    }

    private void updatePower(Level level, BlockPos pos) {
        if (level.isClientSide) return;
        BlockState current = level.getBlockState(pos);
        if (!current.is(this)) return;
        updateCellPower(level, pos, current);
        Direction positive = Direction.fromAxisAndDirection(current.getValue(AXIS), Direction.AxisDirection.POSITIVE);
        // Refresh the whole bounded affected span even if this cell stays lit from a second source.
        // Otherwise that unchanged cell would prevent the loss of the first source reaching its far side.
        for (Direction step : new Direction[]{positive, positive.getOpposite()}) {
            for (int distance = 1; distance <= POWER_RANGE; distance++) {
                BlockPos next = pos.relative(step, distance);
                if (!loaded(level, next)) break;
                BlockState neighbour = level.getBlockState(next);
                if (!matches(neighbour, current.getValue(AXIS), current.getValue(FACING))) break;
                updateCellPower(level, next, neighbour);
            }
        }
    }

    private static void updateCellPower(Level level, BlockPos pos, BlockState state) {
        boolean powered = shouldPower(level, pos, state);
        // Rails emit no redstone; update the bounded span explicitly without recursive neighbour storms.
        if (state.getValue(POWERED) != powered)
            level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
    }

    @Override protected void neighborChanged(BlockState state, Level level, BlockPos pos,
                                              Block neighbour, BlockPos neighbourPos, boolean moving) {
        updatePower(level, pos);
    }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
        super.onPlace(state, level, pos, previous, moving);
        if (!previous.is(this) || previous.getValue(AXIS) != state.getValue(AXIS)
            || previous.getValue(FACING) != state.getValue(FACING))
            updatePower(level, pos);
    }

    @Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return CargoRailMount.canSurvive(state, level, pos);
    }

    @Override protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour,
                                                LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (direction == state.getValue(FACING).getOpposite() && !state.canSurvive(level, pos))
            return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, direction, neighbour, level, pos, neighbourPos);
    }

    @Override public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return CargoRailMount.wrench(state, context);
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return CargoRailMount.rotate(state, rotation);
    }
    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return CargoRailMount.mirror(state, mirror);
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, FACING, POWERED);
    }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }
    @Override protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case UP -> FLOOR_BASE;
            case DOWN -> CEILING_BASE;
            case NORTH -> NORTH_BASE;
            case SOUTH -> SOUTH_BASE;
            case EAST -> EAST_BASE;
            case WEST -> WEST_BASE;
        };
    }
}
