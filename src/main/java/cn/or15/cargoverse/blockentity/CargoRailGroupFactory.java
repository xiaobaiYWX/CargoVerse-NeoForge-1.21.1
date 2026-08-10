package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.joml.Vector3d;

import java.util.List;
import java.util.UUID;

import static cn.or15.cargoverse.blockentity.CargoRailPhysics.axisVector;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.center;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.railAxisOrigin;
import static cn.or15.cargoverse.blockentity.CargoRailTypes.RailGroup;

/** Creates immutable group descriptions from topology data. */
final class CargoRailGroupFactory {
    private CargoRailGroupFactory() {
    }

    static RailGroup createLinear(ServerSubLevel main, Direction.Axis axis, List<BlockPos> members) {
        BlockPos controller = members.stream().min(BlockPos::compareTo).orElseThrow();
        Vector3d axisLocal = axisVector(axis);
        Vector3d origin = railAxisOrigin(controller, axis);
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        for (BlockPos member : members) {
            double t = new Vector3d(center(member)).sub(origin).dot(axisLocal);
            min = Math.min(min, t - 0.5D);
            max = Math.max(max, t + 0.5D);
        }
        return new RailGroup(main, UUID.randomUUID(), axis, axisLocal, origin,
            min, max, members, controller, null);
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
