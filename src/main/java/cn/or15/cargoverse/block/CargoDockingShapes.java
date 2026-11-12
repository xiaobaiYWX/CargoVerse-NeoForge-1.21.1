package cn.or15.cargoverse.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import java.util.EnumMap;
import java.util.Map;

/** Half-height docking housings. The inserted twistlock has no separate collision body. */
final class CargoDockingShapes {
    private static final Map<Direction, VoxelShape> CONNECTOR = shapes(2, 14);
    private static final Map<Direction, VoxelShape> PORT = shapes(0, 16);

    private CargoDockingShapes() {}

    static VoxelShape connector(Direction facing) { return CONNECTOR.get(facing); }
    static VoxelShape port(Direction facing) { return PORT.get(facing); }

    private static Map<Direction, VoxelShape> shapes(double min, double max) {
        Map<Direction, VoxelShape> result = new EnumMap<>(Direction.class);
        for (Direction facing : Direction.values()) {
            Vec3 a = CargoDockingConnectorTransform.transformPosition(facing, new Vec3(min / 16, 0, min / 16));
            Vec3 b = CargoDockingConnectorTransform.transformPosition(facing, new Vec3(max / 16, 0.5, max / 16));
            result.put(facing, Block.box(round(Math.min(a.x, b.x)), round(Math.min(a.y, b.y)),
                round(Math.min(a.z, b.z)), round(Math.max(a.x, b.x)), round(Math.max(a.y, b.y)),
                round(Math.max(a.z, b.z))));
        }
        return result;
    }

    private static double round(double coordinate) { return Math.rint(coordinate * 16); }
}
