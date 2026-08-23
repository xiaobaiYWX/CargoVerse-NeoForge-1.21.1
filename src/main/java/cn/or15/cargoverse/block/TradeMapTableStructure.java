package cn.or15.cargoverse.block;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Resolves one complete 2x2, 3x3, 4x4 or 5x5 coplanar chart-table structure. */
public record TradeMapTableStructure(BlockPos controller, Direction facing,
                                     Direction right, Direction down, int size,
                                     Vec3 center, AABB bounds) {
    public static final int MIN_SIZE = 2;
    public static final int MAX_SIZE = 5;
    private static final int MAX_MEMBERS = MAX_SIZE * MAX_SIZE;

    public static Optional<TradeMapTableStructure> resolve(BlockGetter level,
                                                            BlockPos start) {
        BlockState startState = level.getBlockState(start);
        if (!(startState.getBlock() instanceof TradeMapTableBlock)
            || !startState.hasProperty(TradeMapTableBlock.FACING)) {
            return Optional.empty();
        }
        Direction facing = startState.getValue(TradeMapTableBlock.FACING);
        Direction right = TradeMapTableOrientation.right(facing);
        Direction down = TradeMapTableOrientation.down(facing);
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        Set<BlockPos> members = new HashSet<>();
        queue.add(start.immutable());
        int minU = 0;
        int maxU = 0;
        int minV = 0;
        int maxV = 0;

        while (!queue.isEmpty()) {
            BlockPos current = queue.removeFirst();
            if (!members.add(current)) continue;
            if (members.size() > MAX_MEMBERS) return Optional.empty();
            int u = projection(start, current, right);
            int v = projection(start, current, down);
            minU = Math.min(minU, u);
            maxU = Math.max(maxU, u);
            minV = Math.min(minV, v);
            maxV = Math.max(maxV, v);
            enqueueMatching(level, current.relative(right), facing, members, queue);
            enqueueMatching(level, current.relative(right.getOpposite()), facing, members, queue);
            enqueueMatching(level, current.relative(down), facing, members, queue);
            enqueueMatching(level, current.relative(down.getOpposite()), facing, members, queue);
        }

        int width = maxU - minU + 1;
        int height = maxV - minV + 1;
        if (!isSupportedSquare(width, height, members.size())) return Optional.empty();
        BlockPos controller = start.relative(right, minU).relative(down, minV);
        BlockPos opposite = controller.relative(right, width - 1)
            .relative(down, height - 1);
        Vec3 center = new Vec3(
            (controller.getX() + opposite.getX()) * 0.5D + 0.5D,
            (controller.getY() + opposite.getY()) * 0.5D + 0.5D,
            (controller.getZ() + opposite.getZ()) * 0.5D + 0.5D);
        AABB bounds = new AABB(
            Math.min(controller.getX(), opposite.getX()),
            Math.min(controller.getY(), opposite.getY()),
            Math.min(controller.getZ(), opposite.getZ()),
            Math.max(controller.getX(), opposite.getX()) + 1.0D,
            Math.max(controller.getY(), opposite.getY()) + 1.0D,
            Math.max(controller.getZ(), opposite.getZ()) + 1.0D);
        return Optional.of(new TradeMapTableStructure(controller, facing, right, down,
            width, center, bounds));
    }

    static boolean isSupportedSquare(int width, int height, int count) {
        return width == height && width >= MIN_SIZE && width <= MAX_SIZE
            && count == width * height;
    }

    private static void enqueueMatching(BlockGetter level, BlockPos pos,
                                        Direction facing, Set<BlockPos> members,
                                        ArrayDeque<BlockPos> queue) {
        if (members.contains(pos)) return;
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof TradeMapTableBlock
            && state.hasProperty(TradeMapTableBlock.FACING)
            && state.getValue(TradeMapTableBlock.FACING) == facing) {
            queue.addLast(pos.immutable());
        }
    }

    private static int projection(BlockPos origin, BlockPos point, Direction axis) {
        return (point.getX() - origin.getX()) * axis.getStepX()
            + (point.getY() - origin.getY()) * axis.getStepY()
            + (point.getZ() - origin.getZ()) * axis.getStepZ();
    }
}
