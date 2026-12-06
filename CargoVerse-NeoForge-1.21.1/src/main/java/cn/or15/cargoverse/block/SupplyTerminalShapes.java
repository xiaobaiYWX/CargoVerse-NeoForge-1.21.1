package cn.or15.cargoverse.block;

import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import static cn.or15.cargoverse.block.CargoUnloaderBlock.Part.*;

/** Supply console, inclined fascia and two rear drone berths in model coordinates. */
final class SupplyTerminalShapes {
    private static final Map<CargoUnloaderBlock.Part, BlockPos> CELLS = Map.of(
        CONTROLLER, BlockPos.ZERO,
        BOTTOM_FRONT_LEFT, new BlockPos(0, 0, -1),
        BOTTOM_FRONT_RIGHT, new BlockPos(1, 0, -1),
        BOTTOM_BACK_LEFT, new BlockPos(0, 0, 1),
        BOTTOM_BACK_CENTER, new BlockPos(1, 0, 0),
        BOTTOM_BACK_RIGHT, new BlockPos(1, 0, 1),
        TOP_FRONT_CENTER, new BlockPos(0, 1, 0),
        TOP_FRONT_RIGHT, new BlockPos(1, 1, 0),
        TOP_BACK_LEFT, new BlockPos(0, 1, -1),
        TOP_BACK_CENTER, new BlockPos(1, 1, -1)
    );

    private static final double[][] SOLIDS = {
        {0.625, 0, -0.625, 2, 0.75, 0.375},
        {0.63125, 0.4482233, -0.625, 1.99375, 0.8017767, -0.5},
        {0.63125, 0.3458027, -0.5, 1.99375, 0.8535534, -0.375},
        {0.63125, 0.3800068, -0.375, 1.99375, 0.9053301, -0.25},
        {0.63125, 0.4317835, -0.25, 1.99375, 0.9571068, -0.125},
        {0.63125, 0.4835602, -0.125, 1.99375, 1.0088835, 0},
        {0.63125, 0.5353369, 0, 1.99375, 1.0606602, 0.125},
        {0.63125, 0.5871136, 0.125, 1.99375, 1.1124369, 0.25},
        {0.63125, 0.6388903, 0.25, 1.99375, 1.1642136, 0.375},
        {0.63125, 0.690667, 0.375, 1.99375, 1.1805189, 0.5},
        {0.63125, 0.7424437, 0.5, 1.99375, 0.9737764, 0.5817885},
        {0.625, 0, 0.375, 2, 1.1875, 1},
        {0, 0, 1, 2, 1, 2},
        {0, 0, 0, 0.625, 1, 0.3125},
        {0.00625, 0.9482233, 0, 0.61875, 1.3017767, 0.125},
        {0.00625, 0.8964466, 0.125, 0.61875, 1.6035534, 0.25},
        {0.00625, 0.8446699, 0.25, 0.61875, 1.7506521, 0.375},
        {0.00625, 0.8086583, 0.375, 0.61875, 1.7241136, 0.5},
        {0.00625, 0.9005438, 0.5, 0.61875, 1.6723369, 0.625},
        {0.00625, 1.2023205, 0.625, 0.61875, 1.6205602, 0.75},
        {0.00625, 1.5040972, 0.75, 0.61875, 1.5687835, 0.7728701},
        {0, 0, 0.3125, 0.625, 1.75, 1}
    };
    private static final VoxelShape[][] CACHE = create();

    private SupplyTerminalShapes() {}

    static Set<CargoUnloaderBlock.Part> parts() { return CELLS.keySet(); }

    static BlockPos position(CargoUnloaderBlock.Part part, BlockPos controller, Direction facing) {
        BlockPos offset = CELLS.getOrDefault(part, BlockPos.ZERO);
        return controller.above(offset.getY()).relative(facing.getClockWise(), offset.getX())
            .relative(facing.getOpposite(), offset.getZ());
    }

    static VoxelShape get(CargoUnloaderBlock.Part part, Direction facing) {
        var shape = CACHE[part.ordinal()][facing.get2DDataValue()];
        return shape == null ? Shapes.empty() : shape;
    }

    private static VoxelShape[][] create() {
        var result = new VoxelShape[CargoUnloaderBlock.Part.values().length][4];
        for (var part : CELLS.keySet()) {
            for (var facing : Direction.Plane.HORIZONTAL) {
                result[part.ordinal()][facing.get2DDataValue()] = CargoUnloaderShapes.cell(CELLS.get(part),
                    position(part, BlockPos.ZERO, facing), facing, SOLIDS);
            }
        }
        return result;
    }
}
