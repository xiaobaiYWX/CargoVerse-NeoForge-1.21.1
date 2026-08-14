package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.joml.Vector3d;

import java.util.List;

/** Creates immutable group descriptions from topology data. */
final class CargoRailGroupFactory {
    private CargoRailGroupFactory() {
    }

    static RailGroup createPath(ServerSubLevel main, CargoRailPathSavedData.Path stored,
                                List<BlockPos> ownedMembers) {
        BlockPos controller = ownedMembers.stream().min(BlockPos::compareTo).orElseThrow();
        CargoRailPathGeometry path = CargoRailPathGeometry.create(stored);
        Vector3d startAxis = new Vector3d(path.startTangent);
        return new RailGroup(main, stored.id(), dominantAxis(startAxis), startAxis,
            new Vector3d(path.start), 0.0D, path.totalLength, ownedMembers, controller, path);
    }

    private static Direction.Axis dominantAxis(Vector3d vector) {
        double x = Math.abs(vector.x), y = Math.abs(vector.y), z = Math.abs(vector.z);
        return x >= y && x >= z ? Direction.Axis.X : y >= z ? Direction.Axis.Y : Direction.Axis.Z;
    }
}
