package cn.or15.cargoverse.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

import static cn.or15.cargoverse.block.CargoRailBlock.AXIS;
import static cn.or15.cargoverse.block.CargoRailBlock.FACING;

/** Shared six-face mounting only. Does not grant capture, power or physics behaviour. */
final class CargoRailMount {
    private CargoRailMount() {}

    static Direction placementFace(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        BlockState clicked = context.getLevel().getBlockState(context.getClickedPos().relative(face.getOpposite()));
        // Extending an end inherits its mounting plane, rather than attaching to the end face.
        return isTrackMount(clicked) && clicked.getValue(AXIS) == face.getAxis() ? clicked.getValue(FACING) : face;
    }

    static Direction.Axis placementAxis(BlockPlaceContext context, Direction face) {
        Direction.Axis preferred = BlockPlacementFacing.inPlaneFacingPlayer(context, face).getAxis();
        Direction.Axis best = preferred;
        int bestScore = matchingNeighbours(context.getLevel(), context.getClickedPos(), face, preferred);
        for (Direction.Axis axis : Direction.Axis.values()) {
            if (axis == face.getAxis() || axis == preferred) continue;
            int score = matchingNeighbours(context.getLevel(), context.getClickedPos(), face, axis);
            if (score > bestScore) {
                best = axis;
                bestScore = score;
            }
        }
        return best;
    }

    private static int matchingNeighbours(Level level, BlockPos pos, Direction face, Direction.Axis axis) {
        Direction step = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE);
        int score = 0;
        for (Direction direction : new Direction[]{step, step.getOpposite()}) {
            BlockPos neighbour = pos.relative(direction);
            if (!level.getChunkSource().hasChunk(neighbour.getX() >> 4, neighbour.getZ() >> 4)) continue;
            BlockState state = level.getBlockState(neighbour);
            if (isTrackMount(state) && state.getValue(AXIS) == axis && state.getValue(FACING) == face) score++;
        }
        return score;
    }

    private static boolean isTrackMount(BlockState state) {
        return state.getBlock() instanceof CargoRailBlock || state.getBlock() instanceof CargoRailStopBlock;
    }

    static boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction face = state.getValue(FACING);
        BlockPos support = pos.relative(face.getOpposite());
        return level.getBlockState(support).isFaceSturdy(level, support, face);
    }

    static InteractionResult wrench(BlockState state, UseOnContext context) {
        if (context.getPlayer() == null || !context.getPlayer().mayBuild()) return InteractionResult.FAIL;
        for (Direction.Axis axis : Direction.Axis.values()) {
            if (axis == state.getValue(AXIS) || axis == state.getValue(FACING).getAxis()) continue;
            if (!context.getLevel().isClientSide)
                context.getLevel().setBlock(context.getClickedPos(), state.setValue(AXIS, axis), Block.UPDATE_ALL);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.FAIL;
    }

    static BlockState rotate(BlockState state, Rotation rotation) {
        Direction tangent = Direction.fromAxisAndDirection(state.getValue(AXIS), Direction.AxisDirection.POSITIVE);
        return state.setValue(AXIS, rotation.rotate(tangent).getAxis()).setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    static BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }
}
