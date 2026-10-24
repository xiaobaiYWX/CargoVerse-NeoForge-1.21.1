package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.block.PlayerTradeLogisticsTunnelBlock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import static cn.or15.cargoverse.playertrade.PlayerTradeTunnelShape.Kind.*;

/** Shared geometric ports for model selection, network traversal and permissions. Never loads chunks. */
public final class PlayerTradeTunnelConnections {
    public static boolean loaded(BlockGetter level, BlockPos pos) {
        if (level instanceof PlacementView view) return loaded(view.source, pos);
        return !(level instanceof ServerLevel server) || PlayerTradeLogisticsEndpoints.loaded(server, pos);
    }
    /** Preview the new piece's settled shape without mutating scheduled neighbor geometry. */
    static BlockGetter placementView(ServerLevel level, BlockPos pos) {
        var actual = at(level, pos);
        var predicted = effective(level, pos);
        return predicted == null || predicted == actual ? level : new PlacementView(level, pos.immutable(), predicted);
    }
    private record PlacementView(ServerLevel source, BlockPos placed, PlayerTradeTunnelShape shape) implements BlockGetter {
        @Override public net.minecraft.world.level.block.state.BlockState getBlockState(BlockPos pos) {
            if (!loaded(source, pos)) return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
            var state = source.getBlockState(pos);
            return pos.equals(placed) && state.getBlock() instanceof PlayerTradeLogisticsTunnelBlock
                ? state.setValue(PlayerTradeLogisticsTunnelBlock.SHAPE, shape) : state;
        }
        @Override public net.minecraft.world.level.block.entity.BlockEntity getBlockEntity(BlockPos pos) {
            return loaded(source, pos) ? source.getBlockEntity(pos) : null;
        }
        @Override public net.minecraft.world.level.material.FluidState getFluidState(BlockPos pos) {
            return loaded(source, pos) ? source.getFluidState(pos) : net.minecraft.world.level.material.Fluids.EMPTY.defaultFluidState();
        }
        @Override public int getHeight() { return source.getHeight(); }
        @Override public int getMinBuildHeight() { return source.getMinBuildHeight(); }
    }
    public static PlayerTradeTunnelShape at(BlockGetter level, BlockPos pos) {
        if (!loaded(level, pos)) return null;
        var state = level.getBlockState(pos);
        return state.getBlock() instanceof PlayerTradeLogisticsTunnelBlock ? state.getValue(PlayerTradeLogisticsTunnelBlock.SHAPE) : null;
    }
    public static PlayerTradeTunnelShape effective(BlockGetter level, BlockPos pos) {
        var shape = at(level, pos);
        if (shape == null) return null;
        var result = calculate(level, pos, shape);
        // A ramp occupies the space above its block. In particular, its rear flat node
        // cannot coexist above a previous ramp and create a third, overlapping inlet.
        if (result.kind() == RAMP && loaded(level, pos.above()) && !level.getBlockState(pos.above()).canBeReplaced()) return null;
        return result;
    }
    private static boolean aligned(PlayerTradeTunnelShape shape, Direction uphill) {
        if (shape == null) return false;
        int axisPorts = PlayerTradeTunnelShape.bit(uphill) | PlayerTradeTunnelShape.bit(uphill.getOpposite());
        return (shape.mask() & ~axisPorts) == 0 && (shape.flat() || shape.uphill() == uphill);
    }
    private static boolean flatContact(BlockGetter level, BlockPos pos, Direction direction) {
        var next = pos.relative(direction);
        if (!loaded(level, next)) return false;
        var other = at(level, next);
        if (other != null) return other.flat() || other.kind() != RAMP && other.gradePort() != direction.getOpposite();
        return PlayerTradeLogisticsEndpoints.connects(level.getBlockState(next), direction.getOpposite());
    }
    public static PlayerTradeTunnelShape calculate(BlockGetter level, BlockPos pos, PlayerTradeTunnelShape previous) {
        var directions = new ArrayList<Direction>();
        if (!previous.flat()) directions.add(previous.uphill());
        for (var direction : Direction.Plane.HORIZONTAL) if (!directions.contains(direction) && (previous.flat() || direction == previous.uphill()))
            directions.add(direction);
        // A settled upper landing can become the next ramp when built uphill.
        // Lower endpoints and junctions retain their same-height ports.
        for (var direction : directions) {
            if (previous.kind() == LOWER || !aligned(previous, direction)) continue;
            var high = pos.relative(direction).above();
            var landing = at(level, high);
            if (landing == null || !landing.flat() && landing.uphill() != direction || at(level, pos.relative(direction)) != null) continue;
            if (loaded(level, pos.above()) && !level.getBlockState(pos.above()).canBeReplaced()) continue;
            return PlayerTradeTunnelShape.incline(RAMP, direction, 0);
        }
        for (var direction : directions) {
            var forward = at(level, pos.relative(direction));
            if (forward != null && forward.kind() == RAMP && forward.uphill() == direction)
                return endpoint(level, pos, previous, LOWER, direction);
            var behind = at(level, pos.relative(direction.getOpposite()).below());
            if (behind != null && behind.kind() == RAMP && behind.uphill() == direction)
                return endpoint(level, pos, previous, UPPER, direction);
        }
        // Do not reserve a destroyed incline's port forever. Keep it only while the
        // adjacent chunk is unavailable; an unloaded block is not a removed block.
        if (!previous.flat()) {
            if (previous.kind() == RAMP) return previous;
            var attachment = previous.kind() == LOWER ? pos.relative(previous.uphill())
                : pos.relative(previous.uphill().getOpposite()).below();
            if (!loaded(level, attachment)) return endpoint(level, pos, previous, previous.kind(), previous.uphill());
        }
        int mask = 0;
        for (var direction : Direction.Plane.HORIZONTAL) if (!loaded(level, pos.relative(direction))
            ? previous.planarPort(direction) : flatContact(level, pos, direction)) mask |= PlayerTradeTunnelShape.bit(direction);
        return PlayerTradeTunnelShape.planar(mask, previous.axis());
    }
    private static PlayerTradeTunnelShape endpoint(BlockGetter level, BlockPos pos, PlayerTradeTunnelShape previous,
        PlayerTradeTunnelShape.Kind kind, Direction uphill) {
        var grade = kind == LOWER ? uphill : uphill.getOpposite();
        int mask = 0;
        for (var direction : Direction.Plane.HORIZONTAL) if (direction != grade && (!loaded(level, pos.relative(direction))
            ? previous.planarPort(direction) : flatContact(level, pos, direction))) mask |= PlayerTradeTunnelShape.bit(direction);
        return PlayerTradeTunnelShape.incline(kind, uphill, mask);
    }
    public static List<BlockPos> candidates(BlockPos pos, PlayerTradeTunnelShape shape) {
        var result = new ArrayList<BlockPos>();
        if (shape.flat()) {
            for (var direction : Direction.Plane.HORIZONTAL) if (shape.planarPort(direction)) result.add(pos.relative(direction));
        } else {
            var d = shape.uphill();
            if (shape.kind() == RAMP) {
                result.add(pos.relative(d).above());
                result.add(pos.relative(d.getOpposite()).below());
                result.add(pos.relative(d.getOpposite()));
            } else {
                result.add(shape.kind() == LOWER ? pos.relative(d) : pos.relative(d.getOpposite()).below());
                for (var direction : Direction.Plane.HORIZONTAL) if (shape.planarPort(direction)) result.add(pos.relative(direction));
            }
        }
        return result;
    }
    public static boolean linked(BlockPos a, PlayerTradeTunnelShape first, BlockPos b, PlayerTradeTunnelShape second) {
        if (first == null || second == null) return false;
        if (!candidates(a, first).contains(b) || !candidates(b, second).contains(a)) return false;
        if (first.flat() || second.flat()) return a.getY() == b.getY() && first.kind() != RAMP && second.kind() != RAMP;
        if (first.kind() == RAMP || second.kind() == RAMP) return first.uphill() == second.uphill();
        return a.getY() == b.getY();
    }
    public static List<BlockPos> affected(BlockPos pos) {
        var result = new ArrayList<BlockPos>(); result.add(pos);
        for (var direction : Direction.Plane.HORIZONTAL) for (int y = -1; y <= 1; y++) result.add(pos.relative(direction).above(y));
        return result;
    }
    private PlayerTradeTunnelConnections() {}
}
